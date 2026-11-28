package иркут.консоль;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class Консоль {
    private Консоль() {}
    private static final BufferedReader INPUT=new BufferedReader(
        new InputStreamReader(System.in,StandardCharsets.UTF_8));
    public static String прочитать_строку() throws IOException {return INPUT.readLine();}
}
