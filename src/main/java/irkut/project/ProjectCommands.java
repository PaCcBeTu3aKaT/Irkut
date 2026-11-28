package irkut.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;

public final class ProjectCommands {
    private ProjectCommands() {}

    public static Path create(Path destination) throws IOException {
        Path root=destination.toAbsolutePath().normalize();
        if(Files.exists(root,LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Каталог уже существует: "+root);
        String name=root.getFileName().toString();
        if(!name.matches("[\\p{L}\\p{N}_. -]+"))
            throw new IllegalArgumentException("Для имени проекта допустимы буквы, цифры, _, - и .");
        Path sources=root.resolve("src/main/irk");
        Files.createDirectories(sources);
        Files.writeString(root.resolve("irk.toml"), "[project]\nname = \""+name+"\"\nversion = \"1.0.0\"\nkind = \"application\"\n\n[build]\ntarget = \"jvm\"\njvm_target = 21\nentry = \"src/main/irk/main.irk\"\n", StandardCharsets.UTF_8);
        Files.writeString(sources.resolve("main.irk"),"вывести(\"Иркут\")\n",StandardCharsets.UTF_8);
        return root;
    }

    public static Path packageLibrary(Path compiledClasses, Path jarPath) throws IOException {
        Path jar=jarPath.toAbsolutePath().normalize();
        if(!Files.isDirectory(compiledClasses))throw new IllegalArgumentException("Нет скомпилированных классов библиотеки");
        if(jar.getParent()!=null)Files.createDirectories(jar.getParent());
        java.util.List<Path> files;
        try(var walk=Files.walk(compiledClasses)) {
            files=walk.filter(Files::isRegularFile).sorted().toList();
        }
        if(files.isEmpty())throw new IllegalArgumentException("Пустая библиотека");
        try(java.util.jar.JarOutputStream stream=new java.util.jar.JarOutputStream(Files.newOutputStream(jar))) {
            for(Path file:files) {
                String name=compiledClasses.relativize(file).toString().replace('\\','/');
                java.util.jar.JarEntry entry=new java.util.jar.JarEntry(name);
                entry.setTime(0L);
                stream.putNextEntry(entry);
                Files.copy(file,stream);
                stream.closeEntry();
            }
        }
        return jar;
    }
    public static void deleteTree(Path root) throws IOException {
        if(!Files.exists(root))return;
        try(var walk=Files.walk(root)) {
            for(Path file:walk.sorted(Comparator.reverseOrder()).toList())Files.delete(file);
        }
    }

    public static int clean(Path directory) throws IOException {
        Path root=directory.toAbsolutePath().normalize();
        if(!Files.isRegularFile(root.resolve("irk.toml"),LinkOption.NOFOLLOW_LINKS))
            throw new IllegalArgumentException("Очистка разрешена только для каталога с irk.toml");
        Path build=root.resolve("build");
        if(!Files.exists(build,LinkOption.NOFOLLOW_LINKS))return 0;
        ArrayList<Path> files=new ArrayList<>();
        try(var walk=Files.walk(build)) {walk.forEach(files::add);}
        files.sort(Comparator.comparingInt((Path p)->p.getNameCount()).reversed());
        for(Path path:files)Files.delete(path);
        return files.size();
    }
}
