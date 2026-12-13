package irkut.interop;

import irkut.semantic.SemanticAnalyzer.Type;
import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.Annotation;
import java.lang.classfile.AnnotationElement;
import java.lang.classfile.AnnotationValue;
import java.lang.classfile.Attribute;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassSignature;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.MethodSignature;
import java.lang.classfile.Signature;
import java.lang.classfile.TypeAnnotation;
import java.lang.classfile.attribute.PermittedSubclassesAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeInvisibleTypeAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleAnnotationsAttribute;
import java.lang.classfile.attribute.RuntimeVisibleTypeAnnotationsAttribute;
import java.lang.classfile.attribute.SignatureAttribute;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.ThrowInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Взаимодействие с внешними классами и библиотеками Java исключительно через
 * JDK 27 Class-File API (ClassModel, JEP 484) без runtime-рефлексии и инициализации классов.
 */
public final class JavaInterop {
    public static final class JavaType {
        public enum Kind { PRIMITIVE, ARRAY, CLASS }

        public static final JavaType VOID = new JavaType(Kind.PRIMITIVE, "void", "V", "V", null, null);
        public static final JavaType BOOLEAN = new JavaType(Kind.PRIMITIVE, "boolean", "Z", "Z", null, null);
        public static final JavaType BYTE = new JavaType(Kind.PRIMITIVE, "byte", "B", "B", null, null);
        public static final JavaType SHORT = new JavaType(Kind.PRIMITIVE, "short", "S", "S", null, null);
        public static final JavaType CHAR = new JavaType(Kind.PRIMITIVE, "char", "C", "C", null, null);
        public static final JavaType INT = new JavaType(Kind.PRIMITIVE, "int", "I", "I", null, null);
        public static final JavaType LONG = new JavaType(Kind.PRIMITIVE, "long", "J", "J", null, null);
        public static final JavaType FLOAT = new JavaType(Kind.PRIMITIVE, "float", "F", "F", null, null);
        public static final JavaType DOUBLE = new JavaType(Kind.PRIMITIVE, "double", "D", "D", null, null);

        private final Kind kind;
        private final String binaryName;
        private final String internalName;
        private final String descriptor;
        private final JavaType componentType;
        private final ClassModel model;

        private JavaType(Kind kind, String binaryName, String internalName, String descriptor,
                         JavaType componentType, ClassModel model) {
            this.kind = kind;
            this.binaryName = binaryName;
            this.internalName = internalName;
            this.descriptor = descriptor;
            this.componentType = componentType;
            this.model = model;
        }

        public static JavaType ofClass(ClassModel model) {
            String internal = model.thisClass().asInternalName();
            String binary = internal.replace('/', '.');
            return new JavaType(Kind.CLASS, binary, internal, "L" + internal + ";", null, model);
        }

        public static JavaType arrayOf(JavaType component) {
            if (component == null || component == VOID) return null;
            String desc = "[" + component.descriptor;
            String bin = desc.replace('/', '.');
            return new JavaType(Kind.ARRAY, bin, desc, desc, component, null);
        }

        public Kind kind() { return kind; }
        public String getName() { return binaryName; }
        public String internalName() { return internalName; }
        public String descriptor() { return descriptor; }
        public JavaType getComponentType() { return componentType; }
        public JavaType arrayType() { return arrayOf(this); }
        public ClassModel model() { return model; }

        public boolean isPrimitive() { return kind == Kind.PRIMITIVE; }
        public boolean isArray() { return kind == Kind.ARRAY; }
        public int getModifiers() {
            if (kind == Kind.CLASS && model != null) return model.flags().flagsMask();
            return 0x0011;
        }
        public boolean isInterface() { return kind == Kind.CLASS && (getModifiers() & 0x0200) != 0; }
        public boolean isAnnotation() { return kind == Kind.CLASS && (getModifiers() & 0x2000) != 0; }
        public boolean isEnum() { return kind == Kind.CLASS && (getModifiers() & 0x4000) != 0; }
        public boolean isSealed() {
            if (kind != Kind.CLASS || model == null) return false;
            for (Attribute<?> attr : model.attributes()) {
                if (attr instanceof PermittedSubclassesAttribute) return true;
            }
            return false;
        }

        public String getPackageName() {
            if (kind != Kind.CLASS) return "";
            int dot = binaryName.lastIndexOf('.');
            return dot < 0 ? "" : binaryName.substring(0, dot);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof JavaType other && descriptor.equals(other.descriptor);
        }

        @Override
        public int hashCode() {
            return descriptor.hashCode();
        }

        @Override
        public String toString() {
            return binaryName;
        }
    }

    public sealed interface GenericSig permits ClassSig, TypeVarSig, ArraySig, WildcardSig, BaseSig {
        String typeName();
    }
    public record ClassSig(String rawBinaryName, List<GenericSig> typeArgs) implements GenericSig {
        @Override public String typeName() {
            if (typeArgs.isEmpty()) return rawBinaryName;
            List<String> parts = new ArrayList<>(typeArgs.size());
            for (GenericSig a : typeArgs) parts.add(a.typeName());
            return rawBinaryName + "<" + String.join(", ", parts) + ">";
        }
    }
    public record TypeVarSig(String name) implements GenericSig {
        @Override public String typeName() { return name; }
    }
    public record ArraySig(GenericSig component) implements GenericSig {
        @Override public String typeName() { return component.typeName() + "[]"; }
    }
    public record WildcardSig(WildcardKind kind, GenericSig bound) implements GenericSig {
        public enum WildcardKind { UNBOUNDED, EXTENDS, SUPER }
        @Override public String typeName() {
            return switch (kind) {
                case UNBOUNDED -> "?";
                case EXTENDS -> "? extends " + bound.typeName();
                case SUPER -> "? super " + bound.typeName();
            };
        }
    }
    public record BaseSig(JavaType primitive) implements GenericSig {
        @Override public String typeName() { return primitive.getName(); }
    }

    public record ResolvedConstructor(String owner, String descriptor, List<JavaType> parameters,
                                      List<GenericSig> genericParameters, boolean expandedVarargs) {
        public JavaType argumentType(int index) {
            return expandedVarargs && index >= parameters.size() - 1 ? parameters.getLast().getComponentType() : parameters.get(index);
        }
        public GenericSig genericArgumentType(int index) {
            if (genericParameters == null || genericParameters.isEmpty()) return new BaseSig(argumentType(index));
            if (!expandedVarargs || index < parameters.size() - 1) {
                return index < genericParameters.size() ? genericParameters.get(index) : new BaseSig(argumentType(index));
            }
            GenericSig genericArray = genericParameters.getLast();
            if (genericArray instanceof ArraySig array) return array.component();
            return new ClassSig("java.lang.Object", List.of());
        }
        public boolean supportedArguments() {
            return expandedVarargs ? parameters.subList(0, parameters.size() - 1).stream().allMatch(JavaInterop::supported)
                && JavaInterop.supported(parameters.getLast().getComponentType()) : JavaInterop.supported(parameters);
        }
    }

    public record ResolvedSam(JavaType iface, String internalName, String methodName, String erasedDescriptor,
                              List<JavaType> erasedParams, JavaType erasedReturn,
                              List<GenericSig> genericParams, GenericSig genericReturn,
                              JavaType declaringInterface) {}

    public record ResolvedMethod(String owner, String name, String descriptor, boolean isStatic,
                                 boolean isInterface, List<JavaType> parameters, JavaType result,
                                 List<GenericSig> genericParameters,
                                 GenericSig genericResult, boolean expandedVarargs) {
        public JavaType argumentType(int index) {
            return expandedVarargs && index >= parameters.size() - 1 ? parameters.getLast().getComponentType() : parameters.get(index);
        }
        public GenericSig genericArgumentType(int index) {
            if (genericParameters == null || genericParameters.isEmpty()) return new BaseSig(argumentType(index));
            if (!expandedVarargs || index < parameters.size() - 1) {
                return index < genericParameters.size() ? genericParameters.get(index) : new BaseSig(argumentType(index));
            }
            GenericSig genericArray = genericParameters.getLast();
            if (genericArray instanceof ArraySig array) return array.component();
            return new ClassSig("java.lang.Object", List.of());
        }
        public boolean supportedArguments() {
            return expandedVarargs ? parameters.subList(0, parameters.size() - 1).stream().allMatch(JavaInterop::supported)
                && JavaInterop.supported(parameters.getLast().getComponentType()) : JavaInterop.supported(parameters);
        }
    }

    /** Parameter mapping of a call to a separately compiled Irkut declaration. */
    public record BinaryCallPlan(List<Integer> sourceForParameter, List<Integer> masks,
                                 String invokedName, String invokedDescriptor) {
        public BinaryCallPlan { sourceForParameter=List.copyOf(sourceForParameter); masks=List.copyOf(masks); }
        public int parameterForArgument(int index) { return sourceForParameter.indexOf(index); }
    }
    public record BinaryMethod(ResolvedMethod method, BinaryCallPlan plan) {}
    public record BinaryConstructor(ResolvedConstructor constructor, BinaryCallPlan plan) {}
    private record BinaryCandidate(MethodEntry entry, BinaryCallPlan plan, int omitted, int cost) {}

    private BinaryCandidate bindBinary(MethodEntry entry, List<String> argumentNames, List<Type> args,
                                       List<String> classes, List<ArgHint> hints) {
        var meta = readMetadata(entry.model().attributes());
        if (meta.isEmpty()) return null;
        int n = entry.params().size();
        String[] names = new String[n]; boolean[] optional = new boolean[n];
        if (!meta.get().defaultParameters().isEmpty()) for (String part : meta.get().defaultParameters().split(";")) {
            String[] fields = part.split(":",-1);
            if (fields.length!=3) return null;
            int k; try { k=Integer.parseInt(fields[0]); } catch(NumberFormatException e) { return null; }
            if (k<0 || k>=n || names[k]!=null) return null;
            names[k]=fields[1]; optional[k]=fields[2].equals("default");
        }
        if (java.util.Arrays.stream(names).anyMatch(java.util.Objects::isNull)) return null;
        var source = new ArrayList<Integer>(java.util.Collections.nCopies(n,-1));
        int next=0, cost=0;
        for (int i=0;i<args.size();i++) {
            String name=argumentNames.get(i); int k;
            if (name==null) { while(next<n && source.get(next)!=-1) next++; k=next++; }
            else k=java.util.Arrays.asList(names).indexOf(name);
            if(k<0 || k>=n || source.get(k)!=-1) return null;
            int score=parameterScore(entry.params().get(k), args.get(i), classes.get(i), hints.get(i));
            if (score==Integer.MAX_VALUE) return null;
            cost+=score; source.set(k,i);
        }
        int[] masks=new int[(n+31)/32]; int omitted=0;
        for(int i=0;i<n;i++) if(source.get(i)==-1) {
            if(!optional[i]) return null;
            omitted++; masks[i/32]|=1<<(i%32);
        }
        String name=entry.model().methodName().stringValue(), descriptor=entry.descriptor();
        List<Integer> maskList=List.of();
        if(omitted>0) {
            name=name.equals("<init>")?name:"$irk$default$"+name;
            int close=descriptor.indexOf(')'); descriptor=descriptor.substring(0,close)+"I".repeat(masks.length)+descriptor.substring(close);
            final String bridgeName=name, bridgeDesc=descriptor;
            if(entry.declaringType().model().methods().stream().noneMatch(m -> m.methodName().equalsString(bridgeName) &&
                    m.methodType().equalsString(bridgeDesc) && (m.flags().flagsMask()&1)!=0)) return null;
            maskList=java.util.Arrays.stream(masks).boxed().toList();
        }
        return new BinaryCandidate(entry,new BinaryCallPlan(source,maskList,name,descriptor),omitted,cost);
    }

    private BinaryCandidate selectBinary(List<MethodEntry> candidates, List<String> names, List<Type> args,
                                         List<String> classes, List<ArgHint> hints) {
        BinaryCandidate best=null; boolean ambiguous=false;
        for (var entry:candidates) {
            var candidate=bindBinary(entry,names,args,classes,hints);
            if(candidate==null)continue;
            if(best==null || candidate.omitted()<best.omitted() || candidate.omitted()==best.omitted() && candidate.cost()<best.cost()) {
                best=candidate; ambiguous=false;
            } else if(candidate.omitted()==best.omitted() && candidate.cost()==best.cost()) ambiguous=true;
        }
        if(ambiguous)throw new IllegalArgumentException("Неоднозначный вызов бинарной библиотеки Иркута");
        return best;
    }

    public BinaryMethod binaryMethod(JavaType target,String name,boolean isStatic,List<String> names,
                                     List<Type> args,List<String> classes,List<ArgHint> hints) {
        var c=selectBinary(candidates(target,name,isStatic),names,args,classes,hints);
        if(c==null)return null;
        var e=c.entry(); var owner=e.declaringType();
        return new BinaryMethod(new ResolvedMethod(owner.internalName(),name,e.descriptor(),isStatic,owner.isInterface(),
            e.params(),e.returnType(),e.genericParams(),e.genericReturn(),false),c.plan());
    }
    public BinaryConstructor binaryConstructor(JavaType target,List<String> names,List<Type> args,List<String> classes,List<ArgHint> hints) {
        if(target==null || target.model()==null)return null;
        var entries=new ArrayList<MethodEntry>();
        for(var m:target.model().methods())if(m.methodName().equalsString("<init>") && (m.flags().flagsMask()&0x1001)==1) {
            var entry=toMethodEntry(target,m); if(entry!=null)entries.add(entry);
        }
        var c=selectBinary(entries,names,args,classes,hints);
        if(c==null)return null;
        var e=c.entry();
        return new BinaryConstructor(new ResolvedConstructor(target.internalName(),e.descriptor(),e.params(),e.genericParams(),false),c.plan());
    }

    public record ResolvedField(String owner, String name, String descriptor, boolean isStatic, JavaType result,
                                boolean isFinal) {}

    public enum Nullness { PLATFORM, NULLABLE, NONNULL, UNMARKED }

    public record IrkutClassMeta(
        int schemaVersion,
        String compilerVersion,
        String module,
        boolean moduleInternal,
        String nullability,
        String properties,
        String defaultParameters,
        String layout,
        String regions,
        String regionMasks
    ) {
        public IrkutClassMeta(int schemaVersion,String compilerVersion,String module,boolean moduleInternal,String nullability,String properties,String defaultParameters,String layout,String regions) {
            this(schemaVersion,compilerVersion,module,moduleInternal,nullability,properties,defaultParameters,layout,regions,"");
        }
        public IrkutClassMeta(
            String compilerVersion,
            String module,
            boolean moduleInternal,
            String nullability,
            String properties,
            String defaultParameters,
            String layout
        ) {
            this(1, compilerVersion, module, moduleInternal, nullability, properties, defaultParameters, layout, "", "");
        }
    }

    public record ArgHint(boolean floatLiteral, java.math.BigInteger intLiteral,
                          boolean isLambda, int lambdaArity, boolean lambdaVoidOnly, boolean lambdaValueOnly) {
        public static final ArgHint NONE = new ArgHint(false, null, false, -1, false, false);
        public ArgHint(boolean floatLiteral, java.math.BigInteger intLiteral) {
            this(floatLiteral, intLiteral, false, -1, false, false);
        }
        public static ArgHint ofLambda(int arity, boolean voidOnly, boolean valueOnly) {
            return new ArgHint(false, null, true, arity, voidOnly, valueOnly);
        }
    }

    private final ClassLoader loader;
    private final Map<String, Optional<ClassModel>> classModelCache = new HashMap<>();
    private final Map<String, Optional<JavaType>> typeCache = new HashMap<>();
    private final Map<String, Boolean> pureMethodCache = new HashMap<>();
    private java.util.function.BiPredicate<JavaType, String> sourceSubtypeChecker;

    private record MethodKey(String ownerInternal, String name, boolean isStatic) {}
    private final Map<MethodKey, List<MethodEntry>> methodCandidates = new HashMap<>();

    private record MethodEntry(JavaType declaringType, MethodModel model, List<JavaType> params,
                               JavaType returnType, List<GenericSig> genericParams, GenericSig genericReturn,
                               String descriptor, boolean isVarargs) {}

    private final boolean strictMetadata;
    public JavaInterop(ClassLoader loader) { this(loader, false); }
    public JavaInterop(ClassLoader loader, boolean strictMetadata) {
        this.loader = loader; this.strictMetadata = strictMetadata;
    }

    public void setSourceSubtypeChecker(java.util.function.BiPredicate<JavaType, String> checker) {
        this.sourceSubtypeChecker = checker;
    }

    /**
     * Ленивый разбор .class / .jar через JDK 27 ClassModel (JEP 484)
     * без загрузки класса в JVM и без запуска статических инициализаторов <clinit>.
     */
    public Optional<ClassModel> classModel(String classOrInternalName) {
        if (classOrInternalName == null || classOrInternalName.isEmpty()) return Optional.empty();
        String internal = classOrInternalName.replace('.', '/');
        return classModelCache.computeIfAbsent(internal, key -> {
            String resource = key + ".class";
            InputStream stream = loader != null ? loader.getResourceAsStream(resource) : null;
            if (stream == null) stream = ClassLoader.getSystemResourceAsStream(resource);
            if (stream == null) stream = Object.class.getResourceAsStream("/" + resource);
            if (stream == null) return Optional.empty();
            ClassModel model;
            try (InputStream in = stream) {
                model = java.lang.classfile.ClassFile.of().parse(in.readAllBytes());
            } catch (IOException | IllegalArgumentException ex) { return Optional.empty(); }
            var metadata = readMetadata(model.attributes());
            if (strictMetadata && metadata.isEmpty() && (model.findAttribute(java.lang.classfile.Attributes.sourceFile()).map(a -> a.sourceFile().stringValue().endsWith(".irk")).orElse(false)
                    || model.methods().stream().anyMatch(m -> m.methodName().stringValue().startsWith("$irk$"))))
                throw new IllegalArgumentException("ИРК-МЕТА-0003: Отсутствует @IrkutMetadata: " + key);
            for (var m : model.methods()) readMetadata(m.attributes());
            for (var f : model.fields()) readMetadata(f.attributes());
            return Optional.of(model);
        });
    }

    public JavaType load(String name) {
        if (name == null || name.isEmpty()) return null;
        return switch (name) {
            case "void" -> JavaType.VOID;
            case "boolean" -> JavaType.BOOLEAN;
            case "byte" -> JavaType.BYTE;
            case "short" -> JavaType.SHORT;
            case "char" -> JavaType.CHAR;
            case "int" -> JavaType.INT;
            case "long" -> JavaType.LONG;
            case "float" -> JavaType.FLOAT;
            case "double" -> JavaType.DOUBLE;
            default -> {
                if (name.startsWith("[")) {
                    yield loadDescriptor(name.replace('.', '/'));
                }
                if (name.startsWith("L") && name.endsWith(";")) {
                    yield loadDescriptor(name.replace('.', '/'));
                }
                String internal = name.replace('.', '/');
                Optional<JavaType> cached = typeCache.get(internal);
                if (cached != null) yield cached.orElse(null);
                Optional<ClassModel> cm = classModel(internal);
                Optional<JavaType> resolved = cm.map(JavaType::ofClass);
                typeCache.put(internal, resolved);
                yield resolved.orElse(null);
            }
        };
    }

    public JavaType loadDescriptor(String desc) {
        if (desc == null || desc.isEmpty()) return null;
        if (desc.startsWith("[")) {
            JavaType elem = loadDescriptor(desc.substring(1));
            return elem == null ? null : JavaType.arrayOf(elem);
        }
        return switch (desc) {
            case "V" -> JavaType.VOID;
            case "Z" -> JavaType.BOOLEAN;
            case "B" -> JavaType.BYTE;
            case "S" -> JavaType.SHORT;
            case "C" -> JavaType.CHAR;
            case "I" -> JavaType.INT;
            case "J" -> JavaType.LONG;
            case "F" -> JavaType.FLOAT;
            case "D" -> JavaType.DOUBLE;
            default -> {
                if (desc.startsWith("L") && desc.endsWith(";")) {
                    yield load(desc.substring(1, desc.length() - 1));
                }
                yield load(desc);
            }
        };
    }

    public JavaType superclassOf(JavaType type) {
        if (type == null || type.isPrimitive() || type.isInterface()) return null;
        if (type.isArray()) return load("java.lang.Object");
        ClassModel cm = type.model();
        if (cm == null || cm.superclass().isEmpty()) return null;
        return load(cm.superclass().get().asInternalName());
    }

    public List<JavaType> interfacesOf(JavaType type) {
        if (type == null || type.isPrimitive()) return List.of();
        if (type.isArray()) {
            List<JavaType> arrIfaces = new ArrayList<>(2);
            JavaType cloneable = load("java.lang.Cloneable");
            JavaType serializable = load("java.io.Serializable");
            if (cloneable != null) arrIfaces.add(cloneable);
            if (serializable != null) arrIfaces.add(serializable);
            return List.copyOf(arrIfaces);
        }
        ClassModel cm = type.model();
        if (cm == null) return List.of();
        List<JavaType> out = new ArrayList<>(cm.interfaces().size());
        for (var ifaceEntry : cm.interfaces()) {
            JavaType it = load(ifaceEntry.asInternalName());
            if (it != null) out.add(it);
        }
        return List.copyOf(out);
    }

    public boolean isAssignable(JavaType target, JavaType source) {
        if (target == null || source == null) return false;
        if (target.equals(source)) return true;
        if (target.isPrimitive() || source.isPrimitive()) return false;
        if ("java/lang/Object".equals(target.internalName())) return true;
        if (source.isArray()) {
            if (target.isArray()) {
                JavaType tc = target.getComponentType();
                JavaType sc = source.getComponentType();
                if (tc.isPrimitive() || sc.isPrimitive()) return tc.equals(sc);
                return isAssignable(tc, sc);
            }
            return "java/lang/Cloneable".equals(target.internalName())
                || "java/io/Serializable".equals(target.internalName());
        }
        if (target.isArray()) return false;

        Set<String> visited = new HashSet<>();
        ArrayDeque<JavaType> queue = new ArrayDeque<>();
        queue.add(source);
        while (!queue.isEmpty()) {
            JavaType curr = queue.removeFirst();
            if (!visited.add(curr.internalName())) continue;
            if (curr.equals(target)) return true;
            JavaType sup = superclassOf(curr);
            if (sup != null) queue.addLast(sup);
            for (JavaType it : interfacesOf(curr)) queue.addLast(it);
        }
        return false;
    }

    public List<String> enumConstants(JavaType enumType) {
        if (enumType == null || !enumType.isEnum() || enumType.model() == null) return List.of();
        List<String> constants = new ArrayList<>();
        for (FieldModel fm : enumType.model().fields()) {
            if ((fm.flags().flagsMask() & 0x4000) != 0) {
                constants.add(fm.fieldName().stringValue());
            }
        }
        return List.copyOf(constants);
    }

    public boolean hasEnumConstant(JavaType enumType, String constantName) {
        return enumConstants(enumType).contains(constantName);
    }

    public boolean isFinalMethodByBytecode(String ownerInternal, String methodName, String descriptor) {
        Optional<ClassModel> cm = classModel(ownerInternal);
        if (cm.isEmpty()) return false;
        if ((cm.get().flags().flagsMask() & 0x0010) != 0) return true;
        for (MethodModel mm : cm.get().methods()) {
            if (mm.methodName().equalsString(methodName) && mm.methodType().equalsString(descriptor)) {
                return (mm.flags().flagsMask() & 0x0010) != 0;
            }
        }
        return false;
    }

    public boolean isPureMethodByBytecode(String ownerInternal, String methodName, String descriptor) {
        String key = ownerInternal.replace('.', '/') + "." + methodName + descriptor;
        return pureMethodCache.computeIfAbsent(key, k -> {
            Optional<ClassModel> cm = classModel(ownerInternal);
            if (cm.isEmpty()) return false;
            for (MethodModel mm : cm.get().methods()) {
                if (!mm.methodName().equalsString(methodName) || !mm.methodType().equalsString(descriptor)) continue;
                Optional<CodeModel> codeOpt = mm.code();
                if (codeOpt.isEmpty()) return false;
                for (CodeElement el : codeOpt.get()) {
                    if (el instanceof FieldInstruction fi) {
                        int op = fi.opcode().bytecode();
                        if (op == 179 || op == 181) return false;
                    } else if (el instanceof InvokeInstruction || el instanceof InvokeDynamicInstruction || el instanceof ThrowInstruction) {
                        return false;
                    }
                }
                return true;
            }
            return false;
        });
    }

    public Optional<IrkutClassMeta> readIrkutMetadata(String classOrInternalName) {
        Optional<ClassModel> cm = classModel(classOrInternalName);
        if (cm.isEmpty()) return Optional.empty();
        return readMetadata(cm.get().attributes());
    }

    public Optional<IrkutClassMeta> readIrkutConstructorMetadata(String owner, String descriptor) {
        return readIrkutMethodMetadata(owner, "<init>", descriptor);
    }

    public Optional<IrkutClassMeta> readIrkutMethodMetadata(String owner, String name, String descriptor) {
        return classModel(owner).flatMap(cm -> cm.methods().stream()
            .filter(m -> m.methodName().equalsString(name) && m.methodType().equalsString(descriptor))
            .findFirst().flatMap(m -> readMetadata(m.attributes())));
    }

    public Optional<IrkutClassMeta> readIrkutFieldMetadata(String owner, String name, String descriptor) {
        return classModel(owner).flatMap(cm -> cm.fields().stream()
            .filter(f -> f.fieldName().equalsString(name) && f.fieldType().equalsString(descriptor))
            .findFirst().flatMap(f -> readMetadata(f.attributes())));
    }

    private static Optional<IrkutClassMeta> readMetadata(List<Attribute<?>> attributes) {
        for (Attribute<?> attr : attributes) {
            if (attr instanceof RuntimeVisibleAnnotationsAttribute || attr instanceof RuntimeInvisibleAnnotationsAttribute) {
                var annotations = attr instanceof RuntimeVisibleAnnotationsAttribute rva ? rva.annotations() : ((RuntimeInvisibleAnnotationsAttribute) attr).annotations();
                for (Annotation ann : annotations) {
                    if (ann.className().equalsString("Lиркут/рантайм/IrkutMetadata;")) {
                        Map<String, Object> vals = extractAnnotationMap(ann);
                        Object rawSchema = vals.getOrDefault("schemaVersion", 1);
                        int schemaVersion = rawSchema instanceof Number num ? num.intValue() : -1;
                        if (schemaVersion != 1) {
                            throw new IllegalArgumentException("ИРК-МЕТА-0001: Неподдерживаемая версия схемы @IrkutMetadata: " + rawSchema);
                        }
                        String nullability = String.valueOf(vals.getOrDefault("nullability", ""));
                        String properties = String.valueOf(vals.getOrDefault("properties", ""));
                        String defaultParameters = String.valueOf(vals.getOrDefault("defaultParameters", ""));
                        if (!vals.containsKey("schemaVersion") && !nullability.isEmpty() && !nullability.contains("=")) nullability = "nullableFields=" + nullability;
                        validateMetadataFormat(nullability, properties, defaultParameters);
                        return Optional.of(new IrkutClassMeta(
                            schemaVersion,
                            String.valueOf(vals.getOrDefault("compilerVersion", "2.0.0")),
                            String.valueOf(vals.getOrDefault("module", "")),
                            Boolean.TRUE.equals(vals.get("moduleInternal")),
                            nullability,
                            properties,
                            defaultParameters,
                            String.valueOf(vals.getOrDefault("layout", "auto")),
                            String.valueOf(vals.getOrDefault("regions", "")),
                            String.valueOf(vals.getOrDefault("regionMasks", ""))
                        ));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static void validateMetadataFormat(String nullability, String properties, String defaultParameters) {
        if (!nullability.isEmpty()) {
            for (String part : nullability.split(";")) {
                if (part.isEmpty()) continue;
                int eq = part.indexOf('=');
                if (eq <= 0) {
                    throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректная запись nullability в @IrkutMetadata: " + part);
                }
                String key=part.substring(0,eq), value=part.substring(eq+1);
                boolean valid=switch(key) {
                    case "return", "field" -> value.equals("nonnull") || value.equals("nullable");
                    case "params" -> value.isEmpty() || java.util.Arrays.stream(value.split(",",-1)).allMatch(v->v.equals("nonnull")||v.equals("nullable"));
                    case "returnType", "fieldType" -> validMetadataType(value);
                    case "paramTypes" -> value.isEmpty() || java.util.Arrays.stream(value.split(",",-1)).allMatch(JavaInterop::validMetadataType);
                    case "nullableFields" -> !value.isEmpty();
                    default -> false;
                };
                if(!valid) throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректное значение @IrkutMetadata: " + part);
            }
        }
        if (!properties.isEmpty()) {
            for (String entry : properties.split(",")) {
                if (entry.isEmpty()) continue;
                String[] parts = entry.split(":", -1);
                if ((parts.length != 2 && parts.length != 3) || parts[0].isEmpty()
                        || (!"val".equals(parts[1]) && !"var".equals(parts[1]))
                        || (parts.length == 3 && !"nonnull".equals(parts[2]) && !"nullable".equals(parts[2]))) {
                    throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректная запись properties в @IrkutMetadata: " + entry);
                }
            }
        }
        if (!defaultParameters.isEmpty()) {
            for (String part : defaultParameters.split(";")) {
                if (part.isEmpty()) continue;
                String[] fields = part.split(":", -1);
                if (fields.length == 3) {
                    try {
                        int idx = Integer.parseInt(fields[0]);
                        if (idx < 0 || fields[1].isEmpty() || (!"default".equals(fields[2]) && !"required".equals(fields[2]))) {
                            throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректные параметры по умолчанию в @IrkutMetadata: " + part);
                        }
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректный индекс параметра в @IrkutMetadata: " + part);
                    }
                } else if (fields.length == 2) {
                    try {
                        if (fields[0].isEmpty() || Integer.parseInt(fields[1]) < 0) {
                            throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректная сводка defaultParameters в @IrkutMetadata: " + part);
                        }
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректная сводка defaultParameters в @IrkutMetadata: " + part);
                    }
                } else {
                    throw new IllegalArgumentException("ИРК-МЕТА-0002: Некорректная запись defaultParameters в @IrkutMetadata: " + part);
                }
            }
        }
    }

    private static boolean validMetadataType(String value) { try { Type.valueOf(value); return true; } catch(IllegalArgumentException ex) { return false; } }

    private static Map<String, Object> extractAnnotationMap(Annotation ann) {
        Map<String, Object> map = new HashMap<>();
        for (AnnotationElement el : ann.elements()) {
            AnnotationValue v = el.value();
            if (v instanceof AnnotationValue.OfString s) map.put(el.name().stringValue(), s.stringValue());
            else if (v instanceof AnnotationValue.OfBoolean b) map.put(el.name().stringValue(), b.booleanValue());
            else if (v instanceof AnnotationValue.OfInt i) map.put(el.name().stringValue(), i.intValue());
        }
        return map;
    }

    private static Nullness metadataNullness(List<Attribute<?>> attributes, String key, int index) {
        var meta = readMetadata(attributes);
        if (meta.isEmpty()) return Nullness.PLATFORM;
        for (String part : meta.get().nullability().split(";")) {
            if (!part.startsWith(key+"=")) continue;
            String value=part.substring(key.length()+1);
            if (index >= 0) {
                String[] parts=value.split(",",-1);
                if (index>=parts.length) return Nullness.PLATFORM;
                value=parts[index];
            }
            return switch(value) {
                case "nonnull" -> Nullness.NONNULL;
                case "nullable" -> Nullness.NULLABLE;
                default -> Nullness.PLATFORM;
            };
        }
        return Nullness.PLATFORM;
    }

    public Nullness returnNullness(ResolvedMethod target) {
        if (target.result().isPrimitive()) return Nullness.NONNULL;
        Optional<ClassModel> cmOpt = classModel(target.owner());
        if (cmOpt.isEmpty()) return Nullness.PLATFORM;
        ClassModel cm = cmOpt.get();
        for (MethodModel mm : cm.methods()) {
            if (!mm.methodName().equalsString(target.name()) || !mm.methodType().equalsString(target.descriptor())) continue;
            Nullness metadata = metadataNullness(mm.attributes(), "return", -1);
            if (metadata != Nullness.PLATFORM) return metadata;
            Nullness typeAnn = scanEmptyTargetNullness(mm.attributes());
            if (typeAnn != Nullness.PLATFORM) return typeAnn;
            Nullness methodScope = scanScopeAnnotations(mm.attributes());
            if (methodScope != Nullness.PLATFORM) return methodScope == Nullness.UNMARKED ? Nullness.PLATFORM : methodScope;
            return enclosingScopeNullness(cm);
        }
        return Nullness.PLATFORM;
    }

    public Nullness parameterNullness(ResolvedMethod target, int index) {
        Optional<ClassModel> cmOpt = classModel(target.owner());
        if (cmOpt.isEmpty()) return Nullness.PLATFORM;
        ClassModel cm = cmOpt.get();
        for (MethodModel mm : cm.methods()) {
            if (!mm.methodName().equalsString(target.name()) || !mm.methodType().equalsString(target.descriptor())) continue;
            List<JavaType> params = parseParamTypes(mm.methodTypeSymbol());
            int actualIndex = target.expandedVarargs() ? Math.min(index, params.size() - 1) : index;
            if (actualIndex < 0 || actualIndex >= params.size()) return Nullness.PLATFORM;
            if (params.get(actualIndex).isPrimitive()) return Nullness.NONNULL;
            Nullness metadata = metadataNullness(mm.attributes(), "params", actualIndex);
            if (metadata != Nullness.PLATFORM) return metadata;
            Nullness explicit = scanFormalParamNullness(mm.attributes(), actualIndex);
            if (explicit != Nullness.PLATFORM) return explicit;
            Nullness methodScope = scanScopeAnnotations(mm.attributes());
            if (methodScope != Nullness.PLATFORM) return methodScope == Nullness.UNMARKED ? Nullness.PLATFORM : methodScope;
            return enclosingScopeNullness(cm);
        }
        return Nullness.PLATFORM;
    }

    public Nullness constructorParameterNullness(ResolvedConstructor target, int index) {
        Optional<ClassModel> cmOpt = classModel(target.owner());
        if (cmOpt.isEmpty()) return Nullness.PLATFORM;
        ClassModel cm = cmOpt.get();
        for (MethodModel mm : cm.methods()) {
            if (!mm.methodName().equalsString("<init>") || !mm.methodType().equalsString(target.descriptor())) continue;
            List<JavaType> params = parseParamTypes(mm.methodTypeSymbol());
            int actualIndex = target.expandedVarargs() ? Math.min(index, params.size() - 1) : index;
            if (actualIndex < 0 || actualIndex >= params.size()) return Nullness.PLATFORM;
            if (params.get(actualIndex).isPrimitive()) return Nullness.NONNULL;
            Nullness metadata = metadataNullness(mm.attributes(), "params", actualIndex);
            if (metadata != Nullness.PLATFORM) return metadata;
            Nullness explicit = scanFormalParamNullness(mm.attributes(), actualIndex);
            if (explicit != Nullness.PLATFORM) return explicit;
            Nullness ctorScope = scanScopeAnnotations(mm.attributes());
            if (ctorScope != Nullness.PLATFORM) return ctorScope == Nullness.UNMARKED ? Nullness.PLATFORM : ctorScope;
            return enclosingScopeNullness(cm);
        }
        return Nullness.PLATFORM;
    }

    public Nullness fieldNullness(ResolvedField target) {
        if (target.result().isPrimitive()) return Nullness.NONNULL;
        Optional<ClassModel> cmOpt = classModel(target.owner());
        if (cmOpt.isEmpty()) return Nullness.PLATFORM;
        ClassModel cm = cmOpt.get();
        for (FieldModel fm : cm.fields()) {
            if (!fm.fieldName().equalsString(target.name())) continue;
            if ((fm.flags().flagsMask() & 0x4000) != 0) return Nullness.NONNULL;
            Nullness metadata = metadataNullness(fm.attributes(), "field", -1);
            if (metadata != Nullness.PLATFORM) return metadata;
            Nullness typeAnn = scanEmptyTargetNullness(fm.attributes());
            if (typeAnn != Nullness.PLATFORM) return typeAnn;
            return enclosingScopeNullness(cm);
        }
        return Nullness.PLATFORM;
    }

    private Nullness enclosingScopeNullness(ClassModel cm) {
        Nullness classScope = scanScopeAnnotations(cm.attributes());
        if (classScope != Nullness.PLATFORM) return classScope == Nullness.UNMARKED ? Nullness.PLATFORM : classScope;
        String internal = cm.thisClass().asInternalName();
        int dollar = internal.lastIndexOf('$');
        while (dollar > 0) {
            String outerInternal = internal.substring(0, dollar);
            Optional<ClassModel> outer = classModel(outerInternal);
            if (outer.isPresent()) {
                Nullness s = scanScopeAnnotations(outer.get().attributes());
                if (s != Nullness.PLATFORM) return s == Nullness.UNMARKED ? Nullness.PLATFORM : s;
            }
            dollar = outerInternal.lastIndexOf('$');
        }
        int slash = internal.lastIndexOf('/');
        if (slash > 0) {
            String pkgInfo = internal.substring(0, slash) + "/package-info";
            Optional<ClassModel> pkg = classModel(pkgInfo);
            if (pkg.isPresent()) {
                Nullness s = scanScopeAnnotations(pkg.get().attributes());
                if (s != Nullness.PLATFORM) return s == Nullness.UNMARKED ? Nullness.PLATFORM : s;
            }
        }
        return Nullness.PLATFORM;
    }

    private static Nullness scanEmptyTargetNullness(List<Attribute<?>> attrs) {
        for (Attribute<?> attr : attrs) {
            List<TypeAnnotation> list = null;
            if (attr instanceof RuntimeVisibleTypeAnnotationsAttribute rvta) list = rvta.annotations();
            else if (attr instanceof RuntimeInvisibleTypeAnnotationsAttribute rita) list = rita.annotations();
            if (list == null) continue;
            for (TypeAnnotation ta : list) {
                if (ta.targetInfo() instanceof TypeAnnotation.EmptyTarget && ta.targetPath().isEmpty()) {
                    String desc = ta.annotation().className().stringValue();
                    if ("Lorg/jspecify/annotations/Nullable;".equals(desc)) return Nullness.NULLABLE;
                    if ("Lorg/jspecify/annotations/NonNull;".equals(desc)) return Nullness.NONNULL;
                }
            }
        }
        return Nullness.PLATFORM;
    }

    private static Nullness scanFormalParamNullness(List<Attribute<?>> attrs, int paramIndex) {
        for (Attribute<?> attr : attrs) {
            List<TypeAnnotation> list = null;
            if (attr instanceof RuntimeVisibleTypeAnnotationsAttribute rvta) list = rvta.annotations();
            else if (attr instanceof RuntimeInvisibleTypeAnnotationsAttribute rita) list = rita.annotations();
            if (list == null) continue;
            for (TypeAnnotation ta : list) {
                if (ta.targetInfo() instanceof TypeAnnotation.FormalParameterTarget fpt
                        && fpt.formalParameterIndex() == paramIndex && ta.targetPath().isEmpty()) {
                    String desc = ta.annotation().className().stringValue();
                    if ("Lorg/jspecify/annotations/Nullable;".equals(desc)) return Nullness.NULLABLE;
                    if ("Lorg/jspecify/annotations/NonNull;".equals(desc)) return Nullness.NONNULL;
                }
            }
        }
        return Nullness.PLATFORM;
    }

    private static Nullness scanScopeAnnotations(List<Attribute<?>> attrs) {
        for (Attribute<?> attr : attrs) {
            List<Annotation> list = null;
            if (attr instanceof RuntimeVisibleAnnotationsAttribute rva) list = rva.annotations();
            else if (attr instanceof RuntimeInvisibleAnnotationsAttribute ria) list = ria.annotations();
            if (list == null) continue;
            for (Annotation ann : list) {
                String desc = ann.className().stringValue();
                if ("Lorg/jspecify/annotations/NullUnmarked;".equals(desc)) return Nullness.UNMARKED;
                if ("Lorg/jspecify/annotations/NullMarked;".equals(desc)) return Nullness.NONNULL;
            }
        }
        return Nullness.PLATFORM;
    }

    private List<JavaType> parseParamTypes(MethodTypeDesc mtd) {
        List<JavaType> out = new ArrayList<>(mtd.parameterCount());
        for (ClassDesc cd : mtd.parameterList()) {
            JavaType pt = loadDescriptor(cd.descriptorString());
            if (pt == null) return List.of();
            out.add(pt);
        }
        return List.copyOf(out);
    }

    private MethodEntry toMethodEntry(JavaType declaringType, MethodModel mm) {
        MethodTypeDesc mtd = mm.methodTypeSymbol();
        List<JavaType> params = new ArrayList<>(mtd.parameterCount());
        for (ClassDesc cd : mtd.parameterList()) {
            JavaType pt = loadDescriptor(cd.descriptorString());
            if (pt == null) return null;
            params.add(pt);
        }
        JavaType ret = loadDescriptor(mtd.returnType().descriptorString());
        if (ret == null) return null;

        List<GenericSig> gParams = new ArrayList<>();
        GenericSig gRet = new BaseSig(ret);
        MethodSignature msig = methodSignatureOf(mm);
        if (msig != null) {
            for (Signature s : msig.arguments()) gParams.add(fromClassfileSig(s));
            gRet = fromClassfileSig(msig.result());
        } else {
            for (JavaType pt : params) gParams.add(new BaseSig(pt));
        }
        boolean varargs = (mm.flags().flagsMask() & 0x0080) != 0;
        return new MethodEntry(declaringType, mm, List.copyOf(params), ret, List.copyOf(gParams), gRet,
            mm.methodType().stringValue(), varargs);
    }

    public GenericSig fieldGenericSignature(ResolvedField field) {
        JavaType owner = load(field.owner().replace('/', '.'));
        if (owner == null || owner.model() == null) return null;
        for (FieldModel fm : owner.model().fields()) {
            if (!fm.fieldName().equalsString(field.name()) || !fm.fieldType().equalsString(field.descriptor())) continue;
            for (Attribute<?> attr : fm.attributes())
                if (attr instanceof SignatureAttribute sa) return fromClassfileSig(sa.asTypeSignature());
        }
        return null;
    }

    public MethodSignature genericMethodSignature(ResolvedMethod method) {
        JavaType owner = load(method.owner().replace('/', '.'));
        if (owner == null || owner.model() == null) return null;
        for (MethodModel mm : owner.model().methods())
            if (mm.methodName().equalsString(method.name()) && mm.methodType().equalsString(method.descriptor()))
                return methodSignatureOf(mm);
        return null;
    }

    public static MethodSignature methodSignatureOf(MethodModel mm) {
        for (Attribute<?> attr : mm.attributes()) {
            if (attr instanceof SignatureAttribute sa) {
                return sa.asMethodSignature();
            }
        }
        return null;
    }

    public static ClassSignature classSignatureOf(ClassModel cm) {
        for (Attribute<?> attr : cm.attributes()) {
            if (attr instanceof SignatureAttribute sa) {
                return sa.asClassSignature();
            }
        }
        return null;
    }

    public GenericSig fromClassfileSig(Signature sig) {
        if (sig instanceof Signature.BaseTypeSig bts) {
            JavaType jt = loadDescriptor(String.valueOf(bts.baseType()));
            return new BaseSig(jt != null ? jt : JavaType.VOID);
        }
        if (sig instanceof Signature.TypeVarSig tvs) {
            return new TypeVarSig(tvs.identifier());
        }
        if (sig instanceof Signature.ArrayTypeSig ats) {
            return new ArraySig(fromClassfileSig(ats.componentSignature()));
        }
        if (sig instanceof Signature.ClassTypeSig cts) {
            List<GenericSig> args = new ArrayList<>();
            for (Signature.TypeArg ta : cts.typeArgs()) {
                if (ta instanceof Signature.TypeArg.Unbounded) {
                    args.add(new WildcardSig(WildcardSig.WildcardKind.UNBOUNDED, new ClassSig("java.lang.Object", List.of())));
                } else if (ta instanceof Signature.TypeArg.Bounded b) {
                    if (b.wildcardIndicator() == Signature.TypeArg.Bounded.WildcardIndicator.NONE) {
                        args.add(fromClassfileSig(b.boundType()));
                        continue;
                    }
                    WildcardSig.WildcardKind wk = b.wildcardIndicator() == Signature.TypeArg.Bounded.WildcardIndicator.SUPER
                        ? WildcardSig.WildcardKind.SUPER : WildcardSig.WildcardKind.EXTENDS;
                    args.add(new WildcardSig(wk, fromClassfileSig(b.boundType())));
                }
            }
            String binary = cts.className().replace('/', '.');
            return new ClassSig(binary, List.copyOf(args));
        }
        return new ClassSig("java.lang.Object", List.of());
    }

    private List<MethodEntry> candidates(JavaType owner, String name, boolean requireStatic) {
        return methodCandidates.computeIfAbsent(new MethodKey(owner.internalName(), name, requireStatic), key -> {
            Map<String, MethodEntry> collected = new LinkedHashMap<>();
            collectPublicMethods(owner, name, requireStatic, collected, new HashSet<>());
            return List.copyOf(collected.values());
        });
    }

    private void collectPublicMethods(JavaType current, String name, boolean requireStatic,
                                      Map<String, MethodEntry> out, Set<String> visited) {
        if (current == null || !visited.add(current.internalName())) return;
        if (current.model() != null) {
            for (MethodModel mm : current.model().methods()) {
                int flags = mm.flags().flagsMask();
                if (!mm.methodName().equalsString(name)) continue;
                if ((flags & 0x0001) == 0) continue;
                if (((flags & 0x0008) != 0) != requireStatic) continue;
                if ((flags & 0x0040) != 0 || (flags & 0x1000) != 0) continue;
                MethodEntry entry = toMethodEntry(current, mm);
                if (entry == null) continue;
                String sigKey = name + entry.descriptor().substring(0, entry.descriptor().indexOf(')') + 1);
                out.putIfAbsent(sigKey, entry);
            }
        }
        if (!requireStatic || current.isInterface()) {
            JavaType sup = superclassOf(current);
            if (sup != null) collectPublicMethods(sup, name, requireStatic, out, visited);
            for (JavaType it : interfacesOf(current)) collectPublicMethods(it, name, requireStatic, out, visited);
        }
    }

    private static String stdlibAlias(String written) {
        String type = written;
        if (type.startsWith("иркут.мат.")) type = "иркут.математика." + type.substring("иркут.мат.".length());
        if (type.equals("иркут.математика.Мат")) type = "иркут.математика.Математика";
        if (type.equals("иркут.время.Длит")) type = "иркут.время.Длительность";
        if (type.equals("иркут.время.Давр")) type = "иркут.время.ДатаВремя";
        if (type.equals("иркут.память.раскладка")) type = "иркут.память.РаскладкаДанных";
        return type;
    }

    private static boolean isObjectPublicMethod(MethodEntry m) {
        String name = m.model.methodName().stringValue();
        List<JavaType> p = m.params;
        if (name.equals("toString") && p.isEmpty()) return true;
        if (name.equals("hashCode") && p.isEmpty()) return true;
        return name.equals("equals") && p.size() == 1 && "java.lang.Object".equals(p.getFirst().getName());
    }

    public ResolvedSam resolveSam(JavaType iface) {
        if (iface == null || !iface.isInterface() || iface.isAnnotation()) return null;
        Map<String, MethodEntry> abstractMethods = new LinkedHashMap<>();
        Set<String> visited = new HashSet<>();
        ArrayDeque<JavaType> queue = new ArrayDeque<>();
        queue.add(iface);
        while (!queue.isEmpty()) {
            JavaType curr = queue.removeFirst();
            if (!visited.add(curr.internalName())) continue;
            if (curr.model() != null) {
                for (MethodModel mm : curr.model().methods()) {
                    int flags = mm.flags().flagsMask();
                    if ((flags & 0x0001) == 0 || (flags & 0x0008) != 0) continue;
                    if ((flags & 0x0040) != 0 || (flags & 0x1000) != 0) continue;
                    MethodEntry entry = toMethodEntry(curr, mm);
                    if (entry == null || isObjectPublicMethod(entry)) continue;
                    String sig = mm.methodName().stringValue() + entry.descriptor().substring(0, entry.descriptor().indexOf(')') + 1);
                    if ((flags & 0x0400) != 0) {
                        MethodEntry existing = abstractMethods.get(sig);
                        if (existing == null || isAssignable(existing.returnType, entry.returnType)) {
                            abstractMethods.put(sig, entry);
                        }
                    } else {
                        abstractMethods.remove(sig);
                    }
                }
            }
            for (JavaType it : interfacesOf(curr)) queue.addLast(it);
        }
        if (abstractMethods.size() != 1) return null;
        MethodEntry sam = abstractMethods.values().iterator().next();
        return new ResolvedSam(
            iface,
            iface.internalName(),
            sam.model.methodName().stringValue(),
            sam.descriptor,
            sam.params,
            sam.returnType,
            sam.genericParams,
            sam.genericReturn,
            sam.declaringType
        );
    }

    public Map<String, GenericSig> collectTypeVarBindings(GenericSig sourceType, Map<String, GenericSig> outerBindings) {
        Map<String, GenericSig> result = new HashMap<>();
        if (outerBindings != null) result.putAll(outerBindings);
        collectTypeVarBindingsRec(sourceType, result, new HashSet<>());
        return result;
    }

    private void collectTypeVarBindingsRec(GenericSig type, Map<String, GenericSig> bindings, Set<String> visited) {
        if (type == null) return;
        if (type instanceof WildcardSig wc) {
            collectTypeVarBindingsRec(wc.bound(), bindings, visited);
            return;
        }
        if (!(type instanceof ClassSig cs)) return;
        JavaType raw = load(cs.rawBinaryName());
        if (raw == null || raw.model() == null) return;
        ClassSignature classSig = classSignatureOf(raw.model());
        if (classSig != null) {
            var typeParams = classSig.typeParameters();
            for (int i = 0; i < Math.min(typeParams.size(), cs.typeArgs().size()); i++) {
                bindings.put(typeParams.get(i).identifier(), resolveSig(cs.typeArgs().get(i), bindings));
            }
            if (!visited.add(raw.internalName())) return;
            collectTypeVarBindingsRec(fromClassfileSig(classSig.superclassSignature()), bindings, visited);
            for (Signature.ClassTypeSig isig : classSig.superinterfaceSignatures()) {
                collectTypeVarBindingsRec(fromClassfileSig(isig), bindings, visited);
            }
        } else {
            if (!visited.add(raw.internalName())) return;
            JavaType sup = superclassOf(raw);
            if (sup != null) collectTypeVarBindingsRec(new ClassSig(sup.getName(), List.of()), bindings, visited);
            for (JavaType it : interfacesOf(raw)) collectTypeVarBindingsRec(new ClassSig(it.getName(), List.of()), bindings, visited);
        }
    }

    public GenericSig resolveSig(GenericSig type, Map<String, GenericSig> bindings) {
        if (type == null) return new ClassSig("java.lang.Object", List.of());
        if (type instanceof TypeVarSig tv) {
            GenericSig mapped = bindings == null ? null : bindings.get(tv.name());
            if (mapped != null && !mapped.equals(tv)) return resolveSig(mapped, bindings);
            return new ClassSig("java.lang.Object", List.of());
        }
        if (type instanceof WildcardSig wc) {
            return resolveSig(wc.bound(), bindings);
        }
        return type;
    }

    public JavaType rawClassOf(GenericSig type, Map<String, GenericSig> bindings) {
        GenericSig resolved = resolveSig(type, bindings);
        if (resolved instanceof BaseSig bs) return bs.primitive();
        if (resolved instanceof ClassSig cs) {
            JavaType jt = load(cs.rawBinaryName());
            return jt != null ? jt : load("java.lang.Object");
        }
        if (resolved instanceof ArraySig as) {
            JavaType comp = rawClassOf(as.component(), bindings);
            return comp == null ? load("[Ljava.lang.Object;") : comp.arrayType();
        }
        return load("java.lang.Object");
    }

    public JavaType resolve(String written, List<String> imports) {
        List<String> candidates = new ArrayList<>();
        int firstDot = written.indexOf('.');
        if (firstDot >= 0) {
            candidates.add(written);
            String head = written.substring(0, firstDot);
            String tail = written.substring(firstDot + 1);
            for (String imp : imports) {
                if (imp.equals(head) || imp.endsWith("." + head)) candidates.add(imp + "." + tail);
                else if (imp.endsWith(".*")) candidates.add(imp.substring(0, imp.length() - 1) + written);
            }
            candidates.add("java.lang." + written);
        } else {
            for (String imp : imports) {
                if (imp.equals(written) || imp.endsWith("." + written)) candidates.add(imp);
                else if (imp.endsWith(".*")) candidates.add(imp.substring(0, imp.length() - 1) + written);
            }
            candidates.add("java.lang." + written);
        }
        JavaType found = null;
        for (String candidate : candidates) {
            JavaType type = loadWithNested(stdlibAlias(candidate));
            if (type == null) continue;
            if (found != null && !found.equals(type))
                throw new IllegalArgumentException("Неоднозначное имя Java-класса: " + written + " (" + found.getName() + ", " + type.getName() + ")");
            found = type;
        }
        return found;
    }

    public JavaType loadWithNested(String name) {
        JavaType direct = load(name);
        if (direct != null) return direct;
        String current = name;
        while (true) {
            int dot = current.lastIndexOf('.');
            if (dot <= 0) return null;
            current = current.substring(0, dot) + '$' + current.substring(dot + 1);
            JavaType nested = load(current);
            if (nested != null) return nested;
        }
    }

    public ResolvedConstructor subclassConstructor(JavaType target, List<Type> args, List<String> argClasses) {
        return subclassConstructor(target, args, argClasses, null);
    }

    public ResolvedConstructor subclassConstructor(JavaType target, List<Type> args, List<String> argClasses, List<ArgHint> hints) {
        if (target == null || target.model() == null) return null;
        MethodEntry chosen = null;
        int best = Integer.MAX_VALUE;
        boolean ambiguous = false;
        for (MethodModel mm : target.model().methods()) {
            if (!mm.methodName().equalsString("<init>")) continue;
            int modifier = mm.flags().flagsMask();
            if ((modifier & 0x0001) == 0 && (modifier & 0x0004) == 0) continue;
            MethodEntry entry = toMethodEntry(target, mm);
            if (entry == null) continue;
            int cost = score(entry.params, args, argClasses, hints);
            if (cost < best) { chosen = entry; best = cost; ambiguous = false; }
            else if (cost != Integer.MAX_VALUE && cost == best) ambiguous = true;
        }
        if (ambiguous) throw new IllegalArgumentException("Неоднозначный конструктор Java-родителя: " + target.getName());
        return chosen == null ? null : new ResolvedConstructor(target.internalName(),
            chosen.descriptor, chosen.params, chosen.genericParams, false);
    }

    public ResolvedField inheritedProtectedField(JavaType target, String name, boolean requireStatic) {
        for (JavaType cls = target; cls != null; cls = superclassOf(cls)) {
            if (cls.model() == null) continue;
            for (FieldModel fm : cls.model().fields()) {
                if (!fm.fieldName().equalsString(name)) continue;
                int mod = fm.flags().flagsMask();
                if ((mod & 0x0004) == 0 || ((mod & 0x0008) != 0) != requireStatic) continue;
                JavaType ft = loadDescriptor(fm.fieldType().stringValue());
                if (ft == null) continue;
                return new ResolvedField(cls.internalName(), name, fm.fieldType().stringValue(),
                    requireStatic, ft, (mod & 0x0010) != 0);
            }
        }
        return null;
    }

    public ResolvedMethod inheritedProtectedMethod(JavaType target, String name, List<Type> args, List<String> classes) {
        return inheritedProtectedMethod(target, name, args, classes, null);
    }

    public ResolvedMethod inheritedProtectedMethod(JavaType target, String name, List<Type> args, List<String> classes, List<ArgHint> hints) {
        MethodEntry chosen = null;
        int best = Integer.MAX_VALUE;
        boolean ambiguous = false;
        for (JavaType cls = target; cls != null; cls = superclassOf(cls)) {
            if (cls.model() == null) continue;
            for (MethodModel mm : cls.model().methods()) {
                int mod = mm.flags().flagsMask();
                if (!mm.methodName().equalsString(name) || (mod & 0x0004) == 0
                    || (mod & 0x0008) != 0 || (mod & 0x0040) != 0 || (mod & 0x1000) != 0) continue;
                MethodEntry entry = toMethodEntry(cls, mm);
                if (entry == null) continue;
                int cost = score(entry.params, args, classes, hints);
                if (cost < best) { chosen = entry; best = cost; ambiguous = false; }
                else if (cost != Integer.MAX_VALUE && cost == best) ambiguous = true;
            }
        }
        if (ambiguous) throw new IllegalArgumentException("Неоднозначный защищённый метод Java-родителя: " + name);
        return chosen == null ? null : new ResolvedMethod(chosen.declaringType.internalName(), name,
            chosen.descriptor, false, false, chosen.params, chosen.returnType, chosen.genericParams,
            chosen.genericReturn, false);
    }

    public ResolvedConstructor constructor(JavaType target, List<Type> args, List<String> argClasses) {
        return constructor(target, args, argClasses, null);
    }

    public ResolvedConstructor constructor(JavaType target, List<Type> args, List<String> argClasses, List<ArgHint> hints) {
        if (target == null || target.model() == null) return null;
        List<MethodEntry> publicCtors = new ArrayList<>();
        for (MethodModel mm : target.model().methods()) {
            if (mm.methodName().equalsString("<init>") && (mm.flags().flagsMask() & 0x0001) != 0) {
                MethodEntry entry = toMethodEntry(target, mm);
                if (entry != null) publicCtors.add(entry);
            }
        }
        MethodEntry chosen = null;
        boolean expanded = false;
        for (int phase = 0; phase < 6; phase++) {
            boolean allowHints = (phase % 2) == 1;
            if (allowHints && hints == null) continue;
            List<ArgHint> phaseHints = allowHints ? hints : null;
            boolean varargs = phase >= 4;
            int strictMode = phase < 2 ? 0 : 1;
            List<MethodEntry> applicable = new ArrayList<>();
            for (MethodEntry candidate : publicCtors) {
                int sc = !varargs ? scorePhase(candidate.params, args, argClasses, phaseHints, strictMode)
                    : candidate.isVarargs ? scoreVarargs(candidate.params, args, argClasses, phaseHints) : Integer.MAX_VALUE;
                if (sc != Integer.MAX_VALUE) applicable.add(candidate);
            }
            if (applicable.isEmpty()) continue;
            for (MethodEntry candidate : applicable) {
                boolean mostSpecific = true;
                for (MethodEntry other : applicable) {
                    if (candidate != other && compareParameterSpecificity(
                        varargs ? expandedParameters(candidate.params, args.size()) : candidate.params,
                        varargs ? expandedParameters(other.params, args.size()) : other.params) != 1) {
                        mostSpecific = false;
                        break;
                    }
                }
                if (mostSpecific) { chosen = candidate; break; }
            }
            if (chosen == null && applicable.size() == 1) chosen = applicable.getFirst();
            if (chosen == null) {
                int best = Integer.MAX_VALUE;
                boolean ambiguous = false;
                for (MethodEntry candidate : applicable) {
                    int cost = varargs ? scoreVarargs(candidate.params, args, argClasses, phaseHints)
                        : scorePhase(candidate.params, args, argClasses, phaseHints, strictMode);
                    if (cost < best) { chosen = candidate; best = cost; ambiguous = false; }
                    else if (cost == best) ambiguous = true;
                }
                if (ambiguous) chosen = null;
            }
            if (chosen == null) throw new IllegalArgumentException("Неоднозначный Java-конструктор: " + target.getName());
            expanded = varargs;
            break;
        }
        return chosen == null ? null : new ResolvedConstructor(target.internalName(),
            chosen.descriptor, chosen.params, chosen.genericParams, expanded);
    }

    public ResolvedMethod method(JavaType target, String name, boolean requireStatic, List<Type> args, List<String> argClasses) {
        return method(target, name, requireStatic, args, argClasses, null);
    }

    public ResolvedMethod method(JavaType target, String name, boolean requireStatic, List<Type> args, List<String> argClasses, List<ArgHint> hints) {
        if (target == null) return null;
        MethodEntry chosen = null;
        boolean expanded = false;
        for (int phase = 0; phase < 6; phase++) {
            boolean allowHints = (phase % 2) == 1;
            if (allowHints && hints == null) continue;
            List<ArgHint> phaseHints = allowHints ? hints : null;
            boolean varargs = phase >= 4;
            int strictMode = phase < 2 ? 0 : 1;
            List<MethodEntry> applicable = new ArrayList<>();
            for (MethodEntry candidate : candidates(target, name, requireStatic)) {
                int sc = !varargs ? scorePhase(candidate.params, args, argClasses, phaseHints, strictMode)
                    : candidate.isVarargs ? scoreVarargs(candidate.params, args, argClasses, phaseHints) : Integer.MAX_VALUE;
                if (sc != Integer.MAX_VALUE) applicable.add(candidate);
            }
            if (applicable.isEmpty()) continue;
            for (MethodEntry candidate : applicable) {
                boolean mostSpecific = true;
                for (MethodEntry other : applicable) {
                    if (candidate != other && (varargs
                        ? compareParameterSpecificity(expandedParameters(candidate.params, args.size()), expandedParameters(other.params, args.size()))
                        : compareSpecificity(candidate, other)) != 1) {
                        mostSpecific = false;
                        break;
                    }
                }
                if (mostSpecific) { chosen = candidate; break; }
            }
            if (chosen == null && applicable.size() == 1) chosen = applicable.getFirst();
            if (chosen == null) {
                int best = Integer.MAX_VALUE;
                boolean ambiguous = false;
                for (MethodEntry candidate : applicable) {
                    int cost = varargs ? scoreVarargs(candidate.params, args, argClasses, phaseHints)
                        : scorePhase(candidate.params, args, argClasses, phaseHints, strictMode);
                    if (cost < best) { chosen = candidate; best = cost; ambiguous = false; }
                    else if (cost == best) ambiguous = true;
                }
                if (ambiguous) chosen = null;
            }
            if (chosen == null) throw new IllegalArgumentException("Неоднозначная Java-перегрузка: " + target.getName() + "." + name);
            expanded = varargs;
            break;
        }
        if (chosen == null) return null;
        JavaType declared = chosen.declaringType;
        return new ResolvedMethod(declared.internalName(), name, chosen.descriptor, requireStatic,
            declared.isInterface(), chosen.params, chosen.returnType, chosen.genericParams, chosen.genericReturn, expanded);
    }

    private int scorePhase(List<JavaType> formals, List<Type> actuals, List<String> classes, List<ArgHint> hints, int phase) {
        if (formals.size() != actuals.size()) return Integer.MAX_VALUE;
        int cost = 0;
        for (int i = 0; i < formals.size(); i++) {
            Type actual = actuals.get(i);
            if (actual != null && phase == 0 && (actual.base() == Type.BYTE || actual.base() == Type.SHORT || actual.base() == Type.CHAR
                    || actual.base() == Type.INT || actual.base() == Type.LONG || actual.base() == Type.FLOAT
                    || actual.base() == Type.DOUBLE || actual.base() == Type.BOOL) && !actual.nullable()
                    && !formals.get(i).isPrimitive()) return Integer.MAX_VALUE;
            ArgHint hint = hints != null && i < hints.size() ? hints.get(i) : ArgHint.NONE;
            int c = parameterScore(formals.get(i), actual, classes.get(i), hint);
            if (c == Integer.MAX_VALUE) return c;
            cost += c;
        }
        return cost;
    }

    private List<JavaType> expandedParameters(List<JavaType> formals, int arity) {
        if (formals.isEmpty() || !formals.getLast().isArray()) return formals;
        List<JavaType> result = new ArrayList<>(Math.max(formals.size(), arity));
        for (int i = 0; i < Math.max(formals.size(), arity); i++) {
            result.add(i < formals.size() - 1 ? formals.get(i) : formals.getLast().getComponentType());
        }
        return result;
    }

    private int scoreVarargs(List<JavaType> params, List<Type> args, List<String> classes, List<ArgHint> hints) {
        if (params.isEmpty() || !params.getLast().isArray() || args.size() < params.size() - 1) return Integer.MAX_VALUE;
        int total = 0;
        for (int i = 0; i < args.size(); i++) {
            JavaType formal = i < params.size() - 1 ? params.get(i) : params.getLast().getComponentType();
            ArgHint hint = hints != null && i < hints.size() ? hints.get(i) : ArgHint.NONE;
            int value = parameterScore(formal, args.get(i), classes.get(i), hint);
            if (value == Integer.MAX_VALUE) return value;
            total += value;
        }
        return total;
    }

    private int compareParameterSpecificity(List<JavaType> a, List<JavaType> b) {
        if (a.size() != b.size()) return 0;
        boolean aBetter = false, bBetter = false;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).equals(b.get(i))) continue;
            if (a.get(i).isPrimitive() && b.get(i).isPrimitive()) {
                if (widens(a.get(i), b.get(i))) aBetter = true;
                else if (widens(b.get(i), a.get(i))) bBetter = true;
                else return 0;
            } else if (!a.get(i).isPrimitive() && !b.get(i).isPrimitive()) {
                if (isAssignable(b.get(i), a.get(i))) aBetter = true;
                else if (isAssignable(a.get(i), b.get(i))) bBetter = true;
                else return 0;
            } else return 0;
        }
        return aBetter && !bBetter ? 1 : bBetter && !aBetter ? -1 : 0;
    }

    private boolean widens(JavaType from, JavaType to) {
        if (from.equals(to)) return true;
        if (from == JavaType.CHAR) return to == JavaType.INT || to == JavaType.LONG || to == JavaType.FLOAT || to == JavaType.DOUBLE;
        if (from == JavaType.INT) return to == JavaType.LONG || to == JavaType.FLOAT || to == JavaType.DOUBLE;
        if (from == JavaType.LONG) return to == JavaType.FLOAT || to == JavaType.DOUBLE;
        if (from == JavaType.SHORT) return to == JavaType.INT || to == JavaType.LONG || to == JavaType.FLOAT || to == JavaType.DOUBLE;
        if (from == JavaType.BYTE) return to == JavaType.SHORT || to == JavaType.INT || to == JavaType.LONG || to == JavaType.FLOAT || to == JavaType.DOUBLE;
        if (from == JavaType.FLOAT) return to == JavaType.DOUBLE;
        return false;
    }

    private int compareSpecificity(MethodEntry a, MethodEntry b) {
        if (b == null) return 1;
        int compared = compareParameterSpecificity(a.params, b.params);
        if (compared != 0) return compared;
        if (isAssignable(b.declaringType, a.declaringType) && !a.declaringType.equals(b.declaringType)) return 1;
        if (isAssignable(a.declaringType, b.declaringType) && !a.declaringType.equals(b.declaringType)) return -1;
        return 0;
    }

    public record BinaryProperty(ResolvedMethod getter, ResolvedMethod setter) {}
    public BinaryProperty binaryProperty(JavaType target,String name,boolean isStatic) {
        return binaryProperty(target,name,isStatic,new HashSet<>());
    }
    private BinaryProperty binaryProperty(JavaType target,String name,boolean isStatic,Set<String> seen) {
        if(target==null || !seen.add(target.internalName()))return null;
        var meta=readIrkutMetadata(target.internalName());
        if(meta.isPresent()) {
            String entry=java.util.Arrays.stream(meta.get().properties().split(","))
                .filter(p->p.equals(name+":val")||p.equals(name+":var")||p.startsWith(name+":val:")||p.startsWith(name+":var:"))
                .findFirst().orElse(null);
            if(entry!=null) {
                String[] parts=entry.split(":", -1);
                boolean isVar=parts.length>=2 && "var".equals(parts[1]);
                int first=name.codePointAt(0);
                String suffix=new String(Character.toChars(Character.toUpperCase(first)))+name.substring(Character.charCount(first));
                var getter=method(target,"get"+suffix,isStatic,List.of(),List.of());
                if(getter==null)return null;
                ResolvedMethod setter=null;
                if(isVar) {
                    for(var candidate:candidates(target,"set"+suffix,isStatic)) {
                        if(candidate.params().size()==1 && candidate.params().getFirst().equals(getter.result())) {
                            var owner=candidate.declaringType();
                            setter=new ResolvedMethod(owner.internalName(),"set"+suffix,candidate.descriptor(),isStatic,owner.isInterface(),candidate.params(),candidate.returnType(),candidate.genericParams(),candidate.genericReturn(),false);
                            break;
                        }
                    }
                }
                return new BinaryProperty(getter,setter);
            }
        }
        var inherited=binaryProperty(superclassOf(target),name,isStatic,seen);
        if(inherited!=null)return inherited;
        for(var it:interfacesOf(target)){inherited=binaryProperty(it,name,isStatic,seen);if(inherited!=null)return inherited;}
        return null;
    }
    public static Type metadataType(Optional<IrkutClassMeta> meta,String key) {
        if(meta.isEmpty())return null;
        for(String part:meta.get().nullability().split(";"))if(part.startsWith(key+"=")) {
            try{return Type.valueOf(part.substring(key.length()+1));}catch(IllegalArgumentException ex){return null;}
        }
        return null;
    }

    public ResolvedField field(JavaType target, String name, boolean requireStatic) {
        return findPublicField(target, name, requireStatic, new HashSet<>());
    }

    private ResolvedField findPublicField(JavaType current, String name, boolean requireStatic, Set<String> visited) {
        if (current == null || !visited.add(current.internalName())) return null;
        if (current.model() != null) {
            for (FieldModel fm : current.model().fields()) {
                int mod = fm.flags().flagsMask();
                if (fm.fieldName().equalsString(name) && (mod & 0x0001) != 0) {
                    if (((mod & 0x0008) != 0) != requireStatic) return null;
                    JavaType ft = loadDescriptor(fm.fieldType().stringValue());
                    if (ft == null) return null;
                    return new ResolvedField(current.internalName(), name, fm.fieldType().stringValue(),
                        requireStatic, ft, (mod & 0x0010) != 0);
                }
            }
        }
        for (JavaType it : interfacesOf(current)) {
            ResolvedField found = findPublicField(it, name, requireStatic, visited);
            if (found != null) return found;
        }
        JavaType sup = superclassOf(current);
        return sup != null ? findPublicField(sup, name, requireStatic, visited) : null;
    }

    private int score(List<JavaType> params, List<Type> args, List<String> classes, List<ArgHint> hints) {
        if (params.size() != args.size()) return Integer.MAX_VALUE;
        int score = 0;
        for (int i = 0; i < params.size(); i++) {
            ArgHint hint = hints != null && i < hints.size() ? hints.get(i) : ArgHint.NONE;
            int value = parameterScore(params.get(i), args.get(i), classes.get(i), hint);
            if (value == Integer.MAX_VALUE) return value;
            score += value;
        }
        return score;
    }

    public int parameterScore(JavaType dest, Type src, String srcClass) {
        return parameterScore(dest, src, srcClass, ArgHint.NONE);
    }

    public int parameterScore(JavaType dest, Type src, String srcClass, ArgHint hint) {
        if (dest == null) return Integer.MAX_VALUE;
        if (hint != null && hint.isLambda()) {
            ResolvedSam sam = resolveSam(dest);
            if (sam == null || (hint.lambdaArity() >= 0 && sam.erasedParams().size() != hint.lambdaArity())) return Integer.MAX_VALUE;
            boolean samVoid = sam.erasedReturn() == JavaType.VOID;
            if (hint.lambdaVoidOnly()) return samVoid ? 0 : Integer.MAX_VALUE;
            if (hint.lambdaValueOnly()) return samVoid ? Integer.MAX_VALUE : 0;
            return samVoid ? 2 : 0;
        }
        if (src == null) return Integer.MAX_VALUE;
        if (src == Type.NULL) return dest.isPrimitive() ? Integer.MAX_VALUE : 8;
        if (src.nullable()) {
            if (dest.isPrimitive()) return Integer.MAX_VALUE;
            JavaType actual = switch (src.base()) {
                case BYTE -> load("java.lang.Byte");
                case SHORT -> load("java.lang.Short");
                case CHAR -> load("java.lang.Character");
                case INT -> load("java.lang.Integer");
                case LONG -> load("java.lang.Long");
                case FLOAT -> load("java.lang.Float");
                case DOUBLE -> load("java.lang.Double");
                case BOOL -> load("java.lang.Boolean");
                case STRING -> load("java.lang.String");
                case OBJECT -> srcClass == null ? load("java.lang.Object") : load(srcClass);
                default -> load("java.lang.Object");
            };
            if (actual == null) {
                if (srcClass != null && sourceSubtypeChecker != null && sourceSubtypeChecker.test(dest, srcClass)) return 6;
                return "java.lang.Object".equals(dest.getName()) ? 8 : Integer.MAX_VALUE;
            }
            return dest.equals(actual) ? 2 : isAssignable(dest, actual) ? 6 : Integer.MAX_VALUE;
        }
        String destName = dest.getName();
        if (src == Type.BYTE) {
            if (dest == JavaType.BYTE) return 0;
            if (dest == JavaType.SHORT) return 1;
            if (dest == JavaType.INT) return 2;
            if (dest == JavaType.LONG) return 3;
            if (dest == JavaType.FLOAT || dest == JavaType.DOUBLE) return 4;
            if ("java.lang.Byte".equals(destName)) return 5;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Byte"))) return 6;
        } else if (src == Type.SHORT) {
            if (dest == JavaType.SHORT) return 0;
            if (dest == JavaType.INT) return 1;
            if (dest == JavaType.LONG) return 2;
            if (dest == JavaType.FLOAT || dest == JavaType.DOUBLE) return 3;
            if ("java.lang.Short".equals(destName)) return 5;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Short"))) return 6;
        } else if (src == Type.CHAR) {
            if (dest == JavaType.CHAR) return 0;
            if (dest == JavaType.INT) return 1;
            if (dest == JavaType.LONG) return 2;
            if (dest == JavaType.FLOAT || dest == JavaType.DOUBLE) return 3;
            if ("java.lang.Character".equals(destName)) return 5;
            if ("java.lang.Object".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Character"))) return 6;
        } else if (src == Type.INT) {
            if (dest == JavaType.INT) return 0;
            if (dest == JavaType.LONG) return 1;
            if (dest == JavaType.FLOAT || dest == JavaType.DOUBLE) return 2;
            if (hint != null && hint.intLiteral() != null) {
                long v = hint.intLiteral().longValue();
                if (dest == JavaType.BYTE && v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) return 2;
                if (dest == JavaType.SHORT && v >= Short.MIN_VALUE && v <= Short.MAX_VALUE) return 2;
            }
            if ("java.lang.Integer".equals(destName)) return 3;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Integer"))) return 6;
        } else if (src == Type.LONG) {
            if (dest == JavaType.LONG) return 0;
            if ("java.lang.Long".equals(destName)) return 3;
            if (dest == JavaType.DOUBLE || dest == JavaType.FLOAT) return 1;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Long"))) return 6;
        } else if (src == Type.FLOAT) {
            if (dest == JavaType.FLOAT) return 0;
            if (dest == JavaType.DOUBLE) return 1;
            if ("java.lang.Float".equals(destName)) return 3;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Float"))) return 6;
        } else if (src == Type.DOUBLE) {
            if (dest == JavaType.DOUBLE) return 0;
            if (dest == JavaType.FLOAT && hint != null && hint.floatLiteral()) return 2;
            if ("java.lang.Double".equals(destName)) return 3;
            if ("java.lang.Object".equals(destName) || "java.lang.Number".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Double"))) return 6;
        } else if (src == Type.BOOL) {
            if (dest == JavaType.BOOLEAN) return 0;
            if ("java.lang.Boolean".equals(destName)) return 3;
            if ("java.lang.Object".equals(destName)) return 6;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.Boolean"))) return 6;
        } else if (src == Type.STRING) {
            if ("java.lang.String".equals(destName)) return 0;
            if (!dest.isPrimitive() && isAssignable(dest, load("java.lang.String"))) return 4;
        } else if (src == Type.OBJECT) {
            if (dest.isPrimitive()) return Integer.MAX_VALUE;
            JavaType actual = srcClass == null ? null : load(srcClass);
            if (actual != null) return dest.equals(actual) ? 0 : isAssignable(dest, actual) ? 4 : Integer.MAX_VALUE;
            if (srcClass != null && sourceSubtypeChecker != null && sourceSubtypeChecker.test(dest, srcClass)) return 4;
            if ("java.lang.Object".equals(destName)) return 4;
        }
        return Integer.MAX_VALUE;
    }

    public static Type type(JavaType cls) {
        if (cls == null) return null;
        if (cls == JavaType.VOID) return Type.VOID;
        if (cls == JavaType.BYTE) return Type.BYTE;
        if (cls == JavaType.SHORT) return Type.SHORT;
        if (cls == JavaType.CHAR) return Type.CHAR;
        if (cls == JavaType.INT) return Type.INT;
        if (cls == JavaType.LONG) return Type.LONG;
        if (cls == JavaType.DOUBLE) return Type.DOUBLE;
        if (cls == JavaType.FLOAT) return Type.FLOAT;
        if (cls == JavaType.BOOLEAN) return Type.BOOL;
        if ("java.lang.String".equals(cls.getName())) return Type.STRING;
        if (!cls.isPrimitive()) return Type.OBJECT;
        return null;
    }

    public static boolean supported(JavaType cls) {
        return cls != null && (cls.isArray() ? supported(cls.getComponentType()) : type(cls) != null);
    }

    public static boolean supported(List<JavaType> params) {
        return params.stream().allMatch(JavaInterop::supported);
    }

    public static String descriptor(JavaType cls) {
        return cls.descriptor();
    }

    public static String methodDescriptor(JavaType result, List<JavaType> params) {
        StringBuilder out = new StringBuilder("(");
        for (JavaType param : params) out.append(descriptor(param));
        return out.append(')').append(descriptor(result)).toString();
    }
}
