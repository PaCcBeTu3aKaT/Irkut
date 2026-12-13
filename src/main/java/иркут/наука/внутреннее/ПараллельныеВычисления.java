package иркут.наука.внутреннее;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinTask;
import java.util.concurrent.RecursiveAction;
import java.util.function.IntConsumer;

public final class ПараллельныеВычисления {
    private ПараллельныеВычисления() {}
    private static final int THREADS = Math.max(1, Math.min(256, Integer.getInteger("irkut.science.parallelism", Math.min(8, Runtime.getRuntime().availableProcessors()))));
    private static final ForkJoinPool POOL = THREADS == 1 ? null : new ForkJoinPool(THREADS);
    private static void cancel(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();}
    public static int parallelism(){return THREADS;}
    public static void forRange(int size, IntConsumer work){
        if(size<0 || work==null)throw new IllegalArgumentException("Диапазон");
        cancel();
        if(POOL==null || size<2 || ForkJoinTask.inForkJoinPool()) {for(int i=0;i<size;i++){cancel();work.accept(i);}}
        else POOL.invoke(new Range(0,size,work));
        cancel();
    }
    public static void forBlocks(int size,int block,java.util.function.BiConsumer<Integer,Integer> work){
        if(size<0||block<1||work==null)throw new IllegalArgumentException("Блоки");
        int count=size==0?0:1+(size-1)/block;
        forRange(count,i->{int lo=i*block;work.accept(lo,lo+Math.min(block,size-lo));});
    }
    private static final class Range extends RecursiveAction {
        private final int lo,hi,grain;
        private final IntConsumer work;
        Range(int lo,int hi,IntConsumer work){this(lo,hi,work,Math.max(1,(hi-lo)/(THREADS*4)));}
        private Range(int lo,int hi,IntConsumer work,int grain){this.lo=lo;this.hi=hi;this.work=work;this.grain=grain;}
        @Override protected void compute(){
            if(hi-lo<=grain){for(int i=lo;i<hi;i++){ПараллельныеВычисления.cancel();work.accept(i);}return;}
            int m=lo+(hi-lo)/2;
            invokeAll(new Range(lo,m,work,grain),new Range(m,hi,work,grain));
        }
    }
}
