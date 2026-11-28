package irkut.semantic;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class GenericTypes {
    private GenericTypes() {}
    private static final Set<String> COLLECTIONS = Set.of("Список", "Словарь", "Множество", "Массив");
    public record Reference(String name, List<Reference> args, boolean nullable) {
        public Reference { args = List.copyOf(args); }
        public String canonical() {
            String shortName = name.startsWith("иркут.коллекции.") ? name.substring("иркут.коллекции.".length()) : name;
            return shortName + (args.isEmpty() ? "" : "<" + String.join(",", args.stream().map(Reference::canonical).toList()) + ">") + (nullable ? "?" : "");
        }
        public boolean collection() {
            return COLLECTIONS.contains(name) || name.startsWith("иркут.коллекции.") && COLLECTIONS.contains(name.substring("иркут.коллекции.".length()));
        }
        public String shortName() { return name.substring(name.lastIndexOf('.') + 1); }
    }

    public static Reference parse(String text) {
        if (text == null) return null;
        String cleaned = text.trim();
        boolean nullable = cleaned.endsWith("?");
        if (nullable) cleaned = cleaned.substring(0,cleaned.length()-1);
        int angle = cleaned.indexOf('<');
        if (angle < 0) return new Reference(cleaned, List.of(), nullable);
        if (!cleaned.endsWith(">")) throw new IllegalArgumentException("Некорректный обобщённый тип: " + text);
        String name = cleaned.substring(0, angle);
        if (name.isBlank()) throw new IllegalArgumentException("Отсутствует имя обобщённого типа");
        List<Reference> args = new ArrayList<>();
        String body=cleaned.substring(angle+1,cleaned.length()-1);
        int depth=0,from=0;
        for(int i=0;i<=body.length();i++) {
            if(i==body.length() || body.charAt(i)==',' && depth==0) {
                if(i==from) throw new IllegalArgumentException("Пустой параметр типа: "+text);
                args.add(parse(body.substring(from,i)));
                from=i+1;
            } else if(body.charAt(i)=='<') depth++;
            else if(body.charAt(i)=='>') {if(--depth<0)throw new IllegalArgumentException("Некорректные скобки: "+text);}
        }
        if(depth!=0)throw new IllegalArgumentException("Незакрытая обобщённая скобка: "+text);
        return new Reference(name,args,nullable);
    }
    public static String raw(String type) {
        if(type==null)return null;
        Reference ref=parse(type);
        return ref.name;
    }
    public static String collectionSignature(String type) {
        if(type==null)return null;
        Reference ref=parse(type);
        return !ref.args.isEmpty() ? new Reference(ref.name,ref.args,false).canonical() : null;
    }
}
