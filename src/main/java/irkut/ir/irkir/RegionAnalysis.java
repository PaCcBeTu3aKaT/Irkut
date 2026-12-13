package irkut.ir.irkir;

import irkut.interop.JavaInterop;
import irkut.semantic.SemanticAnalyzer.FunctionSymbol;
import irkut.source.DiagnosticException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class RegionAnalysis {
    private static final String MEMORY="иркут/память/";
    private static final String ARENA=MEMORY+"Арена", BUFFER=MEMORY+"Буфер", SLICE=MEMORY+"Срез", RING=MEMORY+"КольцевойБуфер", CALLBACK=MEMORY+"Колбэк", NATIVE=MEMORY+"Нативные";
    private RegionAnalysis() {}

    public enum Escape { NoEscape, ArgEscape, GlobalEscape }
    public sealed interface Region permits Scope, Param, Global, GC {}
    public record Scope(int valueId) implements Region {}
    public record Param(int index) implements Region {}
    public record Global() implements Region {}
    public record GC() implements Region {}
    public record Summary(Set<Integer> returned,Set<Integer> escaped,Set<Integer> closed,boolean returnsGc,boolean returnsGlobal) {
        public Summary { returned=Set.copyOf(returned);escaped=Set.copyOf(escaped);closed=Set.copyOf(closed); }
        static Summary empty(){return new Summary(Set.of(),Set.of(),Set.of(),false,false);}
        public String encode(){return "v1:"+indices(returned)+":"+indices(escaped)+":"+indices(closed)+":"+(returnsGc?1:0)+(returnsGlobal?1:0);}
        private static String indices(Set<Integer> values){return String.join(",",values.stream().sorted().map(String::valueOf).toList());}
        private static Set<Integer> parseIndices(String field,int arity){
            var result=new LinkedHashSet<Integer>();
            if(!field.isEmpty())for(String s:field.split(",",-1)){int i=Integer.parseInt(s);if(i<0||i>=arity||!result.add(i))throw new IllegalArgumentException();}
            return result;
        }
        static Summary decode(String encoded,int arity){
            if(encoded==null||encoded.isEmpty())return null;
            try {
                String[] parts=encoded.split(":",-1);
                if(parts.length!=5||!parts[0].equals("v1")||!parts[4].matches("[01]{2}"))return null;
                return new Summary(parseIndices(parts[1],arity),parseIndices(parts[2],arity),parseIndices(parts[3],arity),parts[4].charAt(0)=='1',parts[4].charAt(1)=='1');
            } catch(IllegalArgumentException ex){return null;}
        }
    }
    public record Result(Map<Integer,Set<Region>> regions,Summary summary,Map<Integer,Escape> escape) {
        public Result { regions=Map.copyOf(regions);escape=Map.copyOf(escape); }
    }
    private static String maskKey(int[] masks){return String.join(",",Arrays.stream(masks).mapToObj(Integer::toString).toList());}
    private static String maskKey(List<Integer> masks){return maskKey(masks.stream().mapToInt(Integer::intValue).toArray());}
    private record MaskPattern(int[] known,int[] bits) {}
    private record MaskWord(int known,int bits) {
        MaskWord and(MaskWord other){
            int ones=bits&other.bits;
            int zeros=(known&~bits)|(other.known&~other.bits);
            return new MaskWord(ones|zeros,ones);
        }
        Boolean equal(MaskWord other){
            int shared=known&other.known;
            if(((bits^other.bits)&shared)!=0)return false;
            return shared==-1?Boolean.TRUE:null;
        }
    }
    private static Map<String,MaskPattern> masks(FunctionSymbol symbol){
        var positions=new ArrayList<Integer>();
        for(int i=0;i<symbol.syntax.parameters.size();i++)if(symbol.syntax.parameters.get(i).defaultValue!=null)positions.add(i);
        var result=new LinkedHashMap<String,MaskPattern>();
        int words=symbol.maskCount();
        if(positions.isEmpty()||words>8)return result;
        if(positions.size()<=4){
            for(int bits=1;bits<(1<<positions.size());bits++){
                int[] mask=new int[words],known=new int[words];Arrays.fill(known,-1);
                for(int j=0;j<positions.size();j++)if((bits&(1<<j))!=0){int i=positions.get(j);mask[i/32]|=1<<(i%32);}
                result.put(maskKey(mask),new MaskPattern(known,mask));
            }
        }else{
            for(int i:positions.subList(0,Math.min(16,positions.size())))for(int bit=0;bit<=1;bit++){
                int[] known=new int[words],bits=new int[words];
                known[i/32]=1<<(i%32);if(bit!=0)bits[i/32]=known[i/32];
                result.put("p"+i+":"+bit,new MaskPattern(known,bits));
            }
        }
        return result;
    }
    private static Summary join(Summary a,Summary b){return new Summary(union(a.returned(),b.returned()),union(a.escaped(),b.escaped()),union(a.closed(),b.closed()),a.returnsGc()||b.returnsGc(),a.returnsGlobal()||b.returnsGlobal());}
    private static <T> Set<T> intersect(Set<T> a,Set<T> b){var r=new LinkedHashSet<T>(a);r.retainAll(b);return Set.copyOf(r);}
    private static Summary meet(Summary a,Summary b){return new Summary(intersect(a.returned(),b.returned()),intersect(a.escaped(),b.escaped()),intersect(a.closed(),b.closed()),a.returnsGc()&&b.returnsGc(),a.returnsGlobal()&&b.returnsGlobal());}
    private static boolean matches(String pattern,int[] masks){
        if(pattern.equals(maskKey(masks)))return true;
        if(!pattern.startsWith("p"))return false;
        int colon=pattern.indexOf(':');if(colon<2||colon!=pattern.length()-2)return false;
        try{
            int i=Integer.parseInt(pattern.substring(1,colon));char bit=pattern.charAt(colon+1);
            return i>=0&&i/32<masks.length&&(bit=='0'||bit=='1')&&((masks[i/32]>>>(i%32))&1)==bit-'0';
        }catch(NumberFormatException e){return false;}
    }
    private static Summary selectMask(Summary fallback,Map<String,Summary> variants,int[] masks){
        if(fallback==null||masks==null||variants==null)return fallback;
        Summary chosen=fallback;
        for(var e:variants.entrySet())if(matches(e.getKey(),masks))chosen=meet(chosen,e.getValue());
        return chosen;
    }
    private static Summary decodeMask(String encoded,String variants,String key,int arity){
        var fallback=Summary.decode(encoded,arity);
        if(fallback==null||key==null||variants==null||variants.isEmpty())return fallback;
        try{
            int[] mask=Arrays.stream(key.split(",",-1)).mapToInt(Integer::parseInt).toArray();
            var table=new LinkedHashMap<String,Summary>();
            for(String row:variants.split(";",-1)){
                int sep=row.indexOf('=');if(sep<=0)return fallback;
                String pattern=row.substring(0,sep);if(!matches(pattern,mask))continue;
                var summary=Summary.decode(row.substring(sep+1),arity);
                if(summary==null||!join(fallback,summary).equals(fallback)||table.putIfAbsent(pattern,summary)!=null)return fallback;
            }
            return selectMask(fallback,table,mask);
        }catch(NumberFormatException e){return fallback;}
    }
    private record Data(Map<Integer,Set<Region>> origins,Summary summary,Map<Integer,Escape> escape) {}

    public static void verify(Mir.Module module,Path source,Hir.Module hir,JavaInterop interop) {
        var functions=new IdentityHashMap<FunctionSymbol,Mir.Function>();
        var lambdas=new HashMap<String,Mir.Function>();
        var defaults=new IdentityHashMap<FunctionSymbol,Mir.Function>();
        for(var f:module.functions()) {
            var symbol=f.hirSource.symbol();
            if(symbol!=null && f.name.equals(symbol.syntax.name))functions.put(symbol,f);
            else if(symbol!=null && f.name.equals(symbol.defaultName()))defaults.put(symbol,f);
            else if(symbol==null)lambdas.put(f.name,f);
        }
        var summaries=new IdentityHashMap<Mir.Function,Summary>();
        for(var f:module.functions())summaries.put(f,Summary.empty());
        var maskInputs=new IdentityHashMap<Mir.Function,Map<String,MaskPattern>>();
        var maskSummaries=new IdentityHashMap<Mir.Function,Map<String,Summary>>();
        for(var e:defaults.entrySet())if(!enumConstructor(hir,e.getKey())){
            var variants=masks(e.getKey());
            if(!variants.isEmpty()){
                maskInputs.put(e.getValue(),variants);
                var table=new LinkedHashMap<String,Summary>();variants.keySet().forEach(k->table.put(k,Summary.empty()));
                maskSummaries.put(e.getValue(),table);
            }
        }
        boolean changed;
        do {
            changed=false;
            for(var f:module.functions()) {
                var previous=summaries.get(f);
                var computed=new Analyzer(f,source,hir,functions,defaults,lambdas,summaries,maskSummaries,interop,false,null).run().summary();
                var next=join(previous,computed);
                if(!previous.equals(next)){summaries.put(f,next);changed=true;}
                var variants=maskInputs.get(f);
                if(variants!=null)for(var variant:variants.entrySet()){
                    var table=maskSummaries.get(f);var prior=table.get(variant.getKey());
                    var effect=new Analyzer(f,source,hir,functions,defaults,lambdas,summaries,maskSummaries,interop,false,variant.getValue()).run().summary();
                    var updated=join(prior,effect);
                    if(!prior.equals(updated)){table.put(variant.getKey(),updated);changed=true;}
                }
            }
        }while(changed);
        for(var f:module.functions()) {
            var result=new Analyzer(f,source,hir,functions,defaults,lambdas,summaries,maskSummaries,interop,true,null).run();
            f.regionAnalysis=new Result(result.origins(),result.summary(),result.escape());
            if(f.hirSource.symbol()!=null && functions.get(f.hirSource.symbol())==f && (!f.isConstructor || !enumConstructor(hir,f.hirSource.symbol())))
                f.hirSource.symbol().regionContract=result.summary().encode();
            else if(f.hirSource.symbol()!=null && defaults.get(f.hirSource.symbol())==f && (!f.isConstructor || !enumConstructor(hir,f.hirSource.symbol())))
                {
                f.hirSource.symbol().defaultRegionContract=result.summary().encode();
                var variants=maskSummaries.get(f);
                if(variants!=null)f.hirSource.symbol().defaultRegionMasks=encodeMasks(variants);
            }
        }
    }

    private static String encodeMasks(Map<String,Summary> variants){
        var out=new StringBuilder();
        for(var e:variants.entrySet()){
            String row=e.getKey()+"="+e.getValue().encode();
            if(out.length()+row.length()+1>48000)break;
            if(!out.isEmpty())out.append(';');out.append(row);
        }
        return out.toString();
    }

    private static boolean enumConstructor(Hir.Module hir,FunctionSymbol symbol){
        return hir.classes().stream().anyMatch(cls->Objects.equals(cls.name(),symbol.ownerClass)&&cls.isEnum());
    }

    private static <T> Set<T> union(Collection<T> a,Collection<T> b){var r=new LinkedHashSet<T>(a);r.addAll(b);return Set.copyOf(r);}
    private static String owner(Mir.Value value){if(value==null)return "";String d=value.type().descriptor();return d.startsWith("L")&&d.endsWith(";")?d.substring(1,d.length()-1):d;}
    private static String owner(Mir.CallInstr c){return c.targetOwner()==null?"":c.targetOwner().replace('.','/');}
    private static boolean isArena(Mir.CallInstr c){return owner(c).equals(ARENA)||owner(c.receiver()).equals(ARENA);}
    private static boolean isSlice(Mir.CallInstr c){String o=owner(c),r=owner(c.receiver());return o.equals(SLICE)||o.equals(BUFFER)||r.equals(SLICE)||r.equals(BUFFER);}
    private static boolean isRing(Mir.CallInstr c){return owner(c).equals(RING)||owner(c.receiver()).equals(RING);}
    private static boolean local(Region r){return r instanceof Scope;}
    private static boolean managed(Region r){return r instanceof Scope||r instanceof Param;}
    private static boolean localArena(Mir.Instr i){return i instanceof Mir.CallInstr c && c.receiver()==null && isArena(c) && (c.targetName().equals("локальная")||c.targetName().equals("общая"));}
    private static boolean close(Mir.CallInstr c){return isArena(c)&&c.targetName().equals("close")&&c.receiver()!=null;}
    private static boolean status(Mir.CallInstr c){return isArena(c)&&c.targetName().equals("открыта");}
    private static boolean allocation(Mir.CallInstr c){return isArena(c)&&c.receiver()!=null&&(c.targetName().startsWith("выделить")||c.targetName().equals("отобразить_файл"));}
    private static boolean sliceView(Mir.CallInstr c){return isSlice(c)&&Set.of("срез","нативный_сегмент","iterator").contains(c.targetName());}
    private static boolean copy(Mir.CallInstr c){return isSlice(c)&&Set.of("скопировать_в","скопировать_std430_в","скопировать_C_в").contains(c.targetName());}
    private static boolean fileMap(Mir.CallInstr c){return owner(c).equals("иркут/файлы/Файлы")&&c.targetName().equals("отобразить");}
    private static boolean callback(Mir.CallInstr c){return owner(c).equals(NATIVE)&&(c.targetName().equals("колбэк")||c.targetName().startsWith("колбэк_"));}
    private static boolean asyncCallback(Mir.CallInstr c){return owner(c).equals(NATIVE)&&c.targetName().startsWith("асинхронный_колбэк");}
    private static boolean memSegment(Mir.CallInstr c){return owner(c).equals("java/lang/foreign/MemorySegment")||owner(c.receiver()).equals("java/lang/foreign/MemorySegment");}
    private static boolean segmentView(Mir.CallInstr c){return memSegment(c)&&c.receiver()!=null&&Set.of("asSlice","asReadOnly").contains(c.targetName());}
    private static boolean safeMemoryCall(Mir.CallInstr c) {
        String n=c.targetName();
        if(close(c)||status(c)||allocation(c)||copy(c)||sliceView(c)||segmentView(c)||callback(c)||asyncCallback(c)||fileMap(c))return true;
        if(isSlice(c))return n.startsWith("получить_")||n.startsWith("установить_")||Set.of("получить","установить","размер","размер_в_байтах","раскладка","синхронизировать_файл","используется_std430").contains(n);
        if(isRing(c))return n.startsWith("первый_")||n.startsWith("извлечь_")||n.startsWith("добавить_")||Set.of("первый","извлечь","размер","ёмкость","пустой","полный","добавить","сбросить").contains(n);
        if(owner(c).equals(CALLBACK)||owner(c.receiver()).equals(CALLBACK))return n.equals("проверить");
        if(memSegment(c))return Set.of("get","getAtIndex","set","setAtIndex","byteSize","isReadOnly","isNative","fill","copyFrom","force","load","unload","isLoaded","mismatch").contains(n);
        if(owner(c).equals("java/util/Iterator"))return n.equals("hasNext")||n.equals("next");
        return false;
    }
    private static final class Analyzer {
        final Mir.Function fn; final Path entrySource; final Hir.Module hir;
        final IdentityHashMap<FunctionSymbol,Mir.Function> functions,defaults;
        final Map<String,Mir.Function> lambdas;
        final Map<Mir.Function,Summary> summaries;
        final Map<Mir.Function,Map<String,Summary>> maskSummaries;
        final MaskPattern concreteMasks;
        final Map<Integer,MaskWord> maskValues=new HashMap<>();
        final boolean report;
        final Map<Integer,Set<Region>> origins=new HashMap<>();
        final Set<Integer> returned=new LinkedHashSet<>(),escaped=new LinkedHashSet<>(),closedParams=new LinkedHashSet<>();
        boolean returnsGc,returnsGlobal;
        final Map<Integer,Integer> allocationBlock=new HashMap<>();
        final Map<Integer,Set<Region>> inClosed=new HashMap<>();
        final Set<Integer> reachable=new HashSet<>();
        final Set<Integer> closureValues=new HashSet<>();
        final Map<Integer,Mir.Instr> definitions=new HashMap<>();
        final Map<Integer,Mir.Phi> phiDefinitions=new HashMap<>();
        final Map<Integer,Set<Integer>> objectAliases=new HashMap<>();
        final Map<Integer,Escape> escapes=new HashMap<>();
        final JavaInterop interop;
        final Map<Mir.CallInstr,Optional<Summary>> externalCache=new IdentityHashMap<>();
        Analyzer(Mir.Function fn,Path source,Hir.Module hir,IdentityHashMap<FunctionSymbol,Mir.Function> functions,IdentityHashMap<FunctionSymbol,Mir.Function> defaults,Map<String,Mir.Function> lambdas,Map<Mir.Function,Summary> summaries,Map<Mir.Function,Map<String,Summary>> maskSummaries,JavaInterop interop,boolean report,MaskPattern concreteMasks) {
            this.fn=fn;entrySource=source;this.hir=hir;this.functions=functions;this.defaults=defaults;this.lambdas=lambdas;this.summaries=summaries;this.maskSummaries=maskSummaries;this.concreteMasks=concreteMasks;this.interop=interop;this.report=report;
        }
        Set<Region> get(Mir.Value v){return v==null?Set.of():origins.getOrDefault(v.id(),Set.of());}
        Set<Region> getAll(Collection<Mir.Value> values){var r=new LinkedHashSet<Region>();for(var v:values)r.addAll(get(v));return Set.copyOf(r);}
        boolean add(Mir.Value v,Collection<Region> regions){if(v==null||!v.type().isReference()||regions.isEmpty())return false;var prev=get(v);var next=union(prev,regions);if(next.equals(prev))return false;origins.put(v.id(),next);return true;}
        Set<Region> forParams(List<Mir.Value> actual,Set<Integer> indexes){var r=new LinkedHashSet<Region>();for(int i:indexes)if(i<actual.size())r.addAll(get(actual.get(i)));return Set.copyOf(r);}
        List<Mir.Value> actual(Mir.CallInstr c,Mir.Function target){
            var values=new ArrayList<Mir.Value>();
            if(!target.isStatic)values.add(c.receiver());
            if(c.invocationPlan()!=null)for(int i=0;i<c.irkutTarget().parameters.size();i++){
                int a=c.invocationPlan().argumentForParameter(i);values.add(a<0?null:c.arguments().get(a));
            }else values.addAll(c.arguments());
            while(values.size()<target.parameters.size())values.add(null);
            return values;
        }
        Mir.Function target(Mir.CallInstr c){
            if(c.irkutTarget()==null)return null;
            boolean omitted=c.invocationPlan()!=null && c.invocationPlan().hasOmissions();
            var t=(omitted?defaults:functions).get(c.irkutTarget());
            if(t==null)return null;
            if(t.isStatic||c.irkutTarget().syntax.finalMethod)return t;
            boolean finalOwner=hir.classes().stream().anyMatch(cls->cls.name().equals(c.irkutTarget().ownerClass)&&cls.isFinal());
            return finalOwner?t:null;
        }
        Summary selected(Mir.Function target,int[] masks){
            var table=maskSummaries.get(target);
            return selectMask(summaries.get(target),table,masks);
        }
        Summary selected(Mir.CallInstr call,Mir.Function target){
            return selected(target,call.invocationPlan()==null?null:call.invocationPlan().masks());
        }
        Summary external(Mir.CallInstr c){
            return externalCache.computeIfAbsent(c,call->{
                var method=call.javaMethod();
                if(method==null||method.expandedVarargs()||call.invocationPlan()!=null)return Optional.empty();
                var plan=call.rawMethodCall()==null?null:call.rawMethodCall().binaryMethodPlan;
                if(plan==null&&method.parameters().size()!=call.arguments().size())return Optional.empty();
                if(plan!=null&&(plan.sourceForParameter().size()!=method.parameters().size()||plan.sourceForParameter().stream().anyMatch(i->i < -1 || i>=call.arguments().size())))return Optional.empty();
                String name=plan==null?method.name():plan.invokedName();
                String desc=plan==null?method.descriptor():plan.invokedDescriptor();
                if(!method.isStatic()&&(!interop.isFinalMethodByBytecode(method.owner(),method.name(),method.descriptor())||!interop.isFinalMethodByBytecode(method.owner(),name,desc)))return Optional.empty();
                var meta=interop.readIrkutMethodMetadata(method.owner(),name,desc);
                int arity=method.parameters().size()+(method.isStatic()?0:1)+(plan==null?0:plan.masks().size());
                return meta.flatMap(m->Optional.ofNullable(decodeMask(m.regions(),m.regionMasks(),plan==null?null:maskKey(plan.masks()),arity)));
            }).orElse(null);
        }
        List<Mir.Value> externalActual(Mir.CallInstr c){
            var values=new ArrayList<Mir.Value>();
            if(c.receiver()!=null)values.add(c.receiver());
            var plan=c.rawMethodCall()==null?null:c.rawMethodCall().binaryMethodPlan;
            if(plan==null)values.addAll(c.arguments());
            else {
                for(int index:plan.sourceForParameter())values.add(index<0?null:c.arguments().get(index));
                for(int ignored:plan.masks())values.add(null);
            }
            return values;
        }
        record ConstructorCall(Summary summary,List<Mir.Value> actual) {}
        final Map<Mir.Instr,Optional<ConstructorCall>> constructorCache=new IdentityHashMap<>();
        ConstructorCall constructor(Mir.Instr instruction){
            return constructorCache.computeIfAbsent(instruction,i->Optional.ofNullable(resolveConstructor(i))).orElse(null);
        }
        ConstructorCall resolveConstructor(Mir.Instr i){
            FunctionSymbol target; JavaInterop.ResolvedConstructor binary; irkut.ir.InvocationPlan plan;
            JavaInterop.BinaryCallPlan binaryPlan=null; List<Mir.Value> args; Mir.Value receiver=null;
            boolean defaultsOnly=false;
            if(i instanceof Mir.NewObjectInstr n){
                if(n.rawNewObj()==null)return null;
                target=n.rawNewObj().target;binary=n.rawNewObj().javaConstructor;plan=n.rawNewObj().invocation;
                binaryPlan=n.rawNewObj().binaryConstructorPlan;args=n.arguments();
            }else if(i instanceof Mir.ConstructorInitInstr n){
                if(n.enumPrefix()||n.enumSuper())return null;
                target=n.target();binary=n.javaConstructor();plan=n.plan();args=n.arguments();receiver=n.receiver();
            }else if(i instanceof Mir.ForwardCtorInstr n){
                if(n.enumPrefix())return null;
                target=n.target();binary=n.javaConstructor();plan=null;args=n.arguments();receiver=n.receiver();defaultsOnly=n.useDefaults();
            }else return null;
            var actual=new ArrayList<Mir.Value>();actual.add(receiver);
            if(target!=null){
                if(!target.syntax.constructor||enumConstructor(hir,target))return null;
                boolean omitted=defaultsOnly||plan!=null&&plan.hasOmissions();
                var t=(omitted?defaults:functions).get(target);
                if(t==null||!t.isConstructor)return null;
                if(plan!=null){
                    for(int k=0;k<target.parameters.size();k++){
                        int index=plan.argumentForParameter(k);if(index>=args.size())return null;
                        actual.add(index<0?null:args.get(index));
                    }
                }else actual.addAll(args);
                if(actual.size()>t.parameters.size())return null;
                while(actual.size()<t.parameters.size())actual.add(null);
                return new ConstructorCall(selected(t,plan==null?null:plan.masks()),actual);
            }
            if(binary==null||binary.expandedVarargs()||defaultsOnly)return null;
            String descriptor=binaryPlan==null?binary.descriptor():binaryPlan.invokedDescriptor();
            if(binaryPlan==null){
                if(args.size()!=binary.parameters().size())return null;
                actual.addAll(args);
            }else{
                if(!binaryPlan.invokedName().equals("<init>")||binaryPlan.sourceForParameter().size()!=binary.parameters().size())return null;
                for(int index:binaryPlan.sourceForParameter()){
                    if(index < -1 || index>=args.size())return null;
                    actual.add(index<0?null:args.get(index));
                }
                for(int ignored:binaryPlan.masks())actual.add(null);
            }
            String key=binaryPlan==null?null:maskKey(binaryPlan.masks());
            var summary=interop.readIrkutConstructorMetadata(binary.owner(),descriptor).map(m->decodeMask(m.regions(),m.regionMasks(),key,actual.size())).orElse(null);
            return summary==null?null:new ConstructorCall(summary,actual);
        }
        void inspectConstructor(Mir.Instr i,List<Mir.Value> arguments){
            var call=constructor(i);
            if(call==null){escape(getAll(arguments),i.line(),"передача в конструктор без проверенного контракта заимствования");return;}
            escape(forParams(call.actual(),call.summary().escaped()),i.line(),"конструктор может сохранить заимствованную ссылку");
            var closed=forParams(call.actual(),call.summary().closed());params(closedParams,closed);
            if(closed.contains(new GC()))fail("ИРК-РЕГ-0004",i.line(),"Конструктор может закрыть автоматическую арену");
        }
        void markConstructor(Mir.Instr i,List<Mir.Value> arguments){
            var call=constructor(i);
            if(call==null)arguments.forEach(v->mark(v,Escape.GlobalEscape));
            else markCall(call.actual(),call.summary());
        }
        record LambdaCall(Summary summary,List<Mir.Value> actual) {}
        List<LambdaCall> knownLambdas(Mir.CallInstr call){
            if(call.receiver()==null||call.invocationPlan()!=null)return null;
            var pending=new ArrayDeque<Mir.Value>();pending.add(call.receiver());
            var seen=new HashSet<Integer>();var result=new ArrayList<LambdaCall>();
            while(!pending.isEmpty()){
                var value=pending.remove();if(!seen.add(value.id()))continue;
                var phi=phiDefinitions.get(value.id());
                if(phi!=null){
                    for(var incoming:phi.incomingByBlock().entrySet())if(reachable.contains(incoming.getKey())){
                        if(incoming.getValue()==null)return null;pending.add(incoming.getValue());
                    }
                    continue;
                }
                var def=definitions.get(value.id());
                if(def instanceof Mir.LambdaInstr lambda){
                    var syntax=lambda.lambdaSyntax();
                    if(!Objects.equals(syntax.samMethod,call.targetName()))return null;
                    if(call.javaMethod()!=null&&!Objects.equals(syntax.samDescriptor,call.javaMethod().descriptor()))return null;
                    var target=lambdas.get(syntax.generatedName);
                    if(target==null||target.parameters.size()!=lambda.captureValues().size()+call.arguments().size())return null;
                    var actual=new ArrayList<>(lambda.captureValues());actual.addAll(call.arguments());
                    result.add(new LambdaCall(summaries.get(target),actual));continue;
                }
                if(def instanceof Mir.CopyInstr x)pending.add(x.source());
                else if(def instanceof Mir.ConvertInstr x && !x.numericCast()&&x.source().type().isReference()&&x.result().type().isReference())pending.add(x.source());
                else if(def instanceof Mir.CastInstr x && !x.safe())pending.add(x.source());
                else if(def instanceof Mir.CheckNotNullInstr x)pending.add(x.source());
                else return null;
            }
            return result.isEmpty()?null:List.copyOf(result);
        }
        Object maskConstant(Mir.Value value,int depth){
            if(depth>32||value==null)return null;
            if(maskValues.containsKey(value.id()))return maskValues.get(value.id());
            var d=definitions.get(value.id());
            if(d instanceof Mir.ConstInstr c){
                if(value.type().equals(IrType.INT)&&c.literal() instanceof Integer n)return new MaskWord(-1,n);
                if(value.type().equals(IrType.BOOL)&&c.literal() instanceof Boolean)return c.literal();
            }
            if(d instanceof Mir.CopyInstr c&&c.source().type().equals(value.type()))return maskConstant(c.source(),depth+1);
            if(d instanceof Mir.BinaryInstr b&&b.left().type().equals(IrType.INT)&&b.right().type().equals(IrType.INT)){
                Object l=maskConstant(b.left(),depth+1),r=maskConstant(b.right(),depth+1);
                if(l instanceof MaskWord a&&r instanceof MaskWord z){
                    if(b.operator().equals("&"))return a.and(z);
                    Boolean equal=a.equal(z);
                    if(equal!=null)return switch(b.operator()){case "=="->equal;case "!="->!equal;default->null;};
                }
            }
            return null;
        }
        List<Integer> successors(Mir.Block block){
            if(concreteMasks!=null&&block.terminator instanceof Mir.BranchTerm b&&maskConstant(b.condition(),0) instanceof Boolean truth)
                return List.of(truth?b.trueBlockId():b.falseBlockId());
            return block.terminator.successorIds();
        }
        boolean incoming(int pred,int target){return reachable.contains(pred)&&(successors(fn.blocks.get(pred)).contains(target)||fn.blocks.get(pred).exceptionalSuccessors.contains(target));}
        void discoverReachable(){
            var q=new ArrayDeque<Integer>();q.add(fn.entryBlockId);
            while(!q.isEmpty()){int i=q.remove();if(reachable.add(i)){var block=fn.blocks.get(i);q.addAll(successors(block));q.addAll(block.exceptionalSuccessors);}}
        }
        Data run(){
            for(var block:fn.blocks)for(var phi:block.phis)phiDefinitions.put(phi.result().id(),phi);
            for(var block:fn.blocks)for(var ins:block.instructions){
                if(ins.result()!=null)definitions.put(ins.result().id(),ins);
                if(localArena(ins))allocationBlock.put(ins.result().id(),block.id);
            }
            if(concreteMasks!=null&&fn.parameters.size()>=concreteMasks.bits().length){
                var tail=fn.parameters.subList(fn.parameters.size()-concreteMasks.bits().length,fn.parameters.size());
                if(tail.stream().allMatch(v->v.type().equals(IrType.INT)))for(int i=0;i<concreteMasks.bits().length;i++)maskValues.put(tail.get(i).id(),new MaskWord(concreteMasks.known()[i],concreteMasks.bits()[i]));
            }
            discoverReachable();
            for(int i=0;i<fn.parameters.size();i++){var p=fn.parameters.get(i);if(p.type().isReference())add(p,List.of(new Param(i)));}
            boolean changed;
            do{
                changed=false;
                for(var b:fn.blocks)if(reachable.contains(b.id)){
                    for(var phi:b.phis){var incoming=phi.incomingByBlock().entrySet().stream().filter(e->incoming(e.getKey(),b.id)).map(Map.Entry::getValue).filter(Objects::nonNull).toList();changed|=add(phi.result(),getAll(incoming));if(incoming.stream().anyMatch(v->closureValues.contains(v.id())))changed|=closureValues.add(phi.result().id());}
                    for(var ins:b.instructions)changed|=propagate(ins);
                }
            }while(changed);
            var q=new ArrayDeque<Integer>();inClosed.put(fn.entryBlockId,Set.of());q.add(fn.entryBlockId);
            while(!q.isEmpty()){
                int id=q.remove();var b=fn.blocks.get(id);var state=new LinkedHashSet<>(inClosed.get(id));
                var exceptional=new LinkedHashSet<Region>(state);
                for(var ins:b.instructions){
                    if(ins.effects().contains(Mir.Effect.MAY_THROW))exceptional.addAll(state);
                    transition(ins,state);
                    if(ins.effects().contains(Mir.Effect.MAY_THROW))exceptional.addAll(state);
                }
                for(int s:successors(b))if(merge(s,state))q.add(s);
                for(int s:b.exceptionalSuccessors)if(merge(s,exceptional))q.add(s);
            }
            for(var b:fn.blocks)if(inClosed.containsKey(b.id)){
                var state=new LinkedHashSet<>(inClosed.get(b.id));
                for(var ins:b.instructions){inspect(ins,state);transition(ins,state);}
                if(b.terminator instanceof Mir.ReturnTerm r){
                    var regions=get(r.value());
                    if(regions.stream().anyMatch(RegionAnalysis::local))fail("ИРК-РЕГ-0001",r.line(),"Нельзя вернуть значение, принадлежащее локальной арене; скопируйте данные в арену вызывающей стороны");
                    checkLive(regions,state,r.line());
                    params(returned,regions);returnsGc|=regions.contains(new GC());returnsGlobal|=regions.contains(new Global());
                }else if(b.terminator instanceof Mir.ThrowTerm t)escape(get(t.exception()),t.line(),"выброс исключения");
            }
            if(report){
                verifyLoopCarriedRegions();
                classifyAllocations();
            }
            var frozen=new TreeMap<Integer,Set<Region>>(origins);
            return new Data(frozen,new Summary(returned,escaped,closedParams,returnsGc,returnsGlobal),new TreeMap<>(escapes));
        }
        boolean propagate(Mir.Instr i){
            var r=i.result();if(r==null||!r.type().isReference())return false;
            Set<Region> regions=Set.of();boolean closure=false;
            switch(i){
                case Mir.CopyInstr x -> {regions=get(x.source());closure=closureValues.contains(x.source().id());}
                case Mir.ConvertInstr x -> {regions=get(x.source());closure=closureValues.contains(x.source().id());}
                case Mir.CastInstr x -> {regions=get(x.source());closure=closureValues.contains(x.source().id());}
                case Mir.CheckNotNullInstr x -> {regions=get(x.source());closure=closureValues.contains(x.source().id());}
                case Mir.CallInstr c -> {
                    var t=target(c);
                    if(localArena(c))regions=Set.of(new Scope(r.id()));
                    else if(isArena(c)&&c.receiver()==null&&c.targetName().equals("авто"))regions=Set.of(new GC());
                    else if(allocation(c)||sliceView(c)||segmentView(c))regions=get(c.receiver());
                    else if(copy(c)||callback(c)||fileMap(c))regions=c.arguments().isEmpty()?Set.of():get(c.arguments().getFirst());
                    else if(t!=null){
                        var summary=selected(c,t);regions=forParams(actual(c,t),summary.returned());
                        if(summary.returnsGc())regions=union(regions,Set.of(new GC()));
                        if(summary.returnsGlobal())regions=union(regions,Set.of(new Global()));
                    }
                    else if(external(c)!=null){
                        var summary=external(c);regions=forParams(externalActual(c),summary.returned());
                        if(summary.returnsGc())regions=union(regions,Set.of(new GC()));
                        if(summary.returnsGlobal())regions=union(regions,Set.of(new Global()));
                    }
                    else if(knownLambdas(c)!=null){
                        for(var call:knownLambdas(c)){
                            var summary=call.summary();regions=union(regions,forParams(call.actual(),summary.returned()));
                            if(summary.returnsGc())regions=union(regions,Set.of(new GC()));
                            if(summary.returnsGlobal())regions=union(regions,Set.of(new Global()));
                        }
                    }
                    else if(c.receiver()!=null&&closureValues.contains(c.receiver().id()))regions=getAll(IrVerifier.operandsOf(c));
                    else if(memSegment(c)&&owner(r).equals("java/lang/foreign/MemorySegment"))regions=get(c.receiver());
                    else if(!safeMemoryCall(c))regions=getAll(IrVerifier.operandsOf(c));
                    if(regions.isEmpty()&&t==null&&external(c)==null&&knownLambdas(c)==null&&!safeMemoryCall(c)&&regionType(r))regions=Set.of(new Global());
                }
                case Mir.NativeCallInstr n -> {
                    if(n.spec().globalPointer())regions=Set.of(new Global());
                    else if(n.spec().pointerSource()>=0)regions=get(n.arguments().get(n.spec().pointerSource()));
                }
                case Mir.NewObjectInstr n -> {if(n.className().replace('.','/').equals(RING)||n.result().type().descriptor().equals("L"+RING+";"))regions=getAll(n.arguments());}
                case Mir.LambdaInstr l -> {regions=getAll(l.captureValues());closure=true;}
                case Mir.AnonymousClassInstr a -> {regions=getAll(a.captureValues());regions=union(regions,getAll(a.superArgs()));}
                case Mir.FieldLoadInstr f -> {if(f.receiver()!=null)regions=get(f.receiver());else if(regionType(r))regions=Set.of(new Global());}
                case Mir.ArrayLoadInstr a -> regions=get(a.array());
                default -> {}
            }
            boolean changed=add(r,regions);
            if(closure)changed|=closureValues.add(r.id());
            return changed;
        }
        boolean regionType(Mir.Value v){String o=owner(v);return o.equals(ARENA)||o.equals(BUFFER)||o.equals(SLICE)||o.equals(RING)||o.equals(CALLBACK)||o.equals("java/lang/foreign/MemorySegment");}
        boolean merge(int id,Set<Region> state){var old=inClosed.get(id);var next=old==null?Set.copyOf(state):union(old,state);if(next.equals(old))return false;inClosed.put(id,next);return true;}
        void transition(Mir.Instr i,Set<Region> state){
            if(localArena(i))state.remove(new Scope(i.result().id()));
            if(i instanceof Mir.CallInstr c){
                if(close(c))state.addAll(get(c.receiver()).stream().filter(RegionAnalysis::managed).toList());
                var t=target(c);if(t!=null)state.addAll(forParams(actual(c,t),selected(c,t).closed()).stream().filter(RegionAnalysis::managed).toList());
                else if(external(c)!=null)state.addAll(forParams(externalActual(c),external(c).closed()).stream().filter(RegionAnalysis::managed).toList());
                else if(knownLambdas(c)!=null){for(var call:knownLambdas(c))state.addAll(forParams(call.actual(),call.summary().closed()).stream().filter(RegionAnalysis::managed).toList());}
            }else if(i instanceof Mir.NewObjectInstr||i instanceof Mir.ConstructorInitInstr||i instanceof Mir.ForwardCtorInstr){
                var call=constructor(i);
                if(call!=null)state.addAll(forParams(call.actual(),call.summary().closed()).stream().filter(RegionAnalysis::managed).toList());
            }
        }
        void inspect(Mir.Instr i,Set<Region> state){
            if(i instanceof Mir.DebugBindInstr||i instanceof Mir.DebugScopeInstr||i instanceof Mir.CopyInstr||i instanceof Mir.CastInstr||i instanceof Mir.ConvertInstr||i instanceof Mir.CheckNotNullInstr)return;
            if(i instanceof Mir.CallInstr c&&(close(c)||status(c))){
                if(close(c)){
                    var regions=get(c.receiver());params(closedParams,regions);
                    if(regions.contains(new GC()))fail("ИРК-РЕГ-0004",c.line(),"Автоматическую арену нельзя закрывать явно или через использовать");
                }return;
            }
            checkLive(getAll(IrVerifier.operandsOf(i)),state,i.line());
            switch(i){
                case Mir.FieldStoreInstr f -> escape(get(f.value()),i.line(),"сохранение в поле");
                case Mir.RawStoreInstr f -> escape(get(f.value()),i.line(),"сохранение в поле");
                case Mir.ArrayStoreInstr a -> escape(get(a.value()),i.line(),"сохранение в массив или изменяемое замыкание");
                case Mir.NewObjectInstr n -> {
                    if(!owner(n.result()).equals(RING))inspectConstructor(n,n.arguments());
                }
                case Mir.ConstructorInitInstr n -> inspectConstructor(n,n.arguments());
                case Mir.ForwardCtorInstr n -> inspectConstructor(n,n.arguments());
                case Mir.LambdaInstr l -> {
                    var t=lambdas.get(l.lambdaSyntax().generatedName);
                    if(t==null)escape(getAll(l.captureValues()),i.line(),"неизвестное замыкание");
                    else {
                        var s=summaries.get(t);escape(forParams(l.captureValues(),union(s.escaped(),s.closed())),i.line(),"замыкание сохраняет или закрывает заимствованную память");
                    }
                }
                case Mir.AnonymousClassInstr a -> escape(union(getAll(a.captureValues()),getAll(a.superArgs())),i.line(),"захват в анонимный класс без контракта заимствования");
                case Mir.CallInstr c -> inspectCall(c);
                case Mir.NativeCallInstr n -> {if(!n.spec().borrowed())escape(getAll(n.arguments()),i.line(),"нативный вызов без контракта заимствования");}
                default -> {}
            }
        }
        void inspectCall(Mir.CallInstr c){
            if(asyncCallback(c)){
                escape(getAll(c.arguments()),c.line(),"асинхронный колбэк не может захватывать локальную региональную память");
                return;
            }
            if(callback(c)){
                if(c.arguments().size()>1)escape(get(c.arguments().get(1)),c.line(),"колбэк с захватом региональной памяти без контракта времени жизни");
                return;
            }
            if(safeMemoryCall(c)){
                if((isRing(c)&&c.targetName().equals("добавить"))||(isSlice(c)&&c.targetName().equals("установить"))||(memSegment(c)&&Set.of("set","setAtIndex").contains(c.targetName())))escape(getAll(c.arguments()),c.line(),"сохранение региональной ссылки в контейнер или нативную память");
                return;
            }
            var t=target(c);
            if(t!=null){var s=selected(c,t);var actual=actual(c,t);escape(forParams(actual,s.escaped()),c.line(),"вызов "+c.targetName()+" может сохранить заимствованную ссылку");var closed=forParams(actual,s.closed());params(closedParams,closed);
                if(closed.contains(new GC()))fail("ИРК-РЕГ-0004",c.line(),"Вызов "+c.targetName()+" может закрыть автоматическую арену");return;}
            var binary=external(c);
            if(binary!=null){var actual=externalActual(c);escape(forParams(actual,binary.escaped()),c.line(),"Внешняя функция "+c.targetName()+" может сохранить заимствованную ссылку");var closed=forParams(actual,binary.closed());params(closedParams,closed);
                if(closed.contains(new GC()))fail("ИРК-РЕГ-0004",c.line(),"Внешняя функция может закрыть автоматическую арену");return;}
            var lambda=knownLambdas(c);
            if(lambda!=null){
                for(var alternative:lambda){
                    var summary=alternative.summary();escape(forParams(alternative.actual(),summary.escaped()),c.line(),"Лямбда может сохранить заимствованную ссылку");
                    var closed=forParams(alternative.actual(),summary.closed());params(closedParams,closed);
                    if(closed.contains(new GC()))fail("ИРК-РЕГ-0004",c.line(),"Лямбда может закрыть автоматическую арену");
                }
                return;
            }
            if(c.receiver()!=null&&closureValues.contains(c.receiver().id())&&(c.rawCall()!=null&&c.rawCall().callee!=null || Set.of("applyAsInt","applyAsLong","applyAsDouble","apply","accept","getAsInt","get","run","test").contains(c.targetName()))){escape(getAll(c.arguments()),c.line(),"передача региональной ссылки в функциональный объект без контракта");return;}
            escape(getAll(IrVerifier.operandsOf(c)),c.line(),"вызов "+c.targetName()+" без проверенного контракта заимствования");
        }
        void params(Set<Integer> output,Collection<Region> values){for(var r:values)if(r instanceof Param p)output.add(p.index());}
        void checkLive(Collection<Region> regions,Set<Region> closed,int line){if(regions.stream().anyMatch(closed::contains))fail("ИРК-РЕГ-0002",line,"Возможное обращение к памяти после закрытия арены");}
        void escape(Collection<Region> regions,int line,String why){params(escaped,regions);if(regions.stream().anyMatch(RegionAnalysis::local))fail("ИРК-РЕГ-0003",line,"Побег ссылки из локальной арены: "+why);}
        void fail(String code,int line,String message){
            if(!report)return;
            String file=fn.hirSource.symbol()!=null?fn.hirSource.symbol().syntax.sourceFile:entrySource.toString();
            if(file==null)file=entrySource.toString();line=Math.max(1,line);int start=0,end=0;
            try{var lines=Files.readAllLines(Path.of(file),StandardCharsets.UTF_8);for(int i=0;i<Math.min(line-1,lines.size());i++)start+=lines.get(i).getBytes(StandardCharsets.UTF_8).length+1;end=start+(line<=lines.size()?lines.get(line-1).getBytes(StandardCharsets.UTF_8).length:0);}catch(Exception ignored){}
            throw new DiagnosticException(code,file,start,end,line,1,line,1,message+" ("+fn.name+")");
        }
        void verifyLoopCarriedRegions(){
            if(fn.dominatorTree==null)return;
            for(var b:fn.blocks)if(reachable.contains(b.id))for(var phi:b.phis)for(var incoming:phi.incomingByBlock().entrySet()){
                int predecessor=incoming.getKey();
                if(!reachable.contains(predecessor)||!fn.dominatorTree.dominates(b.id,predecessor))continue;
                for(var region:get(incoming.getValue()))if(region instanceof Scope scope){
                    Integer allocation=allocationBlock.get(scope.valueId());
                    if(allocation!=null&&fn.dominatorTree.dominates(b.id,allocation))
                        fail("ИРК-РЕГ-0005",b.terminator.line(),"Ссылка на арену, созданную внутри цикла, переносится между итерациями; выделите арену вне цикла или скопируйте данные");
                }
            }
        }
        void classifyAllocations(){
            for(var b:fn.blocks)for(var i:b.instructions)if(i instanceof Mir.NewObjectInstr||i instanceof Mir.NewArrayInstr||i instanceof Mir.LambdaInstr||i instanceof Mir.AnonymousClassInstr){int id=i.result().id();objectAliases.put(id,Set.of(id));escapes.put(id,Escape.NoEscape);}
            boolean changed;do{changed=false;for(var b:fn.blocks){
                for(var p:b.phis)changed|=alias(p.result(),p.incomingByBlock().values());
                for(var i:b.instructions)if(i instanceof Mir.CopyInstr||i instanceof Mir.CastInstr||i instanceof Mir.ConvertInstr||i instanceof Mir.CheckNotNullInstr)changed|=alias(i.result(),IrVerifier.operandsOf(i));
            }}while(changed);
            for(var b:fn.blocks){for(var i:b.instructions){
                switch(i){
                    case Mir.FieldStoreInstr s -> mark(s.value(),Escape.GlobalEscape);
                    case Mir.RawStoreInstr s -> mark(s.value(),Escape.GlobalEscape);
                    case Mir.ArrayStoreInstr s -> mark(s.value(),Escape.GlobalEscape);
                    case Mir.LambdaInstr l -> l.captureValues().forEach(v->mark(v,Escape.GlobalEscape));
                    case Mir.AnonymousClassInstr a -> IrVerifier.operandsOf(a).forEach(v->mark(v,Escape.GlobalEscape));
                    case Mir.CallInstr c -> {
                        var t=target(c);
                        if(t!=null)markCall(actual(c,t),selected(c,t));
                        else if(external(c)!=null)markCall(externalActual(c),external(c));
                        else if(knownLambdas(c)!=null){for(var call:knownLambdas(c))markCall(call.actual(),call.summary());}
                        else IrVerifier.operandsOf(c).forEach(v->mark(v,Escape.GlobalEscape));
                    }
                    case Mir.NativeCallInstr n -> n.arguments().forEach(v->mark(v,n.spec().borrowed()?Escape.ArgEscape:Escape.GlobalEscape));
                    case Mir.NewObjectInstr n -> markConstructor(n,n.arguments());
                    case Mir.ConstructorInitInstr n -> markConstructor(n,n.arguments());
                    case Mir.ForwardCtorInstr n -> markConstructor(n,n.arguments());
                    default -> {}
                }
            }if(b.terminator instanceof Mir.ReturnTerm r)mark(r.value(),Escape.GlobalEscape);else if(b.terminator instanceof Mir.ThrowTerm t)mark(t.exception(),Escape.GlobalEscape);}
        }
        void markCall(List<Mir.Value> actual,Summary summary){
            for(int k=0;k<actual.size();k++)mark(actual.get(k),summary.escaped().contains(k)||summary.returned().contains(k)?Escape.GlobalEscape:Escape.ArgEscape);
        }
        boolean alias(Mir.Value result,Collection<Mir.Value> inputs){if(result==null||!result.type().isReference())return false;var set=new LinkedHashSet<Integer>(objectAliases.getOrDefault(result.id(),Set.of()));int before=set.size();for(var v:inputs)if(v!=null)set.addAll(objectAliases.getOrDefault(v.id(),Set.of()));if(set.size()==before)return false;objectAliases.put(result.id(),Set.copyOf(set));return true;}
        void mark(Mir.Value v,Escape kind){if(v!=null)for(int id:objectAliases.getOrDefault(v.id(),Set.of()))escapes.computeIfPresent(id,(k,old)->old.ordinal()>kind.ordinal()?old:kind);}
    }
}
