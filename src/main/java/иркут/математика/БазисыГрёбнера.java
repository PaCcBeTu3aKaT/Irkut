package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class БазисыГрёбнера {
    private БазисыГрёбнера() {}

    private static boolean divides(List<Integer> a,List<Integer> b){for(int i=0;i<a.size();i++)if(a.get(i)>b.get(i))return false;return true;}
    private static TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q> reduce(TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q> p,List<TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q>> basis,int[] budget){var r=ТочныеМногомерныеПолиномы.empty();while(!p.isEmpty()){if(--budget[0]<0)throw new ArithmeticException("Лимит редукций");if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();var t=p.lastEntry();boolean done=false;for(var g:basis){if(g.isEmpty()||!divides(g.lastKey(),t.getKey()))continue;ТочныеМногомерныеПолиномы.addShift(p,g,ТочныеМногомерныеПолиномы.shift(t.getKey(),g.lastKey(),-1),t.getValue().div(g.lastEntry().getValue()).neg());done=true;break;}if(!done){r.put(t.getKey(),t.getValue());p.pollLastEntry();}}return r;}
    private static void monic(TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q> p){if(!p.isEmpty()){var c=p.lastEntry().getValue();p.replaceAll((e,v)->v.div(c));}}
    private static List<TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q>> parse(int n,String s){var b=new ArrayList<TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q>>();for(String p:s.split("\\|",-1)){var g=ТочныеМногомерныеПолиномы.parse(n,p);if(!g.isEmpty())b.add(g);}return b;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String базис(int n, String generators, int maxReductions) { if(maxReductions<1)throw new IllegalArgumentException("Лимит");int[] budget={maxReductions};var b=parse(n,generators);b.forEach(БазисыГрёбнера::monic);for(int j=0;j<b.size();j++)for(int i=0;i<j;i++){if(--budget[0]<0)throw new ArithmeticException("Лимит пар");var f=b.get(i);var g=b.get(j);var l=new ArrayList<Integer>();for(int k=0;k<n;k++)l.add(Math.max(f.lastKey().get(k),g.lastKey().get(k)));var s=ТочныеМногомерныеПолиномы.empty();ТочныеМногомерныеПолиномы.addShift(s,f,ТочныеМногомерныеПолиномы.shift(l,f.lastKey(),-1),ТочныеМногомерныеПолиномы.ONE);ТочныеМногомерныеПолиномы.addShift(s,g,ТочныеМногомерныеПолиномы.shift(l,g.lastKey(),-1),ТочныеМногомерныеПолиномы.ONE.neg());var r=reduce(s,b,budget);if(!r.isEmpty()){monic(r);b.add(r);}}var out=new StringJoiner("|");for(var g:b)out.add(ТочныеМногомерныеПолиномы.format(g));return b.isEmpty()?"0":out.toString(); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String basis(int n, String generators, int maxReductions) { return базис(n, generators, maxReductions); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String остаток(int n, String p, String basis, int maxReductions) { if(maxReductions<1)throw new IllegalArgumentException("Лимит");return ТочныеМногомерныеПолиномы.format(reduce(ТочныеМногомерныеПолиномы.parse(n,p),parse(n,basis),new int[]{maxReductions})); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String remainder(int n, String p, String basis, int maxReductions) { return остаток(n, p, basis, maxReductions); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String редуцированный(int n,String generators,int maxReductions){
        var b=parse(n,basis(n,generators,maxReductions));int[] budget={maxReductions};
        b.sort((x,y)->ТочныеМногомерныеПолиномы.ORDER.compare(x.lastKey(),y.lastKey()));
        for(int i=0;i<b.size();){boolean remove=false;for(int j=0;j<b.size();j++)if(i!=j&&divides(b.get(j).lastKey(),b.get(i).lastKey())&&(!b.get(j).lastKey().equals(b.get(i).lastKey())||j<i)){remove=true;break;}if(remove)b.remove(i);else i++;}
        var result=new ArrayList<TreeMap<List<Integer>,ТочныеМногомерныеПолиномы.Q>>();for(int i=0;i<b.size();i++){var other=new ArrayList<>(b);var g=other.remove(i);var q=reduce(new TreeMap<>(g),other,budget);monic(q);if(!q.isEmpty())result.add(q);}
        result.sort((x,y)->ТочныеМногомерныеПолиномы.ORDER.compare(y.lastKey(),x.lastKey()));var out=new StringJoiner("|");for(var g:result)out.add(ТочныеМногомерныеПолиномы.format(g));return result.isEmpty()?"0":out.toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String reduced(int n,String generators,int maxReductions){return редуцированный(n,generators,maxReductions);}
}
