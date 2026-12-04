package irkut.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import irkut.lexer.Lexer;
import irkut.lexer.Token;

public final class SourceFormatter {
    private SourceFormatter() {}

    public static int format(Path input, boolean checkOnly) throws IOException {
        if(!Files.exists(input))throw new IllegalArgumentException("Путь не найден: "+input);
        List<Path> sources;
        if(Files.isDirectory(input)) {
            try(var walk=Files.walk(input)) {
                sources=walk.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".irk") &&
                        !p.toString().contains("/build/") && !p.toString().contains("\\\\build\\\\"))
                        .sorted(Comparator.comparing(Path::toString)).toList();
            }
        } else {
            if(!input.toString().endsWith(".irk"))throw new IllegalArgumentException("Ожидался .irk");
            sources=List.of(input);
        }
        if(sources.isEmpty())throw new IllegalArgumentException("Не найдены исходники .irk");
        int changed=0;
        for(Path source:sources) {
            String original=Files.readString(source,StandardCharsets.UTF_8);
            String formatted=formatText(original);
            if(!original.equals(formatted)) {
                changed++;
                if(!checkOnly)Files.writeString(source,formatted,StandardCharsets.UTF_8);
                System.out.println("FORMAT "+source);
            }
        }
        System.out.println("Форматирование: "+(sources.size()-changed)+" без изменений, "+changed+
                (checkOnly?" требуют форматирования":" изменено"));
        return checkOnly && changed>0 ? 1 : 0;
    }

    public static String formatText(String original) {
        String normalized=original.replace("\r\n","\n").replace('\r','\n');
        String[] lines=normalized.split("\n",-1);
        StringBuilder formatted=new StringBuilder();
        int indentation=0;
        boolean blockComment=false;
        boolean triple=false;
        for(int n=0;n<lines.length;n++) {
            String line=lines[n];
            if(n>0)formatted.append('\n');
            if(line.isBlank())continue;
            String stripped=line.stripLeading();
            if(triple || blockComment)formatted.append(line);
            else {
                int closing=0;
                while(closing<stripped.length() && stripped.charAt(closing)=='}')closing++;
                formatted.append("    ".repeat(Math.max(0,indentation-closing))).append(stripped.stripTrailing());
            }
            int delta=0;
            boolean string=false,charLit=false,escaped=false;
            for(int i=0;i<line.length();) {
                if(triple) {
                    if(line.startsWith("\"\"\"",i)){triple=false;i+=3;}
                    else i++;
                    continue;
                }
                if(blockComment) {
                    if(line.startsWith("###",i)){blockComment=false;i+=3;}
                    else i++;
                    continue;
                }
                if(string) {
                    char ch=line.charAt(i++);
                    if(escaped){escaped=false;continue;}
                    if(ch=='\\'){escaped=true;continue;}
                    if(ch=='"')string=false;
                    continue;
                }
                if(charLit) {
                    char ch=line.charAt(i++);
                    if(escaped){escaped=false;continue;}
                    if(ch=='\\'){escaped=true;continue;}
                    if(ch=='\'')charLit=false;
                    continue;
                }
                if(line.startsWith("###",i)){blockComment=true;i+=3;continue;}
                char ch=line.charAt(i);
                if(ch=='#')break;
                if(line.startsWith("\"\"\"",i)){triple=true;i+=3;continue;}
                if(ch=='"'){string=true;i++;continue;}
                if(ch=='\''){charLit=true;i++;continue;}
                if(ch=='{')delta++;
                if(ch=='}')delta--;
                i++;
            }
            indentation=Math.max(0,indentation+delta);
        }
        String result=formatted.toString();
        List<Token> before=new Lexer("source.irk",original).scan();
        List<Token> after=new Lexer("source.irk",result).scan();
        if(before.size()!=after.size())
            throw new IllegalArgumentException("Форматтер меняет структуру исходника");
        for(int i=0;i<before.size();i++) {
            if(before.get(i).kind()!=after.get(i).kind() ||
               !before.get(i).text().equals(after.get(i).text()))
                throw new IllegalArgumentException("Форматтер меняет содержимое исходника около токена "+i);
        }
        return result;
    }
}
