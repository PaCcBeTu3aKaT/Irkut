package irkut;

import irkut.ast.Ast;
import irkut.backend.JvmBackend;
import irkut.lexer.Lexer;
import irkut.lexer.LanguagePack;
import irkut.parser.Parser;
import irkut.semantic.SemanticAnalyzer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class Compiler {
    public static final String VERSION = "1.0.0";

    public record Compiled(String className, String internalName, byte[] classBytes,
                           Ast.Program syntaxTree, SemanticAnalyzer.Result analysis,
                           java.util.Map<String,byte[]> extraClasses) {}

    private final ClassLoader externalLoader;
    private final boolean optimize;
    private final LanguagePack language;
    public Compiler() { this(Thread.currentThread().getContextClassLoader(),true); }
    public Compiler(ClassLoader loader) {this(loader,true);}
    public Compiler(ClassLoader loader,boolean optimize) {this(loader,optimize,LanguagePack.russian());}
    public Compiler(ClassLoader loader,boolean optimize,LanguagePack language) { this.externalLoader = loader;this.optimize=optimize;this.language=language; }

    public Compiled compile(Path file, Path root, boolean generate) throws IOException {
        return compile(file, root, generate, null);
    }
    public Compiled compile(Path file, Path root, boolean generate, String entry) throws IOException {
        return compile(file,root,generate,entry,false);
    }
    public Compiled compile(Path file,Path root,boolean generate,String entry,boolean library) throws IOException {
        if(Files.isDirectory(file)) return compileProject(file, root, generate, entry,library);
        if(library)throw new IllegalArgumentException("Для библиотеки нужен проект с irk.toml и kind = library");
        Path source = file.toAbsolutePath().normalize();
        if (!source.getFileName().toString().endsWith(".irk")) {
            throw new IllegalArgumentException("Ожидался исходный файл с расширением .irk");
        }
        String text = Files.readString(source, StandardCharsets.UTF_8);
        Ast.Program program = new Parser(source.toString(), new Lexer(source.toString(), text,language).scan()).parse();
        return compilePrograms(program, source, root, generate,false);
    }

    private Compiled compileProject(Path directory, Path root, boolean generate, String selectedEntry,boolean library) throws IOException {
        Path project=directory.toAbsolutePath().normalize();
        Path sourceRoot=Files.isDirectory(project.resolve("src/main/irk"))?project.resolve("src/main/irk"):project;
        java.util.List<Path> files;
        try(var stream=Files.walk(sourceRoot)) {
            files=stream.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".irk")
                && !p.toString().contains("/build/") && !p.toString().contains("/tests/"))
                .sorted().toList();
        }
        if(files.isEmpty())throw new IllegalArgumentException("Не найдены исходники .irk в каталоге "+sourceRoot);
        Path entryPath = null;
        if(library && selectedEntry!=null)throw new IllegalArgumentException("Библиотека не имеет точки входа");
        if(library)entryPath=files.getFirst();
        else if(selectedEntry!=null) {
            Path desired=Path.of(selectedEntry);
            Path resolved=desired.isAbsolute()?desired.toAbsolutePath().normalize():project.resolve(desired).normalize();
            for(Path path:files) if(path.equals(resolved) || path.endsWith(desired)) {
                if(entryPath!=null)throw new IllegalArgumentException("Неоднозначный --entry: "+selectedEntry);
                entryPath=path;
            }
        } else for(Path path:files) if(path.getFileName().toString().equals("main.irk")) {
            if(entryPath!=null)throw new IllegalArgumentException("В проекте несколько main.irk — укажите --entry");
            entryPath=path;
        }
        if(entryPath==null)throw new IllegalArgumentException("Нужно указать единственный main.irk или --entry");
        java.util.List<Ast.Stmt> all=new java.util.ArrayList<>();
        Ast.Program main=null;
        for(Path path:files) {
            Ast.Program unit=readSource(path);
            if(path.equals(entryPath)) { main=unit;all.addAll(unit.statements()); }
        }
        for(Path path:files) if(!path.equals(entryPath)) {
            Ast.Program unit=readSource(path);
            for(Ast.Stmt stmt:unit.statements()) {
                if(!(stmt instanceof Ast.Klass) && !(stmt instanceof Ast.Function))
                    throw new IllegalArgumentException("Исполняемые инструкции в файле объявлений запрещены: "+path);
                all.add(stmt);
            }
        }
        if(library)for(Ast.Stmt stmt:main.statements())
            if(!(stmt instanceof Ast.Klass) && !(stmt instanceof Ast.Function))
                throw new IllegalArgumentException("Исполняемые инструкции в библиотеке запрещены: "+entryPath);
        return compilePrograms(new Ast.Program(main.module(),main.imports(),all),entryPath,project,generate,library);
    }

    private Ast.Program readSource(Path file) throws IOException {
        String text=Files.readString(file,StandardCharsets.UTF_8);
        return new Parser(file.toString(),new Lexer(file.toString(),text,language).scan()).parse();
    }

    private Compiled compilePrograms(Ast.Program program, Path source, Path root, boolean generate,boolean library) {
        SemanticAnalyzer.Result result = new SemanticAnalyzer(source.toString(),externalLoader).analyze(program);
        var annotationCompiler=new irkut.backend.AnnotationCompiler(externalLoader);
        for(Ast.Stmt statement:program.statements())if(statement instanceof Ast.Function function) {
            annotationCompiler.compile(function.annotations,function.imports,function.sourceFile,
                    java.lang.annotation.ElementType.METHOD);
            for(Ast.Parameter param:function.parameters)
                annotationCompiler.compile(param.annotations,function.imports,function.sourceFile,
                        java.lang.annotation.ElementType.PARAMETER);
        }
        for(SemanticAnalyzer.ClassSymbol cls:result.classes()) {
            Ast.Klass klass=cls.syntax;
            annotationCompiler.compile(klass.annotations,klass.imports,klass.sourceFile,java.lang.annotation.ElementType.TYPE);
            for(Ast.Field field:klass.fields)
                annotationCompiler.compile(field.annotations,klass.imports,klass.sourceFile,java.lang.annotation.ElementType.FIELD);
            if(klass.constructor!=null) {
                annotationCompiler.compile(klass.constructor.annotations,klass.imports,klass.sourceFile,
                        java.lang.annotation.ElementType.CONSTRUCTOR);
                for(Ast.Parameter param:klass.constructor.parameters)
                    annotationCompiler.compile(param.annotations,klass.imports,klass.sourceFile,
                            java.lang.annotation.ElementType.PARAMETER);
            }
            for(Ast.Function method:klass.methods) {
                annotationCompiler.compile(method.annotations,klass.imports,klass.sourceFile,
                        java.lang.annotation.ElementType.METHOD);
                for(Ast.Parameter param:method.parameters)
                    annotationCompiler.compile(param.annotations,klass.imports,klass.sourceFile,
                            java.lang.annotation.ElementType.PARAMETER);
            }
        }
        String relative;
        Path normalizedRoot = root.toAbsolutePath().normalize();
        if (source.startsWith(normalizedRoot)) relative = normalizedRoot.relativize(source).toString();
        else relative = source.getFileName().toString();
        String hash = sha256(relative.replace('\\', '/')).substring(0, 12);
        String packageName = program.module().isEmpty() ? "irkut/script/" + hash : program.module().replace('.', '/');
        String internal = packageName + (library?"/$IrkutModule$":"/$IrkutEntry$") + hash;
        java.util.Map<String,String> classNames=new java.util.LinkedHashMap<>();
        for (SemanticAnalyzer.ClassSymbol cls:result.classes()) {
            String clsPackage=cls.syntax.module.isEmpty()?packageName:cls.syntax.module.replace('.', '/');
            String internalName=clsPackage+"/"+cls.syntax.name;
            classNames.put(cls.syntax.name,internalName);
            if(cls.syntax.enclosingName!=null)classNames.put(cls.syntax.name.replace('$','.'),internalName);
            if(!cls.syntax.module.isEmpty()) classNames.put(cls.syntax.module+"."+cls.syntax.name,internalName);
        }
        java.util.Set<String> allImports=new java.util.LinkedHashSet<>(program.imports());
        for(Ast.Stmt stmt:program.statements()) {
            if(stmt instanceof Ast.Klass cls)allImports.addAll(cls.imports);
            if(stmt instanceof Ast.Function fn)allImports.addAll(fn.imports);
        }
        for(String imp:allImports) if(!imp.endsWith(".*") && imp.lastIndexOf('.')>=0)
            classNames.putIfAbsent(imp.substring(imp.lastIndexOf('.')+1),imp.replace('.', '/'));
        java.util.Set<String> interfaceNames = new java.util.HashSet<>();
        for(SemanticAnalyzer.ClassSymbol cls:result.classes())
            if(cls.syntax.interfaceType)interfaceNames.add(cls.syntax.name);
        byte[] bytes;
        try {
            bytes = generate ? new JvmBackend().annotations(new irkut.backend.AnnotationCompiler(externalLoader)).classNames(classNames).interfaceNames(interfaceNames).optimized(optimize).generate(result, internal, source.getFileName().toString(),library) : null;
        } catch(IllegalStateException exception) {
            throw bytecodeDiagnostic(exception,source);
        }
        java.util.Map<String,byte[]> extras=new java.util.LinkedHashMap<>();
        if(generate) for(SemanticAnalyzer.ClassSymbol cls:result.classes()) {
            String binary=cls.syntax.name;
            String rootBinary=binary.contains("$")?binary.substring(0,binary.indexOf('$')):binary;
            java.util.List<irkut.backend.ClassFile.InnerClassDef> innerDefs=new java.util.ArrayList<>();
            java.util.List<String> members=new java.util.ArrayList<>();
            for(SemanticAnalyzer.ClassSymbol candidate:result.classes()) {
                Ast.Klass inner=candidate.syntax;
                if(inner.enclosingName==null || !inner.name.startsWith(rootBinary+"$"))continue;
                int visibility=inner.publicAccess?0x0001:inner.protectedAccess?0x0004:0x0002;
                int flags=visibility|0x0008|(inner.interfaceType?0x0600:0);
                innerDefs.add(new irkut.backend.ClassFile.InnerClassDef(
                    classNames.get(inner.name),classNames.get(inner.enclosingName),
                    inner.name.substring(inner.name.lastIndexOf('$')+1),flags));
                members.add(classNames.get(inner.name));
            }
            String host=cls.syntax.enclosingName==null?null:classNames.get(rootBinary);
            java.util.List<String> nestedMembers=cls.syntax.enclosingName==null?members:java.util.List.of();
            try {
                extras.put(classNames.get(binary),new JvmBackend().annotations(new irkut.backend.AnnotationCompiler(externalLoader)).classNames(classNames).interfaceNames(interfaceNames).optimized(optimize)
                        .nestMetadata(innerDefs,host,nestedMembers)
                        .generateClass(cls,classNames.get(binary),source.getFileName().toString()));
            } catch(IllegalStateException exception) {
                throw bytecodeDiagnostic(exception,source);
            }
        }
        return new Compiled(internal.replace('/', '.'), internal, bytes, program, result,extras);
    }

    private static RuntimeException bytecodeDiagnostic(IllegalStateException exception,Path source) {
        String text=exception.getMessage();
        if(text!=null && (text.startsWith("ИРК-JVM-0010:") || text.startsWith("ИРК-JVM-0011:"))) {
            return new irkut.source.DiagnosticException(text.substring(0,12),source.toString(),
                    0,0,1,1,text.substring(14).trim());
        }
        return exception;
    }

    public Path write(Compiled compiled, Path output) throws IOException {
        Path path = output.toAbsolutePath().resolve(compiled.internalName() + ".class");
        Files.createDirectories(path.getParent());
        Files.write(path, compiled.classBytes());
        for (java.util.Map.Entry<String,byte[]> extra:compiled.extraClasses().entrySet()) {
            Path objectPath=output.toAbsolutePath().resolve(extra.getKey()+".class");
            Files.createDirectories(objectPath.getParent());
            Files.write(objectPath,extra.getValue());
        }
        for(String resource:java.util.List.of(
                "иркут/коллекции/Список.class",
                "иркут/коллекции/СтруктурноеРавенство.class",
                "иркут/коллекции/Словарь.class",
                "иркут/коллекции/Множество.class",
                "иркут/коллекции/Массив.class",
                "иркут/коллекции/Массив$1.class",
                "иркут/числа/Преобразования.class",
                "иркут/математика/Математика.class",
                "иркут/математика/Случайный.class",
                "иркут/файлы/Файлы.class",
                "иркут/файлы/Чтение.class",
                "иркут/файлы/Запись.class",
                "иркут/текст/Текст.class",
                "иркут/основа/Проверки.class",
                "иркут/основа/Аргументы.class",
                "иркут/время/Длительность.class",
                "иркут/время/ДатаВремя.class",
                "иркут/консоль/Консоль.class",
                "иркут/ошибки/ОшибкаПустогоЗначения.class",
                "иркут/ошибки/ОшибкаГраниц.class",
                "иркут/ошибки/НетТакогоКлюча.class",
                "иркут/ошибки/АрифметическаяОшибка.class",
                "иркут/ошибки/ОшибкаФормата.class",
                "иркут/ошибки/ОшибкаВводаВывода.class")) {
            try(var input=Compiler.class.getClassLoader().getResourceAsStream(resource)) {
                if(input==null)throw new IOException("В дистрибутиве отсутствует стандартная библиотека: "+resource);
                Path target=output.toAbsolutePath().resolve(resource);
                Files.createDirectories(target.getParent());
                Files.write(target,input.readAllBytes());
            }
        }
        return path;
    }

    private static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
