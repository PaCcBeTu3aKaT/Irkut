package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Неизменяемый упорядоченный набор цветов RGBA8; текстовый формат: один HEX на строку. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class Палитра {
    private final Цвет[] цвета;
    public Палитра(Цвет[] цвета) {
        if (цвета.length==0 || цвета.length>4096) throw new IllegalArgumentException("Палитра: 1–4096 цветов");
        this.цвета=цвета.clone(); for (Цвет ц:this.цвета) java.util.Objects.requireNonNull(ц);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра из_hex(String текст) {
        if (текст.length()>65536) throw new IllegalArgumentException("Слишком большая палитра");
        var список=new java.util.ArrayList<Цвет>();
        for (String строка:текст.split("\\R")) if (!строка.isBlank()) список.add(Цвет.из_hex(строка.strip()));
        return new Палитра(список.toArray(Цвет[]::new));
    }
    public int количество(){return цвета.length;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет цвет(int индекс){return цвета[индекс];}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет[] цвета(){return цвета.clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public String в_hex(){var текст=new StringBuilder();for(Цвет ц:цвета) текст.append(ц.в_hex()).append('\n');return текст.toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра открыть(String путь) throws java.io.IOException {
        try(var поток=java.nio.file.Files.newInputStream(java.nio.file.Path.of(путь))) {
            byte[] данные=поток.readNBytes(65537); if(данные.length>65536) throw new java.io.IOException("Слишком большая палитра");
            return из_hex(new String(данные,java.nio.charset.StandardCharsets.UTF_8));
        }
    }
    public void сохранить(String путь) throws java.io.IOException {
        var цель=java.nio.file.Path.of(путь).toAbsolutePath();var временный=java.nio.file.Files.createTempFile(цель.getParent(),".irk-palette-",".tmp");
        try {java.nio.file.Files.writeString(временный,в_hex(),java.nio.charset.StandardCharsets.UTF_8);
            try{java.nio.file.Files.move(временный,цель,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
            catch(java.nio.file.AtomicMoveNotSupportedException e){java.nio.file.Files.move(временный,цель,java.nio.file.StandardCopyOption.REPLACE_EXISTING);}
        }finally{java.nio.file.Files.deleteIfExists(временный);}
    }
    public int ближайший_индекс(Цвет цвет){int лучший=0;long расстояние=Long.MAX_VALUE;for(int i=0;i<цвета.length;i++){Цвет ц=цвета[i];long r=ц.красный()-цвет.красный(),g=ц.зелёный()-цвет.зелёный(),b=ц.синий()-цвет.синий(),a=ц.альфа()-цвет.альфа();long d=r*r+g*g+b*b+a*a;if(d<расстояние){расстояние=d;лучший=i;}}return лучший;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Цвет ближайший(Цвет цвет){return цвета[ближайший_индекс(цвет)];}
}
