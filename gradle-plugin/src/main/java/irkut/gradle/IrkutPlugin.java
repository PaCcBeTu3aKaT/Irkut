package irkut.gradle;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.compile.JavaCompile;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;

public final class IrkutPlugin implements Plugin<Project> {
    @Override
    public void apply(Project project) {
        project.getPlugins().apply(JavaPlugin.class);
        Configuration compiler = project.getConfigurations().create("irkutCompiler");
        compiler.setCanBeResolved(true);
        compiler.setCanBeConsumed(false);
        project.getDependencyLocking().lockAllConfigurations();
        Configuration javaCompile = project.getConfigurations().getByName("compileClasspath");
        Configuration javaRuntime = project.getConfigurations().getByName("runtimeClasspath");
        var output = project.getLayout().getBuildDirectory().dir("classes/irkut/main");
        if (!org.gradle.api.JavaVersion.current().isCompatibleWith(org.gradle.api.JavaVersion.VERSION_21)) {
            throw new org.gradle.api.GradleException("Irkut: для Gradle daemon требуется JDK 21 или новее");
        }
        TaskProvider<JavaExec> irkutCompile = project.getTasks().register("compileIrkut", JavaExec.class, task -> {
            task.setGroup("build");
            task.setDescription("Compiles src/main/irk to Gradle's class output (JVM 21)");
            task.getMainClass().set("irkut.cli.Main");
            task.classpath(compiler);
            task.getInputs().files(project.file("irk.toml"), project.fileTree("src/main/irk", tree -> tree.include("**/*.irk")));
            task.getInputs().files(javaCompile);
            task.getOutputs().dir(output);
            task.doFirst(ignored -> {
                requireManagedManifest(project);
                List<String> args = new ArrayList<>(List.of("собрать", "--project", project.getProjectDir().getAbsolutePath(),
                    "--output", output.get().getAsFile().getAbsolutePath(), "--gradle-classes"));
                appendClasspath(args, javaCompile);
                task.setArgs(args);
            });
        });
        project.getExtensions().getByType(SourceSetContainer.class).getByName("main").getOutput()
            .dir(Map.of("builtBy", irkutCompile), output);
        project.getTasks().named("compileJava", JavaCompile.class).configure(task -> {
            task.dependsOn(irkutCompile);
            task.setClasspath(task.getClasspath().plus(project.files(output)));
        });

        TaskProvider<JavaExec> irkutTest = project.getTasks().register("testIrkut", JavaExec.class, task -> {
            task.setGroup("verification");
            task.setDescription("Runs independent src/test/irk source tests using -Xverify:all");
            task.dependsOn("classes");
            task.getMainClass().set("irkut.cli.Main");
            task.classpath(compiler);
            task.getInputs().files(project.file("irk.toml"), project.fileTree("src/test/irk", tree -> tree.include("**/*.irk", "**/*.stdout")));
            task.doFirst(ignored -> {
                requireManagedManifest(project);
                List<String> args = new ArrayList<>(List.of("тестировать", "--project", project.getProjectDir().getAbsolutePath()));
                appendClasspath(args, javaRuntime);
                task.setArgs(args);
            });
        });
        project.getTasks().named("check").configure(task -> task.dependsOn(irkutTest));

        TaskProvider<JavaExec> irkutRun = project.getTasks().register("runIrkut", JavaExec.class, task -> {
            task.setGroup("application");
            task.setDescription("Runs an Irkut application with JVM -Xverify:all");
            task.dependsOn("classes");
            task.getMainClass().set("irkut.cli.Main");
            task.classpath(compiler);
            task.doFirst(ignored -> {
                requireManagedManifest(project);
                List<String> args = new ArrayList<>(List.of("запустить", "--project", project.getProjectDir().getAbsolutePath(),
                    "--output", output.get().getAsFile().getAbsolutePath()));
                appendClasspath(args, javaRuntime, project.getLayout().getBuildDirectory().dir("classes/java/main").get().getAsFile());
                task.setArgs(args);
            });
        });
    }

    private static void requireManagedManifest(Project project) {
        var manifest = project.file("irk.toml").toPath();
        if (!Files.isRegularFile(manifest)) {
            throw new org.gradle.api.GradleException("Irkut: irk.toml отсутствует в корне Gradle-проекта");
        }
        try {
            String config = Files.readString(manifest);
            if (!config.matches("(?ms).*^\\s*gradle_integration\\s*=\\s*\"managed\"\\s*(?:#.*)?$.*")) {
                throw new org.gradle.api.GradleException("Irkut: задайте [build] gradle_integration = \"managed\" в irk.toml");
            }
        } catch (java.io.IOException error) {
            throw new org.gradle.api.GradleException("Irkut: не удалось прочитать irk.toml", error);
        }
        if (Files.exists(project.file("irk.lock").toPath())) {
            throw new org.gradle.api.GradleException("Irkut: в Gradle-проекте запрещён irk.lock; используйте Gradle dependency locking");
        }
    }

    private static void appendClasspath(List<String> args, Configuration configuration, File... extra) {
        List<File> files = new ArrayList<>(configuration.getFiles());
        files.addAll(List.of(extra));
        if (!files.isEmpty()) {
            args.add("--classpath");
            args.add(files.stream().map(File::getAbsolutePath).collect(Collectors.joining(File.pathSeparator)));
        }
    }
}
