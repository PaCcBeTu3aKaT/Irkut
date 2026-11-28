package irkut.project;

import irkut.Compiler;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class ProjectTests {
    private ProjectTests() {}

    public static int run(Path input,Compiler compiler,List<Path> dependencies) throws IOException,InterruptedException {
        Path root=input.toAbsolutePath().normalize();
        Path tests=Files.isDirectory(root.resolve("src/test/irk"))?root.resolve("src/test/irk"):root.resolve("tests");
        if(!Files.isDirectory(tests))throw new IllegalArgumentException("Не найден src/test/irk или tests: "+root);
        List<Path> files;
        try(var walk=Files.walk(tests)) {
            files=walk.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".irk"))
                    .sorted(Comparator.comparing(Path::toString)).toList();
        }
        if(files.isEmpty())throw new IllegalArgumentException("Нет тестовых .irk в каталоге "+tests);
        int passed=0;
        for(Path test:files) {
            Path temp=Files.createTempDirectory("irkut-user-test-");
            try {
                Compiler.Compiled result=compiler.compile(test,root,true);
                compiler.write(result,temp);
                List<String> arguments=new ArrayList<>(List.of(Path.of(System.getProperty("java.home"),"bin","java").toString(),
                        "-Xverify:all","-Dfile.encoding=UTF-8","-Dstdout.encoding=UTF-8","-cp"));
                StringBuilder cp=new StringBuilder(temp.toString());
                for(Path dependency:dependencies)cp.append(File.pathSeparator).append(dependency);
                arguments.add(cp.toString());arguments.add(result.className());
                Process process=new ProcessBuilder(arguments).redirectErrorStream(true).start();
                String actual=new String(process.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
                int exit=process.waitFor();
                Path expectation=test.resolveSibling(test.getFileName().toString().replaceFirst("\\.irk$",".stdout"));
                if(exit!=0 || Files.exists(expectation) && !actual.equals(Files.readString(expectation,StandardCharsets.UTF_8))) {
                    System.err.println("FAIL "+root.relativize(test)+" (exit="+exit+")");
                    System.err.print(actual);
                    return 1;
                }
                System.out.println("OK "+root.relativize(test));
                passed++;
            } catch(Exception failure) {
                System.err.println("FAIL "+root.relativize(test)+": "+failure.getMessage());
                return 1;
            } finally {ProjectCommands.deleteTree(temp);}
        }
        System.out.println("Тесты проекта: "+passed+"/"+files.size());
        return 0;
    }
}
