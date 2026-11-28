package irkut.backend;

import irkut.ast.Ast;
import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer;
import irkut.semantic.SemanticAnalyzer.Type;
import java.math.BigInteger;
import java.util.List;

public final class JvmBackend {
    private final ClassFile cf = new ClassFile();
    private AnnotationCompiler annotationCompiler;
    public JvmBackend annotations(AnnotationCompiler compiler) {annotationCompiler=compiler;return this;}
    private List<ClassFile.AnnotationInfo> annotationDefs(List<Ast.AnnotationUse> syntax,List<String> imports,
                                                            String file,java.lang.annotation.ElementType target) {
        if(syntax.isEmpty())return List.of();
        if(annotationCompiler==null)throw new IllegalStateException("Нет загрузчика Java-аннотаций");
        return annotationCompiler.compile(syntax,imports,file,target);
    }
    private boolean optimized = true;
    private irkut.ir.TypedExpressionIr typedIr = new irkut.ir.TypedExpressionIr();
    private java.util.Map<SemanticAnalyzer.Symbol,SemanticAnalyzer.Symbol> nullableShadows=java.util.Map.of();
    private java.util.Map<SemanticAnalyzer.Symbol,irkut.ir.NullablePairPlan.Pair> nullablePairs=java.util.Map.of();
    private void initializeNullableShadows() {
        for(SemanticAnalyzer.Symbol scalar:nullableShadows.values()) {
            defaultValue(scalar.type);
            out.store(scalar);
        }
        for(var pair:nullablePairs.values()) {
            defaultValue(pair.value().type);
            out.store(pair.value());
            out.number(0);
            out.store(pair.present());
        }
    }
    private void scalarizeNullable(java.util.List<Ast.Stmt> statements,
                                   java.util.List<SemanticAnalyzer.Symbol> locals,int maxLocals,
                                   boolean mainEntry) {
        var plan=optimized?irkut.ir.ScalarNullablePlan.analyze(statements,maxLocals):
            new irkut.ir.ScalarNullablePlan.Result(java.util.Map.of(),java.util.List.of(),maxLocals);
        nullableShadows=plan.shadows();
        var pairs=optimized?irkut.ir.NullablePairPlan.analyze(statements,plan.maxLocals(),plan.shadows().keySet()):
            new irkut.ir.NullablePairPlan.Result(java.util.Map.of(),java.util.List.of(),plan.maxLocals());
        nullablePairs=pairs.pairs();
        var enlarged=new java.util.ArrayList<>(locals);
        enlarged.addAll(plan.extraLocals());
        enlarged.addAll(pairs.extraLocals());
        out=mainEntry?cf.code(enlarged,pairs.maxLocals()):cf.functionCode(enlarged,pairs.maxLocals());
    }
    private irkut.ir.LocalFlowIr.Result localFlow;
    private irkut.ir.SsaIr.Result ssaFlow;
    private java.util.Set<Ast.Stmt> unusedLocalStores=java.util.Set.of();
    private void configureLocalFlow(java.util.List<Ast.Stmt> statements) {
        if(optimized) {
            var pipeline=irkut.ir.OptimizationPipeline.analyze(statements);
            localFlow=pipeline.flow();
            ssaFlow=pipeline.ssa();
            typedIr=pipeline.expressions();
            unusedLocalStores=pipeline.deadStores();
        } else {
            localFlow=null;
            ssaFlow=null;
            typedIr=new irkut.ir.TypedExpressionIr();
            unusedLocalStores=java.util.Set.of();
        }
    }

    public JvmBackend optimized(boolean enabled) {this.optimized=enabled;return this;}
    private ClassFile.Code out;
    private final java.util.ArrayDeque<LoopLabels> loops=new java.util.ArrayDeque<>();
    private record LoopLabels(ClassFile.Label continueAt,ClassFile.Label breakAt) {}
    private record Cleanup(Ast.Block body,int entryLoopDepth) {}
    private final java.util.ArrayDeque<Cleanup> cleanups=new java.util.ArrayDeque<>();
    private SemanticAnalyzer.Symbol returnTemp;

    private void emitCleanups(boolean returning) {
        java.util.ArrayDeque<Cleanup> saved=new java.util.ArrayDeque<>(cleanups);
        try {
            for(Cleanup cleanup:saved) if(returning || loops.size()<=cleanup.entryLoopDepth()) {
                cleanups.remove(cleanup);
                stmt(cleanup.body());
            }
        } finally {
            cleanups.clear();cleanups.addAll(saved);
        }
    }
    private void emitCleanup(Cleanup scope) {
        cleanups.remove(scope);
        try { stmt(scope.body()); }
        finally { cleanups.push(scope); }
    }

    private java.util.List<ClassFile.InnerClassDef> nestedMetadata=java.util.List.of();
    private String nestHost;
    private java.util.List<String> nestMembers=java.util.List.of();
    public JvmBackend nestMetadata(java.util.List<ClassFile.InnerClassDef> classes,String host,java.util.List<String> members) {
        nestedMetadata=java.util.List.copyOf(classes);nestHost=host;nestMembers=java.util.List.copyOf(members);return this;
    }
    private String owner;
    private java.util.Set<String> activeGenericClassParams=java.util.Set.of();
    private Type resultType;
    private String resultClass;
    private java.util.Map<SemanticAnalyzer.Symbol, SemanticAnalyzer.Symbol> lambdaAliases = java.util.Map.of();
    private java.util.Map<SemanticAnalyzer.Symbol, SemanticAnalyzer.Symbol> initializerAliases = java.util.Map.of();
    private record InitializerLocals(java.util.List<SemanticAnalyzer.Symbol> locals, int maxLocals,
                                     java.util.Map<SemanticAnalyzer.Symbol,SemanticAnalyzer.Symbol> aliases) {}
    private InitializerLocals initializerLocals(java.util.List<SemanticAnalyzer.Symbol> base, int start,
                                                java.util.List<SemanticAnalyzer.Symbol> temporaries) {
        var locals=new java.util.ArrayList<>(base);
        var aliases=new java.util.HashMap<SemanticAnalyzer.Symbol,SemanticAnalyzer.Symbol>();
        int next=start;
        for(SemanticAnalyzer.Symbol original:temporaries) {
            var relocated=new SemanticAnalyzer.Symbol(original.name,original.type,original.mutable,next,original.className);
            aliases.put(original,relocated);
            locals.add(relocated);
            next+=original.type.slots;
        }
        return new InitializerLocals(locals,next,java.util.Map.copyOf(aliases));
    }
    private int bridgeShiftStart = Integer.MAX_VALUE;
    private int bridgeShift = 0;
    private java.util.Map<String,String> classOwners = java.util.Map.of();
    private java.util.Set<String> interfaceClassNames = java.util.Set.of();
    public JvmBackend interfaceNames(java.util.Set<String> names) { interfaceClassNames=names;return this; }
    private boolean classIsInterface(String name) { return interfaceClassNames.contains(name); }
    private String classInternal(String name) {
        name=irkut.semantic.GenericTypes.raw(name);
        String result = classOwners.get(name);
        if(result==null && name!=null && (name.contains(".") || name.startsWith("["))) result=name.replace('.', '/');
        if(result==null && "Object".equals(name)) result="java/lang/Object";
        if(result==null) throw new IllegalStateException("Неизвестный класс JVM: "+name);
        return result;
    }
    public JvmBackend classNames(java.util.Map<String,String> owners) {
        this.classOwners=owners;return this;
    }
    private int javaArrayLoadOpcode(Class<?> component) {
        if(!component.isPrimitive())return 50;
        if(component==long.class)return 47;
        if(component==float.class)return 48;
        if(component==double.class)return 49;
        if(component==boolean.class || component==byte.class)return 51;
        if(component==char.class)return 52;
        if(component==short.class)return 53;
        return 46;
    }
    private int javaArrayStoreOpcode(Class<?> component) {
        return javaArrayLoadOpcode(component)+33;
    }
    private int primitiveArrayKind(String signature) {
        if(signature==null)return 0;
        irkut.semantic.GenericTypes.Reference ref=irkut.semantic.GenericTypes.parse(signature);
        if(!ref.shortName().equals("Массив")||ref.args().size()!=1)return 0;
        return switch(ref.args().get(0).canonical()) {
            case "целое32" -> 1;case "целое64" -> 2;case "дробное64" -> 3;
            case "логическое" -> 4;case "дробное32" -> 5;default -> 0;
        };
    }
    private String genericJvmSignature(String declared,java.util.Set<String> parameters,boolean argument) {
        if(declared==null)return "V";
        if(declared.endsWith("[]"))return "["+genericJvmSignature(declared.substring(0,declared.length()-2),parameters,false);
        irkut.semantic.GenericTypes.Reference ref=irkut.semantic.GenericTypes.parse(declared);
        if(parameters.contains(ref.name())&&ref.args().isEmpty())return "T"+ref.name()+";";
        if(ref.args().isEmpty()) {
            if(ref.nullable()||argument) {
                String wrapper=switch(ref.name()) {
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
    private void convertToJava(Type source, Class<?> target) {
        if (target==int.class && source==Type.INT || target==boolean.class && source==Type.BOOL
                || target==long.class && source==Type.LONG || target==double.class && source==Type.DOUBLE
                || target==float.class && source==Type.FLOAT
                || !target.isPrimitive() && (source==Type.STRING || source==Type.NULL)) return;
        if(!target.isPrimitive() && source==Type.OBJECT) {
            if(target!=Object.class)out.classRef(192,target.getName().replace('.','/'));
            return;
        }
        if(!target.isPrimitive() && source.nullable()) {
            if(target!=Object.class)out.classRef(192,target.getName().replace('.','/'));
            return;
        }
        if (source==Type.INT && target==long.class) {out.op(133);return;}
        if (source==Type.INT && target==float.class) {out.op(134);return;}
        if (source==Type.INT && target==double.class) {out.op(135);return;}
        if (source==Type.LONG && target==float.class) {out.op(137);return;}
        if (source==Type.LONG && target==double.class) {out.op(138);return;}
        if (source==Type.FLOAT && target==double.class) {out.op(141);return;}
        if (!target.isPrimitive() && source==Type.INT) {
            out.invoke(184,"java/lang/Integer","valueOf","(I)Ljava/lang/Integer;"); return;
        }
        if (!target.isPrimitive() && source==Type.LONG) {
            out.invoke(184,"java/lang/Long","valueOf","(J)Ljava/lang/Long;"); return;
        }
        if (!target.isPrimitive() && source==Type.DOUBLE) {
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
        if(base==Type.INT || base==Type.LONG || base==Type.DOUBLE || base==Type.FLOAT || base==Type.BOOL) {
            String owner=boxedOwner(base);
            out.classRef(192,owner);
            if(!expected.nullable()) {
                String name=base==Type.BOOL?"booleanValue":base==Type.LONG?"longValue":base==Type.DOUBLE?"doubleValue":base==Type.FLOAT?"floatValue":"intValue";
                out.invoke(182,owner,name,"()"+base.descriptor);
            }
        } else if(base==Type.STRING)out.classRef(192,"java/lang/String");
        else if(base==Type.OBJECT && expectedClass!=null)out.classRef(192,classInternal(expectedClass));
    }
    private void ensureObjectClass(Type type,String className) {
        if(type.base()==Type.OBJECT && className!=null) out.classRef(192,classInternal(className));
    }



    private SemanticAnalyzer.Symbol adapted(SemanticAnalyzer.Symbol symbol) {
        SemanticAnalyzer.Symbol fieldAlias = initializerAliases.get(symbol);
        if(fieldAlias!=null)return fieldAlias;
        SemanticAnalyzer.Symbol alias = lambdaAliases.get(symbol);
        if (alias != null) return alias;
        if (symbol.slot < bridgeShiftStart) return symbol;
        return new SemanticAnalyzer.Symbol(symbol.name, symbol.type, symbol.mutable, symbol.slot + bridgeShift);
    }
    private void load(SemanticAnalyzer.Symbol symbol) {
        SemanticAnalyzer.Symbol scalar=nullableShadows.get(symbol);
        if(scalar!=null) {
            out.load(scalar);
            convert(scalar.type,symbol.type);
            return;
        }
        if(symbol.mutableCapture){
            out.local(25,adapted(symbol).slot);
            out.classRef(192,"[I");
            out.number(0);
            out.op(46);
            return;
        }
        if(symbol.narrowedFromNullable) {
            out.local(25,adapted(symbol).slot);
            convert(symbol.type.asNullable(),symbol.type);
        } else out.load(adapted(symbol));
    }
    private void store(SemanticAnalyzer.Symbol symbol) {
        if(symbol.mutableCapture){
            out.local(25,adapted(symbol).slot);
            out.classRef(192,"[I");
            out.op(95);
            out.number(0);
            out.op(95);
            out.op(79);
        }else out.store(adapted(symbol));
    }

    public byte[] generate(SemanticAnalyzer.Result analyzed, String internalName, String sourceName) {
        return generate(analyzed,internalName,sourceName,false);
    }
    public byte[] generate(SemanticAnalyzer.Result analyzed, String internalName, String sourceName,boolean library) {
        owner = internalName;
        if(!library) {
            scalarizeNullable(analyzed.program().statements(),analyzed.symbols(),analyzed.maxLocals(),true);
            initLocals(analyzed.symbols(), 0);
            initializeNullableShadows();
            configureLocalFlow(analyzed.program().statements());
            out.local(25,0);
            out.invoke(184,"иркут/основа/Аргументы","установить_для_программы","([Ljava/lang/String;)V");
            for (Ast.Stmt statement : analyzed.program().statements()) {
                if (!(statement instanceof Ast.Function) && !(statement instanceof Ast.Klass)) stmt(statement);
            }
            out.op(177);
        }
        ClassFile.Code main = out;
        java.util.ArrayList<ClassFile.MethodDef> methods = new java.util.ArrayList<>();
        for (SemanticAnalyzer.FunctionSymbol function : analyzed.functions()) {
            if (function.ownerClass != null) continue;
            scalarizeNullable(function.syntax.body==null?java.util.List.of():function.syntax.body.statements(),
                              function.locals,function.maxLocals,false);
            resultType = function.returnType;
            resultClass = function.returnClass;
            returnTemp = function.returnTemp;
            initLocals(function.locals, function.parameters.size());
            initializeNullableShadows();
            configureLocalFlow(function.syntax.body==null?java.util.List.of():function.syntax.body.statements());
            if (function.syntax.expressionBody != null) {
                expr(function.syntax.expressionBody);
                convert(function.syntax.expressionBody.type, resultType);
                ensureObjectClass(resultType,resultClass);
                emitReturn(resultType);
            } else {
                for (Ast.Stmt statement : function.syntax.body.statements()) stmt(statement);
                emitDefaultReturn(resultType);
            }
            methods.add(new ClassFile.MethodDef(function.syntax.name, functionDescriptor(function), out,
                    memberFunctionSignature(function.syntax,java.util.Set.of()),
                    annotationDefs(function.syntax.annotations,function.syntax.imports,function.syntax.sourceFile,
                                   java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(function.syntax)));
            if (function.hasDefaults()) methods.add(defaultBridge(function));
        }
        for(Ast.Lambda lambda:analyzed.lambdas())
            if(analyzed.classes().stream().noneMatch(c->c.lambdas.contains(lambda)))methods.add(lambdaMethod(lambda));
        resultType = null;
        return cf.create(internalName, sourceName, main, methods);
    }

    public byte[] generateClass(SemanticAnalyzer.ClassSymbol cls, String internalName, String sourceName) {
        owner=internalName;
        activeGenericClassParams=new java.util.LinkedHashSet<>(cls.syntax.typeParameters);
        java.util.ArrayList<ClassFile.FieldDef> fields=new java.util.ArrayList<>();
        java.util.ArrayList<ClassFile.InstanceMethod> methods=new java.util.ArrayList<>();
        java.util.Set<String> clsVars=new java.util.LinkedHashSet<>(cls.syntax.typeParameters);
        for (SemanticAnalyzer.FieldSymbol field:cls.fields.values())
            if(!field.syntax.computed())fields.add(new ClassFile.FieldDef(backingFieldName(field), fieldDescriptor(field),
                    (field.publicAccess && !field.property ? 0x0001 : field.protectedAccess && !field.property ? 0x0004 : 0x0002) | (field.staticMember ? 0x0008 : 0) | (!field.mutable ? 0x0010 : 0),
                    memberGenericSignature(field.syntax.declaredType,clsVars),
                    annotationDefs(field.syntax.annotations,cls.syntax.imports,cls.syntax.sourceFile,
                                   java.lang.annotation.ElementType.FIELD)));
        SemanticAnalyzer.FunctionSymbol ctor=cls.constructor;
        if(ctor==null && !cls.syntax.interfaceType) {
            SemanticAnalyzer.Symbol thiz=new SemanticAnalyzer.Symbol("это",Type.OBJECT,false,0,cls.syntax.name);
            InitializerLocals init=initializerLocals(java.util.List.of(thiz),1,cls.instanceInitializerTemps);
            initializerAliases=init.aliases();
            out=cf.functionCode(init.locals(),init.maxLocals());
            resultType=Type.VOID;resultClass=null;
            out.local(25,0);
            invokeParentConstructor(cls,null);
            classFieldInit(cls);
            initializerAliases=java.util.Map.of();
            out.op(177);
            methods.add(new ClassFile.InstanceMethod("<init>","()V",out,0x0001));
        } else if(ctor!=null) {
            InitializerLocals init=initializerLocals(ctor.locals,ctor.maxLocals,cls.instanceInitializerTemps);
            initializerAliases=init.aliases();
            out=cf.functionCode(init.locals(),init.maxLocals());
            resultType=Type.VOID;resultClass=null;returnTemp=null;
            initLocals(ctor.locals,1+ctor.parameters.size());
            Ast.SuperCall supercall=ctor.syntax.body.statements().isEmpty()?null:
                    ctor.syntax.body.statements().getFirst() instanceof Ast.SuperCall call?call:null;
            invokeParentConstructor(cls,supercall);
            classFieldInit(cls);
            initializerAliases=java.util.Map.of();
            for(Ast.Stmt statement:ctor.syntax.body.statements()) if(!(statement instanceof Ast.SuperCall))stmt(statement);
            out.op(177);
            methods.add(new ClassFile.InstanceMethod("<init>",functionDescriptor(ctor),out,0x0001,
                    memberFunctionSignature(ctor.syntax,clsVars),
                    annotationDefs(ctor.syntax.annotations,ctor.syntax.imports,ctor.syntax.sourceFile,
                                   java.lang.annotation.ElementType.CONSTRUCTOR),parameterAnnotationDefs(ctor.syntax)));
            if(ctor.hasDefaults())methods.add(compileDefaultConstructor(cls,ctor));
        }
        for(SemanticAnalyzer.FunctionSymbol method:cls.methods.values().stream().flatMap(java.util.List::stream).toList()) {
            if(method.syntax.constructor) continue;
            if(method.syntax.abstractMethod) {
                methods.add(new ClassFile.InstanceMethod(method.syntax.name,functionDescriptor(method),null,0x0400 | visibility(method.publicAccess,method.protectedAccess),
                        memberFunctionSignature(method.syntax,clsVars),
                        annotationDefs(method.syntax.annotations,method.syntax.imports,method.syntax.sourceFile,
                                       java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(method.syntax)));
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
            SemanticAnalyzer.Symbol thiz=new SemanticAnalyzer.Symbol("это",Type.OBJECT,false,0,cls.syntax.name);
            out=cf.functionCode(field.staticMember?java.util.List.of():java.util.List.of(thiz),field.staticMember?0:1);
            if(!field.staticMember){out.local(25,0);out.classRef(192,owner);}
            out.field(field.staticMember?178:180,owner,backingFieldName(field),fieldDescriptor(field));
            emitReturn(field.type);
            methods.add(new ClassFile.InstanceMethod(getter,"()"+fieldDescriptor(field),out,
                    visibility(field.publicAccess,field.protectedAccess) | (field.staticMember?0x0008:0),
                    field.genericType==null?null:"()"+genericJvmSignature(field.syntax.declaredType,clsVars,false)));
            if(field.mutable) {
                String setter=accessorName("set",field.name);
                SemanticAnalyzer.Symbol val=new SemanticAnalyzer.Symbol("значение",field.type,false,field.staticMember?0:1,field.className);
                out=cf.functionCode(field.staticMember?java.util.List.of(val):java.util.List.of(thiz,val),(field.staticMember?0:1)+field.type.slots);
                if(!field.staticMember){out.local(25,0);out.classRef(192,owner);}
                out.load(val);
                ensureObjectClass(field.type,field.className);
                out.field(field.staticMember?179:181,owner,backingFieldName(field),fieldDescriptor(field));out.op(177);
                methods.add(new ClassFile.InstanceMethod(setter,"("+fieldDescriptor(field)+")V",out,
                        visibility(field.publicAccess,field.protectedAccess) | (field.staticMember?0x0008:0),
                        field.genericType==null?null:"("+genericJvmSignature(field.syntax.declaredType,clsVars,false)+")V"));
            }
        }
        if(cls.fields.values().stream().anyMatch(f->f.staticMember && f.syntax.init!=null)) {
            InitializerLocals init=initializerLocals(java.util.List.of(),0,cls.staticInitializerTemps);
            initializerAliases=init.aliases();
            out=cf.functionCode(init.locals(),init.maxLocals());
            resultType=Type.VOID;resultClass=null;returnTemp=null;
            for(SemanticAnalyzer.FieldSymbol field:cls.fields.values()) if(field.staticMember && field.syntax.init!=null) {
                expr(field.syntax.init);
                convert(field.syntax.init.type,field.type);
                ensureObjectClass(field.type,field.className);
                out.field(179,owner,backingFieldName(field),fieldDescriptor(field));
            }
            initializerAliases=java.util.Map.of();
            out.op(177);
            methods.add(new ClassFile.InstanceMethod("<clinit>","()V",out,0x0008));
        }
        resultType=null;
        String parent=cls.externalParent!=null?cls.externalParent.getName().replace('.','/'):
            cls.parent==null?"java/lang/Object":classInternal(cls.parent.syntax.name);
        java.util.List<String> interfaces=new java.util.ArrayList<>(cls.interfaces.stream().map(it->classInternal(it.syntax.name)).toList());
        for(Class<?> external:cls.externalInterfaces)interfaces.add(external.getName().replace('.','/'));
        int flags=(cls.syntax.interfaceType?0x0600:0x0020) | (cls.syntax.publicAccess?0x0001:0);
        if(cls.syntax.abstractType && !cls.syntax.interfaceType)flags |= 0x0400;
        if(cls.syntax.finalType)flags |= 0x0010;
        return cf.createObject(internalName,sourceName,parent,interfaces,flags,fields,methods,classGenericSignature(cls),
                nestedMetadata,nestHost,nestMembers,
                annotationDefs(cls.syntax.annotations,cls.syntax.imports,cls.syntax.sourceFile,
                               java.lang.annotation.ElementType.TYPE));
    }

    private static int visibility(boolean publicly,boolean protectedAccess){return publicly?0x0001:protectedAccess?0x0004:0x0002;}

    private ClassFile.InstanceMethod compileInstanceMethod(SemanticAnalyzer.FunctionSymbol method) {
        scalarizeNullable(method.syntax.body==null?java.util.List.of():method.syntax.body.statements(),
                          method.locals,method.maxLocals,false);
        resultType=method.returnType;resultClass=method.returnClass;
        returnTemp=method.returnTemp;
        initLocals(method.locals,(method.staticMember?0:1)+method.parameters.size());
        initializeNullableShadows();
        configureLocalFlow(method.syntax.body==null?java.util.List.of():method.syntax.body.statements());
        if(method.syntax.expressionBody!=null) {
            expr(method.syntax.expressionBody);
            convert(method.syntax.expressionBody.type,resultType);
            ensureObjectClass(resultType,resultClass);
            emitReturn(resultType);
        } else {
            for(Ast.Stmt statement:method.syntax.body.statements())stmt(statement);
            emitDefaultReturn(resultType);
        }
        return new ClassFile.InstanceMethod(method.syntax.name,functionDescriptor(method),out,
                visibility(method.publicAccess,method.protectedAccess)|(method.syntax.finalMethod?0x0010:0)|(method.staticMember?0x0008:0),
                memberFunctionSignature(method.syntax,activeGenericClassParams),
                annotationDefs(method.syntax.annotations,method.syntax.imports,method.syntax.sourceFile,
                               java.lang.annotation.ElementType.METHOD),parameterAnnotationDefs(method.syntax));
    }
    private java.util.List<java.util.List<ClassFile.AnnotationInfo>> parameterAnnotationDefs(Ast.Function syntax) {
        java.util.List<java.util.List<ClassFile.AnnotationInfo>> result=new java.util.ArrayList<>();
        for(Ast.Parameter parameter:syntax.parameters)
            result.add(annotationDefs(parameter.annotations,syntax.imports,syntax.sourceFile,
                                      java.lang.annotation.ElementType.PARAMETER));
        return java.util.List.copyOf(result);
    }
    private void emitPlan(irkut.ir.InvocationPlan plan) {
        boolean direct=!plan.hasOmissions();
        for(int i=0;i<plan.supplied().size();i++)if(plan.supplied().get(i).parameterIndex()!=i)direct=false;
        if(direct) {
            for(int i=0;i<plan.supplied().size();i++) {
                Ast.Expr value=plan.supplied().get(i).expression();
                expr(value);
                convert(value.type,plan.target().parameters.get(i));
                if(plan.target().parameters.get(i).base()==Type.OBJECT)
                    ensureObjectClass(Type.OBJECT,parameterClass(plan.target().syntax.parameters.get(i)));
            }
            return;
        }
        for(irkut.ir.InvocationPlan.BoundArgument arg:plan.supplied()) {
            expr(arg.expression());
            convert(arg.expression().type,plan.target().parameters.get(arg.parameterIndex()));
            store(arg.temporary());
        }
        for(int i=0;i<plan.target().parameters.size();i++) {
            int source=plan.argumentForParameter(i);
            if(source>=0)load(plan.supplied().get(source).temporary());
            else defaultPlaceholder(plan.target().parameters.get(i));
            if(plan.target().parameters.get(i).base()==Type.OBJECT)
                ensureObjectClass(Type.OBJECT,parameterClass(plan.target().syntax.parameters.get(i)));
        }
        if(plan.hasOmissions())for(int mask:plan.masks())out.number(mask);
    }

    private java.util.ArrayList<SemanticAnalyzer.Symbol> defaultLocals(SemanticAnalyzer.FunctionSymbol function,
                                                                        int prefix) {
        int initial=prefix+function.parameters.size();
        int maskSlots=function.maskCount();
        int firstExtra=prefix+function.parameterSlots();
        java.util.ArrayList<SemanticAnalyzer.Symbol> locals=new java.util.ArrayList<>();
        locals.addAll(function.locals.subList(0,initial));
        for(int i=0;i<maskSlots;i++)locals.add(new SemanticAnalyzer.Symbol("$mask"+i,Type.INT,false,firstExtra+i));
        for(int i=initial;i<function.locals.size();i++) {
            SemanticAnalyzer.Symbol old=function.locals.get(i);
            locals.add(new SemanticAnalyzer.Symbol(old.name,old.type,old.mutable,old.slot+maskSlots,old.className));
        }
        return locals;
    }

    private void assignDefaultParams(SemanticAnalyzer.FunctionSymbol function,int initialSlot) {
        for(int i=0;i<function.parameters.size();i++) {
            Ast.Parameter parameter=function.syntax.parameters.get(i);
            if(parameter.defaultValue==null)continue;
            ClassFile.Label skip=out.label();
            out.local(21,initialSlot+i/32);
            out.number(1 << (i % 32));
            out.op(126);
            out.branch(153,skip);
            expr(parameter.defaultValue);
            convert(parameter.defaultValue.type,function.parameters.get(i));
            store(parameter.symbol);
            out.mark(skip);
        }
    }

    private ClassFile.InstanceMethod compileDefaultInstanceMethod(SemanticAnalyzer.FunctionSymbol method) {
        int prefix=method.staticMember?0:1;
        int parameterSlots=prefix+method.parameterSlots();
        int maskCount=method.maskCount();
        var locals=defaultLocals(method,prefix);
        out=cf.functionCode(locals,method.maxLocals+maskCount);
        resultType=method.returnType;resultClass=method.returnClass;returnTemp=null;
        bridgeShiftStart=parameterSlots;bridgeShift=maskCount;
        try {
            initLocals(locals,prefix+method.parameters.size()+maskCount);
            assignDefaultParams(method,parameterSlots);
            if(!method.staticMember){out.local(25,0);out.classRef(192,owner);}
            for(int i=0;i<method.parameters.size();i++) {
                Ast.Parameter param=method.syntax.parameters.get(i);
                load(param.symbol);
                if(method.parameters.get(i).base()==Type.OBJECT)ensureObjectClass(Type.OBJECT,parameterClass(param));
            }
            if(method.staticMember)out.invoke(184,owner,method.syntax.name,functionDescriptor(method));
            else out.invoke(182,owner,method.syntax.name,functionDescriptor(method));
            emitReturn(method.returnType);
            return new ClassFile.InstanceMethod(method.defaultName(),defaultDescriptor(method),out,
                    visibility(method.publicAccess,method.protectedAccess)|0x1000|(method.staticMember?0x0008:0));
        } finally {
            bridgeShiftStart=Integer.MAX_VALUE;bridgeShift=0;
        }
    }

    private ClassFile.InstanceMethod compileDefaultConstructor(SemanticAnalyzer.ClassSymbol cls,
                                                                SemanticAnalyzer.FunctionSymbol ctor) {
        int maskCount=ctor.maskCount();
        int firstMask=1+ctor.parameterSlots();
        var locals=defaultLocals(ctor,1);
        out=cf.functionCode(locals,ctor.maxLocals+maskCount);
        resultType=Type.VOID;resultClass=null;returnTemp=null;
        bridgeShiftStart=firstMask;bridgeShift=maskCount;
        try {
            initLocals(locals,1+ctor.parameters.size()+maskCount);
            Ast.SuperCall supercall=ctor.syntax.body.statements().isEmpty()?null:
                    ctor.syntax.body.statements().getFirst() instanceof Ast.SuperCall call?call:null;
            assignDefaultParams(ctor,firstMask);
            invokeParentConstructor(cls,supercall);
            classFieldInit(cls);
            for(Ast.Stmt statement:ctor.syntax.body.statements())if(!(statement instanceof Ast.SuperCall))stmt(statement);
            out.op(177);
            return new ClassFile.InstanceMethod("<init>",defaultDescriptor(ctor),out,0x0001|0x1000);
        } finally {
            bridgeShiftStart=Integer.MAX_VALUE;bridgeShift=0;
        }
    }

    private void emitJavaVarargs(java.util.List<Ast.Argument> arguments,int start,Class<?> component) {
        out.number(arguments.size()-start);
        if(component.isPrimitive()) {
            int atype=component==int.class?10:component==long.class?11:
                component==double.class?7:component==float.class?6:component==boolean.class?4:-1;
            if(atype<0)throw new IllegalStateException("Неподдерживаемый Java varargs-компонент: "+component.getName());
            out.op(188);out.op(atype);
        } else out.classRef(189,component.getName().replace('.','/'));
        for(int i=start;i<arguments.size();i++) {
            out.op(89);out.number(i-start);
            Ast.Expr argument=arguments.get(i).value();
            expr(argument);convertToJava(argument.type,component);
            out.op(component==long.class?80:component==double.class?82:
                component==float.class?81:component==int.class||component==boolean.class?79:83);
        }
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
            else convertToJava(implementation.returnType,java.lang.Object.class);
        } else convert(implementation.returnType,original.returnType);
        emitReturn(original.returnType);
        int access=visibility(original.publicAccess,original.protectedAccess) | 0x0040 | 0x1000;
        return new ClassFile.InstanceMethod(original.syntax.name,oldDescriptor,out,access);
    }

    private void invokeParentConstructor(SemanticAnalyzer.ClassSymbol cls,Ast.SuperCall call) {
        String superName=cls.externalParent!=null?cls.externalParent.getName().replace('.','/'):
            cls.parent==null?"java/lang/Object":classInternal(cls.parent.syntax.name);
        out.local(25,0);
        if(cls.externalParent!=null) {
            JavaInterop.ResolvedConstructor javaCtor=cls.externalSuperConstructor;
            if(javaCtor==null)throw new IllegalStateException("Не проверен Java-конструктор родителя: "+superName);
            if(call!=null)for(int i=0;i<call.arguments().size();i++) {
                Ast.Expr value=call.arguments().get(i).value();
                expr(value);convertToJava(value.type,javaCtor.argumentType(i));
            }
            out.invoke(183,superName,"<init>",javaCtor.descriptor());
            out.constructorInitialized();
            return;
        }
        if(call==null)out.invoke(183,superName,"<init>","()V");
        else {
            SemanticAnalyzer.FunctionSymbol ctor=cls.parent.constructor;
            for(int i=0;i<call.arguments().size();i++) {
                Ast.Expr value=call.arguments().get(i).value();
                expr(value);
                convert(value.type,ctor.parameters.get(i));
                if(ctor.parameters.get(i).base()==Type.OBJECT)
                    ensureObjectClass(Type.OBJECT,parameterClass(ctor.syntax.parameters.get(i)));
            }
            out.invoke(183,superName,"<init>",ctor==null?"()V":functionDescriptor(ctor));
        }
        out.constructorInitialized();
    }

    private void classFieldInit(SemanticAnalyzer.ClassSymbol cls) {
        for(SemanticAnalyzer.FieldSymbol field:cls.fields.values()) {
            if(field.syntax.init==null || field.syntax.computed() || field.staticMember) continue;
            out.local(25,0);out.classRef(192,owner);
            expr(field.syntax.init);
            convert(field.syntax.init.type,field.type);
            ensureObjectClass(field.type,field.className);
            out.field(181,owner,backingFieldName(field),fieldDescriptor(field));
        }
    }

    private static String lambdaCaptureDescriptor(Ast.Lambda lambda) {
        StringBuilder out = new StringBuilder();
        for (SemanticAnalyzer.Symbol capture : lambda.captures)
            out.append(capture.mutableCapture?"[I":capture.type.descriptor);
        return out.toString();
    }
    private static String lambdaSamDescriptor(Ast.Lambda lambda) {
        return "("+"I".repeat(lambda.parameters.size())+")"+lambda.resultType.descriptor;
    }
    private static String lambdaMethodDescriptor(Ast.Lambda lambda) {
        return "("+lambdaCaptureDescriptor(lambda)+"I".repeat(lambda.parameters.size())+")"+lambda.resultType.descriptor;
    }

    private ClassFile.MethodDef lambdaMethod(Ast.Lambda lambda) {
        java.util.ArrayList<SemanticAnalyzer.Symbol> locals = new java.util.ArrayList<>();
        java.util.Map<SemanticAnalyzer.Symbol, SemanticAnalyzer.Symbol> aliases = new java.util.IdentityHashMap<>();
        int slot = 0;
        for (SemanticAnalyzer.Symbol capture : lambda.captures) {
            SemanticAnalyzer.Symbol mapped = new SemanticAnalyzer.Symbol(capture.name,
                    capture.mutableCapture?Type.OBJECT:capture.type,false,slot);
            aliases.put(capture,mapped);
            locals.add(mapped);
            slot += capture.mutableCapture?1:capture.type.slots;
        }
        int capturedSlots = slot;
        for (SemanticAnalyzer.Symbol local : lambda.locals) {
            SemanticAnalyzer.Symbol mapped = new SemanticAnalyzer.Symbol(local.name, local.type, false, local.slot + capturedSlots);
            aliases.put(local, mapped);
            locals.add(mapped);
        }
        out = cf.functionCode(locals, capturedSlots + lambda.maxLocals);
        resultType=lambda.resultType;
        resultClass=null;returnTemp=null;
        lambdaAliases=aliases;
        try {
            initLocals(locals,lambda.captures.size()+lambda.parameters.size());
            if(lambda.blockBody!=null) {
                for(Ast.Stmt statement:lambda.blockBody.statements())stmt(statement);
                emitDefaultReturn(lambda.resultType);
            } else {
                expr(lambda.body);
                emitReturn(lambda.resultType);
            }
            return new ClassFile.MethodDef(lambda.generatedName,lambdaMethodDescriptor(lambda),out);
        } finally {
            lambdaAliases = java.util.Map.of();
        }
    }

    private ClassFile.MethodDef defaultBridge(SemanticAnalyzer.FunctionSymbol function) {
        int params = function.parameters.size();
        int maskCount = function.maskCount();
        int paramSlots = function.parameterSlots();
        java.util.ArrayList<SemanticAnalyzer.Symbol> locals = new java.util.ArrayList<>();
        for (int i = 0; i < params; i++) locals.add(function.locals.get(i));
        java.util.ArrayList<SemanticAnalyzer.Symbol> masks = new java.util.ArrayList<>();
        for (int m = 0; m < maskCount; m++) {
            SemanticAnalyzer.Symbol mask = new SemanticAnalyzer.Symbol("$mask" + m, Type.INT, false, paramSlots + m);
            masks.add(mask);
            locals.add(mask);
        }
        for (int i = params; i < function.locals.size(); i++) {
            SemanticAnalyzer.Symbol old = function.locals.get(i);
            locals.add(new SemanticAnalyzer.Symbol(old.name, old.type, old.mutable, old.slot + maskCount));
        }
        out = cf.functionCode(locals, function.maxLocals + maskCount);
        bridgeShiftStart = paramSlots;
        bridgeShift = maskCount;
        try {
            initLocals(locals, params + maskCount);
            for (int i = 0; i < params; i++) {
                Ast.Parameter param = function.syntax.parameters.get(i);
                if (param.defaultValue == null) continue;
                ClassFile.Label skip = out.label();
                out.load(masks.get(i / 32));
                out.number(1 << (i % 32));
                out.op(126);
                out.branch(153, skip);
                expr(param.defaultValue);
                convert(param.defaultValue.type, function.parameters.get(i));
                out.store(param.symbol);
                out.mark(skip);
            }
            for (int i = 0; i < function.syntax.parameters.size(); i++) {
                Ast.Parameter param = function.syntax.parameters.get(i);
                out.load(param.symbol);
                if (function.parameters.get(i).base() == Type.OBJECT)
                    ensureObjectClass(Type.OBJECT, parameterClass(param).replace("?", ""));
            }
            out.invoke(184, owner, function.syntax.name, functionDescriptor(function));
            ensureObjectClass(function.returnType,function.returnClass);
            emitReturn(function.returnType);
            return new ClassFile.MethodDef(function.defaultName(), defaultDescriptor(function), out);
        } finally {
            bridgeShiftStart = Integer.MAX_VALUE;
            bridgeShift = 0;
        }
    }

    private void initLocals(List<SemanticAnalyzer.Symbol> locals, int parameterCount) {
        for (int i = parameterCount; i < locals.size(); i++) {
            SemanticAnalyzer.Symbol symbol = locals.get(i);
            if(symbol.mutableCapture){
                out.op(1);
                out.local(58,symbol.slot);
                continue;
            }
            switch (symbol.type) {
                case INT, BOOL -> out.number(0);
                case LONG -> out.number(0L);
                case FLOAT -> out.number(0f);
                case DOUBLE -> out.number(0.0);
                case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> out.op(1);
                case VOID -> throw new IllegalStateException("Нельзя создать локальную переменную типа ничего");
            }
            out.store(symbol);
        }
    }

    private void emitReturn(Type type) {
        out.op(switch (type) {
            case INT, BOOL -> 172;
            case LONG -> 173;
            case FLOAT -> 174;
            case DOUBLE -> 175;
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 176;
            case VOID -> 177;
        });
    }

    private void emitDefaultReturn(Type type) {
        switch (type) {
            case INT, BOOL -> out.number(0);
            case LONG -> out.number(0L);
            case FLOAT -> out.number(0f);
                case DOUBLE -> out.number(0.0);
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> out.op(1);
            case VOID -> { }
        }
        emitReturn(type);
    }

    /** Store a nullable primitive as (primitive value, non-null flag).
     *  Java-visible references and identity-sensitive uses cannot reach here. */
    private void storeNullablePair(irkut.ir.NullablePairPlan.Pair pair,Ast.Expr value) {
        if(value.type==Type.NULL) {
            // Re-use the initialized payload slot; its bits are irrelevant when absent.
            out.number(0);out.store(pair.present());
        } else {
            expr(value);
            convert(value.type,pair.value().type);
            out.store(pair.value());
            out.number(1);out.store(pair.present());
        }
    }
    private void stmt(Ast.Stmt statement) {
        if(optimized && unusedLocalStores.contains(statement))return;
        if (statement instanceof Ast.Return ret) {
            if (ret.value() != null) {
                expr(ret.value());
                convert(ret.value().type, resultType);
                ensureObjectClass(resultType,resultClass);
                if(!cleanups.isEmpty()) {
                    if(returnTemp==null)throw new IllegalStateException("Нет временного слота результата для наконец");
                    store(returnTemp);
                }
            }
            if(!cleanups.isEmpty()) {
                emitCleanups(true);
                if(ret.value()!=null) {
                    load(returnTemp);
                    ensureObjectClass(resultType,resultClass);
                }
            }
            emitReturn(resultType);
            out.mark(out.label());
            out.op(0);
        } else if(statement instanceof Ast.Throw thrown) {
            expr(thrown.value());
            out.classRef(192,"java/lang/Throwable");
            out.op(191);
            out.mark(out.label());out.op(0);
        } else if(statement instanceof Ast.Using use) {
            stmt(use.lowered);
        } else if(statement instanceof Ast.TryCatch attempt) {
            ClassFile.Label begin=out.label(),endTry=out.label(),finish=out.label();
            boolean hasFinally=attempt.finallyBlock!=null;
            ClassFile.Label normalCleanup=hasFinally?out.label():finish;
            Cleanup cleanup=hasFinally?new Cleanup(attempt.finallyBlock,loops.size()):null;
            if(hasFinally)cleanups.push(cleanup);
            out.mark(begin);
            int startPc=out.pc();
            stmt(attempt.body);
            out.mark(endTry);
            boolean tryHasInstructions=out.pc()>startPc;
            out.branch(167,normalCleanup);
            java.util.List<ClassFile.Label[]> catchRanges=new java.util.ArrayList<>();
            for(Ast.Catch handler:attempt.catches) {
                ClassFile.Label entry=out.label(),catchEnd=out.label();
                out.mark(entry,List.of(9));
                out.store(handler.symbol);
                stmt(handler.body);
                out.mark(catchEnd);
                catchRanges.add(new ClassFile.Label[]{entry,catchEnd});
                out.branch(167,normalCleanup);
                if(tryHasInstructions)out.addHandler(begin,endTry,entry,handler.jvmClass);
            }
            if(hasFinally) {
                ClassFile.Label uncaught=out.label();
                out.mark(uncaught,List.of(9));
                out.store(attempt.exceptionTemp);
                if(attempt.resourceCleanup) {
                    ClassFile.Label closeStart=out.label(),closeEnd=out.label();
                    ClassFile.Label closeFailed=out.label(),rethrow=out.label();
                    out.mark(closeStart);
                    emitCleanup(cleanup);
                    out.mark(closeEnd);
                    out.branch(167,rethrow);
                    out.mark(closeFailed,List.of(9));
                    out.store(attempt.closeExceptionTemp);
                    out.load(attempt.exceptionTemp);out.classRef(192,"java/lang/Throwable");
                    out.load(attempt.closeExceptionTemp);out.classRef(192,"java/lang/Throwable");
                    out.invoke(182,"java/lang/Throwable","addSuppressed","(Ljava/lang/Throwable;)V");
                    out.addHandler(closeStart,closeEnd,closeFailed,"java/lang/Throwable");
                    out.mark(rethrow);
                } else {
                    emitCleanup(cleanup);
                }
                out.load(attempt.exceptionTemp);
                out.classRef(192,"java/lang/Throwable");
                out.op(191);
                out.mark(out.label());out.op(0);
                if(tryHasInstructions)out.addHandler(begin,endTry,uncaught,"java/lang/Throwable");
                for(ClassFile.Label[] range:catchRanges)
                    out.addHandler(range[0],range[1],uncaught,"java/lang/Throwable");
                out.mark(normalCleanup);
                emitCleanup(cleanup);
                cleanups.pop();
            }
            out.mark(finish);
        } else if(statement instanceof Ast.SuperCall) {
            throw new IllegalStateException("родитель(...) должен обрабатываться конструктором");
        } else if(statement instanceof Ast.IndexAssign assign) {
            if(assign.javaArrayComponent!=null) {
                expr(assign.receiver);expr(assign.index);expr(assign.value);
                convertToJava(assign.value.type,assign.javaArrayComponent);
                out.op(javaArrayStoreOpcode(assign.javaArrayComponent));
                return;
            }
            expr(assign.lowered);
            if(assign.lowered.type!=Type.VOID)out.op(assign.lowered.type.slots==2?88:87);
        } else if (statement instanceof Ast.ExpressionStmt exprStatement) {
            expr(exprStatement.value());
            if (exprStatement.value().type != Type.VOID) {
                out.op(exprStatement.value().type.slots == 2 ? 88 : 87);
            }
        } else if (statement instanceof Ast.Var var) {
            var pair=nullablePairs.get(var.symbol);
            if(pair!=null) {
                storeNullablePair(pair,var.init);
                return;
            }
            SemanticAnalyzer.Symbol scalar=nullableShadows.get(var.symbol);
            if(scalar!=null) {
                expr(var.init);
                out.store(scalar);
                return;
            }
            if(var.symbol.mutableCapture){
                out.number(1);out.op(188);out.u1(10);out.op(89);out.number(0);
                if(var.init == null)out.number(0);
                else {expr(var.init);convert(var.init.type,var.symbol.type);}
                out.op(79);
                out.local(58,adapted(var.symbol).slot);
            }else{
                if(var.init == null)defaultValue(var.symbol.type);
                else {expr(var.init);convert(var.init.type,var.symbol.type);}
                store(var.symbol);
            }
        } else if (statement instanceof Ast.MemberAssign assign) {
            memberAssign(assign.member,assign.operator,assign.value);
        } else if (statement instanceof Ast.Assign assign) {
            var pair=assign.symbol==null?null:nullablePairs.get(assign.symbol);
            if(pair!=null && assign.operator.equals("=")) {
                storeNullablePair(pair,assign.value);
                return;
            }
            SemanticAnalyzer.Symbol scalar=assign.symbol==null?null:nullableShadows.get(assign.symbol);
            if(scalar!=null && assign.operator.equals("=")) {
                expr(assign.value);
                out.store(scalar);
                return;
            }
            if(assign.symbol!=null && !assign.symbol.mutableCapture && assign.symbol.type==Type.INT && optimized
                    && (assign.operator.equals("+=")||assign.operator.equals("-="))
                    && assign.value instanceof Ast.Literal lit && lit.value instanceof BigInteger constant) {
                BigInteger delta=assign.operator.equals("-=") ? constant.negate():constant;
                if(delta.compareTo(BigInteger.valueOf(Short.MIN_VALUE))>=0 && delta.compareTo(BigInteger.valueOf(Short.MAX_VALUE))<=0) {
                    out.incrementLocal(adapted(assign.symbol).slot,delta.intValue());
                    return;
                }
            }
            if (assign.field != null) {
                Ast.Name thiz=new Ast.Name(assign.token,"это");
                thiz.type=Type.OBJECT;thiz.className=assign.field.ownerClass;
                memberAssignDirect(assign.field,assign.operator,assign.value);
                return;
            }
            if (assign.operator.equals("=")) {
                expr(assign.value);
                convert(assign.value.type, assign.symbol.type);
            } else {
                load(assign.symbol);
                expr(assign.value, List.of(tag(assign.symbol.type)));
                if (assign.operator.equals("/=")) {
                    convert(assign.value.type,assign.symbol.type);
                    out.op(assign.symbol.type==Type.FLOAT?110:111);
                } else if (assign.symbol.type == Type.STRING) {
                    asString(assign.value.type);
                    out.invoke(182, "java/lang/String", "concat", "(Ljava/lang/String;)Ljava/lang/String;");
                } else {
                    Type type = assign.symbol.type;
                    convert(assign.value.type, type);
                    arithmetic(assign.operator.substring(0, 1), type);
                }
            }
            store(assign.symbol);
        } else if (statement instanceof Ast.Print print) {
            if (print.value() == null) {
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.invoke(182, "java/io/PrintStream", "println", "()V");
            } else {
                expr(print.value());
                asString(print.value().type);
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.op(95);
                out.invoke(182, "java/io/PrintStream", "print", "(Ljava/lang/String;)V");
                if (print.end() == null) out.text("\n");
                else expr(print.end());
                out.field(178, "java/lang/System", "out", "Ljava/io/PrintStream;");
                out.op(95);
                out.invoke(182, "java/io/PrintStream", "print", "(Ljava/lang/String;)V");
            }
        } else if (statement instanceof Ast.If conditional) {
            // Effect-safe IR branch elimination: only remove evaluation if the
            // entire condition is proven constant and has no observable effects.
            var test=optimized?typedIr.node(conditional.condition()):null;
            if(test!=null && test.constant() && test.effect()==irkut.ir.TypedExpressionIr.Effect.PURE
                    && test.value() instanceof Boolean value) {
                if(value)stmt(conditional.thenBlock());
                else if(conditional.elseBlock()!=null)stmt(conditional.elseBlock());
                return;
            }
            ClassFile.Label elseLabel = out.label();
            ClassFile.Label endLabel = out.label();
            branchIfFalse(conditional.condition(),elseLabel);
            stmt(conditional.thenBlock());
            out.branch(167, endLabel);
            out.mark(elseLabel);
            if (conditional.elseBlock() != null) stmt(conditional.elseBlock());
            out.mark(endLabel);
        } else if (statement instanceof Ast.While loop) {
            var test=optimized?typedIr.node(loop.condition()):null;
            if(test!=null && test.constant() && test.effect()==irkut.ir.TypedExpressionIr.Effect.PURE
                    && Boolean.FALSE.equals(test.value()))return;
            ClassFile.Label start = out.label();
            ClassFile.Label end = out.label();
            out.mark(start);
            branchIfFalse(loop.condition(),end);
            loops.push(new LoopLabels(start,end));
            try {stmt(loop.body());} finally {loops.pop();}
            out.branch(167, start);
            out.mark(end);
        } else if(statement instanceof Ast.ForRange loop) {
            expr(loop.first);out.store(loop.variable);
            expr(loop.last);out.store(loop.limit);
            ClassFile.Label start=out.label(),step=out.label(),end=out.label();
            out.mark(start);
            out.load(loop.variable);out.load(loop.limit);
            out.branch(163,end);
            loops.push(new LoopLabels(step,end));
            try {stmt(loop.body);} finally {loops.pop();}
            out.mark(step);
            out.load(loop.variable);out.load(loop.limit);
            out.branch(159,end);
            out.incrementLocal(loop.variable.slot,1);
            out.branch(167,start);
            out.mark(end);
        } else if(statement instanceof Ast.ForEach loop) {
            if (loop.index!=null && optimized) {
                // Массив has immutable size; unlike Список, its iterator has no fail-fast semantics.
                // Evaluate the collection expression exactly once and retain the original array.
                expr(loop.collection);
                out.classRef(192,"иркут/коллекции/Массив");
                out.store(loop.iterator);
                out.number(0);out.store(loop.index);
                ClassFile.Label start=out.label(),step=out.label(),end=out.label();
                out.mark(start);
                out.load(loop.index);
                out.load(loop.iterator);out.classRef(192,"иркут/коллекции/Массив");
                out.invoke(182,"иркут/коллекции/Массив","размер","()I");
                out.branch(162,end);
                out.load(loop.iterator);out.classRef(192,"иркут/коллекции/Массив");
                out.load(loop.index);
                String getter=switch(loop.variable.type) {
                    case INT -> "получить_целое32";
                    case LONG -> "получить_целое64";
                    case DOUBLE -> "получить_дробное64";
                    case FLOAT -> "получить_дробное32";
                    case BOOL -> "получить_логическое";
                    default -> null;
                };
                if(getter==null) {
                    out.invoke(182,"иркут/коллекции/Массив","получить","(I)Ljava/lang/Object;");
                    unpackGenericResult(loop.variable.type,loop.variable.className);
                } else {
                    out.invoke(182,"иркут/коллекции/Массив",getter,"(I)"+loop.variable.type.descriptor);
                }
                out.store(loop.variable);
                loops.push(new LoopLabels(step,end));
                try {stmt(loop.body);} finally {loops.pop();}
                out.mark(step);
                out.incrementLocal(loop.index.slot,1);
                out.branch(167,start);
                out.mark(end);
            } else {
                expr(loop.collection);
                out.classRef(192,"java/lang/Iterable");
                out.invokeInterface("java/lang/Iterable","iterator","()Ljava/util/Iterator;",1);
                out.store(loop.iterator);
                ClassFile.Label start=out.label(),end=out.label();
                out.mark(start);
                out.load(loop.iterator);out.classRef(192,"java/util/Iterator");
                out.invokeInterface("java/util/Iterator","hasNext","()Z",1);
                out.branch(153,end);
                out.load(loop.iterator);out.classRef(192,"java/util/Iterator");
                out.invokeInterface("java/util/Iterator","next","()Ljava/lang/Object;",1);
                unpackGenericResult(loop.variable.type,loop.variable.className);
                out.store(loop.variable);
                loops.push(new LoopLabels(start,end));
                try {stmt(loop.body);} finally {loops.pop();}
                out.branch(167,start);
                out.mark(end);
            }
        } else if(statement instanceof Ast.Break) {
            emitCleanups(false);
            out.branch(167,loops.peek().breakAt());
            out.mark(out.label());out.op(0);
        } else if(statement instanceof Ast.Continue) {
            emitCleanups(false);
            out.branch(167,loops.peek().continueAt());
            out.mark(out.label());out.op(0);
        } else if (statement instanceof Ast.Block block) {
            for (Ast.Stmt child : block.statements()) stmt(child);
        }
    }

    private String getterName(SemanticAnalyzer.FieldSymbol field) {
        return accessorName("get",field.name);
    }
    private String setterName(SemanticAnalyzer.FieldSymbol field) {
        return accessorName("set",field.name);
    }
    private void memberAssignDirect(SemanticAnalyzer.FieldSymbol field,String operator,Ast.Expr value) {
        if(!field.staticMember){out.local(25,0);out.classRef(192,owner);}
        writeMember(field,operator,value,java.util.List.of());
    }
    private void memberAssign(Ast.Member member,String operator,Ast.Expr value) {
        if(member.javaField!=null) {
            JavaInterop.ResolvedField field=member.javaField;
            if(!field.isStatic()){
                expr(member.object);
                if(!(member.object instanceof Ast.Name n && n.name.equals("это")))out.classRef(192,field.owner());
            }
            expr(value);convertToJava(value.type,field.result());
            out.field(field.isStatic()?179:181,field.owner(),field.name(),field.descriptor());
            return;
        }
        if(!member.field.staticMember){expr(member.object);out.classRef(192,classInternal(member.field.ownerClass));}
        writeMember(member.field,operator,value,java.util.List.of());
    }
    private void writeMember(SemanticAnalyzer.FieldSymbol field,String operator,Ast.Expr value,List<Integer> prefix) {
        String ownerName=classInternal(field.ownerClass);
        boolean accessor=field.property && (!owner.equals(ownerName) || field.syntax.computed());
        if(!operator.equals("=")) {
            if(accessor) {
                if(!field.staticMember)out.op(89);
                out.invoke(field.staticMember?184:(!field.publicAccess && !field.protectedAccess && owner.equals(ownerName)?183:182),
                        ownerName,getterName(field),"()"+fieldDescriptor(field));
            } else {
            if(!field.staticMember)out.op(89);
            out.field(field.staticMember?178:180,ownerName,backingFieldName(field),fieldDescriptor(field));
            }
            expr(value,field.staticMember?java.util.List.of(tag(field.type)):java.util.List.of(9,tag(field.type)));
            if(field.type==Type.STRING) {
                asString(value.type);
                out.invoke(182,"java/lang/String","concat","(Ljava/lang/String;)Ljava/lang/String;");
            } else {
                convert(value.type,field.type);
                if(operator.equals("/="))out.op(field.type==Type.FLOAT?110:111);
                else arithmetic(operator.substring(0,1),field.type);
            }
        } else {
            expr(value,field.staticMember?java.util.List.of():java.util.List.of(9));
            convert(value.type,field.type);
        }
        ensureObjectClass(field.type,field.className);
        if(accessor) out.invoke(field.staticMember?184:(!field.publicAccess && !field.protectedAccess && owner.equals(ownerName)?183:182),
                ownerName,setterName(field),"("+fieldDescriptor(field)+")V");
        else out.field(field.staticMember?179:181,ownerName,backingFieldName(field),fieldDescriptor(field));
    }

    private void expr(Ast.Expr expression) {
        expr(expression, List.of());
    }
    private boolean emitTypedConstant(Ast.Expr expression) {
        var node=typedIr.node(expression);
        if(!node.constant() || node.type()==null)return false;
        Object value=node.value();
        if(value==null) {out.op(1);return true;}
        switch(node.type()) {
            case INT -> out.number((Integer)value);
            case BOOL -> out.number((Boolean)value ? 1:0);
            case LONG -> out.number((Long)value);
            case FLOAT -> out.number(((Number)value).floatValue());
            case DOUBLE -> out.number((Double)value);
            case STRING -> out.text((String)value);
            default -> {return false;}
        }
        return true;
    }

    /** The StringConcatFactory signature; nullable values use Object to preserve null conversion. */
    private String concatArgumentDescriptor(Type type) {
        return switch(type) {
            case INT -> "I";case LONG -> "J";case FLOAT -> "F";
            case DOUBLE -> "D";case BOOL -> "Z";
            case STRING -> "Ljava/lang/String;";
            default -> "Ljava/lang/Object;";
        };
    }
    private boolean emitConcatIndy(List<Ast.Expr> parts,List<Integer> prefix,boolean strictString) {
        if(!optimized || parts.size()<2 || parts.size()>24)return false;
        int slots=0;
        StringBuilder signature=new StringBuilder();
        for(Ast.Expr part:parts) {
            if(part.type==null || part.type==Type.VOID)return false;
            slots+=part.type.slots;
            // Convert references to String before evaluating later operands:
            // their toString() may have side effects or throw.
            String desc=concatArgumentDescriptor(part.type);
            signature.append(desc.equals("Ljava/lang/Object;")?"Ljava/lang/String;":desc);
        }
        if(slots>128)return false;
        List<Integer> stack=new java.util.ArrayList<>(prefix);
        for(Ast.Expr part:parts) {
            expr(part,stack);
            if(strictString && part.type==Type.STRING) {
                // String.concat would throw on null, including before later operands run.
                out.invoke(184,"java/util/Objects","requireNonNull","(Ljava/lang/Object;)Ljava/lang/Object;");
                out.classRef(192,"java/lang/String");
            } else if(concatArgumentDescriptor(part.type).equals("Ljava/lang/Object;")) {
                // A user-defined toString() must run before the NEXT expression,
                // not at the invokedynamic call-site after all arguments are evaluated.
                out.invoke(184,"java/lang/String","valueOf","(Ljava/lang/Object;)Ljava/lang/String;");
            }
            stack.add(concatArgumentDescriptor(part.type).equals("Ljava/lang/Object;")?7:tag(part.type));
        }
        out.invokeConcat(signature.toString());
        return true;
    }

    private void defaultValue(Type type) {
        switch(type) {
            case INT, BOOL -> out.number(0);
            case LONG -> out.number(0L);
            case FLOAT -> out.number(0f);
            case DOUBLE -> out.number(0d);
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> out.op(1);
            case VOID -> throw new IllegalStateException("Переменная с типом ничего");
        }
    }
    private void defaultPlaceholder(Type type) {
        switch (type) {
            case INT, BOOL -> out.number(0);
            case LONG -> out.number(0L);
            case FLOAT -> out.number(0f);
                case DOUBLE -> out.number(0.0);
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> out.op(1);
            case VOID -> throw new IllegalStateException("Недопустимое пустое значение параметра");
        }
    }

    private static int tag(Type type) {
        return switch (type) {
            case INT, BOOL -> 1;
            case FLOAT -> 2;
            case DOUBLE -> 3;
            case LONG -> 4;
            case STRING, NSTRING -> 7;
            case FUNCTION, NFUNCTION -> 8;
            case OBJECT, NOBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL -> 9;
            case VOID -> throw new IllegalStateException("Тип ничего не хранится на стеке");
        };
    }

    private static List<Integer> extended(List<Integer> prefix, int next) {
        java.util.ArrayList<Integer> result = new java.util.ArrayList<>(prefix);
        result.add(next);
        return List.copyOf(result);
    }

    private boolean emitInlinedFunction(Ast.Call call,irkut.ir.InvocationPlan plan,
                                        List<Integer> prefix,Ast.Expr inlineBody) {
        java.util.Map<SemanticAnalyzer.Symbol,SemanticAnalyzer.Symbol> saved=lambdaAliases;
        java.util.Map<SemanticAnalyzer.Symbol,SemanticAnalyzer.Symbol> merged=new java.util.IdentityHashMap<>(saved);
        for(int j=0;j<call.target.syntax.parameters.size();j++) {
            int source=plan.argumentForParameter(j);
            if(source<0)return false;
            merged.put(call.target.syntax.parameters.get(j).symbol,plan.supplied().get(source).temporary());
        }
        lambdaAliases=merged;
        try {expr(inlineBody,prefix);}
        finally {lambdaAliases=saved;}
        return true;
    }
    private boolean emitInterproceduralConstant(Ast.Expr expression) {
        if(!(expression instanceof Ast.Call call))return false;
        irkut.ir.InterproceduralIr.Constant c=irkut.ir.InterproceduralIr.evaluate(call,typedIr);
        if(c==null || c.type()!=expression.type)return false;
        switch(c.type()) {
            case INT -> out.number((Integer)c.value());
            case BOOL -> out.number((Boolean)c.value()?1:0);
            case LONG -> out.number((Long)c.value());
            case FLOAT -> out.number(((Number)c.value()).floatValue());
            case DOUBLE -> out.number((Double)c.value());
            default -> {return false;}
        }
        return true;
    }
    private void expr(Ast.Expr expression, List<Integer> prefix) {
        if(optimized && emitInterproceduralConstant(expression))return;
        if(optimized && emitTypedConstant(expression))return;
        if(expression instanceof Ast.ListLiteral literal) {
            boolean arrayLiteral=literal.genericType!=null && literal.genericType.startsWith("Массив<");
            String listClass=arrayLiteral?"иркут/коллекции/Массив":"иркут/коллекции/Список";
            out.classRef(187,listClass);
            out.op(89);
            if(arrayLiteral) {
                out.number(literal.items.size());out.number(primitiveArrayKind(literal.genericType));
                out.invoke(183,listClass,"<init>","(II)V");
            }
            else out.invoke(183,listClass,"<init>","()V");
            for(int index=0;index<literal.items.size();index++) {
                Ast.Expr item=literal.items.get(index);
                out.op(89);
                if(arrayLiteral)out.number(index);
                int primitiveKind=arrayLiteral?primitiveArrayKind(literal.genericType):0;
                if(primitiveKind!=0) {
                    Type primitiveType=switch(primitiveKind) {
                        case 1 -> Type.INT;case 2 -> Type.LONG;case 3 -> Type.DOUBLE;
                        case 4 -> Type.BOOL;case 5 -> Type.FLOAT;
                        default -> throw new IllegalStateException("Unsupported primitive array kind");
                    };
                    expr(item,extended(extended(prefix,9),1));
                    convert(item.type,primitiveType);
                    String name=switch(primitiveKind) {
                        case 1 -> "установить_целое32";case 2 -> "установить_целое64";
                        case 3 -> "установить_дробное64";case 4 -> "установить_логическое";
                        case 5 -> "установить_дробное32";
                        default -> throw new IllegalStateException("Unsupported primitive array kind");
                    };
                    out.invoke(182,listClass,name,"(I"+primitiveType.descriptor+")V");
                } else {
                    expr(item,extended(extended(prefix,9),9));
                    convertToJava(item.type,Object.class);
                    if(arrayLiteral)out.invoke(182,listClass,"установить","(ILjava/lang/Object;)V");
                    else out.invoke(182,listClass,"добавить","(Ljava/lang/Object;)V");
                }
            }
        } else if (expression instanceof Ast.NewObject object) {
            if(object.javaArrayComponent!=null) {
                expr(object.arguments.getFirst().value());
                Class<?> component=object.javaArrayComponent;
                if(!component.isPrimitive())out.classRef(189,component.getName().replace('.','/'));
                else {out.op(188);out.u1(component==boolean.class?4:component==char.class?5:
                    component==float.class?6:component==double.class?7:component==byte.class?8:
                    component==short.class?9:component==int.class?10:11);}
                return;
            }
            String className=classInternal(object.resolvedClass==null?object.name:object.resolvedClass);
            out.classRef(187,className);
            out.op(89);
            if(object.javaConstructor!=null) {
                for(int i=0;i<object.arguments.size();i++) {
                    Ast.Expr value=object.arguments.get(i).value();
                    if(object.javaConstructor.expandedVarargs() && i>=object.javaConstructor.parameters().size()-1)break;
                    expr(value);convertToJava(value.type,object.javaConstructor.argumentType(i));
                }
                if(object.javaConstructor.expandedVarargs())
                    emitJavaVarargs(object.arguments,object.javaConstructor.parameters().size()-1,
                        object.javaConstructor.parameters().getLast().getComponentType());
                if(object.javaConstructor.owner().equals("иркут/коллекции/Массив") &&
                   object.javaConstructor.descriptor().equals("(I)V") && object.genericType!=null) {
                    out.number(primitiveArrayKind(object.genericType));
                    out.invoke(183,"иркут/коллекции/Массив","<init>","(II)V");
                } else out.invoke(183,object.javaConstructor.owner(),"<init>",object.javaConstructor.descriptor());
            } else if(object.target!=null) {
                emitPlan(object.invocation);
                out.invoke(183,className,"<init>",object.invocation.hasOmissions()?defaultDescriptor(object.target):functionDescriptor(object.target));
            } else out.invoke(183,className,"<init>","()V");
        } else if (expression instanceof Ast.Member member) {
            if(member.javaArrayLength) {
                expr(member.object);out.op(190);return;
            }
            if(member.collectionSizeProperty) {
                expr(member.object,prefix);
                String className=classInternal(member.object.className);
                out.classRef(192,className);
                out.invoke(182,className,"размер","()I");
                return;
            }
            ClassFile.Label safePresent=null, safeEnd=null;
            if(member.safe) {
                safePresent=out.label();safeEnd=out.label();
                expr(member.object,prefix);
                out.op(89);out.branch(199,safePresent,extended(prefix,tag(member.object.type)));
                out.op(87);out.op(1);out.branch(167,safeEnd);
                out.mark(safePresent,extended(prefix,tag(member.object.type)));
                if(member.javaField!=null)out.classRef(192,member.javaField.owner());
            }
            if(member.javaField!=null) {
                if (!member.javaField.isStatic() && !member.safe) {
                    if(member.object instanceof Ast.Name n && n.name.equals("родитель"))out.local(25,0);
                    else expr(member.object);
                    if(!(member.object instanceof Ast.Name n && (n.name.equals("это") || n.name.equals("родитель"))))
                        out.classRef(192,member.javaField.owner());
                }
                out.field(member.javaField.isStatic()?178:180,member.javaField.owner(),
                        member.javaField.name(),member.javaField.descriptor());
                if(!member.javaField.result().isPrimitive() && annotationCompiler!=null &&
                        annotationCompiler.fieldNullness(member.javaField)==JavaInterop.Nullness.NONNULL && !member.safe) {
                    out.invoke(184,"иркут/основа/Проверки","проверить_не_пусто",
                            "(Ljava/lang/Object;)Ljava/lang/Object;");
                    out.classRef(192,member.javaField.result().getName().replace('.','/'));
                }
            } else {
            if(!member.safe && !member.field.staticMember) expr(member.object);
            String ownerName=classInternal(member.field.ownerClass);
            if(!member.field.staticMember)out.classRef(192,ownerName);
            if(member.field.property && (!owner.equals(ownerName)||member.field.syntax.computed()))
                out.invoke(member.field.staticMember?184:(!member.field.publicAccess && !member.field.protectedAccess && owner.equals(ownerName)?183:182),
                        ownerName,getterName(member.field),"()"+fieldDescriptor(member.field));
            else out.field(member.field.staticMember?178:180,ownerName,backingFieldName(member.field),fieldDescriptor(member.field));
            }
            if(member.javaField==null && member.field.type==Type.OBJECT && expression.type!=Type.OBJECT)
                unpackGenericResult(expression.type,expression.className);
            if(member.safe) {
                convert(member.javaField!=null ? JavaInterop.type(member.javaField.result()):member.field.type,expression.type);
                out.mark(safeEnd,extended(prefix,tag(expression.type)));
            }
        } else if(expression instanceof Ast.MethodCall call) {
            // For known primitive Массив<T>, write directly into the primitive storage.
            // Respect receiver/argument evaluation order and leave the generic Java API intact.
            if(optimized && !call.safe && call.javaMethod!=null && !call.javaMethod.isStatic()
                    && call.javaMethod.owner().equals("иркут/коллекции/Массив")
                    && call.javaMethod.name().equals("установить")
                    && call.javaMethod.descriptor().equals("(ILjava/lang/Object;)V")
                    && call.arguments.size()==2 && call.object.genericType!=null) {
                int kind=primitiveArrayKind(call.object.genericType);
                if(kind!=0) {
                    Type primitive=switch(kind) {
                        case 1 -> Type.INT;case 2 -> Type.LONG;case 3 -> Type.DOUBLE;
                        case 4 -> Type.BOOL;case 5 -> Type.FLOAT;
                        default -> throw new IllegalStateException("Unsupported array primitive type");
                    };
                    String setter=switch(kind) {
                        case 1 -> "установить_целое32";case 2 -> "установить_целое64";
                        case 3 -> "установить_дробное64";case 4 -> "установить_логическое";
                        case 5 -> "установить_дробное32";
                        default -> throw new IllegalStateException("Unsupported array primitive type");
                    };
                    expr(call.object);
                    out.classRef(192,"иркут/коллекции/Массив");
                    Ast.Expr index=call.arguments.get(0).value();
                    expr(index);convertToJava(index.type,int.class);
                    Ast.Expr value=call.arguments.get(1).value();
                    expr(value);convert(value.type,primitive);
                    out.invoke(182,"иркут/коллекции/Массив",setter,"(I"+primitive.descriptor+")V");
                    return;
                }
            }
            // Reading a statically known primitive Массив<T> should not box
            // and immediately unbox the element via the erased Object getter.
            // The specialized getter retains index bounds checks and handles
            // arrays constructed through the generic Java-facing API.
            if(optimized && !call.safe && call.javaMethod!=null && !call.javaMethod.isStatic()
                    && call.javaMethod.owner().equals("иркут/коллекции/Массив")
                    && call.javaMethod.name().equals("получить")
                    && call.javaMethod.descriptor().equals("(I)Ljava/lang/Object;")
                    && call.arguments.size()==1 && call.object.genericType!=null) {
                int kind=primitiveArrayKind(call.object.genericType);
                Type primitive=switch(kind) {
                    case 1 -> Type.INT;case 2 -> Type.LONG;case 3 -> Type.DOUBLE;
                    case 4 -> Type.BOOL;case 5 -> Type.FLOAT;
                    default -> null;
                };
                if(primitive!=null && expression.type==primitive) {
                    String getter=switch(kind) {
                        case 1 -> "получить_целое32";case 2 -> "получить_целое64";
                        case 3 -> "получить_дробное64";case 4 -> "получить_логическое";
                        case 5 -> "получить_дробное32";
                        default -> throw new IllegalStateException("Unsupported array primitive type");
                    };
                    expr(call.object);
                    out.classRef(192,"иркут/коллекции/Массив");
                    Ast.Expr index=call.arguments.getFirst().value();
                    expr(index);convertToJava(index.type,int.class);
                    out.invoke(182,"иркут/коллекции/Массив",getter,"(I)"+primitive.descriptor);
                    return;
                }
            }
            if(call.javaArrayComponent!=null) {
                expr(call.object);
                expr(call.arguments.getFirst().value());
                out.op(javaArrayLoadOpcode(call.javaArrayComponent));
                return;
            }
            ClassFile.Label safePresent=null,safeEnd=null;
            if(call.safe) {
                safePresent=out.label();safeEnd=out.label();
                expr(call.object,prefix);
                out.op(89);out.branch(199,safePresent,extended(prefix,tag(call.object.type)));
                out.op(87);
                if(expression.type!=Type.VOID)out.op(1);
                out.branch(167,safeEnd);
                out.mark(safePresent,extended(prefix,tag(call.object.type)));
                String target=call.javaMethod!=null?call.javaMethod.owner():classInternal(call.target.ownerClass);
                out.classRef(192,target);
            }
            if (call.javaMethod != null) {
                JavaInterop.ResolvedMethod javaMethod=call.javaMethod;
                if(!javaMethod.isStatic() && !call.safe) {
                    if(call.object instanceof Ast.Name n && n.name.equals("родитель"))out.local(25,0);
                    else {expr(call.object);
                        if(!(call.object instanceof Ast.Name n && n.name.equals("это")))out.classRef(192,javaMethod.owner());}
                }
                for(int i=0;i<call.arguments.size();i++) {
                    if(javaMethod.expandedVarargs() && i>=javaMethod.parameters().size()-1)break;
                    Ast.Expr arg=call.arguments.get(i).value();
                    expr(arg);convertToJava(arg.type,javaMethod.argumentType(i));
                }
                if(javaMethod.expandedVarargs())
                    emitJavaVarargs(call.arguments,javaMethod.parameters().size()-1,
                        javaMethod.parameters().getLast().getComponentType());
                if(javaMethod.isStatic()) {
                    if(javaMethod.isInterface())out.invokeStaticInterface(javaMethod.owner(),javaMethod.name(),javaMethod.descriptor());
                    else out.invoke(184,javaMethod.owner(),javaMethod.name(),javaMethod.descriptor());
                }
                else if(javaMethod.isInterface()) out.invokeInterface(javaMethod.owner(),javaMethod.name(),
                        javaMethod.descriptor(),1+javaMethod.parameters().stream().mapToInt(c->c==long.class||c==double.class?2:1).sum());
                else if(call.object instanceof Ast.Name parentName && parentName.name.equals("родитель"))
                    out.invoke(183,javaMethod.owner(),javaMethod.name(),javaMethod.descriptor());
                else out.invoke(182,javaMethod.owner(),javaMethod.name(),javaMethod.descriptor());
                if(!javaMethod.result().isPrimitive() && annotationCompiler!=null &&
                   annotationCompiler.returnNullness(javaMethod)==JavaInterop.Nullness.NONNULL && !call.safe) {
                    out.invoke(184,"иркут/основа/Проверки","проверить_не_пусто",
                            "(Ljava/lang/Object;)Ljava/lang/Object;");
                    String resultOwner=javaMethod.result().isArray()?
                            javaMethod.result().getName().replace('.','/'):
                            javaMethod.result().getName().replace('.','/');
                    out.classRef(192,resultOwner);
                }
                Type actualType=JavaInterop.type(javaMethod.result());
                if((call.object.genericType!=null || expression.genericType!=null ||
                    expression.type.base()==Type.STRING ||
                    expression.className!=null && !expression.className.equals(javaMethod.result().getName())) &&
                   actualType==Type.OBJECT && expression.type!=Type.VOID) {
                    unpackGenericResult(expression.type,expression.className);
                } else if(call.safe && expression.type!=Type.VOID)convert(actualType,expression.type);
            } else {
            boolean parentCall=call.object instanceof Ast.Name name && name.name.equals("родитель");
            if(parentCall)out.local(25,0);
            else if(!call.safe && !call.target.staticMember) expr(call.object);
            String ownerName=classInternal(call.target.ownerClass);
            if(!parentCall && !call.target.staticMember)out.classRef(192,ownerName);
            emitPlan(call.invocation);
            String invokedName=call.invocation.hasOmissions()?call.target.defaultName():call.name;
            String invokedDescriptor=call.invocation.hasOmissions()?defaultDescriptor(call.target):functionDescriptor(call.target);
            if(call.target.staticMember)out.invoke(184,ownerName,invokedName,invokedDescriptor);
            else if(call.object instanceof Ast.Name supername && supername.name.equals("родитель"))
                out.invoke(183,ownerName,invokedName,invokedDescriptor);
            else if(!call.target.publicAccess && !call.target.protectedAccess && !call.invocation.hasOmissions())
                out.invoke(183,ownerName,invokedName,invokedDescriptor);
            else if(call.target.ownerClass!=null && classIsInterface(call.target.ownerClass))
                out.invokeInterface(ownerName,invokedName,invokedDescriptor,
                        1+call.target.parameterSlots()+(call.invocation.hasOmissions()?call.target.maskCount():0));
            else out.invoke(182,ownerName,invokedName,invokedDescriptor);
            if(call.target.returnType==Type.OBJECT && expression.type!=Type.OBJECT)
                unpackGenericResult(expression.type,expression.className);
            if(call.safe && expression.type!=Type.VOID && call.target.returnType!=Type.OBJECT)
                convert(call.target.returnType,expression.type);
            }
            if(call.safe)out.mark(safeEnd,expression.type==Type.VOID?prefix:extended(prefix,tag(expression.type)));
        } else if (expression instanceof Ast.Lambda lambda) {
            for(SemanticAnalyzer.Symbol capture:lambda.captures){
                if(capture.mutableCapture){
                    out.local(25,adapted(capture).slot);
                    out.classRef(192,"[I");
                }else load(capture);
            }
            out.invokeLambda(owner,lambda.generatedName,lambdaMethodDescriptor(lambda),lambdaCaptureDescriptor(lambda),
                    lambda.samInterface,lambda.samMethod,lambdaSamDescriptor(lambda));
        } else if(expression instanceof Ast.Call call && call.builtinReadLine) {
            out.invoke(184,"иркут/консоль/Консоль","прочитать_строку","()Ljava/lang/String;");
        } else if(expression instanceof Ast.Call call && call.builtinNumericCast!=null) {
            Ast.Expr value=call.arguments.getFirst().value();
            expr(value,prefix);
            convertNumeric(value.type,call.builtinNumericCast);
        } else if(expression instanceof Ast.Call call && call.builtinCheckNotNull) {
            Ast.Expr item=call.arguments.getFirst().value();
            expr(item,prefix);
            convert(item.type,Type.OBJECT);
            out.invoke(184,"иркут/основа/Проверки","проверить_не_пусто","(Ljava/lang/Object;)Ljava/lang/Object;");
            unpackGenericResult(expression.type,expression.className);
        } else if (expression instanceof Ast.Call call && call.callee != null) {
            load(call.callee);
            String receiver=call.callee.type==Type.FUNCTION?"java/util/function/IntUnaryOperator":
                    call.callee.className.replace('.','/');
            out.classRef(192,receiver);
            for(Ast.Argument arg:call.arguments)expr(arg.value(),extended(prefix,8));
            String method=switch(receiver){
                case "java/lang/Runnable" -> "run";
                case "java/util/function/IntSupplier" -> "getAsInt";
                case "java/util/function/IntConsumer" -> "accept";
                default -> "applyAsInt";
            };
            String desc="("+"I".repeat(call.arguments.size())+")"+expression.type.descriptor;
            out.invokeInterface(receiver,method,desc,1+call.arguments.size());
        } else if (expression instanceof Ast.Call call) {
            irkut.ir.InvocationPlan plan = call.invocation;
            for (irkut.ir.InvocationPlan.BoundArgument argument : plan.supplied()) {
                expr(argument.expression(), prefix);
                convert(argument.expression().type, plan.target().parameters.get(argument.parameterIndex()));
                store(argument.temporary());
            }
            Ast.Expr inlineBody=optimized?irkut.ir.InterproceduralIr.inlinable(call):null;
            if(inlineBody==null)for (int j = 0; j < plan.target().parameters.size(); j++) {
                int source = plan.argumentForParameter(j);
                if (source >= 0) load(plan.supplied().get(source).temporary());
                else defaultPlaceholder(plan.target().parameters.get(j));
                if(plan.target().parameters.get(j).base()==Type.OBJECT)ensureObjectClass(Type.OBJECT,parameterClass(plan.target().syntax.parameters.get(j)));
            }
            if (inlineBody!=null && emitInlinedFunction(call,plan,prefix,inlineBody)) {
                // The source function remains emitted with its original ABI.
            } else if (plan.hasOmissions()) {
                for (int mask : plan.masks()) out.number(mask);
                out.invoke(184, owner, plan.target().defaultName(), defaultDescriptor(plan.target()));
            } else out.invoke(184, owner, plan.target().syntax.name, functionDescriptor(plan.target()));
            if(plan.target().returnType==Type.OBJECT && expression.type!=Type.OBJECT)
                unpackGenericResult(expression.type,expression.className);
        } else if(expression instanceof Ast.Interpolated formatted) {
            if(!emitConcatIndy(formatted.parts,prefix,false)) {
                out.classRef(187,"java/lang/StringBuilder");
                out.op(89);
                out.invoke(183,"java/lang/StringBuilder","<init>","()V");
                for(Ast.Expr part:formatted.parts) {
                    expr(part,extended(prefix,10));
                    out.invoke(182,"java/lang/StringBuilder","append",
                            "("+concatArgumentDescriptor(part.type)+")Ljava/lang/StringBuilder;");
                }
                out.invoke(182,"java/lang/StringBuilder","toString","()Ljava/lang/String;");
            }
        } else if (expression instanceof Ast.Literal literal) {
            if(literal.value==null)out.op(1);
            else if (literal.value instanceof Boolean value) out.number(value ? 1 : 0);
            else if (literal.value instanceof String value) out.text(value);
            else if (literal.value instanceof BigInteger value) {
                if (expression.type == Type.INT) out.number(value.intValueExact());
                else out.number(value.longValueExact());
            } else if (expression.type==Type.FLOAT) out.number(((Number)literal.value).floatValue());
            else out.number((Double) literal.value);
        } else if (expression instanceof Ast.Name name) {
            // Flow-narrowed non-null primitive uses can read the scalar slot directly.
            SemanticAnalyzer.Symbol scalar=name.symbol==null?null:nullableShadows.get(name.symbol);
            if(scalar!=null && name.type==scalar.type) {
                out.load(scalar);
                return;
            }
            if(name.staticClass!=null)throw new IllegalStateException("Имя класса без статического члена: "+name.name);
            if(name.javaClass!=null) throw new IllegalStateException("Java-класс нельзя использовать как значение без обращения к члену: "+name.name);
            if(name.name.equals("родитель")) {
                out.local(25,0);
                out.classRef(192,classInternal(name.className));
            } else if (name.field!=null) {
                String fieldOwner=classInternal(name.field.ownerClass);
                if(!name.field.staticMember){out.local(25,0);if(!name.field.protectedAccess || fieldOwner.equals(owner))out.classRef(192,fieldOwner);}
                if(name.field.property && (name.field.syntax.computed()||!fieldOwner.equals(owner)))
                    out.invoke(name.field.staticMember?184:(!name.field.publicAccess && !name.field.protectedAccess && fieldOwner.equals(owner)?183:182),
                            fieldOwner,getterName(name.field),"()"+fieldDescriptor(name.field));
                else out.field(name.field.staticMember?178:180,fieldOwner,backingFieldName(name.field),fieldDescriptor(name.field));
            } else load(name.symbol);
        } else if (expression instanceof Ast.Unary unary) {
            if (unary.operator.equals("-") && unary.value instanceof Ast.Literal literal && literal.value instanceof BigInteger value) {
                if (value.equals(BigInteger.valueOf(Integer.MAX_VALUE).add(BigInteger.ONE))) {
                    out.number(Integer.MIN_VALUE);
                    return;
                }
                if (value.equals(BigInteger.valueOf(Long.MAX_VALUE).add(BigInteger.ONE))) {
                    out.number(Long.MIN_VALUE);
                    return;
                }
            }
            expr(unary.value, prefix);
            switch (unary.operator) {
                case "-" -> out.op(switch (expression.type) {
                    case INT -> 116;
                    case LONG -> 117;
                    case FLOAT -> 118;
                    case DOUBLE -> 119;
                    default -> throw new IllegalStateException("Тип унарного минуса");
                });
                case "не", "!" -> { out.number(1); out.op(130); }
                default -> {}
            }
        } else {
            Ast.Binary binary = (Ast.Binary) expression;
            String op = binary.operator;
            if(op.equals("??")) {
                irkut.ir.NullablePairPlan.Pair pair=(binary.left instanceof Ast.Name n && n.symbol!=null)
                        ?nullablePairs.get(n.symbol):null;
                SemanticAnalyzer.Symbol scalar=(binary.left instanceof Ast.Name n && n.symbol!=null)
                        ?nullableShadows.get(n.symbol):null;
                if(pair!=null) {
                    ClassFile.Label absent=out.label(),end=out.label();
                    out.load(pair.present());
                    out.branch(153,absent,prefix);
                    out.load(pair.value());
                    convert(pair.value().type,expression.type);
                    out.branch(167,end);
                    out.mark(absent,prefix);
                    expr(binary.right,prefix);
                    convert(binary.right.type,expression.type);
                    out.mark(end,extended(prefix,tag(expression.type)));
                } else if(scalar!=null) {
                    out.load(scalar);
                    convert(scalar.type,expression.type);
                } else if(binary.left.type==Type.NULL) {
                    expr(binary.right,prefix);convert(binary.right.type,expression.type);
                } else {
                    ClassFile.Label present=out.label(),end=out.label();
                    expr(binary.left,prefix);
                    out.op(89);out.branch(199,present,extended(prefix,tag(binary.left.type)));
                    out.op(87);
                    expr(binary.right,prefix);convert(binary.right.type,expression.type);
                    out.branch(167,end);
                    out.mark(present,extended(prefix,tag(binary.left.type)));
                    convert(binary.left.type,expression.type);
                    out.mark(end,extended(prefix,tag(expression.type)));
                }
            } else if (List.of("и", "&&", "или", "||").contains(op)) {
                boolean and = op.equals("и") || op.equals("&&");
                ClassFile.Label shortcut = out.label();
                ClassFile.Label end = out.label();
                expr(binary.left, prefix);
                out.branch(and ? 153 : 154, shortcut,prefix);
                expr(binary.right, prefix);
                out.branch(167, end);
                out.mark(shortcut, prefix);
                out.number(and ? 0 : 1);
                out.mark(end, extended(prefix, 1));
            } else if (List.of("==", "!=", "===", "!==", "<", "<=", ">", ">=").contains(op)) {
                compare(binary, prefix);
            } else if (expression.type == Type.STRING) {
                // Left-associative chains a + b + c create a temporary String for every "+".
                // Emit one StringBuilder for chains of 3+ parts, preserving left-to-right evaluation.
                java.util.ArrayList<Ast.Expr> parts = new java.util.ArrayList<>();
                Ast.Expr current = binary;
                while(current instanceof Ast.Binary step && step.type==Type.STRING && step.operator.equals("+")) {
                    parts.add(step.right);
                    current = step.left;
                }
                parts.add(current);
                if(optimized && parts.size() >= 3) {
                    java.util.Collections.reverse(parts);
                    if(emitConcatIndy(parts,prefix,true))return;
                    out.classRef(187,"java/lang/StringBuilder");
                    out.op(89);
                    out.invoke(183,"java/lang/StringBuilder","<init>","()V");
                    for(Ast.Expr part : parts) {
                        expr(part,extended(prefix,10));
                        Type type=part.type;
                        // The old String.concat path throws NPE on a null non-nullable String.
                        // StringBuilder.append(String) would silently append "null": preserve the contract.
                        if(type==Type.STRING) {
                            out.invoke(184,"java/util/Objects","requireNonNull","(Ljava/lang/Object;)Ljava/lang/Object;");
                            out.classRef(192,"java/lang/String");
                        }
                        String desc = switch(type) {
                            case INT -> "I";
                            case LONG -> "J";
                            case FLOAT -> "F";
                            case DOUBLE -> "D";
                            case BOOL -> "Z";
                            case STRING -> "Ljava/lang/String;";
                            default -> "Ljava/lang/Object;";
                        };
                        out.invoke(182,"java/lang/StringBuilder","append","("+desc+")Ljava/lang/StringBuilder;");
                    }
                    out.invoke(182,"java/lang/StringBuilder","toString","()Ljava/lang/String;");
                } else {
                    expr(binary.left, prefix);
                    asString(binary.left.type);
                    expr(binary.right, extended(prefix, 7));
                    asString(binary.right.type);
                    out.invoke(182, "java/lang/String", "concat", "(Ljava/lang/String;)Ljava/lang/String;");
                }
            } else if (op.equals("/")) {
                Type divType=expression.type==Type.FLOAT?Type.FLOAT:Type.DOUBLE;
                expr(binary.left, prefix); convert(binary.left.type, divType);
                expr(binary.right, extended(prefix, tag(divType))); convert(binary.right.type, divType);
                out.op(divType==Type.FLOAT?110:111);
            } else if (op.equals("//") || op.equals("%")) {
                expr(binary.left, prefix); convert(binary.left.type, expression.type);
                expr(binary.right, extended(prefix, tag(expression.type))); convert(binary.right.type, expression.type);
                String desc = expression.type == Type.LONG ? "(JJ)J" : "(II)I";
                out.invoke(184, "java/lang/Math", op.equals("//") ? "floorDiv" : "floorMod", desc);
            } else {
                expr(binary.left, prefix); convert(binary.left.type, expression.type);
                expr(binary.right, extended(prefix, tag(expression.type))); convert(binary.right.type, expression.type);
                arithmetic(op, expression.type);
            }
        }
    }

    private void compare(Ast.Binary binary, List<Integer> prefix) {
        // For a local nullable primitive represented as (value,present),
        // comparisons with the null literal depend only on the presence bit.
        // This avoids materializing Java wrapper objects on every test.
        if(optimized && java.util.Set.of("==","!=","===","!==").contains(binary.operator)) {
            Ast.Name tested=null;
            if(binary.left instanceof Ast.Name n && binary.right instanceof Ast.Literal lit && lit.value==null)tested=n;
            else if(binary.right instanceof Ast.Name n && binary.left instanceof Ast.Literal lit && lit.value==null)tested=n;
            if(tested!=null && tested.symbol!=null) {
                irkut.ir.NullablePairPlan.Pair pair=nullablePairs.get(tested.symbol);
                if(pair!=null) {
                    out.load(pair.present());
                    if(binary.operator.equals("==") || binary.operator.equals("===")) {
                        out.number(1);
                        out.op(130); // IXOR, since present is exactly 0 or 1
                    }
                    return;
                }
            }
        }
        Type l = binary.left.type;
        Type r = binary.right.type;
        String op = binary.operator;
        if(l.reference() || r.reference() || op.equals("===") || op.equals("!==")) {
            expr(binary.left,prefix);
            expr(binary.right,extended(prefix,tag(l)));
            if(!l.reference() && l.numeric()) convert(l,l.asNullable());
            if(!r.reference() && r.numeric()) convert(r,r.asNullable());
            if(op.equals("===") || op.equals("!==")) {
                ClassFile.Label yes=out.label();
                ClassFile.Label end=out.label();
                out.branch(op.equals("===")?165:166,yes,prefix);
                out.number(0);
                out.branch(167,end);
                out.mark(yes,prefix);
                out.number(1);
                out.mark(end,extended(prefix,1));
            } else {
                out.invoke(184,"java/util/Objects","equals","(Ljava/lang/Object;Ljava/lang/Object;)Z");
                if(op.equals("!=")){out.number(1);out.op(130);}
            }
            return;
        }
        Type type = l == r ? l : SemanticAnalyzer.commonNumber(l, r);
        expr(binary.left, prefix); convert(l, type);
        expr(binary.right, extended(prefix, tag(type))); convert(r, type);
        int code;
        if (type == Type.INT || type == Type.BOOL) {
            code = switch (op) {
                case "==" -> 159;
                case "!=" -> 160;
                case "<" -> 161;
                case ">=" -> 162;
                case ">" -> 163;
                case "<=" -> 164;
                default -> throw new IllegalStateException(op);
            };
        } else {
            if (type == Type.LONG) out.op(148);
            else if (type == Type.FLOAT) out.op(op.equals("<") || op.equals("<=") ? 150 : 149);
            else out.op(op.equals("<") || op.equals("<=") ? 152 : 151);
            code = switch (op) {
                case "==" -> 153;
                case "!=" -> 154;
                case "<" -> 155;
                case ">=" -> 156;
                case ">" -> 157;
                case "<=" -> 158;
                default -> throw new IllegalStateException(op);
            };
        }
        ClassFile.Label yes = out.label();
        ClassFile.Label end = out.label();
        out.branch(code, yes,prefix);
        out.number(0);
        out.branch(167, end);
        out.mark(yes, prefix);
        out.number(1);
        out.mark(end, extended(prefix, 1));
    }

    // Conditions in if/while need a branch, not a materialized boolean.
    // Emit the inverted primitive comparison directly; preserve the generic
    // short-circuit and reference comparison paths when this is not possible.
    private void branchIfFalse(Ast.Expr condition,ClassFile.Label target) {
        if(optimized && condition instanceof Ast.Binary binary &&
           java.util.List.of("==","!=","<","<=",">",">=").contains(binary.operator) &&
           !binary.left.type.reference() && !binary.right.type.reference() &&
           (binary.left.type.numeric() && binary.right.type.numeric() ||
            binary.left.type==Type.BOOL && binary.right.type==Type.BOOL)) {
            Type type=binary.left.type==binary.right.type?binary.left.type:
                SemanticAnalyzer.commonNumber(binary.left.type,binary.right.type);
            expr(binary.left);
            convert(binary.left.type,type);
            expr(binary.right,java.util.List.of(tag(type)));
            convert(binary.right.type,type);
            int code;
            if(type==Type.INT || type==Type.BOOL) {
                code=switch(binary.operator) {
                    case "==" -> 160; case "!=" -> 159;
                    case "<" -> 162; case "<=" -> 163;
                    case ">" -> 164; case ">=" -> 161;
                    default -> throw new IllegalStateException(binary.operator);
                };
            } else {
                if(type==Type.LONG)out.op(148);
                else if(type==Type.FLOAT)out.op(binary.operator.equals("<") || binary.operator.equals("<=")?150:149);
                else out.op(binary.operator.equals("<") || binary.operator.equals("<=")?152:151);
                code=switch(binary.operator) {
                    case "==" -> 154; case "!=" -> 153;
                    case "<" -> 156; case "<=" -> 157;
                    case ">" -> 158; case ">=" -> 155;
                    default -> throw new IllegalStateException(binary.operator);
                };
            }
            out.branch(code,target);
            return;
        }
        expr(condition);
        out.branch(153,target);
    }

    private void arithmetic(String op, Type type) {
        int code = switch (type) {
            case INT -> switch (op) { case "+" -> 96; case "-" -> 100; case "*" -> 104; default -> throw new IllegalStateException(op); };
            case LONG -> switch (op) { case "+" -> 97; case "-" -> 101; case "*" -> 105; default -> throw new IllegalStateException(op); };
            case FLOAT -> switch (op) { case "+" -> 98; case "-" -> 102; case "*" -> 106; default -> throw new IllegalStateException(op); };
            case DOUBLE -> switch (op) { case "+" -> 99; case "-" -> 103; case "*" -> 107; default -> throw new IllegalStateException(op); };
            default -> throw new IllegalStateException("Неарифметический тип");
        };
        out.op(code);
    }

    private static String boxedOwner(Type base) {
        return switch(base) {
            case INT -> "java/lang/Integer";
            case LONG -> "java/lang/Long";
            case FLOAT -> "java/lang/Float";
            case DOUBLE -> "java/lang/Double";
            case BOOL -> "java/lang/Boolean";
            default -> throw new IllegalStateException("Невозможно упаковать тип: "+base);
        };
    }
    private void convertNumeric(Type source, Type target) {
        if(source==target)return;
        String helper="иркут/числа/Преобразования";
        if(source==Type.STRING) {
            String method=switch(target) {case INT->"целое32";case LONG->"целое64";
                case FLOAT->"дробное32";case DOUBLE->"дробное64";default->throw new IllegalStateException();};
            out.invoke(184,helper,method,"(Ljava/lang/String;)"+target.descriptor);
            return;
        }
        if(target==Type.INT) {
            if(source==Type.LONG || source==Type.FLOAT || source==Type.DOUBLE) {
                out.invoke(184,helper,"целое32","("+source.descriptor+")I");return;
            }
        }
        if(target==Type.LONG) {
            if(source==Type.INT){out.op(133);return;}
            if(source==Type.FLOAT || source==Type.DOUBLE) {
                out.invoke(184,helper,"целое64","("+source.descriptor+")J");return;
            }
        }
        if(target==Type.FLOAT) {
            if(source==Type.INT)out.op(134);
            else if(source==Type.LONG)out.op(137);
            else if(source==Type.DOUBLE)out.op(144);
            else throw new IllegalStateException("Неподдерживаемое числовое преобразование");
            return;
        }
        if(target==Type.DOUBLE) {
            if(source==Type.INT)out.op(135);
            else if(source==Type.LONG)out.op(138);
            else if(source==Type.FLOAT)out.op(141);
            else throw new IllegalStateException("Неподдерживаемое числовое преобразование");
            return;
        }
        throw new IllegalStateException("Неподдерживаемое числовое преобразование");
    }
    private void convert(Type source, Type target) {
        if (source==Type.NULL && target==Type.OBJECT)return;
        if (target==Type.OBJECT && source!=Type.VOID && source!=Type.NULL && source!=Type.OBJECT && source!=Type.NOBJECT) {
            convertToJava(source,Object.class);return;
        }
        if(source==Type.OBJECT && (target==Type.STRING || target==Type.NSTRING)) {
            out.classRef(192,"java/lang/String");return;
        }
        if(source==Type.OBJECT && (target==Type.INT || target==Type.LONG || target==Type.DOUBLE || target==Type.FLOAT || target==Type.BOOL)) {
            unpackGenericResult(target,null);return;
        }
        if (source == target) {
            if(target==Type.NINT || target==Type.NLONG || target==Type.NDOUBLE || target==Type.NFLOAT || target==Type.NBOOL)
                out.classRef(192,boxedOwner(target.base()));
            return;
        }
        if(source==Type.NULL && target.nullable()) return;
        if(source.nullable() && target==source.base()) {
            Type base=target;
            if(base.numeric() || base==Type.BOOL) {
                out.classRef(192,boxedOwner(base));
                String name=base==Type.BOOL?"booleanValue":base==Type.LONG?"longValue":base==Type.DOUBLE?"doubleValue":base==Type.FLOAT?"floatValue":"intValue";
                out.invoke(182,boxedOwner(base),name,"()"+base.descriptor);
            } else if(base==Type.STRING) out.classRef(192,"java/lang/String");
            else if(base==Type.FUNCTION) out.classRef(192,"java/util/function/IntUnaryOperator");
            return;
        }
        if(target.nullable() && source==target.base()) {
            if(source.numeric() || source==Type.BOOL)
                out.invoke(184,boxedOwner(source),"valueOf","("+source.descriptor+")"+target.descriptor);
            return;
        }
        if (source == Type.INT && target == Type.LONG) out.op(133);
        else if (source == Type.INT && target == Type.FLOAT) out.op(134);
        else if (source == Type.FLOAT && target == Type.DOUBLE) out.op(141);
        else if (source == Type.INT && target == Type.DOUBLE) out.op(135);
        else throw new IllegalStateException("Недопустимое преобразование " + source + " -> " + target);
    }

    private void asString(Type type) {
        if (type == Type.STRING) return;
        if(type==Type.NULL || type.nullable()) out.invoke(184,"java/lang/String","valueOf","(Ljava/lang/Object;)Ljava/lang/String;");
        else out.invoke(184, "java/lang/String", "valueOf", "(" + type.descriptor + ")Ljava/lang/String;");
    }
}
