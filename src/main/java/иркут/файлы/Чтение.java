package иркут.файлы;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class Чтение implements AutoCloseable {
    private final BufferedReader reader;
    public Чтение(String путь) throws IOException {reader=Files.newBufferedReader(Path.of(путь),StandardCharsets.UTF_8);}
    public String прочитать_строку() throws IOException {return reader.readLine();}
    @Override public void close() throws IOException {reader.close();}
}
