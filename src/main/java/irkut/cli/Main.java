package irkut.cli;

import irkut.Compiler;
import irkut.lexer.LanguagePack;
import irkut.project.ProjectCommands;
import irkut.project.ProjectConfig;
import irkut.project.ProjectTests;
import irkut.project.SourceFormatter;
import irkut.source.DiagnosticException;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class Main {
    private Main() {}

    public static void main(String[] args) {
        int code=execute(args);
        if(code!=0)System.exit(code);
    }

    private static int execute(String[] args) {
        if(args.length==0 || args[0].equals("--help") || args[0].equals("помощь")) {
            System.out.println("Irkut "+Compiler.VERSION);
            System.out.println("irkut создать <каталог> | очистить <проект> | проверить|собрать|запустить|тестировать <файл.irk|проект> [--project каталог] [--entry файл] [--output каталог] [--classpath пути] [--module-path пути] [--add-modules модули] [--jvm-arg флаг] [--profile auto|jvm|balanced|performance] [--feature флаг] [--diagnostics json] [--lang ru|en] [--source-language id] [--language-pack irk-language.toml] [--language-sha256 hex] [--no-opt] [--dump-ir=hir|mir|lir] [--gradle-classes (Gradle only)] [-- аргументы]");
            System.out.println("irkut форматировать <файл.irk|каталог> [--check|--write]");
            System.out.println("English aliases: new, clean, check, build, run, test, format");
            System.out.println("Standalone-проекты: irk.toml, локальные зависимости: irk.lock");
            return 0;
        }
        if(args[0].equals("--version")) {System.out.println(Compiler.VERSION);return 0;}
        String command=switch(args[0]) {
            case "создать","new" -> "new";
            case "очистить","clean" -> "clean";
            case "проверить","check" -> "check";
            case "собрать","build" -> "build";
            case "запустить","run" -> "run";
            case "тестировать","test" -> "test";
            case "форматировать","format" -> "format";
            default -> null;
        };
        if(command==null)return usageError("Неизвестная команда: "+args[0]);
        if(command.equals("new") || command.equals("clean")) {
            if(args.length!=2)return usageError("Команда требует ровно один путь к проекту");
            try {
                if(command.equals("new"))System.out.println("Создан проект: "+ProjectCommands.create(Path.of(args[1])));
                else System.out.println("Удалено элементов: "+ProjectCommands.clean(Path.of(args[1])));
                return 0;
            } catch(IllegalArgumentException ex){return usageError(ex.getMessage());}
              catch(IOException ex){System.err.println("Ошибка файловой системы: "+ex.getMessage());return 3;}
        }
        if(command.equals("format")) {
            if(args.length<2 || args.length>3)return usageError("Форматирование: путь [--check|--write]");
            Path path=Path.of(args[1]);
            String mode=args.length==3?args[2]:"--write";
            if(!mode.equals("--check") && !mode.equals("--write"))return usageError("Ожидалось --check или --write");
            try {return SourceFormatter.format(path,mode.equals("--check"));}
            catch(IllegalArgumentException ex){return usageError(ex.getMessage());}
            catch(IOException ex){System.err.println(ex.getMessage());return 3;}
        }
        Path positional=null;
        Path projectOption=null;
        Path output=null;
        String entry=null;
        String classpath=null;
        String modulePath=null;
        String addModules=null;
        List<String> cliJvmArgs=new ArrayList<>();
        boolean outputExplicit=false;
        boolean gradleClasses=false;
        boolean json=false;
        boolean optimize=true;
        Compiler.IrDumpMode dumpMode=Compiler.IrDumpMode.NONE;
        String target=null;
        String sourceLanguage=null;
        String diagnosticLanguage=null;
        String languagePackPath=null;
        String languageSha256=null;
        String cliProfile=null;
        List<String> cliFeatures=new ArrayList<>();
        List<String> applicationArguments=new ArrayList<>();
        for(int i=1;i<args.length;i++) {
            String arg=args[i];
            if(arg.equals("--")) {
                if(!command.equals("run"))return usageError("-- допустимо только для запуска");
                for(int j=i+1;j<args.length;j++)applicationArguments.add(args[j]);
                break;
            }
            switch(arg) {
                case "--project" -> {
                    if(++i>=args.length)return usageError("После --project ожидается каталог");
                    projectOption=Path.of(args[i]);
                }
                case "--output" -> {
                    if(++i>=args.length)return usageError("После --output ожидается каталог");
                    output=Path.of(args[i]);outputExplicit=true;
                }
                case "--entry" -> {
                    if(++i>=args.length)return usageError("После --entry ожидается файл");
                    entry=args[i];
                }
                case "--classpath","--cp" -> {
                    if(++i>=args.length)return usageError("После --classpath ожидаются JAR или каталоги");
                    classpath=args[i];
                }
                case "--module-path","--mp" -> {
                    if(++i>=args.length)return usageError("После --module-path ожидаются пути к модулям");
                    modulePath=args[i];
                }
                case "--add-modules" -> {
                    if(++i>=args.length)return usageError("После --add-modules ожидается список модулей");
                    addModules=args[i];
                }
                case "--jvm-arg" -> {
                    if(++i>=args.length)return usageError("После --jvm-arg ожидается аргумент JVM");
                    cliJvmArgs.add(args[i]);
                }
                case "--target" -> {
                    if(++i>=args.length)return usageError("После --target ожидается цель");
                    target=args[i];
                }
                case "--no-opt" -> optimize=false;
                case "--dump-ir" -> {
                    if(++i>=args.length)return usageError("После --dump-ir ожидается hir, mir или lir");
                    dumpMode=parseDumpMode(args[i]);
                    if(dumpMode==null)return usageError("Поддерживается --dump-ir=hir|mir|lir");
                }
                case "--gradle-classes" -> gradleClasses=true;
                case "--source-language" -> {
                    if(++i>=args.length)return usageError("После --source-language ожидается id локали");
                    sourceLanguage=args[i];
                }
                case "--lang" -> {
                    if(++i>=args.length)return usageError("После --lang ожидается ru или en");
                    diagnosticLanguage=args[i];
                }
                case "--language-pack" -> {
                    if(++i>=args.length)return usageError("После --language-pack ожидается irk-language.toml");
                    languagePackPath=args[i];
                }
                case "--language-sha256" -> {
                    if(++i>=args.length)return usageError("После --language-sha256 ожидается контрольная сумма");
                    languageSha256=args[i];
                }
                case "--profile" -> {
                    if(++i>=args.length)return usageError("После --profile ожидается профиль исполнения");
                    cliProfile=args[i];
                }
                case "--feature" -> {
                    if(++i>=args.length)return usageError("После --feature ожидается имя флага");
                    cliFeatures.add(args[i]);
                }
                case "--diagnostics" -> {
                    if(++i>=args.length || !args[i].equals("json"))return usageError("Поддерживается --diagnostics json");
                    json=true;
                }
                default -> {
                    if(arg.startsWith("--dump-ir=")) {
                        dumpMode=parseDumpMode(arg.substring("--dump-ir=".length()));
                        if(dumpMode==null)return usageError("Поддерживается --dump-ir=hir|mir|lir");
                    } else if(arg.startsWith("--profile=")) {
                        cliProfile=arg.substring("--profile=".length());
                    } else if(arg.startsWith("--feature=")) {
                        cliFeatures.add(arg.substring("--feature=".length()));
                    } else {
                        if(arg.startsWith("--") || positional!=null)return usageError("Неизвестный параметр: "+arg);
                        positional=Path.of(arg);
                    }
                }
            }
        }
        if(gradleClasses && !command.equals("build"))return usageError("--gradle-classes допускается только для сборки");
        if(json && (command.equals("run") || command.equals("test")))
            return usageError("--diagnostics json недопустим для запуска и тестирования");
        if(projectOption!=null && positional!=null)return usageError("Используйте либо путь, либо --project");
        if(target!=null && !target.equals("jvm"))return usageError("Поддерживается только --target jvm");
        Path input=projectOption!=null?projectOption:positional;
        if(input==null)return usageError("Не указан исходный файл или проект");
        if(projectOption!=null && !Files.isDirectory(input))return usageError("--project требует каталог");
        try {
            ProjectConfig config=null;
            boolean directory=Files.isDirectory(input);
            if(directory && Files.exists(input.resolve("irk.toml")))config=ProjectConfig.load(input,entry,target);
            if(projectOption!=null && config==null)throw new IllegalArgumentException("--project требует файл irk.toml");
            if(config!=null && entry==null)entry=config.entry();
            if(sourceLanguage==null)sourceLanguage=config==null?"ru":config.sourceLanguage();
            if(diagnosticLanguage==null)diagnosticLanguage=config==null?"ru":config.diagnosticsLanguage();
            if(!diagnosticLanguage.equals("ru") && !diagnosticLanguage.equals("en"))
                throw new IllegalArgumentException("Неизвестная локаль --lang: "+diagnosticLanguage);
            String pinned=languageSha256!=null?languageSha256:config==null?null:config.languageSha256();
            String packFile=languagePackPath!=null?languagePackPath:config==null?null:config.languagePack();
            LanguagePack language;
            if(sourceLanguage.equals("ru")) {
                if(packFile!=null)throw new IllegalArgumentException("Встроенная локаль ru не принимает внешний языковой пакет");
                language=LanguagePack.russian();
            } else {
                if(packFile==null)throw new IllegalArgumentException("Для --source-language "+sourceLanguage+" требуется --language-pack и закреплённая SHA-256");
                Path pack=Path.of(packFile);
                if(config!=null && languagePackPath==null) {
                    pack=config.root().resolve(pack).normalize();
                    if(!pack.startsWith(config.root()))throw new IllegalArgumentException("Языковой пакет выходит за пределы проекта");
                }
                language=LanguagePack.load(pack,pinned,sourceLanguage);
            }
            if(gradleClasses && (config==null || !(Files.exists(config.root().resolve("build.gradle.kts")) || Files.exists(config.root().resolve("build.gradle")))))
                throw new IllegalArgumentException("--gradle-classes поддерживается только в Gradle-проекте с irk.toml");
            if(config!=null && config.kind().equals("library") && command.equals("run"))
                throw new IllegalArgumentException("Библиотека не имеет точки входа: используйте собрать");
            Path effectiveOutput=outputExplicit?output:(config!=null?config.root().resolve("build/irkut-classes"):Path.of("build/irkut-classes"));
            List<Path> dependencies=new ArrayList<>();
            if(classpath!=null)for(String path:classpath.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
                Path resolved=Path.of(path).toAbsolutePath().normalize();
                if(!Files.exists(resolved))throw new IOException("Зависимость отсутствует: "+resolved);
                dependencies.add(resolved);
            }
            if(config!=null && classpath==null)dependencies.addAll(config.dependencies());

            // Optional adapters are loaded by the same loader as user-supplied dependencies.
            irkut.RuntimeBundle.addAdapters(dependencies);
            String effectiveModulePath = modulePath != null ? modulePath : (config != null ? config.modulePath() : null);
            String effectiveAddModules = addModules != null ? addModules : (config != null ? config.addModules() : null);
            List<String> effectiveJvmArgs = new ArrayList<>();
            if (config != null && config.jvmArgs() != null) effectiveJvmArgs.addAll(config.jvmArgs());
            effectiveJvmArgs.addAll(cliJvmArgs);

            List<Path> resolvedModuleEntries = new ArrayList<>();
            List<Path> compileLoaderEntries = new ArrayList<>(dependencies);
            if (effectiveModulePath != null && !effectiveModulePath.isBlank()) {
                Path baseRoot = config != null ? config.root() : Path.of(".").toAbsolutePath().normalize();
                for (String rawEntry : effectiveModulePath.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
                    if (rawEntry.isBlank()) continue;
                    Path p = Path.of(rawEntry);
                    if (!p.isAbsolute()) p = baseRoot.resolve(p);
                    p = p.toAbsolutePath().normalize();
                    if (!Files.exists(p)) throw new IOException("Путь модулей отсутствует: " + p);
                    resolvedModuleEntries.add(p);
                    if (Files.isDirectory(p)) {
                        try (var stream = Files.list(p)) {
                            List<Path> jars = stream.filter(f -> Files.isRegularFile(f) && f.toString().endsWith(".jar"))
                                    .sorted().toList();
                            compileLoaderEntries.addAll(jars);
                        }
                        compileLoaderEntries.add(p);
                    } else {
                        compileLoaderEntries.add(p);
                    }
                }
            }

            List<URL> urls=new ArrayList<>();
            for(Path dependency:compileLoaderEntries)urls.add(dependency.toUri().toURL());
            String effectiveProfile = cliProfile != null ? cliProfile : (config != null ? config.executionProfile() : "auto");
            List<String> effectiveFeatures = new ArrayList<>();
            if (config != null && config.features() != null) effectiveFeatures.addAll(config.features());
            ProjectConfig.validateProfileAndFeatures(effectiveProfile, cliFeatures);
            for (String cf : cliFeatures) {
                effectiveFeatures.removeIf(f -> ProjectConfig.featureKey(f).equals(ProjectConfig.featureKey(cf)));
                effectiveFeatures.add(cf);
            }
            ProjectConfig.validateProfileAndFeatures(effectiveProfile, effectiveFeatures);

            try(URLClassLoader loader=new URLClassLoader(urls.toArray(URL[]::new),Main.class.getClassLoader())) {
                Compiler compiler=new Compiler(loader,optimize,language,dumpMode,effectiveProfile,effectiveFeatures);
                if(command.equals("test"))return ProjectTests.run(input,compiler,compileLoaderEntries);
                boolean library=config!=null && config.kind().equals("library");
                Compiler.Compiled compiled=compiler.compile(input,Path.of("."),!command.equals("check"),entry,library);
                Path libraryJar=null;
                if(command.equals("build") && library && !gradleClasses) {
                    Path temp=Files.createTempDirectory("irkut-library-classes-");
                    try {
                        compiler.write(compiled,temp);
                        Path destination=outputExplicit
                            ? (output.toString().endsWith(".jar")?output:output.resolve(config.name()+"-"+config.version()+".jar"))
                            : config.root().resolve("build/libs/"+config.name()+"-"+config.version()+".jar");
                        libraryJar=ProjectCommands.packageLibrary(temp,destination);
                    } finally {ProjectCommands.deleteTree(temp);}
                } else if(!command.equals("check"))compiler.write(compiled,effectiveOutput);
                if(json)System.out.println(jsonResult(true,null,diagnosticLanguage));
                else if(command.equals("check"))System.out.println((diagnosticLanguage.equals("en")?"Check succeeded: ":"Проверка успешна: ")+input);
                else if(command.equals("build")) {
                    if(library && !gradleClasses)System.out.println("Библиотека: "+libraryJar);
                    else {
                        System.out.println("Собран класс: "+compiled.className());
                        System.out.println("Каталог: "+effectiveOutput.toAbsolutePath().normalize());
                    }
                }
                if(command.equals("run")) {
                    List<String> run=new ArrayList<>();
                    run.add(Path.of(System.getProperty("java.home"),"bin","java").toString());
                    run.add("-Xverify:all");
                    run.add("-Dfile.encoding=UTF-8");
                    run.add("-Dstdout.encoding=UTF-8");
                    run.add("-Dstderr.encoding=UTF-8");
                    if (!resolvedModuleEntries.isEmpty()) {
                        run.add("--module-path");
                        StringBuilder mp = new StringBuilder();
                        for (int k = 0; k < resolvedModuleEntries.size(); k++) {
                            if (k > 0) mp.append(File.pathSeparator);
                            mp.append(resolvedModuleEntries.get(k));
                        }
                        run.add(mp.toString());
                    }
                    String vectorModule = java.lang.module.ModuleFinder.ofSystem().find("jdk.incubator.vector").isPresent()
                            ? "jdk.incubator.vector" : "";
                    String combinedModules = effectiveAddModules == null ? "" : effectiveAddModules.trim();
                    if (!vectorModule.isEmpty() && ("," + combinedModules.replace(" ", "") + ",").indexOf("," + vectorModule + ",") < 0) {
                        combinedModules = combinedModules.isEmpty() ? vectorModule : combinedModules + "," + vectorModule;
                    }
                    if (!combinedModules.isEmpty()) {
                        run.add("--add-modules");
                        run.add(combinedModules);
                    }
                    irkut.RuntimeBundle.configureVulkan(effectiveJvmArgs);
                    run.addAll(effectiveJvmArgs);
                    run.add("-cp");
                    StringBuilder cp=new StringBuilder(effectiveOutput.toAbsolutePath().normalize().toString());
                    for(Path dependency:dependencies)cp.append(File.pathSeparator).append(dependency);
                    if (!resolvedModuleEntries.isEmpty() && (effectiveAddModules == null || effectiveAddModules.isBlank())) {
                        for (Path entryPath : compileLoaderEntries) {
                            if (!dependencies.contains(entryPath)) cp.append(File.pathSeparator).append(entryPath);
                        }
                    }
                    run.add(cp.toString());
                    run.add(compiled.className());
                    run.addAll(applicationArguments);
                    Process process=new ProcessBuilder(run).inheritIO().start();
                    return process.waitFor();
                }
                return 0;
            }
        } catch(DiagnosticException ex) {
            if(json)System.out.println(jsonResult(false,ex,diagnosticLanguage));
            else printDiagnostic(ex,diagnosticLanguage);
            return 1;
        } catch(IllegalArgumentException ex) {
            boolean local=ex.getMessage()!=null && ex.getMessage().startsWith("ИРК-ЛОК-1301:");
            if(json)System.out.println(jsonResult(false,new DiagnosticException(local?"ИРК-ЛОК-1301":"ИРК-СБОР-0001",input.toString(),0,0,1,1,ex.getMessage()),diagnosticLanguage));
            else System.err.println(ex.getMessage());
            return 2;
        } catch(IOException ex) {
            if(json)System.out.println(jsonResult(false,new DiagnosticException("ИРК-СРЕДА-0001",input.toString(),0,0,1,1,ex.getMessage()),diagnosticLanguage));
            else System.err.println("Ошибка файловой системы: "+ex.getMessage());
            return 3;
        } catch(Exception ex) {
            System.err.println("Внутренняя ошибка компилятора: "+ex.getMessage());
            ex.printStackTrace(System.err);
            return 4;
        }
    }

    private static String jsonResult(boolean success,DiagnosticException error,String locale) {
        String prefix="{\"schema_version\":1,\"compiler_version\":\""+Compiler.VERSION+"\",\"success\":"+success+",\"diagnostics\":[";
        if(error==null)return prefix+"]}";
        return prefix+"{\"code\":\""+escape(error.code)+"\",\"severity\":\"error\",\"message\":\""+escape(localizedMessage(error,locale))+"\",\"file\":\""+escape(error.file)+"\",\"range\":{\"start_byte\":"+error.startByte+",\"end_byte\":"+error.endByte+",\"start_line\":"+error.line+",\"start_column\":"+error.column+",\"end_line\":"+error.endLine+",\"end_column\":"+error.endColumn+"},\"related\":[],\"notes\":[],\"fixes\":[]}]}";
    }

    private static String escape(String source) {
        StringBuilder b=new StringBuilder();
        for(int i=0;i<source.length();i++) {
            char c=source.charAt(i);
            switch(c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if(c<32)b.append(String.format("\\u%04x",(int)c));
                    else b.append(c);
                }
            }
        }
        return b.toString();
    }

    private static String localizedMessage(DiagnosticException error,String locale) {
        if(!"en".equals(locale))return error.getMessage();
        return switch(error.code) {
            case "ИРК-ДОСТ-0002" -> "Module-internal type is inaccessible from another module";
            case "ИРК-ЛОК-1301" -> "Invalid language package";
            case "ИРК-ИМЯ-0001" -> "Unknown or inaccessible source declaration";
            case "ИРК-СИН-0001" -> "Source syntax error: "+error.getMessage();
            default -> "[ru] "+error.getMessage();
        };
    }

    private static void printDiagnostic(DiagnosticException error,String locale) {
        System.err.println(error.file+":"+error.line+":"+error.column+": "+error.code+": "+localizedMessage(error,locale));
        try {
            Path path=Path.of(error.file);
            if(!Files.isRegularFile(path))return;
            List<String> lines=Files.readAllLines(path,StandardCharsets.UTF_8);
            if(error.line<=0 || error.line>lines.size())return;
            String line=lines.get(error.line-1);
            System.err.println("  "+line);
            int offset=Math.max(0,Math.min(error.column-1,line.codePointCount(0,line.length())));
            System.err.println("  "+" ".repeat(Math.min(offset,200))+"^");
        } catch(IOException | IllegalArgumentException ignored) {}
    }

    private static Compiler.IrDumpMode parseDumpMode(String raw) {
        return switch(raw.toLowerCase(java.util.Locale.ROOT)) {
            case "hir" -> Compiler.IrDumpMode.HIR;
            case "mir" -> Compiler.IrDumpMode.MIR;
            case "lir" -> Compiler.IrDumpMode.LIR;
            default -> null;
        };
    }

    private static int usageError(String message) {System.err.println(message);return 2;}
}
