package irkut;

import irkut.ast.Ast;
import irkut.backend.JvmBackend;
import irkut.ir.irkir.Hir;
import irkut.ir.irkir.HirBuilder;
import irkut.ir.irkir.IrPrinter;
import irkut.ir.irkir.IrVerifier;
import irkut.ir.irkir.JvmLir;
import irkut.ir.irkir.Mir;
import irkut.ir.irkir.MirBuilder;
import irkut.ir.irkir.MirOptimizer;
import irkut.ir.irkir.MirToJvmLir;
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
import java.util.Map;

public final class Compiler {
    public static final String VERSION = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION;

    public enum IrDumpMode { NONE, HIR, MIR, LIR }

    public record Compiled(String className, String internalName, byte[] classBytes,
                           Ast.Program syntaxTree, SemanticAnalyzer.Result analysis,
                           Map<String,byte[]> extraClasses,
                           Map<String,byte[]> nativeArtifacts,
                           Map<String,byte[]> spirvModules,
                           Map<String,String> buildMetadata,
                           Hir.Module hirModule,
                           Mir.Module mirModule,
                           JvmLir.Module lirModule) {
        public Compiled(String className, String internalName, byte[] classBytes,
                        Ast.Program syntaxTree, SemanticAnalyzer.Result analysis,
                        Map<String,byte[]> extraClasses) {
            this(className, internalName, classBytes, syntaxTree, analysis, extraClasses,
                 Map.of(), Map.of(), Map.of("compiler_version", VERSION, "jvm_target", "27"),
                 null, null, null);
        }
    }

    private final ClassLoader externalLoader;
    private final boolean optimize;
    private final LanguagePack language;
    private final IrDumpMode dumpMode;
    private final String executionProfile;
    private final java.util.List<String> features;

    public Compiler() { this(Thread.currentThread().getContextClassLoader(), true); }
    public Compiler(ClassLoader loader) { this(loader, true); }
    public Compiler(ClassLoader loader, boolean optimize) { this(loader, optimize, LanguagePack.russian(), IrDumpMode.NONE); }
    public Compiler(ClassLoader loader, boolean optimize, LanguagePack language) { this(loader, optimize, language, IrDumpMode.NONE); }
    public Compiler(ClassLoader loader, boolean optimize, LanguagePack language, IrDumpMode dumpMode) {
        this(loader, optimize, language, dumpMode, "auto", java.util.List.of());
    }
    public Compiler(ClassLoader loader, boolean optimize, LanguagePack language, IrDumpMode dumpMode,
                    String executionProfile, java.util.List<String> features) {
        String effectiveProfile = executionProfile == null ? "auto" : executionProfile;
        java.util.List<String> effectiveFeatures = features == null ? java.util.List.of() : java.util.List.copyOf(features);
        irkut.project.ProjectConfig.validateProfileAndFeatures(effectiveProfile, effectiveFeatures);
        this.externalLoader = loader;
        this.optimize = optimize;
        this.language = language;
        this.dumpMode = dumpMode == null ? IrDumpMode.NONE : dumpMode;
        this.executionProfile = effectiveProfile;
        this.features = effectiveFeatures;
    }

    private boolean enabled(String flag) { return irkut.project.ProjectConfig.featureEnabled(executionProfile, features, flag); }

    public Compiled compile(Path file, Path root, boolean generate) throws IOException {
        return compile(file, root, generate, null);
    }
    public Compiled compile(Path file, Path root, boolean generate, String entry) throws IOException {
        return compile(file, root, generate, entry, false);
    }
    public Compiled compile(Path file, Path root, boolean generate, String entry, boolean library) throws IOException {
        if (Files.isDirectory(file)) return compileProject(file, root, generate, entry, library);
        if (library) throw new IllegalArgumentException("Для библиотеки нужен проект с irk.toml и kind = library");
        Path source = file.toAbsolutePath().normalize();
        if (!source.getFileName().toString().endsWith(".irk")) {
            throw new IllegalArgumentException("Ожидался исходный файл с расширением .irk");
        }
        String text = Files.readString(source, StandardCharsets.UTF_8);
        Ast.Program program = new Parser(source.toString(), new Lexer(source.toString(), text, language).scan()).parse();
        return compilePrograms(program, source, root, generate, false);
    }

    private Compiled compileProject(Path directory, Path root, boolean generate, String selectedEntry, boolean library) throws IOException {
        Path project = directory.toAbsolutePath().normalize();
        Path sourceRoot = Files.isDirectory(project.resolve("src/main/irk")) ? project.resolve("src/main/irk") : project;
        java.util.List<Path> files;
        try (var stream = Files.walk(sourceRoot)) {
            files = stream.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".irk")
                && !java.util.stream.StreamSupport.stream(sourceRoot.relativize(p).spliterator(), false)
                    .anyMatch(part -> part.toString().equals("build") || part.toString().equals("tests")))
                .sorted().toList();
        }
        if (files.isEmpty()) throw new IllegalArgumentException("Не найдены исходники .irk в каталоге " + sourceRoot);
        Path entryPath = null;
        if (library && selectedEntry != null) throw new IllegalArgumentException("Библиотека не имеет точки входа");
        if (library) entryPath = files.getFirst();
        else if (selectedEntry != null) {
            Path desired = Path.of(selectedEntry);
            Path resolved = desired.isAbsolute() ? desired.toAbsolutePath().normalize() : project.resolve(desired).normalize();
            for (Path path : files) if (path.equals(resolved) || path.endsWith(desired)) {
                if (entryPath != null) throw new IllegalArgumentException("Неоднозначный --entry: " + selectedEntry);
                entryPath = path;
            }
        } else for (Path path : files) if (path.getFileName().toString().equals("main.irk")) {
            if (entryPath != null) throw new IllegalArgumentException("В проекте несколько main.irk — укажите --entry");
            entryPath = path;
        }
        if (entryPath == null) throw new IllegalArgumentException("Нужно указать единственный main.irk или --entry");
        java.util.List<Ast.Stmt> all = new java.util.ArrayList<>();
        Ast.Program main = null;
        for (Path path : files) {
            Ast.Program unit = readSource(path);
            if (path.equals(entryPath)) { main = unit; all.addAll(unit.statements()); }
        }
        for (Path path : files) if (!path.equals(entryPath)) {
            Ast.Program unit = readSource(path);
            for (Ast.Stmt stmt : unit.statements()) {
                if (!(stmt instanceof Ast.Klass) && !(stmt instanceof Ast.Function))
                    throw new IllegalArgumentException("Исполняемые инструкции в файле объявлений запрещены: " + path);
                all.add(stmt);
            }
        }
        if (library) for (Ast.Stmt stmt : main.statements())
            if (!(stmt instanceof Ast.Klass) && !(stmt instanceof Ast.Function))
                throw new IllegalArgumentException("Исполняемые инструкции в библиотеке запрещены: " + entryPath);
        return compilePrograms(new Ast.Program(main.module(), main.imports(), all), entryPath, project, generate, library);
    }

    private Ast.Program readSource(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        return new Parser(file.toString(), new Lexer(file.toString(), text, language).scan()).parse();
    }

    private Compiled compilePrograms(Ast.Program program, Path source, Path root, boolean generate, boolean library) {
        SemanticAnalyzer.Result result = new SemanticAnalyzer(source.toString(), externalLoader, enabled("strict-metadata")).analyze(program);
        var annotationCompiler = new irkut.backend.AnnotationCompiler(externalLoader);
        for (Ast.Stmt statement : program.statements()) if (statement instanceof Ast.Function function) {
            annotationCompiler.compile(function.annotations, function.imports, function.sourceFile,
                    java.lang.annotation.ElementType.METHOD);
            for (Ast.Parameter param : function.parameters)
                annotationCompiler.compile(param.annotations, function.imports, function.sourceFile,
                        java.lang.annotation.ElementType.PARAMETER);
        }
        for (SemanticAnalyzer.ClassSymbol cls : result.classes()) {
            Ast.Klass klass = cls.syntax;
            annotationCompiler.compile(klass.annotations, klass.imports, klass.sourceFile, java.lang.annotation.ElementType.TYPE);
            for (Ast.Field field : klass.fields)
                annotationCompiler.compile(field.annotations, klass.imports, klass.sourceFile, java.lang.annotation.ElementType.FIELD);
            for (Ast.Function ctor : klass.constructors) {
                annotationCompiler.compile(ctor.annotations, ctor.imports, ctor.sourceFile,
                        java.lang.annotation.ElementType.CONSTRUCTOR);
                for (Ast.Parameter param : ctor.parameters)
                    annotationCompiler.compile(param.annotations, klass.imports, klass.sourceFile,
                            java.lang.annotation.ElementType.PARAMETER);
            }
            for (Ast.Function method : klass.methods) {
                annotationCompiler.compile(method.annotations, klass.imports, klass.sourceFile,
                        java.lang.annotation.ElementType.METHOD);
                for (Ast.Parameter param : method.parameters)
                    annotationCompiler.compile(param.annotations, klass.imports, klass.sourceFile,
                            java.lang.annotation.ElementType.PARAMETER);
            }
        }
        String relative;
        Path normalizedRoot = root.toAbsolutePath().normalize();
        if (source.startsWith(normalizedRoot)) relative = normalizedRoot.relativize(source).toString();
        else relative = source.getFileName().toString();
        String hash = sha256(relative.replace('\\', '/')).substring(0, 12);
        String packageName = program.module().isEmpty() ? "irkut/script/" + (Character.isJavaIdentifierStart(hash.charAt(0)) ? hash : "_" + hash) : program.module().replace('.', '/');
        String internal = packageName + (library ? "/$IrkutModule$" : "/$IrkutEntry$") + hash;
        java.util.Map<String, String> classNames = new java.util.LinkedHashMap<>();
        for (SemanticAnalyzer.ClassSymbol cls : result.classes()) {
            String clsPackage = cls.syntax.module.isEmpty() ? packageName : cls.syntax.module.replace('.', '/');
            String internalName = clsPackage + "/" + cls.syntax.name;
            classNames.put(cls.syntax.name, internalName);
            if (cls.syntax.enclosingName != null) classNames.put(cls.syntax.name.replace('$', '.'), internalName);
            if (!cls.syntax.module.isEmpty()) classNames.put(cls.syntax.module + "." + cls.syntax.name, internalName);
        }
        java.util.Set<String> allImports = new java.util.LinkedHashSet<>(program.imports());
        for (Ast.Stmt stmt : program.statements()) {
            if (stmt instanceof Ast.Klass cls) allImports.addAll(cls.imports);
            if (stmt instanceof Ast.Function fn) allImports.addAll(fn.imports);
        }
        for (String imp : allImports) if (!imp.endsWith(".*") && imp.lastIndexOf('.') >= 0)
            classNames.putIfAbsent(imp.substring(imp.lastIndexOf('.') + 1), imp.replace('.', '/'));
        java.util.Set<String> interfaceNames = new java.util.HashSet<>();
        for (SemanticAnalyzer.ClassSymbol cls : result.classes())
            if (cls.syntax.interfaceType) interfaceNames.add(cls.syntax.name);

        // Unified 3-level SSA ИРК-IR (HIR -> MIR -> IrVerifier -> JVM-LIR)
        Hir.Module hirModule = new HirBuilder().build(program, result, source.getFileName().toString(), internal, library, classNames);
        Mir.Module mirModule = new MirBuilder(new irkut.interop.JavaInterop(externalLoader, enabled("strict-metadata")), enabled("debug-scopes"), enabled("switch-opt"), optimize && enabled("mir-primitive-lists"), optimize && enabled("mir-primitive-hashes")).build(hirModule);
        irkut.ir.irkir.RegionAnalysis.verify(mirModule,source,hirModule,new irkut.interop.JavaInterop(externalLoader, enabled("strict-metadata")));
        irkut.ir.irkir.LayoutAnalysis.apply(mirModule);
        var genericInstantiations = dumpMode == IrDumpMode.MIR ? irkut.ir.irkir.GenericInstantiations.collect(mirModule) : java.util.Map.<String,Integer>of();
        java.util.Map<String,irkut.ir.irkir.GenericClassStorage.Plan> genericStorage = java.util.Map.of();
        java.util.Map<String,irkut.ir.irkir.MultiGenericClassStorage.Plan> multiStorage = java.util.Map.of();
        java.util.Map<String,irkut.ir.irkir.NominalGenericStorage.Plan> nominalStorage = java.util.Map.of();
        if (optimize) {
            if (enabled("mir-generic-mutable-sra")) irkut.ir.irkir.GenericClassScalarization.runMutable(mirModule, hirModule, enabled("mir-generic-mutable-cfg"), enabled("mir-generic-mutable-liveness"), enabled("mir-generic-mutable-ipa"));
            if (enabled("mir-generic-classes")) irkut.ir.irkir.GenericClassScalarization.run(mirModule, hirModule, enabled("mir-aggregate-ipa"));
            if (enabled("mir-generic-nested-sra") && !enabled("debug-scopes")) {
                var rewritten = irkut.ir.irkir.GenericClassScalarization.runNested(mirModule, hirModule, enabled("mir-generic-nested-mutable"), enabled("mir-generic-nominal-sra"));
                if (enabled("mir-generic-nested-mutable")) irkut.ir.irkir.GenericClassScalarization.runMutable(mirModule, hirModule, enabled("mir-generic-mutable-cfg"), enabled("mir-generic-mutable-liveness"), enabled("mir-generic-mutable-ipa"), rewritten);
            }
            if (enabled("mir-project-rta-inline") && !enabled("debug-scopes")) mirModule=irkut.ir.irkir.ProjectRta.inlineGuards(mirModule,hirModule);
            if (enabled("mir-exact-inline")) irkut.ir.irkir.ExactReceiverInlining.run(mirModule, hirModule, enabled("mir-exact-hierarchy"), enabled("mir-project-ipa"));
            if (enabled("mir-tail-recursion") && enabled("mir-extended-tail") && enabled("mir-mutual-tail")) mirModule=irkut.ir.irkir.MutualTailRecursion.run(mirModule,hirModule,enabled("mir-mutual-tail-members"),enabled("mir-tail-defaults"),enabled("mir-mutual-tail-effects"),enabled("mir-shared-tail-dispatch"),enabled("mir-tail-computed-defaults"),enabled("mir-mutual-tail-memory"),enabled("mir-tail-rich-defaults"),enabled("mir-tail-generic-owners"),enabled("mir-tail-large-groups"),enabled("mir-tail-cfg-defaults"),enabled("mir-tail-nullable-bank"),enabled("mir-tail-debug-bindings"),enabled("mir-tail-reference-defaults"),enabled("mir-tail-protected-body") && enabled("mir-mutual-tail-protected"),enabled("mir-mutual-tail-local-calls"),enabled("mir-tail-transitive-calls"),enabled("mir-tail-reference-calls"),enabled("mir-tail-array-write-calls") && enabled("mir-mutual-tail-memory") && enabled("mir-mutual-tail-effects"),enabled("mir-tail-generic-alpha"),enabled("mir-tail-dispatch-cost"),enabled("jvm-slot-coalescing"));
            if (enabled("mir-tail-recursion")) mirModule=irkut.ir.irkir.TailRecursion.run(mirModule,hirModule,enabled("mir-extended-tail"),enabled("mir-tail-defaults"),enabled("mir-tail-computed-defaults"),enabled("mir-tail-rich-defaults"),enabled("mir-tail-generic-owners"),enabled("mir-tail-cfg-defaults"),enabled("mir-tail-protected-body"),enabled("mir-tail-reference-defaults"),enabled("mir-mutual-tail-local-calls"),enabled("mir-tail-transitive-calls"),enabled("mir-tail-reference-calls"),enabled("mir-tail-array-write-calls") && enabled("mir-mutual-tail-memory") && enabled("mir-mutual-tail-effects"));
            irkut.ir.irkir.TailContract.verify(program,mirModule,source);
            mirModule=irkut.ir.irkir.InlineContract.apply(program,mirModule,source,enabled("mir-cfg-inline"));
            if (enabled("mir-cfg-inline")) mirModule=irkut.ir.irkir.ScalarCfgInlining.run(mirModule,hirModule,enabled("mir-exact-inline"),enabled("mir-exact-hierarchy"),enabled("mir-cfg-inline-cost"));
            if (enabled("mir-scalar-closures") && !enabled("debug-scopes")) mirModule=irkut.ir.irkir.LocalScalarClosures.run(mirModule, enabled("mir-higher-order-closures"),enabled("mir-higher-order-cfg"),enabled("mir-cfg-inline-cost"),enabled("mir-higher-order-memory"),enabled("mir-higher-order-writes"));
            mirModule=MirOptimizer.optimize(mirModule, executionProfile, features);
            if (enabled("mir-array-map-reduce-fusion") && !enabled("debug-scopes")) mirModule=irkut.ir.irkir.ArrayMapReduceFusion.run(mirModule, executionProfile);
            if (enabled("mir-total-calls")) irkut.ir.irkir.TotalCalls.run(mirModule, enabled("mir-value-numbering"), enabled("mir-licm"), executionProfile);
            if (enabled("mir-readonly-calls") && enabled("mir-value-numbering")) irkut.ir.irkir.ReadOnlyCalls.run(mirModule, executionProfile);
            if (enabled("mir-generic-nominal-functions") && enabled("mir-generic-specialization") && !enabled("debug-scopes")) mirModule=irkut.ir.irkir.GenericSpecialization.runNominal(mirModule, hirModule, executionProfile);
            if (enabled("mir-generic-storage")) genericStorage = irkut.ir.irkir.GenericClassStorage.run(mirModule, hirModule, executionProfile, enabled("mir-generic-storage-compact"), enabled("mir-generic-storage-final"), enabled("mir-generic-storage-cost"), enabled("mir-generic-storage-mutable-initial"));
            if (enabled("mir-generic-storage") && enabled("mir-generic-storage-multi")) multiStorage = irkut.ir.irkir.MultiGenericClassStorage.run(mirModule, hirModule, executionProfile, enabled("mir-generic-storage-cost"), enabled("mir-generic-storage-poly"), enabled("mir-generic-storage-extended"));
            if (enabled("mir-generic-nominal-storage") && !enabled("debug-scopes")) {
                var occupied = new java.util.HashSet<>(genericStorage.keySet()); occupied.addAll(multiStorage.keySet());
                nominalStorage = irkut.ir.irkir.NominalGenericStorage.run(mirModule, hirModule, executionProfile, occupied);
            }
        }
        if (!optimize) {
            irkut.ir.irkir.TailContract.verify(program,mirModule,source);
            irkut.ir.irkir.InlineContract.apply(program,mirModule,source,false);
        }
        if ("jvm".equals(executionProfile)) for (var fn : mirModule.functions()) {
            var effects = java.util.EnumSet.noneOf(Mir.Effect.class);
            effects.addAll(fn.summaryEffects.asSet());
            effects.remove(Mir.Effect.GPU_ELIGIBLE); effects.remove(Mir.Effect.LLVM_ELIGIBLE);
            fn.summaryEffects = new Mir.EffectMask(effects);
        }
        IrVerifier.verifyOrThrow(mirModule);
        var callGraph = enabled("mir-callgraph") ? irkut.ir.irkir.CallGraph.analyze(mirModule, hirModule, executionProfile, optimize && enabled("mir-exact-hierarchy"), enabled("mir-project-ipa")) : null;
        JvmLir.Module lirModule = new MirToJvmLir(optimize && enabled("jvm-slot-coalescing")).lower(mirModule);

        if (dumpMode == IrDumpMode.HIR) {
            System.out.print(IrPrinter.dumpHir(hirModule));
        } else if (dumpMode == IrDumpMode.MIR) {
            System.out.print(irkut.ir.irkir.GenericInstantiations.dump(genericInstantiations));
            System.out.print(irkut.ir.irkir.GenericClassStorage.dump(genericStorage));
            System.out.print(irkut.ir.irkir.MultiGenericClassStorage.dump(multiStorage));
            System.out.print(irkut.ir.irkir.NominalGenericStorage.dump(nominalStorage));
            System.out.print(IrPrinter.dumpMir(mirModule));
            if (callGraph != null) {
                System.out.print(callGraph.dump());
                if (enabled("mir-project-ipa")) System.out.print(irkut.ir.irkir.ProjectCallGraph.dump(mirModule, hirModule, callGraph, new irkut.interop.JavaInterop(externalLoader)));
                if (enabled("mir-project-rta")) System.out.print(irkut.ir.irkir.ProjectRta.dump(mirModule, hirModule));
            }
        } else if (dumpMode == IrDumpMode.LIR) {
            System.out.print(IrPrinter.dumpLir(lirModule));
        }

        byte[] bytes;
        try {
            bytes = generate ? new JvmBackend()
                .loader(externalLoader)
                    .condyConstants(enabled("condy-constants"))
                    .primitiveLists(optimize && enabled("mir-primitive-lists"))
                    .primitiveHashes(optimize && enabled("mir-primitive-hashes"))
                .lir(lirModule)
                .hierarchy(hirModule)
                .annotations(new irkut.backend.AnnotationCompiler(externalLoader))
                .classNames(classNames)
                .interfaceNames(interfaceNames)
                .generate(result, internal, source.getFileName().toString(), library) : null;
        } catch (IllegalStateException exception) {
            throw bytecodeDiagnostic(exception, source);
        }
        java.util.Map<String, byte[]> extras = new java.util.LinkedHashMap<>();
        if (generate) for (SemanticAnalyzer.ClassSymbol cls : result.classes()) {
            String binary = cls.syntax.name;
            String rootBinary = binary.contains("$") ? binary.substring(0, binary.indexOf('$')) : binary;
            java.util.List<irkut.backend.JvmClassEmitter.InnerClassDef> innerDefs = new java.util.ArrayList<>();
            java.util.List<String> members = new java.util.ArrayList<>();
            for (SemanticAnalyzer.ClassSymbol candidate : result.classes()) {
                Ast.Klass inner = candidate.syntax;
                if (inner.enclosingName == null || !inner.name.startsWith(rootBinary + "$")) continue;
                int visibility = inner.publicAccess ? 0x0001 : inner.protectedAccess ? 0x0004 : 0x0002;
                int flags = visibility | 0x0008 | (inner.interfaceType ? 0x0600 : 0);
                innerDefs.add(new irkut.backend.JvmClassEmitter.InnerClassDef(
                    classNames.get(inner.name), classNames.get(inner.enclosingName),
                    inner.name.substring(inner.name.lastIndexOf('$') + 1), flags));
                members.add(classNames.get(inner.name));
            }
            String host = cls.syntax.enclosingName == null ? null : classNames.get(rootBinary);
            java.util.List<String> nestedMembers = cls.syntax.enclosingName == null ? members : java.util.List.of();
            try {
                extras.put(classNames.get(binary), new JvmBackend()
                    .loader(externalLoader)
                    .condyConstants(enabled("condy-constants"))
                    .primitiveLists(optimize && enabled("mir-primitive-lists"))
                    .primitiveHashes(optimize && enabled("mir-primitive-hashes"))
                    .lir(lirModule)
                    .hierarchy(hirModule)
                    .annotations(new irkut.backend.AnnotationCompiler(externalLoader))
                    .classNames(classNames)
                    .interfaceNames(interfaceNames)
                        .nestMetadata(innerDefs, host, nestedMembers)
                    .genericStorage(genericStorage.get(binary))
                    .multiStorage(multiStorage.get(binary))
                    .nominalStorage(nominalStorage.get(binary))
                    .generateClass(cls, classNames.get(binary), source.getFileName().toString()));
            } catch (IllegalStateException exception) {
                throw bytecodeDiagnostic(exception, source);
            }
        }
        Map<String, String> buildMeta = Map.of(
            "compiler_version", VERSION,
            "jvm_target", "27",
            "ir_pipeline", "HIR->MIR->JVM-LIR",
            "library", Boolean.toString(library),
            "execution_profile", executionProfile,
            "enabled_features", java.util.Arrays.stream(irkut.project.ProjectConfig.FeatureFlag.values()).filter(f -> f.supportedInBlock1() && enabled(f.id()) && (optimize || !java.util.Set.of("mir-scalar-nullable", "mir-generic-specialization", "mir-primitive-lists", "mir-primitive-hashes", "mir-generic-classes", "mir-generic-nested-sra", "mir-generic-nested-mutable", "mir-generic-storage", "mir-generic-storage-compact", "mir-generic-storage-final", "mir-generic-storage-cost", "mir-generic-storage-multi", "mir-generic-storage-poly", "mir-generic-storage-extended", "mir-generic-mutable-sra", "mir-generic-mutable-cfg", "mir-generic-mutable-liveness", "mir-generic-mutable-ipa", "mir-generic-storage-mutable-initial", "mir-aggregate-ipa", "mir-exact-inline", "mir-exact-hierarchy", "mir-total-calls", "mir-readonly-calls", "mir-tail-recursion", "mir-extended-tail", "mir-mutual-tail", "mir-mutual-tail-members", "mir-mutual-tail-effects", "mir-tail-defaults", "mir-shared-tail-dispatch", "mir-tail-computed-defaults", "mir-tail-rich-defaults", "mir-tail-cfg-defaults", "mir-tail-nullable-bank", "mir-tail-debug-bindings", "mir-tail-reference-defaults", "mir-tail-protected-body", "mir-mutual-tail-protected", "mir-mutual-tail-local-calls", "mir-tail-transitive-calls", "mir-tail-reference-calls", "mir-tail-array-write-calls", "mir-tail-generic-alpha", "mir-tail-dispatch-cost", "mir-tail-generic-owners", "mir-tail-large-groups", "mir-mutual-tail-memory", "mir-cfg-inline", "mir-value-numbering", "mir-integer-ranges", "mir-licm", "mir-strength-reduction", "mir-bce", "mir-cfg-cleanup", "mir-check-reuse", "mir-local-memory", "mir-array-scalarization", "mir-array-memory-flow", "mir-array-aliases", "mir-memory-joins", "mir-memory-licm", "mir-slice-kind-reuse", "mir-array-dse", "mir-post-dse-sra", "mir-counted-loops", "mir-array-index-domains", "jvm-slot-coalescing", "mir-dead-control").contains(f.id()))).map(f -> f.id()).collect(java.util.stream.Collectors.joining(","))
        );
        return new Compiled(internal.replace('/', '.'), internal, bytes, program, result, extras,
            Map.of(), Map.of(), buildMeta, hirModule, mirModule, lirModule);
    }

    private static RuntimeException bytecodeDiagnostic(IllegalStateException exception, Path source) {
        String text = exception.getMessage();
        if (text != null && (text.startsWith("ИРК-JVM-0010:") || text.startsWith("ИРК-JVM-0011:"))) {
            return new irkut.source.DiagnosticException(text.substring(0, 12), source.toString(),
                    0, 0, 1, 1, text.substring(14).trim());
        }
        return exception;
    }

    public Path write(Compiled compiled, Path output) throws IOException {
        Path path = output.toAbsolutePath().resolve(compiled.internalName() + ".class");
        RuntimeBundle.publish(path, compiled.classBytes());
        for (java.util.Map.Entry<String, byte[]> extra : compiled.extraClasses().entrySet()) {
            Path objectPath = output.toAbsolutePath().resolve(extra.getKey() + ".class");
            RuntimeBundle.publish(objectPath, extra.getValue());
        }
        RuntimeBundle.exportTo(output);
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
