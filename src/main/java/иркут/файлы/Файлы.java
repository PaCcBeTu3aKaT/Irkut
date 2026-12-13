package иркут.файлы;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Файлы {
    private Файлы() {}
    public static String прочитать_текст(String путь) throws IOException {
        return Files.readString(Path.of(путь),StandardCharsets.UTF_8);
    }
    public static void записать_текст(String путь,String текст) throws IOException {
        Files.writeString(Path.of(путь),текст,StandardCharsets.UTF_8);
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull,nonnull,nonnull")
    public static иркут.память.Буфер<Byte> отобразить(иркут.память.Арена арена,String путь,long смещение,long длина,boolean запись) throws IOException {
        return арена.отобразить_файл(путь,смещение,длина,запись);
    }
    public static Чтение открыть_чтение(String путь) throws IOException {return new Чтение(путь);}
    public static Запись открыть_запись(String путь) throws IOException {return new Запись(путь);}
}
