package иркут.система;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Безопасный запуск внешних процессов с параллельным чтением потоков вывода и контролем таймаута.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.система")
public final class Процессы {
    private Процессы() {}

    public static long пид() {
        return ProcessHandle.current().pid();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПроцесса выполнить(String... команда) throws IOException {
        return запустить(ПараметрыПроцесса.команда(команда));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПроцесса запустить(ПараметрыПроцесса параметры) throws IOException {
        Objects.requireNonNull(параметры, "параметры");
        ProcessBuilder pb = new ProcessBuilder(параметры.команда());
        if (параметры.рабочий_каталог() != null) {
            pb.directory(параметры.рабочий_каталог().toFile());
        }
        if (!параметры.переменные().isEmpty()) {
            pb.environment().putAll(параметры.переменные());
        }

        long startNs = System.nanoTime();
        Process proc = pb.start();
        CompletableFuture<String> outFuture = CompletableFuture.supplyAsync(() -> readAll(proc.getInputStream()));
        CompletableFuture<String> errFuture = CompletableFuture.supplyAsync(() -> readAll(proc.getErrorStream()));

        try (OutputStream stdin = proc.getOutputStream()) {
            if (параметры.ввод() != null) {
                stdin.write(параметры.ввод().getBytes(StandardCharsets.UTF_8));
                stdin.flush();
            }
        }

        boolean finished;
        try {
            finished = proc.waitFor(параметры.таймаут_мс(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            destroyTree(proc);
            throw new IOException("Ожидание процесса прервано", interrupted);
        }

        if (!finished) {
            destroyTree(proc);
            long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
            return new РезультатПроцесса(-1, outFuture.join(), errFuture.join(), elapsedMs, true);
        }
        long elapsedMs = (System.nanoTime() - startNs) / 1_000_000L;
        return new РезультатПроцесса(proc.exitValue(), outFuture.join(), errFuture.join(), elapsedMs, false);
    }

    private static void destroyTree(Process proc) {
        proc.descendants().forEach(ProcessHandle::destroyForcibly);
        proc.destroyForcibly();
        try {
            proc.waitFor(1000, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static String readAll(InputStream in) {
        try (in) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "";
        }
    }
}
