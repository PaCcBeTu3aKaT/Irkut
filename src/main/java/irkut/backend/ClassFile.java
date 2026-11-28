package irkut.backend;

import irkut.semantic.SemanticAnalyzer;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class ClassFile {
    private final Pool pool = new Pool();
    private final List<int[]> bootstraps = new ArrayList<>();
    private final Map<String,Integer> concatSites = new HashMap<>();

    public int lambdaCallSite(String owner, String implName, String implDescriptor, String capturedDescriptor) {
        return lambdaCallSite(owner,implName,implDescriptor,capturedDescriptor,
                "java/util/function/IntUnaryOperator","applyAsInt","(I)I");
    }
    public int lambdaCallSite(String owner,String implName,String implDescriptor,String capturedDescriptor,
                              String samInterface,String samMethod,String samDescriptor) {
        String bootstrapDescriptor = "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;"
                + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;"
                + "Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";
        int factory = pool.methodHandle(6, "java/lang/invoke/LambdaMetafactory", "metafactory", bootstrapDescriptor);
        int sam = pool.methodType(samDescriptor);
        int implementation = pool.methodHandle(6, owner, implName, implDescriptor);
        int instantiated = pool.methodType(samDescriptor);
        int index = bootstraps.size();
        bootstraps.add(new int[]{factory, sam, implementation, instantiated});
        return pool.invokeDynamic(index, samMethod, "(" + capturedDescriptor
                + ")L"+samInterface+";");
    }

    /** JVM StringConcatFactory call site, zero bootstrap constants. */
    public int concatCallSite(String argumentsDescriptor) {
        Integer existing=concatSites.get(argumentsDescriptor);
        if(existing!=null)return existing;
        String factoryDesc="(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;"
                + "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";
        int factory=pool.methodHandle(6,"java/lang/invoke/StringConcatFactory","makeConcat",factoryDesc);
        int index=bootstraps.size();
        bootstraps.add(new int[]{factory});
        int site=pool.invokeDynamic(index,"makeConcat","("+argumentsDescriptor+")Ljava/lang/String;");
        concatSites.put(argumentsDescriptor,site);
        return site;
    }
    private void writeBootstrapMethods(DataOutputStream out,int bootstrapName) throws IOException {
        out.writeShort(bootstrapName);
        int length=2;
        for(int[] bootstrap:bootstraps)length+=4+2*(bootstrap.length-1);
        out.writeInt(length);
        out.writeShort(bootstraps.size());
        for(int[] bootstrap:bootstraps) {
            out.writeShort(bootstrap[0]);
            out.writeShort(bootstrap.length-1);
            for(int i=1;i<bootstrap.length;i++)out.writeShort(bootstrap[i]);
        }
    }

    public static final class Pool {
        private final List<byte[]> entries = new ArrayList<>();
        private final Map<String, Integer> indexes = new HashMap<>();
        private Pool() { entries.add(null); }
        private int entry(String key, int slots, EntryWriter writer) {
            Integer old = indexes.get(key);
            if (old != null) return old;
            byte[] bytes = write(writer);
            int id = entries.size();
            entries.add(bytes);
            if (slots == 2) entries.add(null);
            indexes.put(key, id);
            return id;
        }
        public int utf8(String value) { return entry("U" + value, 1, out -> { out.writeByte(1); out.writeUTF(value); }); }
        public int clazz(String name) {
            int str = utf8(name);
            return entry("C" + name, 1, out -> { out.writeByte(7); out.writeShort(str); });
        }
        public int string(String value) {
            int str = utf8(value);
            return entry("S" + value, 1, out -> { out.writeByte(8); out.writeShort(str); });
        }
        public int integer(int value) { return entry("I" + value, 1, out -> { out.writeByte(3); out.writeInt(value); }); }
        public int longValue(long value) { return entry("J" + value, 2, out -> { out.writeByte(5); out.writeLong(value); }); }
        public int floatValue(float value) { return entry("F" + Float.floatToRawIntBits(value), 1, out -> { out.writeByte(4); out.writeFloat(value); }); }
        public int doubleValue(double value) { return entry("D" + Double.doubleToRawLongBits(value), 2, out -> { out.writeByte(6); out.writeDouble(value); }); }
        public int nameType(String name, String descriptor) {
            int n = utf8(name), d = utf8(descriptor);
            return entry("N" + name + ":" + descriptor, 1, out -> { out.writeByte(12); out.writeShort(n); out.writeShort(d); });
        }
        public int method(String owner, String name, String descriptor) {
            int c = clazz(owner), nt = nameType(name, descriptor);
            return entry("M" + owner + "." + name + descriptor, 1, out -> { out.writeByte(10); out.writeShort(c); out.writeShort(nt); });
        }
        public int interfaceMethod(String owner, String name, String descriptor) {
            int c = clazz(owner), nt = nameType(name, descriptor);
            return entry("IM" + owner + "." + name + descriptor, 1,
                    out -> { out.writeByte(11); out.writeShort(c); out.writeShort(nt); });
        }
        public int methodType(String descriptor) {
            int d = utf8(descriptor);
            return entry("MT" + descriptor, 1, out -> { out.writeByte(16); out.writeShort(d); });
        }
        public int methodHandle(int kind, String owner, String name, String descriptor) {
            int target = method(owner, name, descriptor);
            return entry("MH" + kind + ":" + owner + "." + name + descriptor, 1,
                    out -> { out.writeByte(15); out.writeByte(kind); out.writeShort(target); });
        }
        public int invokeDynamic(int index, String name, String descriptor) {
            int nt = nameType(name, descriptor);
            return entry("INDY" + index + ":" + name + descriptor, 1,
                    out -> { out.writeByte(18); out.writeShort(index); out.writeShort(nt); });
        }
        public int field(String owner, String name, String descriptor) {
            int c = clazz(owner), nt = nameType(name, descriptor);
            return entry("F" + owner + "." + name + descriptor, 1, out -> { out.writeByte(9); out.writeShort(c); out.writeShort(nt); });
        }
        private void output(DataOutputStream out) throws IOException {
            out.writeShort(entries.size());
            for (int i = 1; i < entries.size(); i++) if (entries.get(i) != null) out.write(entries.get(i));
        }
    }

    private interface EntryWriter { void write(DataOutputStream out) throws IOException; }
    private static byte[] write(EntryWriter writer) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            writer.write(out);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static final class Label {
        private int at = -1;
        private List<Integer> stack = List.of();
    }
    private record Patch(int pos, Label target, boolean wide) {}
    private record ExceptionHandler(Label start,Label end,Label handler,int classIndex) {}

    public final class Code {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final List<Patch> patches = new ArrayList<>();
        private final List<ExceptionHandler> handlers=new ArrayList<>();
        private final List<Label> labels = new ArrayList<>();
        private final List<SemanticAnalyzer.Symbol> locals;
        private final int maxLocals;
        private final boolean mainEntry;
        private int initializedThisAt;
        public void constructorInitialized() { initializedThisAt=pc(); }

        public Code(List<SemanticAnalyzer.Symbol> locals, int maxLocals, boolean mainEntry) {
            this.locals = locals;
            this.maxLocals = maxLocals;
            this.mainEntry = mainEntry;
        }
        public int pc() { return bytes.size(); }
        public void op(int opcode) { bytes.write(opcode); }
        public void u1(int v) { bytes.write(v & 255); }
        public void u2(int v) { u1(v >>> 8); u1(v); }
        public void invoke(int opcode, String owner, String name, String desc) {
            op(opcode); u2(pool.method(owner, name, desc));
        }
        public void invokeStaticInterface(String owner,String name,String desc) {
            op(184);u2(pool.interfaceMethod(owner,name,desc));
        }
        public void invokeInterface(String owner, String name, String desc, int count) {
            op(185); u2(pool.interfaceMethod(owner, name, desc)); u1(count); u1(0);
        }
        public void invokeLambda(String owner,String implName,String implDesc,String captures,
                                 String samInterface,String samMethod,String samDescriptor) {
            op(186);u2(lambdaCallSite(owner,implName,implDesc,captures,samInterface,samMethod,samDescriptor));u2(0);
        }
        public void invokeLambda(String owner, String implName, String implDesc, String captures) {
            op(186); u2(lambdaCallSite(owner, implName, implDesc, captures)); u2(0);
        }
        public void invokeConcat(String argumentDescriptor) {
            op(186);u2(concatCallSite(argumentDescriptor));u2(0);
        }
        public void field(int opcode, String owner, String name, String desc) {
            op(opcode); u2(pool.field(owner, name, desc));
        }
        public void classRef(int opcode, String owner) { op(opcode); u2(pool.clazz(owner)); }
        public Label label() { return new Label(); }
        public void mark(Label label) { mark(label, List.of()); }
        public void mark(Label label, List<Integer> stack) {
            if (label.at != -1) throw new IllegalStateException("Метка установлена повторно");
            label.at = pc();
            label.stack = List.copyOf(stack);
            labels.add(label);
        }
        public void addHandler(Label start,Label end,Label handler,String catchType) {
            handlers.add(new ExceptionHandler(start,end,handler,pool.clazz(catchType)));
        }
        public byte[] exceptionTable() {
            return write(out -> {
                for(ExceptionHandler item:handlers) {
                    if(item.start.at<0 || item.end.at<0 || item.handler.at<0)
                        throw new IllegalStateException("Незавершённый обработчик JVM");
                    out.writeShort(item.start.at);
                    out.writeShort(item.end.at);
                    out.writeShort(item.handler.at);
                    out.writeShort(item.classIndex);
                }
            });
        }
        public int handlerCount() {return handlers.size();}
        public void branch(int opcode, Label target) { branch(opcode,target,List.of()); }
        public void branch(int opcode, Label target,List<Integer> remainingStack) {
            if(opcode==167) {
                int pos=pc();
                op(200);u2(0);u2(0);
                patches.add(new Patch(pos,target,true));
                return;
            }
            int opposite=switch(opcode) {
                case 153 -> 154;case 154 -> 153;
                case 155 -> 156;case 156 -> 155;
                case 157 -> 158;case 158 -> 157;
                case 159 -> 160;case 160 -> 159;
                case 161 -> 162;case 162 -> 161;
                case 163 -> 164;case 164 -> 163;
                case 165 -> 166;case 166 -> 165;
                case 198 -> 199;case 199 -> 198;
                default -> throw new IllegalStateException("Неподдерживаемый переход JVM: "+opcode);
            };
            op(opposite);u2(8);
            int widePosition=pc();
            op(200);u2(0);u2(0);
            patches.add(new Patch(widePosition,target,true));
            mark(label(),remainingStack);
        }
        public void number(int value) {
            if (value == -1) op(2);
            else if (value >= 0 && value <= 5) op(3 + value);
            else if (value >= -128 && value <= 127) { op(16); u1(value); }
            else if (value >= -32768 && value <= 32767) { op(17); u2(value); }
            else { op(19); u2(pool.integer(value)); }
        }
        public void number(long value) {
            if (value == 0) op(9);
            else if (value == 1) op(10);
            else { op(20); u2(pool.longValue(value)); }
        }
        public void number(float value) {
            if (Float.floatToRawIntBits(value) == Float.floatToRawIntBits(0f)) op(11);
            else if (value == 1f) op(12);
            else if (value == 2f) op(13);
            else { op(19); u2(pool.floatValue(value)); }
        }
        public void number(double value) {
            if (Double.doubleToRawLongBits(value) == Double.doubleToRawLongBits(0.0)) op(14);
            else if (value == 1.0) op(15);
            else { op(20); u2(pool.doubleValue(value)); }
        }
        public void text(String value) { op(19); u2(pool.string(value)); }
        public void load(SemanticAnalyzer.Symbol symbol) { local(switch (symbol.type) {
            case INT, BOOL -> 21;
            case LONG -> 22;
            case FLOAT -> 23;
            case DOUBLE -> 24;
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 25;
            case VOID -> throw new IllegalStateException("Нельзя загрузить ничего");
        }, symbol.slot); }
        public void store(SemanticAnalyzer.Symbol symbol) { local(switch (symbol.type) {
            case INT, BOOL -> 54;
            case LONG -> 55;
            case FLOAT -> 56;
            case DOUBLE -> 57;
            case STRING, FUNCTION, OBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL, NSTRING, NOBJECT, NFUNCTION -> 58;
            case VOID -> throw new IllegalStateException("Нельзя сохранить ничего");
        }, symbol.slot); }
        public void incrementLocal(int slot, int delta) {
            if(slot<=255 && delta>=-128 && delta<=127) {
                op(132);u1(slot);u1(delta);
            } else {
                op(196);op(132);u2(slot);u2(delta);
            }
        }
        public void local(int opcode, int slot) {
            if (slot <= 255) { op(opcode); u1(slot); }
            else { op(196); op(opcode); u2(slot); }
        }

        public byte[] finish() {
            byte[] code = bytes.toByteArray();
            if(code.length > 65535)throw new IllegalStateException("ИРК-JVM-0011: Код одного JVM-метода превышает 65535 байт");
            for(Patch patch : patches) {
                if(patch.target.at < 0)throw new IllegalStateException("Неустановленная метка");
                int offset = patch.target.at - patch.pos;
                if(patch.wide) {
                    code[patch.pos + 1] = (byte)(offset >>> 24);
                    code[patch.pos + 2] = (byte)(offset >>> 16);
                    code[patch.pos + 3] = (byte)(offset >>> 8);
                    code[patch.pos + 4] = (byte)offset;
                } else {
                    if(offset < Short.MIN_VALUE || offset > Short.MAX_VALUE)
                        throw new IllegalStateException("ИРК-JVM-0010: Условный переход превышает 16-битный диапазон; разбейте метод на части");
                    code[patch.pos + 1] = (byte)(offset >>> 8);
                    code[patch.pos + 2] = (byte)offset;
                }
            }
            return code;
        }
        private byte[] stackMap() {
            TreeMap<Integer, List<Integer>> frames = new TreeMap<>();
            for (Label label : labels) if (label.at >= 0) {
                List<Integer> existing = frames.putIfAbsent(label.at, label.stack);
                if (existing != null && !existing.equals(label.stack)) throw new IllegalStateException("Конфликт кадров JVM на " + label.at);
            }
            return write(out -> {
                out.writeShort(frames.size());
                int previous = -1;
                for (Map.Entry<Integer, List<Integer>> frame : frames.entrySet()) {
                    out.writeByte(255);
                    out.writeShort(frame.getKey() - previous - 1);
                    previous = frame.getKey();
                    out.writeShort((mainEntry ? 1 : 0) + locals.size());
                    if (mainEntry) {
                        out.writeByte(7);
                        out.writeShort(pool.clazz("[Ljava/lang/String;"));
                    }
                    for(int i=0;i<locals.size();i++){
                        SemanticAnalyzer.Symbol symbol=locals.get(i);
                        int tag=i==0 && initializedThisAt>0 && frame.getKey()<initializedThisAt
                                ?6:symbol.mutableCapture?9:typeTag(symbol.type);
                        verification(out,tag);
                    }
                    out.writeShort(frame.getValue().size());
                    for (int tag : frame.getValue()) verification(out, tag);
                }
            });
        }
        private int typeTag(SemanticAnalyzer.Type type) {
            return switch (type) {
                case INT, BOOL -> 1;
                case FLOAT -> 2;
                case DOUBLE -> 3;
                case LONG -> 4;
                case STRING, NSTRING -> 7;
                case FUNCTION, NFUNCTION -> 8;
                case OBJECT, NOBJECT, NULL, NINT, NLONG, NFLOAT, NDOUBLE, NBOOL -> 9;
                case VOID -> throw new IllegalStateException("Нельзя иметь локальную переменную ничего");
            };
        }
        private void verification(DataOutputStream out, int tag) throws IOException {
            out.writeByte(tag == 8 || tag == 9 || tag == 10 ? 7 : tag);
            if (tag == 7) out.writeShort(pool.clazz("java/lang/String"));
            if (tag == 8) out.writeShort(pool.clazz("java/util/function/IntUnaryOperator"));
            if (tag == 9) out.writeShort(pool.clazz("java/lang/Object"));
            if (tag == 10) out.writeShort(pool.clazz("java/lang/StringBuilder"));
        }
    }

    public record MethodDef(String name, String descriptor, Code code,String signature,
                            List<AnnotationInfo> annotations,List<List<AnnotationInfo>> parameterAnnotations) {
        public MethodDef(String name,String descriptor,Code code) {this(name,descriptor,code,null,List.of(),List.of());}
        public MethodDef(String name,String descriptor,Code code,String signature) {
            this(name,descriptor,code,signature,List.of(),List.of());
        }
    }
    private record EncodedMethod(String name, String descriptor, Code code, byte[] bytes, byte[] frames) {}

    public byte[] create(String internalName, String sourceName, Code main, List<MethodDef> userMethods) {
        List<EncodedMethod> encoded = new ArrayList<>();
        if(main!=null)encoded.add(new EncodedMethod("main", "([Ljava/lang/String;)V", main, main.finish(), main.stackMap()));
        for (MethodDef method : userMethods) {
            encoded.add(new EncodedMethod(method.name(), method.descriptor(), method.code(),
                    method.code().finish(), method.code().stackMap()));
        }
        int thisClass = pool.clazz(internalName);
        int superClass = pool.clazz("java/lang/Object");
        int codeName = pool.utf8("Code");
        int stackMapName = pool.utf8("StackMapTable");
        int sourceFileName = pool.utf8("SourceFile");
        int bootstrapName = bootstraps.isEmpty() ? 0 : pool.utf8("BootstrapMethods");
        int sourceText = pool.utf8(sourceName);
        int initName = pool.utf8("<init>");
        int initDesc = pool.utf8("()V");
        int objectInit = pool.method("java/lang/Object", "<init>", "()V");
        boolean signatures=userMethods.stream().anyMatch(m->m.signature()!=null);
        int signatureName=signatures?pool.utf8("Signature"):0;
        int offset=main==null?0:1;
        for (int i=0;i<encoded.size();i++) {
            EncodedMethod method=encoded.get(i);
            pool.utf8(method.name());pool.utf8(method.descriptor());
            if(i>=offset) {
                MethodDef definition=userMethods.get(i-offset);
                if(definition.signature()!=null)pool.utf8(definition.signature());
                prepareAnnotations(definition.annotations());
                prepareParameterAnnotations(definition.parameterAnnotations());
            }
        }
        byte[] ctor = write(out -> {
            out.writeByte(42);
            out.writeByte(183);
            out.writeShort(objectInit);
            out.writeByte(177);
        });
        return write(out -> {
            out.writeInt(0xCAFEBABE);
            out.writeShort(0);
            out.writeShort(65);
            pool.output(out);
            out.writeShort(0x0021);
            out.writeShort(thisClass);
            out.writeShort(superClass);
            out.writeShort(0);
            out.writeShort(0);
            out.writeShort(encoded.size() + 1);
            out.writeShort(0x0001);
            out.writeShort(initName);
            out.writeShort(initDesc);
            out.writeShort(1);
            emitCodeAttribute(out, codeName, stackMapName, ctor, 1, 1, new byte[0], false);
            for(int i=0;i<encoded.size();i++) {
                EncodedMethod method=encoded.get(i);
                String genericSignature=i<offset?null:userMethods.get(i-offset).signature();
                out.writeShort(0x0009);
                out.writeShort(pool.utf8(method.name()));
                out.writeShort(pool.utf8(method.descriptor()));
                MethodDef definition=i<offset?null:userMethods.get(i-offset);
                out.writeShort((genericSignature==null?1:2)+
                        (definition==null?0:annotationAttributeCount(definition.annotations())+
                         parameterAnnotationAttributeCount(definition.parameterAnnotations())));
                emitCodeAttribute(out, codeName, stackMapName,
                        method.bytes(), 512, method.code().maxLocals, method.frames(), true,
                        method.code().exceptionTable(),method.code().handlerCount());
                if(genericSignature!=null) {
                    out.writeShort(signatureName);out.writeInt(2);out.writeShort(pool.utf8(genericSignature));
                }
                if(definition!=null) {
                    emitAnnotationAttributes(out,definition.annotations());
                    emitParameterAnnotationAttributes(out,definition.parameterAnnotations());
                }
            }
            out.writeShort(bootstraps.isEmpty() ? 1 : 2);
            out.writeShort(sourceFileName);
            out.writeInt(2);
            out.writeShort(sourceText);
            if (!bootstraps.isEmpty()) {
                writeBootstrapMethods(out,bootstrapName);
            }
        });
    }

    public record AnnotationInfo(String descriptor,Map<String,Object> values,boolean visible) {}

    private int annotationAttributeCount(List<AnnotationInfo> annotations) {
        boolean visible=false,invisible=false;
        for(AnnotationInfo a:annotations){if(a.visible())visible=true;else invisible=true;}
        return (visible?1:0)+(invisible?1:0);
    }
    private void prepareAnnotations(List<AnnotationInfo> annotations) {
        for(AnnotationInfo annotation:annotations) {
            pool.utf8(annotation.descriptor());
            for(Map.Entry<String,Object> entry:annotation.values().entrySet()) {
                pool.utf8(entry.getKey());
                prepareAnnotationValue(entry.getValue());
            }
        }
        if(annotations.stream().anyMatch(AnnotationInfo::visible))pool.utf8("RuntimeVisibleAnnotations");
        if(annotations.stream().anyMatch(a->!a.visible()))pool.utf8("RuntimeInvisibleAnnotations");
    }
    private void prepareAnnotationValue(Object value) {
        if(value instanceof String str)pool.utf8(str);
        else if(value instanceof Boolean bool)pool.integer(bool?1:0);
        else if(value instanceof Byte val)pool.integer(val);
        else if(value instanceof Short val)pool.integer(val);
        else if(value instanceof Character val)pool.integer(val);
        else if(value instanceof Integer val)pool.integer(val);
        else if(value instanceof Long val)pool.longValue(val);
        else if(value instanceof Float val)pool.floatValue(val);
        else if(value instanceof Double val)pool.doubleValue(val);
        else if(value instanceof Class<?> type)pool.utf8(irkut.interop.JavaInterop.descriptor(type));
        else if(value instanceof Enum<?> val) {
            pool.utf8(irkut.interop.JavaInterop.descriptor(val.getDeclaringClass()));pool.utf8(val.name());
        } else if(value instanceof List<?> vals)for(Object element:vals)prepareAnnotationValue(element);
        else throw new IllegalStateException("Неподдерживаемое значение JVM-аннотации");
    }
    private void emitAnnotationValue(DataOutputStream out,Object value) throws IOException {
        if(value instanceof List<?> vals) {
            out.writeByte('[');out.writeShort(vals.size());
            for(Object element:vals)emitAnnotationValue(out,element);
        } else if(value instanceof Enum<?> val) {
            out.writeByte('e');out.writeShort(pool.utf8(irkut.interop.JavaInterop.descriptor(val.getDeclaringClass())));
            out.writeShort(pool.utf8(val.name()));
        } else if(value instanceof Class<?> type) {
            out.writeByte('c');out.writeShort(pool.utf8(irkut.interop.JavaInterop.descriptor(type)));
        } else if(value instanceof String val){out.writeByte('s');out.writeShort(pool.utf8(val));}
        else if(value instanceof Boolean val){out.writeByte('Z');out.writeShort(pool.integer(val?1:0));}
        else if(value instanceof Byte val){out.writeByte('B');out.writeShort(pool.integer(val));}
        else if(value instanceof Short val){out.writeByte('S');out.writeShort(pool.integer(val));}
        else if(value instanceof Character val){out.writeByte('C');out.writeShort(pool.integer(val));}
        else if(value instanceof Integer val){out.writeByte('I');out.writeShort(pool.integer(val));}
        else if(value instanceof Long val){out.writeByte('J');out.writeShort(pool.longValue(val));}
        else if(value instanceof Float val){out.writeByte('F');out.writeShort(pool.floatValue(val));}
        else if(value instanceof Double val){out.writeByte('D');out.writeShort(pool.doubleValue(val));}
        else throw new IllegalStateException("Недопустимое значение JVM-аннотации");
    }
    private void emitAnnotationAttributes(DataOutputStream out,List<AnnotationInfo> annotations) throws IOException {
        for(boolean visible:new boolean[]{true,false}) {
            List<AnnotationInfo> selected=annotations.stream().filter(a->a.visible()==visible).toList();
            if(selected.isEmpty())continue;
            byte[] data=write(bytes -> {
                bytes.writeShort(selected.size());
                for(AnnotationInfo a:selected) {
                    bytes.writeShort(pool.utf8(a.descriptor()));
                    bytes.writeShort(a.values().size());
                    for(Map.Entry<String,Object> entry:a.values().entrySet()) {
                        bytes.writeShort(pool.utf8(entry.getKey()));
                        emitAnnotationValue(bytes,entry.getValue());
                    }
                }
            });
            out.writeShort(pool.utf8(visible?"RuntimeVisibleAnnotations":"RuntimeInvisibleAnnotations"));
            out.writeInt(data.length);out.write(data);
        }
    }

    private int parameterAnnotationAttributeCount(List<List<AnnotationInfo>> parameters) {
        boolean visible=false,invisible=false;
        for(List<AnnotationInfo> annotations:parameters)for(AnnotationInfo annotation:annotations) {
            if(annotation.visible())visible=true;else invisible=true;
        }
        return (visible?1:0)+(invisible?1:0);
    }
    private void prepareParameterAnnotations(List<List<AnnotationInfo>> parameters) {
        for(List<AnnotationInfo> annotations:parameters)prepareAnnotations(annotations);
        if(parameters.stream().flatMap(List::stream).anyMatch(AnnotationInfo::visible))
            pool.utf8("RuntimeVisibleParameterAnnotations");
        if(parameters.stream().flatMap(List::stream).anyMatch(a->!a.visible()))
            pool.utf8("RuntimeInvisibleParameterAnnotations");
    }
    private void emitParameterAnnotationAttributes(DataOutputStream out,List<List<AnnotationInfo>> parameters) throws IOException {
        if(parameters.size()>255)throw new IllegalStateException("Слишком много параметров для JVM-аннотаций");
        for(boolean visible:new boolean[]{true,false}) {
            if(parameters.stream().flatMap(List::stream).noneMatch(a->a.visible()==visible))continue;
            byte[] data=write(bytes->{
                bytes.writeByte(parameters.size());
                for(List<AnnotationInfo> anns:parameters) {
                    List<AnnotationInfo> selected=anns.stream().filter(a->a.visible()==visible).toList();
                    bytes.writeShort(selected.size());
                    for(AnnotationInfo a:selected) {
                        bytes.writeShort(pool.utf8(a.descriptor()));
                        bytes.writeShort(a.values().size());
                        for(Map.Entry<String,Object> entry:a.values().entrySet()) {
                            bytes.writeShort(pool.utf8(entry.getKey()));
                            emitAnnotationValue(bytes,entry.getValue());
                        }
                    }
                }
            });
            out.writeShort(pool.utf8(visible?"RuntimeVisibleParameterAnnotations":"RuntimeInvisibleParameterAnnotations"));
            out.writeInt(data.length);out.write(data);
        }
    }

    public record FieldDef(String name,String descriptor,int access,String signature,List<AnnotationInfo> annotations) {
        public FieldDef(String name,String descriptor,int access){this(name,descriptor,access,null,List.of());}
        public FieldDef(String name,String descriptor,int access,String signature){this(name,descriptor,access,signature,List.of());}
    }
    public record InstanceMethod(String name,String descriptor,Code code,int access,String signature,
                                 List<AnnotationInfo> annotations,List<List<AnnotationInfo>> parameterAnnotations) {
        public InstanceMethod(String name,String descriptor,Code code,int access){this(name,descriptor,code,access,null,List.of(),List.of());}
        public InstanceMethod(String name,String descriptor,Code code,int access,String signature){this(name,descriptor,code,access,signature,List.of(),List.of());}
        public InstanceMethod(String name,String descriptor,Code code,int access,String signature,List<AnnotationInfo> annotations) {
            this(name,descriptor,code,access,signature,annotations,List.of());
        }
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods) {
        return createObject(internalName,sourceName,parent,interfaces,classFlags,fields,methods,null);
    }
    public record InnerClassDef(String innerInternal,String outerInternal,String simpleName,int access) {}

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods,String classSignature) {
        return createObject(internalName,sourceName,parent,interfaces,classFlags,fields,methods,
                classSignature,List.of(),null,List.of());
    }
    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods,String classSignature,
                               List<InnerClassDef> nested,String nestHost,List<String> nestMembers) {
        return createObject(internalName,sourceName,parent,interfaces,classFlags,fields,methods,classSignature,
                            nested,nestHost,nestMembers,List.of());
    }

    public byte[] createObject(String internalName, String sourceName, String parent,
                               List<String> interfaces, int classFlags,
                               List<FieldDef> fields, List<InstanceMethod> methods,String classSignature,
                               List<InnerClassDef> nested,String nestHost,List<String> nestMembers,
                               List<AnnotationInfo> annotations) {
        List<EncodedMethod> encoded = new ArrayList<>();
        for (InstanceMethod method : methods) encoded.add(new EncodedMethod(method.name(), method.descriptor(),
                method.code(), method.code()==null ? null : method.code().finish(),
                method.code()==null ? null : method.code().stackMap()));
        int thisClass = pool.clazz(internalName);
        int superClass = pool.clazz(parent == null ? "java/lang/Object" : parent);
        List<Integer> interfaceIndices = interfaces.stream().map(pool::clazz).toList();
        int codeName = pool.utf8("Code");
        int stackMapName = pool.utf8("StackMapTable");
        int sourceFileName = pool.utf8("SourceFile");
        int bootstrapName = bootstraps.isEmpty() ? 0 : pool.utf8("BootstrapMethods");
        int sourceText = pool.utf8(sourceName);
        int innerAttributeName=nested.isEmpty()?0:pool.utf8("InnerClasses");
        for(InnerClassDef item:nested){pool.clazz(item.innerInternal());pool.clazz(item.outerInternal());pool.utf8(item.simpleName());}
        int nestHostAttributeName=nestHost==null?0:pool.utf8("NestHost");
        if(nestHost!=null)pool.clazz(nestHost);
        int nestMembersAttributeName=nestMembers.isEmpty()?0:pool.utf8("NestMembers");
        for(String member:nestMembers)pool.clazz(member);
        boolean hasSignature=classSignature!=null || fields.stream().anyMatch(f->f.signature()!=null)
                || methods.stream().anyMatch(m->m.signature()!=null);
        int signatureName=hasSignature?pool.utf8("Signature"):0;
        if(classSignature!=null)pool.utf8(classSignature);
        prepareAnnotations(annotations);
        for (FieldDef field : fields) {
            prepareAnnotations(field.annotations());
            pool.utf8(field.name());pool.utf8(field.descriptor());
            if(field.signature()!=null)pool.utf8(field.signature());
        }
        for (int i=0;i<encoded.size();i++) {
            EncodedMethod method=encoded.get(i);
            prepareAnnotations(methods.get(i).annotations());
            prepareParameterAnnotations(methods.get(i).parameterAnnotations());
            pool.utf8(method.name());pool.utf8(method.descriptor());
            if(methods.get(i).signature()!=null)pool.utf8(methods.get(i).signature());
        }
        return write(out -> {
            out.writeInt(0xCAFEBABE);
            out.writeShort(0); out.writeShort(65);
            pool.output(out);
            out.writeShort(classFlags);
            out.writeShort(thisClass); out.writeShort(superClass);
            out.writeShort(interfaceIndices.size());
            for(int item : interfaceIndices)out.writeShort(item);
            out.writeShort(fields.size());
            for (FieldDef field : fields) {
                out.writeShort(field.access());
                out.writeShort(pool.utf8(field.name()));
                out.writeShort(pool.utf8(field.descriptor()));
                out.writeShort((field.signature()==null?0:1)+annotationAttributeCount(field.annotations()));
                if(field.signature()!=null) {
                    out.writeShort(signatureName);out.writeInt(2);out.writeShort(pool.utf8(field.signature()));
                }
                emitAnnotationAttributes(out,field.annotations());
            }
            out.writeShort(encoded.size());
            for (int i=0; i<encoded.size(); i++) {
                EncodedMethod method=encoded.get(i);
                out.writeShort(methods.get(i).access());
                out.writeShort(pool.utf8(method.name()));
                out.writeShort(pool.utf8(method.descriptor()));
                String methodSignature=methods.get(i).signature();
                out.writeShort((method.code()==null?0:1)+(methodSignature==null?0:1)+
                        annotationAttributeCount(methods.get(i).annotations())+
                        parameterAnnotationAttributeCount(methods.get(i).parameterAnnotations()));
                if(method.code()!=null)
                    emitCodeAttribute(out,codeName,stackMapName,method.bytes(),512,
                            method.code().maxLocals,method.frames(),true,
                            method.code().exceptionTable(),method.code().handlerCount());
                if(methodSignature!=null) {
                    out.writeShort(signatureName);out.writeInt(2);out.writeShort(pool.utf8(methodSignature));
                }
                emitAnnotationAttributes(out,methods.get(i).annotations());
                emitParameterAnnotationAttributes(out,methods.get(i).parameterAnnotations());
            }
            out.writeShort((bootstraps.isEmpty()?1:2)+(classSignature==null?0:1)
                    +(nested.isEmpty()?0:1)+(nestHost==null?0:1)+(nestMembers.isEmpty()?0:1)
                    +annotationAttributeCount(annotations));
            out.writeShort(sourceFileName);out.writeInt(2);out.writeShort(sourceText);
            if(classSignature!=null) {
                out.writeShort(signatureName);out.writeInt(2);out.writeShort(pool.utf8(classSignature));
            }
            if(!nested.isEmpty()) {
                out.writeShort(innerAttributeName);out.writeInt(2+8*nested.size());
                out.writeShort(nested.size());
                for(InnerClassDef item:nested) {
                    out.writeShort(pool.clazz(item.innerInternal()));
                    out.writeShort(pool.clazz(item.outerInternal()));
                    out.writeShort(pool.utf8(item.simpleName()));
                    out.writeShort(item.access());
                }
            }
            if(nestHost!=null) {
                out.writeShort(nestHostAttributeName);out.writeInt(2);out.writeShort(pool.clazz(nestHost));
            }
            if(!nestMembers.isEmpty()) {
                out.writeShort(nestMembersAttributeName);out.writeInt(2+2*nestMembers.size());
                out.writeShort(nestMembers.size());
                for(String item:nestMembers)out.writeShort(pool.clazz(item));
            }
            emitAnnotationAttributes(out,annotations);
            if (!bootstraps.isEmpty()) {
                writeBootstrapMethods(out,bootstrapName);
            }
        });
    }

    private static void emitCodeAttribute(DataOutputStream out, int codeName, int stackMapName,
                                          byte[] code, int maxStack, int maxLocals,
                                          byte[] frames, boolean hasFrames) throws IOException {
        emitCodeAttribute(out,codeName,stackMapName,code,maxStack,maxLocals,frames,hasFrames,new byte[0],0);
    }
    private static void emitCodeAttribute(DataOutputStream out, int codeName, int stackMapName,
                                          byte[] code, int maxStack, int maxLocals,
                                          byte[] frames, boolean hasFrames, byte[] exceptionTable, int handlerCount) throws IOException {
        out.writeShort(codeName);
        int nestedLength = hasFrames ? 6 + frames.length : 0;
        out.writeInt(12 + code.length + nestedLength + exceptionTable.length);
        out.writeShort(maxStack);
        out.writeShort(maxLocals);
        out.writeInt(code.length);
        out.write(code);
        out.writeShort(handlerCount);
        out.write(exceptionTable);
        out.writeShort(hasFrames ? 1 : 0);
        if (hasFrames) {
            out.writeShort(stackMapName);
            out.writeInt(frames.length);
            out.write(frames);
        }
    }

    public Code code(List<SemanticAnalyzer.Symbol> locals, int maxLocals) { return new Code(locals, maxLocals, true); }
    public Code functionCode(List<SemanticAnalyzer.Symbol> locals, int maxLocals) { return new Code(locals, maxLocals, false); }
}
