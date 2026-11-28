package irkut.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record ProjectConfig(Path root, String name, String version, String kind,
                            String target, int jvmTarget, String entry, List<Path> dependencies,
                            String sourceLanguage, String diagnosticsLanguage, String languagePack, String languageSha256) {
    public static ProjectConfig load(Path directory) throws IOException {return load(directory,null,null);}
    public static ProjectConfig load(Path directory,String selectedEntry) throws IOException {return load(directory,selectedEntry,null);}
    public static ProjectConfig load(Path directory,String selectedEntry,String selectedTarget) throws IOException {
        Path root=directory.toAbsolutePath().normalize();
        Path manifest=root.resolve("irk.toml");
        if(!Files.isRegularFile(manifest))throw new IllegalArgumentException("Файл irk.toml не найден: "+manifest);
        boolean gradleProject=Files.exists(root.resolve("build.gradle.kts")) || Files.exists(root.resolve("build.gradle"));
        Map<String,String> values=readManifest(manifest);
        String gradleIntegration=values.get("build.gradle_integration");
        if(gradleIntegration!=null && !gradleIntegration.equals("managed"))
            throw new IllegalArgumentException("irk.toml: build.gradle_integration поддерживает только значение managed");
        if(gradleProject && !"managed".equals(gradleIntegration))
            throw new IllegalArgumentException("Gradle и irk.toml требуют явного build.gradle_integration = \"managed\"");
        if(!gradleProject && gradleIntegration!=null)
            throw new IllegalArgumentException("irk.toml: build.gradle_integration = managed требует build.gradle(.kts)");
        if(gradleProject && Files.exists(root.resolve("irk.lock")))
            throw new IllegalArgumentException("Gradle управляет зависимостями: одновременный irk.lock запрещён");
        String name=required(values,"project.name");
        String version=required(values,"project.version");
        String kind=required(values,"project.kind");
        String target=required(values,"build.target");
        if(selectedTarget!=null)target=selectedTarget;
        String jvm=required(values,"build.jvm_target");
        if(name.isBlank() || version.isBlank())throw new IllegalArgumentException("Имя и версия проекта не должны быть пустыми");
        if(!kind.equals("application") && !kind.equals("library"))throw new IllegalArgumentException("Неизвестный project.kind: "+kind);
        if(!target.equals("jvm"))throw new IllegalArgumentException("Неподдерживаемая build.target: "+target);
        int jvmTarget;
        try {jvmTarget=Integer.parseInt(jvm);} catch(NumberFormatException ex) {
            throw new IllegalArgumentException("build.jvm_target должен быть числом: "+jvm);
        }
        if(jvmTarget!=21)throw new IllegalArgumentException("Поддерживается только build.jvm_target = 21");
        String entry=values.get("build.entry");
        if(kind.equals("library") && (entry!=null || selectedEntry!=null))
            throw new IllegalArgumentException("Для library запрещён build.entry и --entry");
        if(entry!=null) {
            if(entry.isBlank())throw new IllegalArgumentException("build.entry не может быть пустым");
            Path path=root.resolve(entry).normalize();
            if(!path.startsWith(root))throw new IllegalArgumentException("build.entry выходит за пределы проекта");
            if(!path.toString().endsWith(".irk"))throw new IllegalArgumentException("build.entry должен указывать на файл .irk");
        }
        int sourceCount=0;
        Path sources=Files.isDirectory(root.resolve("src/main/irk"))?root.resolve("src/main/irk"):root;
        try(var stream=Files.walk(sources)) {
            sourceCount=(int)stream.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".irk") &&
                !p.startsWith(root.resolve("build")) && !p.startsWith(root.resolve("tests"))).count();
        }
        if(kind.equals("application") && sourceCount>1 && entry==null && selectedEntry==null)
            throw new IllegalArgumentException("В многoфайловом приложении требуется build.entry или флаг --entry");
        return new ProjectConfig(root,name,version,kind,target,jvmTarget,entry,readLock(root),
                values.getOrDefault("project.language","ru"),values.getOrDefault("diagnostics.language","ru"),
                values.get("project.language_pack"),values.get("project.language_sha256"));
    }

    private static String required(Map<String,String> values,String name) {
        String value=values.get(name);
        if(value==null)throw new IllegalArgumentException("В irk.toml отсутствует обязательное поле "+name);
        return value;
    }

    private static Map<String,String> readManifest(Path file) throws IOException {
        Map<String,String> values=new LinkedHashMap<>();
        Set<String> supported=Set.of("project.name","project.version","project.kind", "build.target","build.jvm_target","build.entry",
                "project.language","project.language_pack","project.language_sha256","diagnostics.language","build.gradle_integration");
        String section="";
        Set<String> sections=new java.util.HashSet<>();
        List<String> lines=Files.readAllLines(file,StandardCharsets.UTF_8);
        for(int i=0;i<lines.size();i++) {
            String line=uncomment(lines.get(i)).trim();
            if(i==0 && line.startsWith("\uFEFF"))line=line.substring(1);
            if(line.isEmpty())continue;
            if(line.startsWith("[") && line.endsWith("]")) {
                section=line.substring(1,line.length()-1).trim();
                if(!section.equals("project") && !section.equals("build") && !section.equals("diagnostics"))
                    throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": неподдерживаемая секция "+section);
                if(!sections.add(section))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": повторная секция "+section);
                continue;
            }
            int pos=line.indexOf('=');
            if(pos<1)throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": ожидалось имя = значение");
            String name=section+"."+line.substring(0,pos).trim();
            if(!supported.contains(name))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": неподдерживаемое поле "+name);
            if(values.containsKey(name))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": повторное поле "+name);
            String raw=line.substring(pos+1).trim();
            if(name.equals("build.jvm_target") && raw.matches("[0-9]+")) values.put(name,raw);
            else values.put(name,quoted(raw,"irk.toml, строка "+(i+1)));
        }
        return values;
    }

    private static String uncomment(String source) {
        boolean quoted=false;
        boolean escaped=false;
        for(int i=0;i<source.length();i++) {
            char ch=source.charAt(i);
            if(escaped){escaped=false;continue;}
            if(quoted && ch=='\\'){escaped=true;continue;}
            if(ch=='"')quoted=!quoted;
            if(ch=='#' && !quoted)return source.substring(0,i);
        }
        return source;
    }

    private static String quoted(String raw,String location) {
        if(raw.length()<2 || !raw.startsWith("\"") || !raw.endsWith("\""))
            throw new IllegalArgumentException(location+": требуется строка в двойных кавычках");
        String body=raw.substring(1,raw.length()-1);
        if(body.indexOf('"')>=0 || body.indexOf('\\')>=0)
            throw new IllegalArgumentException(location+": экранированные строки в этом профиле TOML не поддерживаются");
        return body;
    }

    private static List<Path> readLock(Path root) throws IOException {
        Path lock=root.resolve("irk.lock");
        if(!Files.exists(lock))return List.of();
        List<String> lines=Files.readAllLines(lock,StandardCharsets.UTF_8);
        List<Map<String,String>> artifacts=new ArrayList<>();
        Map<String,String> current=null;
        boolean versionSeen=false;
        for(int i=0;i<lines.size();i++) {
            String line=uncomment(lines.get(i)).trim();
            if(i==0 && line.startsWith("\uFEFF"))line=line.substring(1);
            if(line.isEmpty())continue;
            if(line.equals("[[artifact]]")) {
                current=new LinkedHashMap<>();artifacts.add(current);continue;
            }
            int sep=line.indexOf('=');
            if(sep<1)throw new IllegalArgumentException("irk.lock, строка "+(i+1)+": ожидалось имя = значение");
            String key=line.substring(0,sep).trim(),val=line.substring(sep+1).trim();
            if(current==null) {
                if(!key.equals("lock_version") || versionSeen || !val.equals("1"))
                    throw new IllegalArgumentException("irk.lock: ожидается lock_version = 1 до [[artifact]]");
                versionSeen=true;
            } else {
                if(!Set.of("path","version","sha256").contains(key) || current.containsKey(key))
                    throw new IllegalArgumentException("irk.lock: неизвестное или повторное поле "+key);
                current.put(key,quoted(val,"irk.lock, строка "+(i+1)));
            }
        }
        if(!versionSeen)throw new IllegalArgumentException("irk.lock: отсутствует lock_version = 1");
        List<Path> resolved=new ArrayList<>();
        for(Map<String,String> values:artifacts) {
            String filename=required(values,"path");
            String ver=required(values,"version");
            String digest=required(values,"sha256");
            if(ver.isBlank() || !digest.matches("[0-9a-fA-F]{64}"))
                throw new IllegalArgumentException("irk.lock: обязательны версия и SHA-256 (64 hex-символа)");
            Path path=root.resolve(filename).normalize();
            if(!path.startsWith(root) || !filename.endsWith(".jar"))
                throw new IllegalArgumentException("irk.lock: разрешены только локальные JAR внутри проекта: "+filename);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Зависимость из irk.lock отсутствует: "+path);
            if(!path.toRealPath().startsWith(root.toRealPath()))
                throw new IOException("Путь зависимости выходит за пределы проекта: "+path);
            String actual;
            try {
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                try(var input=Files.newInputStream(path)) {
                    byte[] buffer=new byte[8192];int len;
                    while((len=input.read(buffer))!=-1)sha.update(buffer,0,len);
                }
                actual=HexFormat.of().formatHex(sha.digest());
            } catch(NoSuchAlgorithmException ex) {throw new IllegalStateException(ex);}
            if(!actual.equalsIgnoreCase(digest))throw new IOException("Неверная контрольная сумма JAR: "+path);
            resolved.add(path);
        }
        return List.copyOf(resolved);
    }
}
