package irkut.lexer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class LanguagePack {
    private static final Map<String,String> KEYWORDS=createKeywords();
    private static final Map<String,String> SYMBOLS=Map.of("irkut.core.print","вывести");
    private final String id;
    private final String diagnosticsLocale;
    private final Map<String,String> forms;
    private final String sha256;

    private LanguagePack(String id,String diagnosticsLocale,Map<String,String> forms,String sha256) {
        this.id=id;
        this.diagnosticsLocale=diagnosticsLocale;
        this.forms=Map.copyOf(forms);
        this.sha256=sha256;
    }

    public static LanguagePack russian() {return new LanguagePack("ru","ru",Map.of(),"builtin:ru");}
    public String id(){return id;}
    public String diagnosticsLocale(){return diagnosticsLocale;}
    public String sha256(){return sha256;}
    public String canonical(String word){return forms.getOrDefault(word,word);}

    public static LanguagePack load(Path path,String expectedSha256,String expectedId) throws IOException {
        if(expectedSha256==null || !expectedSha256.matches("(?i)[0-9a-f]{64}"))
            throw invalid("Для внешнего языкового пакета требуется закреплённая SHA-256 (64 hex)");
        Path source=path.toAbsolutePath().normalize();
        if(!source.getFileName().toString().equals("irk-language.toml"))
            throw invalid("Файл языкового пакета должен называться irk-language.toml");
        if(!Files.isRegularFile(source))throw invalid("Языковой пакет не найден: "+source);
        byte[] bytes=Files.readAllBytes(source);
        String actual=sha256(bytes);
        if(!actual.equalsIgnoreCase(expectedSha256))throw invalid("Контрольная сумма языкового пакета не совпадает");
        String content;
        try {
            content=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch(CharacterCodingException exception) {throw invalid("Языковой пакет не является корректным UTF-8");}
        Map<String,String> header=new LinkedHashMap<>();
        Map<String,List<String>> keywords=new LinkedHashMap<>();
        Map<String,List<String>> aliases=new LinkedHashMap<>();
        String section="";
        for(String raw:content.split("\\R",-1)) {
            String line=stripComment(raw).trim();
            if(line.startsWith("\uFEFF"))line=line.substring(1);
            if(line.isEmpty())continue;
            if(line.matches("\\[(keywords|stdlib_aliases)\\]")) {section=line.substring(1,line.length()-1);continue;}
            int equal=line.indexOf('=');
            if(equal<1)throw invalid("Некорректная строка irk-language.toml: "+line);
            String key=line.substring(0,equal).trim();
            String value=line.substring(equal+1).trim();
            if(section.isEmpty()) {
                if(!Set.of("format_version","id","version","min_compiler","diagnostics_locale").contains(key))
                    throw invalid("Неизвестное поле пакета: "+key);
                String result=key.equals("format_version")?value:decodeString(value);
                if(header.putIfAbsent(key,result)!=null)throw invalid("Повторное поле: "+key);
            } else {
                String symbol=section.equals("stdlib_aliases")?decodeString(key):key;
                Map<String,List<String>> selected=section.equals("keywords")?keywords:aliases;
                if(selected.putIfAbsent(symbol,parseForms(value))!=null)throw invalid("Повторный ID: "+symbol);
            }
        }
        for(String required:List.of("format_version","id","version","min_compiler","diagnostics_locale"))
            if(!header.containsKey(required))throw invalid("Не указан параметр языкового пакета: "+required);
        if(!header.get("format_version").equals("1"))throw invalid("Требуется format_version = 1");
        String id=header.get("id");
        if(!id.matches("[a-z]{2,8}(-[A-Za-z0-9]{1,8})*"))throw invalid("Неверный BCP 47 id: "+id);
        if(!id.equals(expectedId))throw invalid("Запрошен язык "+expectedId+", а пакет содержит "+id);
        if(id.equals("ru"))throw invalid("Нельзя переопределять встроенный русский пакет");
        if(!header.get("version").matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[A-Za-z0-9.-]+)?"))
            throw invalid("Некорректная версия языкового пакета");
        String minimum=header.get("min_compiler");
        if(!minimum.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[A-Za-z0-9.-]+)?"))
            throw invalid("Некорректная min_compiler");
        if(compareVersion(minimum,"1.0.0")>0)throw invalid("Требуется более новый компилятор: "+minimum);
        if(!Set.of("ru","en").contains(header.get("diagnostics_locale")))
            throw invalid("Неизвестная локаль диагностики: "+header.get("diagnostics_locale"));
        if(!keywords.keySet().equals(KEYWORDS.keySet())) {
            Set<String> missing=new LinkedHashSet<>(KEYWORDS.keySet());missing.removeAll(keywords.keySet());
            Set<String> extra=new LinkedHashSet<>(keywords.keySet());extra.removeAll(KEYWORDS.keySet());
            throw invalid("Неполный реестр token_id; отсутствуют "+missing+", неизвестны "+extra);
        }
        Map<String,String> mapped=new HashMap<>();
        Map<String,String> owners=new HashMap<>();
        for(var entry:keywords.entrySet())
            for(String word:entry.getValue())addForm(mapped,owners,word,entry.getKey(),KEYWORDS.get(entry.getKey()));
        for(var entry:aliases.entrySet()) {
            if(!SYMBOLS.containsKey(entry.getKey()))throw invalid("Неизвестный stable_symbol_id: "+entry.getKey());
            for(String word:entry.getValue())addForm(mapped,owners,word,entry.getKey(),SYMBOLS.get(entry.getKey()));
        }
        return new LanguagePack(id,header.get("diagnostics_locale"),mapped,actual);
    }

    private static void addForm(Map<String,String> mapped,Map<String,String> owners,
                                String word,String stableId,String canonical) {
        if(word.isEmpty() || !validIdentifier(word))throw invalid("Некорректная Unicode-форма: "+word);
        String normalized=Normalizer.normalize(word,Normalizer.Form.NFC);
        String earlier=owners.putIfAbsent(normalized,stableId);
        if(earlier!=null && !earlier.equals(stableId))throw invalid("Конфликт форм: "+word+" ("+earlier+" / "+stableId+")");
        mapped.putIfAbsent(normalized,canonical);
    }

    private static boolean validIdentifier(String text) {
        int first=text.codePointAt(0);
        if(first!='_' && !Character.isUnicodeIdentifierStart(first))return false;
        return text.codePoints().skip(1).allMatch(c->c=='_' || Character.isUnicodeIdentifierPart(c));
    }

    private static List<String> parseForms(String value) {
        if(!value.startsWith("[") || !value.endsWith("]"))throw invalid("Ожидался TOML-массив строк: "+value);
        String inner=value.substring(1,value.length()-1).trim();
        if(inner.isEmpty())throw invalid("Массив форм не может быть пустым");
        List<String> result=new ArrayList<>();
        for(String fragment:inner.split(",",-1)) {
            String word=decodeString(fragment.trim());
            if(!word.equals(Normalizer.normalize(word,Normalizer.Form.NFC)))
                throw invalid("Форма языкового пакета должна быть нормализована как NFC: "+word);
            result.add(word);
        }
        return result;
    }
    private static String decodeString(String raw) {
        if(raw.length()<2 || !raw.startsWith("\"") || !raw.endsWith("\"") ||
           raw.substring(1,raw.length()-1).contains("\"") || raw.contains("\\"))
            throw invalid("Ожидалась простая TOML-строка без escape: "+raw);
        return raw.substring(1,raw.length()-1);
    }
    private static String stripComment(String source) {
        boolean string=false;
        for(int i=0;i<source.length();i++) {
            if(source.charAt(i)=='"')string=!string;
            if(source.charAt(i)=='#' && !string)return source.substring(0,i);
        }
        return source;
    }
    private static String sha256(byte[] content) {
        try {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static int compareVersion(String a,String b) {
        String[] left=a.split("-",2),right=b.split("-",2);
        String[] coreA=left[0].split("\\."),coreB=right[0].split("\\.");
        for(int i=0;i<3;i++) {
            int diff=Integer.compare(Integer.parseInt(coreA[i]),Integer.parseInt(coreB[i]));
            if(diff!=0)return diff;
        }
        if(left.length==1)return right.length==1?0:1;
        if(right.length==1)return -1;
        String[] preA=left[1].split("[.-]"),preB=right[1].split("[.-]");
        for(int i=0;i<Math.min(preA.length,preB.length);i++) {
            boolean numA=preA[i].matches("[0-9]+"),numB=preB[i].matches("[0-9]+");
            int diff=numA && numB ? Integer.compare(Integer.parseInt(preA[i]),Integer.parseInt(preB[i]))
                    : numA ? -1 : numB ? 1 : preA[i].compareTo(preB[i]);
            if(diff!=0)return diff;
        }
        return Integer.compare(preA.length,preB.length);
    }
    private static IllegalArgumentException invalid(String message){return new IllegalArgumentException("ИРК-ЛОК-1301: "+message);}

    private static Map<String,String> createKeywords() {
        Map<String,String> map=new LinkedHashMap<>();
        String[] entries={
            "MODULE=модуль","IMPORT=подключить","CLASS=класс","INTERFACE=интерфейс",
            "INTERNAL=внутренний","ABSTRACT=абстрактный","FINAL=окончательный","EXTENDS=наследует",
            "IMPLEMENTS=реализует","OVERRIDE=переопределить","PUBLIC=публичный","PRIVATE=приватный",
            "PROTECTED=защищённый","STATIC=общий","STATIC_ALT=статический","FUNCTION=функция",
            "RETURN=вернуть","LET=пусть","VAR=перем","PROPERTY=свойство","CONSTRUCTOR=создать",
            "GET=получить","SET=установить","THIS=это","SUPER=родитель","NEW=новый",
            "IF=если","ELSE=иначе","ELSEIF=инес","ELSEIF_ALT=иначеесли","WHILE=пока",
            "FOR=для","IN=в","BREAK=прервать","CONTINUE=продолжить",
            "TRY=попробовать","CATCH=поймать","FINALLY=наконец","THROW=выбросить",
            "USE=использовать","TRUE=истина","FALSE=ложь","NULL=пусто",
            "INT=целое32","LONG=целое64","DOUBLE=дробное64","FLOAT=дробное32",
            "BOOL=логическое","STRING=строка","NUMBER=число",
            "VOID=ничего","AND=и","OR=или","NOT=не","WHERE=где"
        };
        for(String s:entries) {
            int idx=s.indexOf('=');map.put(s.substring(0,idx),s.substring(idx+1));
        }
        return Map.copyOf(map);
    }
}
