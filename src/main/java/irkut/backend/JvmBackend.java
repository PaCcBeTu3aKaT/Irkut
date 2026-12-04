package irkut.backend;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer;
import irkut.semantic.SemanticAnalyzer.Type;
import java.util.List;

public final class JvmBackend {
    private final ClassFile cf = new ClassFile();
    private static final JavaInterop.JavaType JAVA_OBJECT = new JavaInterop(ClassLoader.getSystemClassLoader()).load("java.lang.Object");
    private AnnotationCompiler annotationCompiler;
    private irkut.ir.irkir.JvmLir.Module lirModule;
    public JvmBackend annotations(AnnotationCompiler compiler) {annotationCompiler=compiler;return this;}
    public JvmBackend condyConstants(boolean enabled) {cf.setCondyConstants(enabled);return this;}
    public JvmBackend loader(ClassLoader loader) {cf.setExternalLoader(loader);return this;}
    public JvmBackend hierarchy(irkut.ir.irkir.Hir.Module module) {
        for (var cls : module.classes()) {
            cf.registerClassHierarchy(cls.internalName(), cls.superInternalName(), cls.isInterface());
        }
        return this;
    }
    public JvmBackend lir(irkut.ir.irkir.JvmLir.Module module) {this.lirModule=module;return this;}
    private List<ClassFile.AnnotationInfo> annotationDefs(List<Ast.AnnotationUse> syntax,List<String> imports,
                                                            String file,java.lang.annotation.ElementType target) {
        if(syntax.isEmpty())return List.of();
        if(annotationCompiler==null)throw new IllegalStateException("Нет загрузчика Java-аннотаций");
        return annotationCompiler.compile(syntax,imports,file,target);
    }
    private static String nullness(Type type) { return type.nullable() ? "nullable" : "nonnull"; }
    private List<ClassFile.AnnotationInfo> functionAnnotations(SemanticAnalyzer.FunctionSymbol fn,
                                                               java.lang.annotation.ElementType target) {
        var result = new java.util.ArrayList<>(annotationDefs(fn.syntax.annotations, fn.syntax.imports, fn.syntax.sourceFile, target));
        String params = String.join(",", fn.parameters.stream().map(JvmBackend::nullness).toList());
        var defaults = new java.util.StringJoiner(";");
        for (int i=0;i<fn.syntax.parameters.size();i++) {
            var p=fn.syntax.parameters.get(i);
            defaults.add(i+":"+p.name+":"+(p.defaultValue!=null?"default":"required"));
        }
        result.add(ClassFile.toAnnotationInfo(new ClassFile.IrkutMetadataDef(
            ClassFile.IrkutMetadataDef.CURRENT_SCHEMA_VERSION,
            irkut.Compiler.VERSION,
            fn.syntax.module,
            fn.syntax.moduleInternal,
            "return="+nullness(fn.returnType)+";params="+params+";returnType="+fn.returnType.name()+";paramTypes="+String.join(",",fn.parameters.stream().map(Type::name).toList()),
            "",
            defaults.toString(),
            "auto"
        )));
        return List.copyOf(result);
    }
    private List<ClassFile.AnnotationInfo> fieldAnnotations(SemanticAnalyzer.ClassSymbol cls, SemanticAnalyzer.FieldSymbol field) {
        var result = new java.util.ArrayList<>(annotationDefs(field.syntax.annotations, cls.syntax.imports, cls.syntax.sourceFile, java.lang.annotation.ElementType.FIELD));
        String propEntry = field.property ? field.name + ":" + (field.mutable ? "var" : "val") + ":" + nullness(field.type) : "";
        result.add(ClassFile.toAnnotationInfo(new ClassFile.IrkutMetadataDef(
            ClassFile.IrkutMetadataDef.CURRENT_SCHEMA_VERSION,
            irkut.Compiler.VERSION,
            cls.syntax.module,
            cls.syntax.moduleInternal || field.syntax.moduleInternal,
            "field="+nullness(field.type)+";fieldType="+field.type.name(),
            propEntry,
            "",
            "auto"
        )));
        return List.copyOf(result);
    }
    private List<ClassFile.AnnotationInfo> accessorAnnotations(SemanticAnalyzer.ClassSymbol cls, SemanticAnalyzer.FieldSymbol field, boolean setter) {
        String propEntry = field.name + ":" + (field.mutable ? "var" : "val") + ":" + nullness(field.type);
        return List.of(ClassFile.toAnnotationInfo(new ClassFile.IrkutMetadataDef(
            ClassFile.IrkutMetadataDef.CURRENT_SCHEMA_VERSION,
            irkut.Compiler.VERSION,
            cls.syntax.module,
            cls.syntax.moduleInternal || field.syntax.moduleInternal,
            setter?"return=nonnull;params="+nullness(field.type)+";returnType=VOID;paramTypes="+field.type.name():"return="+nullness(field.type)+";params=;returnType="+field.type.name(),
            propEntry,
            "",
            "auto"
        )));
    }
    private ClassFile.Code out;
    private java.util.List<ClassFile.InnerClassDef> nestedMetadata=java.util.List.of();
    private String nestHost;
    private java.util.List<String> nestMembers=java.util.List.of();
    public JvmBackend nestMetadata(java.util.List<ClassFile.InnerClassDef> classes,String host,java.util.List<String> members) {
        nestedMetadata=java.util.List.copyOf(classes);nestHost=host;nestMembers=java.util.List.copyOf(members);return this;
    }
    private String owner;
    private java.util.Set<String> activeGenericClassParams=java.util.Set.of();
    private static String anonCaptureFieldDescriptor(SemanticAnalyzer.Symbol cap) {
        return cap.mutableCapture ? mutableCellDescriptor(cap.type) : lambdaLocalJvmDescriptor(cap.type);
    }
    private String enumCtorDescriptor(SemanticAnalyzer.FunctionSymbol ctor) {
        String raw = functionDescriptor(ctor);
        return "(Ljava/lang/String;I" + raw.substring(1);
    }
    private String enumDefaultCtorDescriptor(SemanticAnalyzer.FunctionSymbol ctor) {
        String raw = defaultDescriptor(ctor);
        return "(Ljava/lang/String;I" + raw.substring(1);
    }
    private String anonInitDescriptor(SemanticAnalyzer.ClassSymbol cls) {
        StringBuilder sb = new StringBuilder("(");
        if (cls.anonymousSuperCtor != null) {
            String raw = cls.anonymousSuperHasOmissions
                    ? defaultDescriptor(cls.anonymousSuperCtor)
                    : functionDescriptor(cls.anonymousSuperCtor);
            sb.append(raw, 1, raw.indexOf(')'));
        } else if (cls.anonymousJavaSuperCtor != null) {
            String raw = cls.anonymousJavaSuperCtor.descriptor();
            sb.append(raw, 1, raw.indexOf(')'));
        }
        for (SemanticAnalyzer.Symbol cap : cls.anonymousCaptures) {
            sb.append(anonCaptureFieldDescriptor(cap));
        }
        return sb.append(")V").toString();
    }
    private java.util.Map<String,String> classOwners = java.util.Map.of();
    private java.util.Set<String> interfaceClassNames = java.util.Set.of();
    public JvmBackend interfaceNames(java.util.Set<String> names) { interfaceClassNames=names;return this; }
    private boolean classIsInterface(String name) { return interfaceClassNames.contains(name); }
    private String classInternal(String name) {
        name=irkut.semantic.GenericTypes.raw(name);
        String result = classOwners.get(name);
        if(result==null && name!=null && name.startsWith("[")) result=resolveClassConstInternal(name.replace('.', '/'));
        if(result==null && name!=null && (name.contains(".") || name.contains("/"))) result=name.replace('.', '/');
        if(result==null && "Object".equals(name)) result="java/lang/Object";
        if(result==null) throw new IllegalStateException("Неизвестный класс JVM: "+name);
        return result;
    }
    private String resolveClassConstInternal(String jvmInternal) {
        if (jvmInternal == null) return null;
        if (jvmInternal.startsWith("[")) {
            int dims = 0;
            while (dims < jvmInternal.length() && jvmInternal.charAt(dims) == '[') dims++;
            String rest = jvmInternal.substring(dims);
            if (rest.startsWith("L") && rest.endsWith(";")) {
                String inner = rest.substring(1, rest.length() - 1);
                String mapped = classOwners.get(inner);
                if (mapped != null) return "[".repeat(dims) + "L" + mapped + ";";
            }
            return jvmInternal;
        }
        String mapped = classOwners.get(jvmInternal);
        return mapped != null ? mapped : jvmInternal;
    }
    private String resolveJvmDescriptor(String desc) {
        if (desc == null) return null;
        StringBuilder sb = new StringBuilder(desc.length());
        int i = 0;
        while (i < desc.length()) {
            char c = desc.charAt(i);
            if (c == 'L') {
                int semi = desc.indexOf(';', i + 1);
                if (semi > i) {
                    String internal = desc.substring(i + 1, semi);
                    sb.append('L').append(resolveClassConstInternal(internal)).append(';');
                    i = semi + 1;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }
    private static String mutableCellDescriptor(Type type) {
        return switch (type) {
            case BYTE -> "[B";
            case SHORT -> "[S";
            case CHAR -> "[C";
            case INT -> "[I";
            case BOOL -> "[Z";
            case LONG -> "[J";
            case FLOAT -> "[F";
            case DOUBLE -> "[D";
            default -> "[Ljava/lang/Object;";
        };
    }
    private static String lambdaLocalJvmDescriptor(Type type) {
        return switch (type) {
            case BYTE -> "B";
            case SHORT -> "S";
            case CHAR -> "C";
            case INT -> "I";
            case LONG -> "J";
            case FLOAT -> "F";
            case DOUBLE -> "D";
            case BOOL -> "Z";
            case STRING, NSTRING -> "Ljava/lang/String;";
            case FUNCTION, NFUNCTION -> "Ljava/util/function/IntUnaryOperator;";
            default -> "Ljava/lang/Object;";
        };
    }
    public JvmBackend classNames(java.util.Map<String,String> owners) {
        this.classOwners=owners;
        cf.setLocalDescriptorResolver(this::descriptor);
        return this;
    }
    private String genericJvmSignature(String declared,java.util.Set<String> parameters,boolean argument) {
        if(declared==null)return "V";
        if(declared.endsWith("[]"))return "["+genericJvmSignature(declared.substring(0,declared.length()-2),parameters,false);
        irkut.semantic.GenericTypes.Reference ref=irkut.semantic.GenericTypes.parse(declared);
        if(parameters.contains(ref.name())&&ref.args().isEmpty())return "T"+ref.name()+";";
        if(ref.args().isEmpty()) {
            if(ref.nullable()||argument) {
                String wrapper=switch(ref.name()) {
                    case "байт"->"java/lang/Byte";
                    case "целое16"->"java/lang/Short";
                    case "символ"->"java/lang/Character";
                    case "целое32"->"java/lang/Integer";
                    case "целое64"->"java/lang/Long";
                    case "дробное64"->"java/lang/Double";
                    case "дробное32"->"java/lang/Float";
                    case "логическое"->"java/lang/Boolean";
                    default->null;
                };
                if(wrapper!=null)return "L"+wrapper+";";
            }
            return switch(ref.name()) {
                case "байт"->"B";case "целое16"->"S";case "символ"->"C";
                case "целое32"->"I";case "целое64"->"J";
                case "дробное64"->"D";case "дробное32"->"F";case "логическое"->"Z";
                case "ничего"->"V";case "строка"->"Ljava/lang/String;";
                default->"L"+classInternal(ref.name())+";";
            };
        }
        String owner=ref.name().equals("Список")||ref.name().equals("Словарь")||
                    ref.name().equals("Множество")||ref.name().equals("Массив")
                  ?"иркут/коллекции/"+ref.name():classInternal(ref.name());
        StringBuilder code=new StringBuilder("L"+owner+"<");
        for(var arg:ref.args())code.append(genericJvmSignature(arg.canonical(),parameters,true));
        return code.append(">;").toString();
    }
    private String classGenericSignature(SemanticAnalyzer.ClassSymbol cls) {
        if (cls.syntax.enumType) {
            StringBuilder eb = new StringBuilder("Ljava/lang/Enum<L").append(owner).append(";>;");
            for (String implemented : cls.syntax.interfaces) eb.append(genericJvmSignature(implemented, java.util.Set.of(), false));
            return eb.toString();
        }
        boolean specialized=cls.syntax.parent!=null && cls.syntax.parent.contains("<") ||
                cls.syntax.interfaces.stream().anyMatch(i->i.contains("<"));
        if(cls.syntax.typeParameters.isEmpty() && !specialized)return null;
        StringBuilder b=new StringBuilder();
        if(!cls.syntax.typeParameters.isEmpty()) {
            b.append('<');
            for(String type:cls.syntax.typeParameters)b.append(type).append(":L")
                .append(cls.syntax.resolvedBounds.getOrDefault(type,"java.lang.Object").replace('.','/')).append(';');
            b.append('>');
        }
        java.util.Set<String> vars=new java.util.LinkedHashSet<>(cls.syntax.typeParameters);
        b.append(cls.syntax.parent==null?"Ljava/lang/Object;":genericJvmSignature(cls.syntax.parent,vars,false));
        for(String implemented:cls.syntax.interfaces)b.append(genericJvmSignature(implemented,vars,false));
        return b.toString();
    }
    private String memberGenericSignature(String declared,java.util.Set<String> vars) {
        if(declared==null)return null;
        if(vars.isEmpty() && !declared.contains("<"))return null;
        return genericJvmSignature(declared,vars,false);
    }
    private String memberFunctionSignature(Ast.Function fn,java.util.Set<String> clsVars) {
        java.util.Set<String> vars=new java.util.LinkedHashSet<>(clsVars);
        vars.addAll(fn.typeParameters);
        boolean generic=!fn.typeParameters.isEmpty();
        for(var p:fn.parameters)if(p.typeName.contains("<")||vars.contains(irkut.semantic.GenericTypes.raw(p.typeName)))generic=true;
        if(fn.declaredReturnType!=null && (fn.declaredReturnType.contains("<")||
                 vars.contains(irkut.semantic.GenericTypes.raw(fn.declaredReturnType))))generic=true;
        if(!generic)return null;
        StringBuilder sig=new StringBuilder();
        if(!fn.typeParameters.isEmpty()) {
            sig.append('<');
            for(String name:fn.typeParameters)sig.append(name).append(":L")
                .append(fn.resolvedBounds.getOrDefault(name,"java.lang.Object").replace('.','/')).append(';');
            sig.append('>');
        }
        sig.append('(');
        for(var param:fn.parameters)sig.append(genericJvmSignature(param.typeName,vars,false));
        sig.append(')').append(genericJvmSignature(fn.declaredReturnType==null?"ничего":fn.declaredReturnType,vars,false));
        return sig.toString();
    }
    private String descriptor(Type type,String className) {
        return type.base()==Type.OBJECT && className!=null ?
            (className.startsWith("[")?classInternal(className):"L"+classInternal(className)+";") : type.descriptor;
    }
    private String fieldDescriptor(SemanticAnalyzer.FieldSymbol field) {
        return descriptor(field.type,field.className);
    }
    private String backingFieldName(SemanticAnalyzer.FieldSymbol field) {
        return field.property?"$irk$prop$"+field.name:field.name;
    }
    private static String accessorName(String prefix, String fieldName) {
        int first=fieldName.codePointAt(0);
        return prefix+new String(Character.toChars(Character.toUpperCase(first)))+
                fieldName.substring(Character.charCount(first));
    }
    private static String parameterClass(Ast.Parameter parameter) {
        return parameter.resolvedTypeName == null ? parameter.typeName : parameter.resolvedTypeName;
    }
    private String functionDescriptor(SemanticAnalyzer.FunctionSymbol f) {
        StringBuilder out=new StringBuilder("(");
        for(int i=0;i<f.parameters.size();i++) out.append(descriptor(f.parameters.get(i),
                f.parameters.get(i).base()==Type.OBJECT?parameterClass(f.syntax.parameters.get(i)).replace("?",""):null));
        return out.append(')').append(descriptor(f.returnType,f.returnClass)).toString();
    }
    private String defaultDescriptor(SemanticAnalyzer.FunctionSymbol f) {
        String raw=functionDescriptor(f);
        int at=raw.indexOf(')');
        return raw.substring(0,at)+"I".repeat(f.maskCount())+raw.substring(at);
    }
    private void convertToJava(Type source, JavaInterop.JavaType target) {
        if (target==JavaInterop.JavaType.BYTE && source==Type.BYTE || target==JavaInterop.JavaType.SHORT && source==Type.SHORT
                || target==JavaInterop.JavaType.CHAR && source==Type.CHAR
                || target==JavaInterop.JavaType.INT && source==Type.INT || target==JavaInterop.JavaType.BOOLEAN && source==Type.BOOL
                || target==JavaInterop.JavaType.LONG && source==Type.LONG || target==JavaInterop.JavaType.DOUBLE && source==Type.DOUBLE
                || target==JavaInterop.JavaType.FLOAT && source==Type.FLOAT
                || !target.isPrimitive() && (source==Type.STRING || source==Type.NULL)) return;
        if(!target.isPrimitive() && source==Type.OBJECT) {
            if(!target.getName().equals("java.lang.Object"))out.classRef(192,target.getName().replace('.','/'));
            return;
        }
        if(!target.isPrimitive() && source.nullable()) {
            if(!target.getName().equals("java.lang.Object"))out.classRef(192,target.getName().replace('.','/'));
            return;
        }
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR) && target==JavaInterop.JavaType.INT) return;
        if (source==Type.BYTE && target==JavaInterop.JavaType.SHORT) return;
        if (source==Type.INT && target==JavaInterop.JavaType.BYTE) {out.op(145);return;}
        if (source==Type.INT && target==JavaInterop.JavaType.SHORT) {out.op(147);return;}
        if (source==Type.INT && target==JavaInterop.JavaType.CHAR) {out.op(146);return;}
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target==JavaInterop.JavaType.LONG) {out.op(133);return;}
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target==JavaInterop.JavaType.FLOAT) {out.op(134);return;}
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target==JavaInterop.JavaType.DOUBLE) {out.op(135);return;}
        if (source==Type.LONG && target==JavaInterop.JavaType.FLOAT) {out.op(137);return;}
        if (source==Type.LONG && target==JavaInterop.JavaType.DOUBLE) {out.op(138);return;}
        if (source==Type.FLOAT && target==JavaInterop.JavaType.DOUBLE) {out.op(141);return;}
        if (!target.isPrimitive() && source==Type.BYTE) {
            out.invoke(184,"java/lang/Byte","valueOf","(B)Ljava/lang/Byte;"); return;
        }
        if (!target.isPrimitive() && source==Type.SHORT) {
            out.invoke(184,"java/lang/Short","valueOf","(S)Ljava/lang/Short;"); return;
        }
        if (!target.isPrimitive() && source==Type.CHAR) {
            out.invoke(184,"java/lang/Character","valueOf","(C)Ljava/lang/Character;"); return;
        }
        if (!target.isPrimitive() && source==Type.INT) {
            if (target.getName().equals("java.lang.Byte")) {out.op(145);out.invoke(184,"java/lang/Byte","valueOf","(B)Ljava/lang/Byte;");return;}
            if (target.getName().equals("java.lang.Short")) {out.op(147);out.invoke(184,"java/lang/Short","valueOf","(S)Ljava/lang/Short;");return;}
            if (target.getName().equals("java.lang.Character")) {out.op(146);out.invoke(184,"java/lang/Character","valueOf","(C)Ljava/lang/Character;");return;}
            out.invoke(184,"java/lang/Integer","valueOf","(I)Ljava/lang/Integer;"); return;
        }
        if (!target.isPrimitive() && source==Type.LONG) {
            out.invoke(184,"java/lang/Long","valueOf","(J)Ljava/lang/Long;"); return;
        }
        if (!target.isPrimitive() && source==Type.DOUBLE) {
            if (target.getName().equals("java.lang.Float")) {out.op(144);out.invoke(184,"java/lang/Float","valueOf","(F)Ljava/lang/Float;");return;}
            out.invoke(184,"java/lang/Double","valueOf","(D)Ljava/lang/Double;"); return;
        }
        if (!target.isPrimitive() && source==Type.FLOAT) {
            out.invoke(184,"java/lang/Float","valueOf","(F)Ljava/lang/Float;"); return;
        }
        if (!target.isPrimitive() && source==Type.BOOL) {
            out.invoke(184,"java/lang/Boolean","valueOf","(Z)Ljava/lang/Boolean;"); return;
        }
        throw new IllegalStateException("Неподдерживаемый аргумент Java: "+source+" → "+target.getName());
    }
    private void unpackGenericResult(Type expected,String expectedClass) {
        Type base=expected.base();
        if(expected==Type.NULL || expected==Type.VOID)return;
        if(base==Type.BYTE || base==Type.SHORT || base==Type.CHAR || base==Type.INT
                || base==Type.LONG || base==Type.DOUBLE || base==Type.FLOAT || base==Type.BOOL) {
            String owner=boxedOwner(base);
            out.classRef(192,owner);
            if(!expected.nullable()) {
                String name=switch(base) {
                    case BOOL -> "booleanValue";
                    case BYTE -> "byteValue";
                    case SHORT -> "shortValue";
                    case CHAR -> "charValue";
                    case LONG -> "longValue";
                    case DOUBLE -> "doubleValue";
                    case FLOAT -> "floatValue";
                    default -> "intValue";
                };
                out.invoke(182,owner,name,"()"+base.descriptor);
            }
        } else if(base==Type.STRING)out.classRef(192,"java/lang/String");
        else if(base==Type.OBJECT && expectedClass!=null)out.classRef(192,classInternal(expectedClass));
    }
    private void ensureObjectClass(Type type,String className) {
        if(type.base()==Type.OBJECT && className!=null) out.classRef(192,classInternal(className));
    }



    public byte[] generate(SemanticAnalyzer.Result analyzed, String internalName, String sourceName) {
        return generate(analyzed,internalName,sourceName,false);
    }
    public byte[] generate(SemanticAnalyzer.Result analyzed, String internalName, String sourceName,boolean library) {
        owner = internalName;
        if(!library) {
            var mainLir = lirModule.findFunction(internalName, "main", "([Ljava/lang/String;)V");
            if (mainLir == null) throw new IllegalStateException("Отсутствует JVM-LIR main");
            out = cf.code(mainLir.debugSymbols(), mainLir.maxLocals());
            out.local(25, 0);
            out.invoke(184, "иркут/основа/Аргументы", "установить_для_программы", "([Ljava/lang/String;)V");
            new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), internalName, annotationCompiler).emit(mainLir, out);
        } else out = null;
        ClassFile.Code main = out;
        java.util.ArrayList<ClassFile.MethodDef> methods = new java.util.ArrayList<>();
        for (SemanticAnalyzer.FunctionSymbol function : analyzed.functions()) {
            if (function.ownerClass != null) continue;
            var fnLir = lirModule.requireFunction(function);
            var paramDebug = function.locals.stream().filter(sym -> sym.slot < function.parameterSlots()).toList();
            out = cf.functionCode(paramDebug, fnLir.maxLocals());
            new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), internalName, annotationCompiler).emit(fnLir, out);
            methods.add(new ClassFile.MethodDef(function.syntax.name, functionDescriptor(function), out,
                    memberFunctionSignature(function.syntax,java.util.Set.of()),
                    functionAnnotations(function,java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(function.syntax)));
            if (function.hasDefaults()) methods.add(defaultBridge(function));
        }
        for(Ast.Lambda lambda:analyzed.lambdas())
            if(analyzed.classes().stream().noneMatch(c->c.lambdas.contains(lambda)))methods.add(lambdaMethod(lambda));
        StringBuilder fnDefaults = new StringBuilder();
        for (SemanticAnalyzer.FunctionSymbol fn : analyzed.functions()) {
            if (fn.ownerClass == null && fn.hasDefaults()) {
                if (!fnDefaults.isEmpty()) fnDefaults.append(';');
                fnDefaults.append(fn.syntax.name).append(':').append(fn.maskCount());
            }
        }
        var meta = new ClassFile.IrkutMetadataDef(
            irkut.Compiler.VERSION,
            analyzed.program().module(),
            false,
            "",
            "",
            fnDefaults.toString(),
            "auto"
        );
        return cf.create(internalName, sourceName, main, methods, meta);
    }

    private final class LirClassResolver implements irkut.ir.irkir.JvmLirEmitter.ClassResolver {
        @Override public String classInternal(String name) {
            if (name == null || name.isEmpty()) return "java/lang/Object";
            String raw = irkut.semantic.GenericTypes.raw(name);
            String mapped = classOwners.get(raw);
            if (mapped != null) return mapped;
            if (raw.startsWith("[")) return resolveClassConstInternal(raw.replace('.', '/'));
            if (raw.contains("/")) return resolveClassConstInternal(raw);
            if ("String".equals(raw) || "строка".equals(raw)) return "java/lang/String";
            return JvmBackend.this.classInternal(raw);
        }
        @Override public boolean isInterface(String name) { return JvmBackend.this.classIsInterface(name); }
    }

    public byte[] generateClass(SemanticAnalyzer.ClassSymbol cls, String internalName, String sourceName) {
        owner=internalName;
        activeGenericClassParams=new java.util.LinkedHashSet<>(cls.syntax.typeParameters);
        java.util.ArrayList<ClassFile.FieldDef> fields=new java.util.ArrayList<>();
        java.util.ArrayList<ClassFile.InstanceMethod> methods=new java.util.ArrayList<>();
        java.util.Set<String> clsVars=new java.util.LinkedHashSet<>(cls.syntax.typeParameters);
        java.util.Set<String> enumEntryNames = new java.util.HashSet<>();
        if (cls.syntax.enumType) {
            for (Ast.EnumEntry entry : cls.syntax.enumEntries) enumEntryNames.add(entry.name());
        }
        for (SemanticAnalyzer.FieldSymbol field:cls.fields.values()) {
            if(field.syntax.computed()) continue;
            int fFlags = enumEntryNames.contains(field.name)
                    ? 0x4019
                    : ((field.publicAccess && !field.property ? 0x0001 : field.protectedAccess && !field.property ? 0x0004 : 0x0002)
                        | (field.staticMember ? 0x0008 : 0) | (!field.mutable ? 0x0010 : 0));
            fields.add(new ClassFile.FieldDef(backingFieldName(field), fieldDescriptor(field), fFlags,
                    memberGenericSignature(field.syntax.declaredType,clsVars),
                    fieldAnnotations(cls,field)));
        }
        if (cls.syntax.enumType) {
            fields.add(new ClassFile.FieldDef("$VALUES", "[L" + owner + ";", 0x101a));
        }
        if (cls.syntax.anonymousType) {
            for (int i = 0; i < cls.anonymousCaptures.size(); i++) {
                fields.add(new ClassFile.FieldDef("$cap$" + i, anonCaptureFieldDescriptor(cls.anonymousCaptures.get(i)), 0x1012));
            }
        }
        if (cls.syntax.anonymousType) {
            methods.add(compileAnonymousConstructor(cls));
        } else if (cls.syntax.enumType) {
            if (cls.constructors.isEmpty()) methods.add(compileLirConstructor(cls, null));
            else for (var ctor : cls.constructors) {
                methods.add(compileLirConstructor(cls, ctor));
                if (ctor.hasDefaults()) methods.add(compileDefaultConstructor(cls, ctor));
            }
            for(String synthetic:List.of("values","valueOf")) {
                var symbol=cls.methods.get(synthetic).stream().filter(m->m.syntax.body==null && m.syntax.expressionBody==null).findFirst().orElseThrow();
                methods.add(compileInstanceMethod(symbol));
            }
        } else if(!cls.syntax.interfaceType) {
            if (cls.constructors.isEmpty()) methods.add(compileLirConstructor(cls, null));
            else for (var ctor : cls.constructors) {
                methods.add(compileLirConstructor(cls, ctor));
                if (ctor.hasDefaults()) methods.add(compileDefaultConstructor(cls, ctor));
            }
        }
        for(SemanticAnalyzer.FunctionSymbol method:cls.methods.values().stream().flatMap(java.util.List::stream).toList()) {
            if(method.syntax.constructor) continue;
            if(method.syntax.body == null && method.syntax.expressionBody == null && !method.syntax.abstractMethod) continue;
            if(method.syntax.abstractMethod) {
                methods.add(new ClassFile.InstanceMethod(method.syntax.name,functionDescriptor(method),null,0x0400 | visibility(method.publicAccess,method.protectedAccess),
                        memberFunctionSignature(method.syntax,clsVars),
                        functionAnnotations(method,java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(method.syntax)));
                continue;
            }
            methods.add(compileInstanceMethod(method));
            if(method.hasDefaults())methods.add(compileDefaultInstanceMethod(method));
        }
        for(Ast.Lambda lambda:cls.lambdas) {
            ClassFile.MethodDef generated=lambdaMethod(lambda);
            methods.add(new ClassFile.InstanceMethod(generated.name(),generated.descriptor(),generated.code(),0x000a|0x1000));
        }
        for(SemanticAnalyzer.Bridge bridge:cls.bridges) {
            ClassFile.InstanceMethod generated=compileBridge(bridge);
            if(generated!=null)methods.add(generated);
        }
        for(SemanticAnalyzer.FieldSymbol field:cls.fields.values()) {
            if(!field.property) continue;
            String getter=accessorName("get",field.name);
            if(field.syntax.computed()) {
                methods.add(compileInstanceMethod(field.getter));
                if(field.setter != null)methods.add(compileInstanceMethod(field.setter));
                continue;
            }
            var getLir=lirModule.findFunction(cls.syntax.name,"$property$get$"+field.name,null);
            if(getLir==null)throw new IllegalStateException("Missing property getter IR: "+field.name);
            out=cf.functionCode(List.of(),getLir.maxLocals());
            new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(),owner,annotationCompiler).emit(getLir,out);
            methods.add(new ClassFile.InstanceMethod(getter,"()"+fieldDescriptor(field),out,
                    visibility(field.publicAccess,field.protectedAccess) | (field.staticMember?0x0008:0),
                    field.genericType==null?null:"()"+genericJvmSignature(field.syntax.declaredType,clsVars,false),accessorAnnotations(cls,field,false)));
            if(field.mutable) {
                String setter=accessorName("set",field.name);
                var setLir=lirModule.findFunction(cls.syntax.name,"$property$set$"+field.name,null);
                if(setLir==null)throw new IllegalStateException("Missing property setter IR: "+field.name);
                out=cf.functionCode(List.of(),setLir.maxLocals());
                new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(),owner,annotationCompiler).emit(setLir,out);
                methods.add(new ClassFile.InstanceMethod(setter,"("+fieldDescriptor(field)+")V",out,
                        visibility(field.publicAccess,field.protectedAccess) | (field.staticMember?0x0008:0),
                        field.genericType==null?null:"("+genericJvmSignature(field.syntax.declaredType,clsVars,false)+")V",accessorAnnotations(cls,field,true)));
            }
        }
        if(cls.syntax.enumType || cls.fields.values().stream().anyMatch(f->f.staticMember && f.syntax.init!=null)) {
            var fn = lirModule.findFunction(cls.syntax.name, "<clinit>", null);
            if (fn == null) throw new IllegalStateException("Отсутствует JVM-LIR <clinit> " + cls.syntax.name);
            out = cf.functionCode(java.util.List.of(), fn.maxLocals());
            new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
            methods.add(new ClassFile.InstanceMethod("<clinit>","()V",out,0x0008));
        }
        String parent=cls.externalParent!=null?cls.externalParent.getName().replace('.','/'):
            cls.parent==null?"java/lang/Object":classInternal(cls.parent.syntax.name);
        java.util.List<String> interfaces=new java.util.ArrayList<>(cls.interfaces.stream().map(it->classInternal(it.syntax.name)).toList());
        for(JavaInterop.JavaType external:cls.externalInterfaces)interfaces.add(external.getName().replace('.','/'));
        int flags=(cls.syntax.interfaceType?0x0600:0x0020) | (cls.syntax.publicAccess?0x0001:0);
        if(cls.syntax.abstractType && !cls.syntax.interfaceType)flags |= 0x0400;
        if(cls.syntax.finalType || cls.syntax.enumType)flags |= 0x0010;
        if(cls.syntax.enumType)flags |= 0x4000;
        StringBuilder propList = new StringBuilder();
        StringBuilder nullList = new StringBuilder();
        for (SemanticAnalyzer.FieldSymbol f : cls.fields.values()) {
            if (f.property) {
                if (!propList.isEmpty()) propList.append(',');
                propList.append(f.name).append(':').append(f.mutable ? "var" : "val").append(':').append(nullness(f.type));
            }
            if (f.type.nullable()) {
                if (!nullList.isEmpty()) nullList.append(',');
                nullList.append(f.name);
            }
        }
        StringBuilder ctorDefaults = new StringBuilder();
        for (SemanticAnalyzer.FunctionSymbol c : cls.constructors) {
            if (c.hasDefaults()) {
                if (!ctorDefaults.isEmpty()) ctorDefaults.append(';');
                ctorDefaults.append("<init>:").append(c.maskCount());
            }
        }
        for (var entry : cls.methods.values()) {
            for (SemanticAnalyzer.FunctionSymbol m : entry) {
                if (!m.syntax.constructor && m.hasDefaults()) {
                    if (!ctorDefaults.isEmpty()) ctorDefaults.append(';');
                    ctorDefaults.append(m.syntax.name).append(':').append(m.maskCount());
                }
            }
        }
        var clsMeta = new ClassFile.IrkutMetadataDef(
            irkut.Compiler.VERSION,
            cls.syntax.module,
            cls.syntax.moduleInternal,
            nullList.isEmpty() ? "" : "nullableFields=" + nullList,
            propList.toString(),
            ctorDefaults.toString(),
            "auto"
        );
        return cf.createObject(internalName,sourceName,parent,interfaces,flags,fields,methods,classGenericSignature(cls),
                nestedMetadata,nestHost,nestMembers,
                annotationDefs(cls.syntax.annotations,cls.syntax.imports,cls.syntax.sourceFile,
                               java.lang.annotation.ElementType.TYPE), clsMeta);
    }

    private ClassFile.InstanceMethod compileAnonymousConstructor(SemanticAnalyzer.ClassSymbol cls) {
        var fn = lirModule.findFunction(cls.syntax.name, "<init>", null);
        if (fn == null) throw new IllegalStateException("Отсутствует JVM-LIR анонимного конструктора " + cls.syntax.name);
        out = cf.functionCode(java.util.List.of(), fn.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
        return new ClassFile.InstanceMethod("<init>", anonInitDescriptor(cls), out, 0x0001);
    }

    private static int visibility(boolean publicly,boolean protectedAccess){return publicly?0x0001:protectedAccess?0x0004:0x0002;}

    private ClassFile.InstanceMethod compileLirConstructor(SemanticAnalyzer.ClassSymbol cls, SemanticAnalyzer.FunctionSymbol ctor) {
        var fn = ctor == null ? lirModule.findFunction(cls.syntax.name, "<init>", null) : lirModule.requireFunction(ctor);
        if (fn == null) throw new IllegalStateException("Отсутствует JVM-LIR конструктора " + cls.syntax.name);
        int fixed = (cls.syntax.enumType ? 3 : 1) + (ctor == null ? 0 : ctor.parameterSlots());
        var debug = ctor == null ? java.util.List.<SemanticAnalyzer.Symbol>of() : ctor.locals.stream().filter(sym -> sym.slot < fixed).toList();
        out = cf.functionCode(debug, fn.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
        String desc = ctor == null ? (cls.syntax.enumType ? "(Ljava/lang/String;I)V" : "()V") :
            cls.syntax.enumType ? enumCtorDescriptor(ctor) : functionDescriptor(ctor);
        int access = cls.syntax.enumType ? 0x0002 : ctor == null ? 0x0001 : visibility(ctor.publicAccess, ctor.protectedAccess);
        return new ClassFile.InstanceMethod("<init>", desc, out, access,
            ctor == null || cls.syntax.enumType ? null : memberFunctionSignature(ctor.syntax, activeGenericClassParams),
            ctor == null ? java.util.List.of() : functionAnnotations(ctor, java.lang.annotation.ElementType.CONSTRUCTOR), ctor == null ? java.util.List.of() : parameterAnnotationDefs(ctor.syntax));
    }

    private ClassFile.InstanceMethod compileInstanceMethod(SemanticAnalyzer.FunctionSymbol method) {
        var methodLir = lirModule.requireFunction(method);
        int fixedSlots = (method.staticMember ? 0 : 1) + method.parameterSlots();
        var paramDebug = method.locals.stream().filter(sym -> sym.slot < fixedSlots).toList();
        out = cf.functionCode(paramDebug, methodLir.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(methodLir, out);
        return new ClassFile.InstanceMethod(method.syntax.name,functionDescriptor(method),out,
                visibility(method.publicAccess,method.protectedAccess)|(method.syntax.finalMethod?0x0010:0)|(method.staticMember?0x0008:0),
                memberFunctionSignature(method.syntax,activeGenericClassParams),
                functionAnnotations(method,java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(method.syntax));
    }
    private java.util.List<java.util.List<ClassFile.AnnotationInfo>> parameterAnnotationDefs(Ast.Function syntax) {
        java.util.List<java.util.List<ClassFile.AnnotationInfo>> result=new java.util.ArrayList<>();
        for(Ast.Parameter parameter:syntax.parameters)
            result.add(annotationDefs(parameter.annotations,syntax.imports,syntax.sourceFile,
                                      java.lang.annotation.ElementType.PARAMETER));
        return java.util.List.copyOf(result);
    }
    private ClassFile.InstanceMethod compileDefaultInstanceMethod(SemanticAnalyzer.FunctionSymbol method) {
        var fn = lirModule.requireDefaults(method);
        out = cf.functionCode(java.util.List.of(), fn.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
        return new ClassFile.InstanceMethod(method.defaultName(), defaultDescriptor(method), out,
            visibility(method.publicAccess, method.protectedAccess) | 0x1000 | (method.staticMember ? 0x0008 : 0));
    }

    private ClassFile.InstanceMethod compileDefaultConstructor(SemanticAnalyzer.ClassSymbol cls,
                                                                SemanticAnalyzer.FunctionSymbol ctor) {
        var fn = lirModule.requireDefaults(ctor);
        out = cf.functionCode(java.util.List.of(), fn.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
        return new ClassFile.InstanceMethod("<init>", cls.syntax.enumType ? enumDefaultCtorDescriptor(ctor) : defaultDescriptor(ctor), out,
            (cls.syntax.enumType ? 0x0002 : visibility(ctor.publicAccess, ctor.protectedAccess)) | 0x1000);
    }

    private ClassFile.InstanceMethod compileBridge(SemanticAnalyzer.Bridge bridge) {
        SemanticAnalyzer.FunctionSymbol original=bridge.erased();
        SemanticAnalyzer.FunctionSymbol implementation=bridge.implementation();
        String oldDescriptor=functionDescriptor(original);
        String implementationDescriptor=functionDescriptor(implementation);
        if(oldDescriptor.equals(implementationDescriptor))return null;
        java.util.List<SemanticAnalyzer.Symbol> locals=new java.util.ArrayList<>();
        int offset=1;
        locals.add(new SemanticAnalyzer.Symbol("это",Type.OBJECT,false,0,owner));
        for(int i=0;i<original.parameters.size();i++) {
            Type t=original.parameters.get(i);
            locals.add(new SemanticAnalyzer.Symbol("$bridge$"+i,t,false,offset));
            offset+=t.slots;
        }
        out=cf.functionCode(locals,offset);
        out.local(25,0);
        for(int i=0;i<original.parameters.size();i++) {
            Type expected=implementation.parameters.get(i);
            out.load(locals.get(i+1));
            Type erased=original.parameters.get(i);
            String targetClass=expected.base()==Type.OBJECT?parameterClass(implementation.syntax.parameters.get(i)):null;
            if(erased.base()==Type.OBJECT && expected.base()!=Type.OBJECT)
                unpackGenericResult(expected,targetClass);
            else {
                convert(erased,expected);
                ensureObjectClass(expected,targetClass);
            }
        }
        out.invoke(182,owner,implementation.syntax.name,implementationDescriptor);
        if(original.returnType.base()==Type.OBJECT && implementation.returnType.base()!=Type.OBJECT) {
            if(implementation.returnType.base()==Type.STRING)out.classRef(192,"java/lang/String");
            else convertToJava(implementation.returnType,JAVA_OBJECT);
        } else convert(implementation.returnType,original.returnType);
        emitReturn(original.returnType);
        int access=visibility(original.publicAccess,original.protectedAccess) | 0x0040 | 0x1000;
        return new ClassFile.InstanceMethod(original.syntax.name,oldDescriptor,out,access);
    }

    private String lambdaCaptureDescriptor(Ast.Lambda lambda) {
        StringBuilder sb = new StringBuilder();
        for (SemanticAnalyzer.Symbol capture : lambda.captures) {
            if (capture.mutableCapture) sb.append(mutableCellDescriptor(capture.type));
            else sb.append(lambdaLocalJvmDescriptor(capture.type));
        }
        return sb.toString();
    }
    private String lambdaImplReturnDescriptor(Ast.Lambda lambda) {
        if (lambda.resultType == Type.VOID) return "V";
        if (!lambda.resultType.reference()) return lambda.resultType.descriptor;
        if (lambda.samReturnDescriptor != null) return resolveJvmDescriptor(lambda.samReturnDescriptor);
        return descriptor(lambda.resultType, lambda.resultClass);
    }
    private String lambdaMethodDescriptor(Ast.Lambda lambda) {
        StringBuilder sb = new StringBuilder("(").append(lambdaCaptureDescriptor(lambda));
        for (Ast.Parameter param : lambda.parameters) {
            sb.append(lambdaLocalJvmDescriptor(param.symbol.type));
        }
        return sb.append(')').append(lambdaImplReturnDescriptor(lambda)).toString();
    }

    private ClassFile.MethodDef lambdaMethod(Ast.Lambda lambda) {
        String className = classOwners.entrySet().stream().filter(e -> e.getValue().equals(owner))
            .map(java.util.Map.Entry::getKey).findFirst().orElse(null);
        var fn = lirModule.findFunction(className, lambda.generatedName, null);
        if (fn == null) fn = lirModule.findFunction(null, lambda.generatedName, null);
        if (fn == null) throw new IllegalStateException("Отсутствует JVM-LIR лямбды " + lambda.generatedName);
        out = cf.functionCode(java.util.List.of(), fn.maxLocals());
        String ret = lambdaImplReturnDescriptor(lambda);
        var emitter = new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler);
        if (lambda.resultType.reference()) emitter.returnReferenceDescriptor(ret);
        emitter.emit(fn, out);
        return new ClassFile.MethodDef(lambda.generatedName, lambdaMethodDescriptor(lambda), out);
    }

    private ClassFile.MethodDef defaultBridge(SemanticAnalyzer.FunctionSymbol function) {
        var fn = lirModule.requireDefaults(function);
        out = cf.functionCode(java.util.List.of(), fn.maxLocals());
        new irkut.ir.irkir.JvmLirEmitter(new LirClassResolver(), owner, annotationCompiler).emit(fn, out);
        return new ClassFile.MethodDef(function.defaultName(), defaultDescriptor(function), out);
    }

    private void emitReturn(Type type) {
        out.op(switch (type) {
            case BYTE, SHORT, CHAR, INT, BOOL -> 172;
            case LONG -> 173;
            case FLOAT -> 174;
            case DOUBLE -> 175;
            case STRING, FUNCTION, OBJECT, NULL, NBYTE, NSHORT, NCHAR, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 176;
            case VOID -> 177;
        });
    }

    private static String boxedOwner(Type base) {
        return switch(base) {
            case BYTE -> "java/lang/Byte";
            case SHORT -> "java/lang/Short";
            case CHAR -> "java/lang/Character";
            case INT -> "java/lang/Integer";
            case LONG -> "java/lang/Long";
            case FLOAT -> "java/lang/Float";
            case DOUBLE -> "java/lang/Double";
            case BOOL -> "java/lang/Boolean";
            default -> throw new IllegalStateException("Невозможно упаковать тип: "+base);
        };
    }
    private void convert(Type source, Type target) {
        if (source==Type.NULL && target==Type.OBJECT)return;
        if (target==Type.OBJECT && source!=Type.VOID && source!=Type.NULL && source!=Type.OBJECT && source!=Type.NOBJECT) {
            convertToJava(source,JAVA_OBJECT);return;
        }
        if(source==Type.OBJECT && (target==Type.STRING || target==Type.NSTRING)) {
            out.classRef(192,"java/lang/String");return;
        }
        if(source==Type.OBJECT && (target==Type.BYTE || target==Type.SHORT || target==Type.CHAR ||
                target==Type.INT || target==Type.LONG || target==Type.DOUBLE || target==Type.FLOAT || target==Type.BOOL)) {
            unpackGenericResult(target,null);return;
        }
        if (source == target) {
            if(target==Type.NBYTE || target==Type.NSHORT || target==Type.NCHAR ||
                    target==Type.NINT || target==Type.NLONG || target==Type.NDOUBLE || target==Type.NFLOAT || target==Type.NBOOL)
                out.classRef(192,boxedOwner(target.base()));
            return;
        }
        if(source==Type.NULL && target.nullable()) return;
        if(source.nullable() && target==source.base()) {
            Type base=target;
            if(base.numeric() || base==Type.CHAR || base==Type.BOOL) {
                out.classRef(192,boxedOwner(base));
                String name=switch(base) {
                    case BOOL -> "booleanValue";
                    case BYTE -> "byteValue";
                    case SHORT -> "shortValue";
                    case CHAR -> "charValue";
                    case LONG -> "longValue";
                    case DOUBLE -> "doubleValue";
                    case FLOAT -> "floatValue";
                    default -> "intValue";
                };
                out.invoke(182,boxedOwner(base),name,"()"+base.descriptor);
            } else if(base==Type.STRING) out.classRef(192,"java/lang/String");
            else if(base==Type.FUNCTION) out.classRef(192,"java/util/function/IntUnaryOperator");
            return;
        }
        if(target.nullable() && !source.nullable()) {
            Type base=target.base();
            if(base.numeric() || base==Type.CHAR || base==Type.BOOL) {
                if(source!=base) convert(source, base);
                out.invoke(184,boxedOwner(base),"valueOf","("+base.descriptor+")"+target.descriptor);
                return;
            }
            if(source==base) return;
        }
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR) && target==Type.INT) return;
        if (source==Type.BYTE && target==Type.SHORT) return;
        if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target == Type.LONG) out.op(133);
        else if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target == Type.FLOAT) out.op(134);
        else if (source == Type.FLOAT && target == Type.DOUBLE) out.op(141);
        else if ((source==Type.BYTE || source==Type.SHORT || source==Type.CHAR || source==Type.INT) && target == Type.DOUBLE) out.op(135);
        else throw new IllegalStateException("Недопустимое преобразование " + source + " -> " + target);
    }

}
