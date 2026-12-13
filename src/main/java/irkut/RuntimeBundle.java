package irkut;

import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.jar.JarFile;

/** Export only our own runtime, never dependencies or classes from a user's class path. */
public final class RuntimeBundle {
    private RuntimeBundle() {}
    private static final List<String> ASSETS = List.of(
        "irkut/science/llvm/linux-x86_64/libirkut_science_llvm.so",
        "irkut/science/vulkan/science.spv");

    private static Path location() throws IOException {
        try {
            return Path.of(RuntimeBundle.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IOException("Недоступен путь к компилятору", e);
        }
    }

    public static void configureVulkan(List<String> options) throws IOException {
        if (options.stream().anyMatch(s -> s.startsWith("-Dirkut.vulkan.helper="))) return;
        Path jar = location();
        if (!Files.isRegularFile(jar) || !jar.getParent().endsWith("dist")) return;
        Path helper = jar.getParent().resolveSibling("lib").resolve("irkut-vulkan-java.jar");
        if (Files.isRegularFile(helper)) options.add("-Dirkut.vulkan.helper=" + helper);
    }

    public static void addAdapters(List<Path> dependencies) throws IOException {
        Path jar = location();
        if (!Files.isRegularFile(jar) || !jar.getParent().endsWith("dist")) return;
        Path lib = jar.getParent().resolveSibling("lib");
        for (String file : List.of("irkut-base-javafx.jar", "irkut-base-gdx.jar", "irkut-science-commons.jar", "commons-math3-3.6.1.jar")) {
            Path adapter = lib.resolve(file);
            if (Files.isRegularFile(adapter) && dependencies.stream().noneMatch(p -> p.endsWith(file)))
                dependencies.add(adapter);
        }
    }

    static void exportTo(Path output) throws IOException {
        Path source = location();
        Path root = output.toAbsolutePath().normalize();
        if (Files.isDirectory(source)) {
            Path runtime = source.resolve("иркут");
            try (var files = Files.walk(runtime)) {
                for (Path from : files.filter(p -> p.toString().endsWith(".class")).toList()) {
                    try (InputStream input = Files.newInputStream(from)) {
                        write(root, source.relativize(from).toString(), input);
                    }
                }
            }
        } else {
            try (var jar = new JarFile(source.toFile())) {
                for (var entry : jar.stream().filter(e -> e.getName().startsWith("иркут/")
                        && e.getName().endsWith(".class")).toList()) {
                    try (var input = jar.getInputStream(entry)) {
                        write(root, entry.getName(), input);
                    }
                }
            }
        }
        // Gradle places classes and resources into different directories.
        for (String name : ASSETS) {
            try (var data = RuntimeBundle.class.getResourceAsStream("/" + name)) {
                if (data != null) write(root, name, data);
            }
        }
    }

    private static void write(Path root, String name, InputStream input) throws IOException {
        Path out = root.resolve(name).normalize();
        if (!out.startsWith(root)) throw new IOException("Некорректный путь ресурса " + name);
        publish(out, input.readAllBytes());
    }

    // Concurrent CLI invocations may share build/irkut-classes. Never truncate a
    // class or native resource that another JVM may be reading.
    static void publish(Path out, byte[] bytes) throws IOException {
        if (Files.isRegularFile(out, LinkOption.NOFOLLOW_LINKS)
                && Files.size(out) == bytes.length
                && java.util.Arrays.equals(Files.readAllBytes(out), bytes)) return;
        Path dir = Files.createDirectories(out.getParent());
        Path tmp = Files.createTempFile(dir, ".irkut-", ".tmp");
        try {
            Files.write(tmp, bytes);
            try {
                Files.move(tmp, out, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
