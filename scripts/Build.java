import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.jar.*;
import javax.tools.ToolProvider;

/** Offline, single-source builder shared by the Windows and Unix launchers. */
public class Build {
    static final String VERSION = "2.2.0";
    static final int RELEASE = 27;

    public static void main(String[] args) throws Exception {
        if (Runtime.version().feature() != RELEASE || ToolProvider.getSystemJavaCompiler() == null) {
            System.err.println("Для сборки Иркута 2.2.0 нужен полный JDK 27. Текущая Java " + Runtime.version());
            System.exit(2);
        }
        Path root = Path.of(args.length == 0 ? "." : args[0]).toAbsolutePath().normalize();
        Path sources = root.resolve("src/main/java"), resources = root.resolve("src/main/resources");
        if (!Files.isRegularFile(sources.resolve("irkut/Compiler.java")))
            throw new IOException("Не найдены исходники Иркута в " + sources);
        Path dist = Files.createDirectories(root.resolve("dist"));
        Path tmp = Files.createTempDirectory(dist, ".build-");
        try {
            Path classes = Files.createDirectory(tmp.resolve("classes"));
            var compiler = ToolProvider.getSystemJavaCompiler();
            try (var manager = compiler.getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8);
                 var tree = Files.walk(sources)) {
                var files = tree.filter(p -> p.toString().endsWith(".java")).sorted().toList();
                var options = List.of("--release", "" + RELEASE, "--add-modules", "jdk.incubator.vector",
                    "-encoding", "UTF-8", "-proc:none", "-d", classes.toString(), "-classpath", classes.toString());
                if (!compiler.getTask(null, manager, null, options, null,
                        manager.getJavaFileObjectsFromPaths(files)).call())
                    throw new IOException("Ошибка компиляции Иркута");
            }
            Path result = tmp.resolve("irkut-compiler.jar");
            try (var out = new JarOutputStream(new BufferedOutputStream(Files.newOutputStream(result)))) {
                entry(out, "META-INF/MANIFEST.MF");
                out.write(("Manifest-Version: 1.0\r\nMain-Class: irkut.cli.Main\r\n" +
                    "Implementation-Title: Irkut\r\nImplementation-Version: " + VERSION + "\r\n\r\n")
                    .getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
                add(out, classes);
                add(out, resources);
            }
            try (JarFile jf = new JarFile(result.toFile())) {
                for (String required : List.of("irkut/cli/Main.class", "иркут/цвета/Цвет.class",
                        "иркут/математика/Матрица.class", "иркут/физика/Механика.class",
                        "иркут/наука/внутреннее/ВекторныйSIMD.class",
                        "irkut/science/vulkan/science.spv",
                        "irkut/science/llvm/linux-x86_64/libirkut_science_llvm.so"))
                    if (jf.getJarEntry(required) == null) throw new IOException("В сборке отсутствует " + required);
            }
            Path target = dist.resolve("irkut-compiler.jar");
            try {
                Files.move(result, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(result, target, StandardCopyOption.REPLACE_EXISTING);
            }
            System.err.println("Собран Иркут " + VERSION + " → " + target);
        } finally {
            try (var paths = Files.walk(tmp)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    static void entry(JarOutputStream out, String name) throws IOException {
        var item = new JarEntry(name);
        item.setTimeLocal(LocalDateTime.of(2026, 12, 12, 0, 0));
        out.putNextEntry(item);
    }
    static void add(JarOutputStream out, Path dir) throws IOException {
        try (var tree = Files.walk(dir)) {
            for (var file : tree.filter(Files::isRegularFile).sorted().toList()) {
                entry(out, dir.relativize(file).toString().replace(File.separatorChar, '/'));
                Files.copy(file, out);
                out.closeEntry();
            }
        }
    }
}
