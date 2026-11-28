package иркут.файлы;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class Запись implements AutoCloseable {
    private final BufferedWriter writer;
    public Запись(String путь) throws IOException {
        writer=Files.newBufferedWriter(Path.of(путь),StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
    }
    public void записать(String текст) throws IOException {writer.write(текст);}
    public void записать_строку(String текст) throws IOException {writer.write(текст);writer.newLine();}
    @Override public void close() throws IOException {writer.close();}
}
