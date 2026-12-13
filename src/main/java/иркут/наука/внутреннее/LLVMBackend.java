package иркут.наука.внутреннее;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.atomic.LongAdder;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import static java.lang.foreign.ValueLayout.*;

public final class LLVMBackend implements ВычислительныйBackend, AutoCloseable {
    private static final int CHUNK=8192;
    private final ВычислительныйBackend cpu;
    private final long minMatrixWork=Math.max(0,Long.getLong("irkut.science.llvm.minMatrixWork",262144L));
    private final long minElements=Math.max(0,Long.getLong("irkut.science.llvm.minElements",32768L));
    private final long maxNativeBytes=Math.max(0,Long.getLong("irkut.science.llvm.maxNativeBytes",256L*1024*1024));
    private final ReentrantReadWriteLock lock=new ReentrantReadWriteLock();
    private final LongAdder completed=new LongAdder();
    private Arena library;
    private MethodHandle scale,add,multiply,lap;
    private String failure;
    private Path temporary;

    public LLVMBackend(ВычислительныйBackend cpu, boolean strict) {
        this.cpu=java.util.Objects.requireNonNull(cpu);
        try {
            library=Arena.ofShared();
            String explicit=System.getProperty("irkut.science.llvm.library");
            Path path;
            if(explicit!=null) path=Path.of(explicit).toAbsolutePath();
            else {
                String os=System.getProperty("os.name").toLowerCase(Locale.ROOT);
                String arch=System.getProperty("os.arch").toLowerCase(Locale.ROOT);
                if(!os.contains("linux")||!(arch.equals("amd64")||arch.equals("x86_64")))
                    throw new UnsupportedOperationException("Bundled LLVM: Linux x86-64 only");
                try(var in=LLVMBackend.class.getResourceAsStream("/irkut/science/llvm/linux-x86_64/libirkut_science_llvm.so")){
                    if(in==null)throw new IOException("LLVM resource missing");
                    temporary=Files.createTempFile("irkut-science-llvm-", ".so");
                    Files.copy(in,temporary,StandardCopyOption.REPLACE_EXISTING);
                    path=temporary;
                }
            }
            SymbolLookup symbols=SymbolLookup.libraryLookup(path,library);
            Linker linker=Linker.nativeLinker();
            MethodHandle abi=linker.downcallHandle(symbols.findOrThrow("irkut_science_abi"),FunctionDescriptor.of(JAVA_INT));
            if((int)abi.invokeExact()!=1)throw new IllegalStateException("Unsupported LLVM ABI");
            scale=linker.downcallHandle(symbols.findOrThrow("irkut_scale"),
                FunctionDescriptor.ofVoid(JAVA_INT,JAVA_DOUBLE,ADDRESS,ADDRESS),Linker.Option.critical(true));
            add=linker.downcallHandle(symbols.findOrThrow("irkut_add_scaled"),
                FunctionDescriptor.ofVoid(JAVA_INT,JAVA_DOUBLE,ADDRESS,ADDRESS,ADDRESS),Linker.Option.critical(true));
            multiply=linker.downcallHandle(symbols.findOrThrow("irkut_matmul"),
                FunctionDescriptor.ofVoid(JAVA_INT,JAVA_INT,JAVA_INT,ADDRESS,ADDRESS,ADDRESS));
            lap=linker.downcallHandle(symbols.findOrThrow("irkut_laplacian"),
                FunctionDescriptor.ofVoid(JAVA_INT,JAVA_INT,ADDRESS,ADDRESS,ADDRESS,ADDRESS));
        } catch(Throwable t) {
            failure=t.toString();
            try{close();}catch(RuntimeException e){t.addSuppressed(e);}
            if(t instanceof Error e && !(e instanceof LinkageError))throw e;
            if(strict)throw new IllegalStateException("LLVM initialization failed",t);
        }
    }

    @Override public String name(){return available()?"llvm-aot-fp64 + "+cpu.name():cpu.name()+" (LLVM unavailable)";}
    public boolean available(){lock.readLock().lock();try{return library!=null;}finally{lock.readLock().unlock();}}
    public String failure(){return failure;}
    public long dispatches(){return completed.sum();}
    @Override public boolean isSimdAvailable(){return cpu.isSimdAvailable();}
    @Override public double dot(double[] a,double[] b){return cpu.dot(a,b);}
    @Override public double dotSimd(double[] a,double[] b){return cpu.dotSimd(a,b);}
    @Override public double normSq(double[] a){return cpu.normSq(a);}

    private static void cancel(){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();}
    private static RuntimeException invocation(Throwable t){
        if(t instanceof Error e)throw e;
        if(t instanceof RuntimeException e)return e;
        return new IllegalStateException("LLVM invocation failed",t);
    }
    private static MemorySegment part(MemorySegment s,int off,int n){return s.asSlice(8L*off,8L*n);}
    private static MemorySegment nativeCopy(Arena arena,double[] a){
        MemorySegment s=arena.allocate(8L*a.length,8);
        s.copyFrom(MemorySegment.ofArray(a));
        return s;
    }

    private boolean vector(double alpha,double[] a,double[] b,double[] out){
        lock.readLock().lock();
        try {
            if(library==null||out.length==0||out.length<minElements)return false;
            cancel();
            var aa=MemorySegment.ofArray(a);var oo=MemorySegment.ofArray(out);
            var bb=b==null?null:MemorySegment.ofArray(b);
            for(int i=0;i<out.length;){
                int n=Math.min(CHUNK,out.length-i);
                if(b==null)scale.invokeExact(n,alpha,part(aa,i,n),part(oo,i,n));
                else add.invokeExact(n,alpha,part(aa,i,n),part(bb,i,n),part(oo,i,n));
                i+=n;
            }
            completed.increment();
            return true;
        }catch(Throwable t){throw invocation(t);}
        finally{lock.readLock().unlock();}
    }
    @Override public void scaleInto(double alpha,double[] a,double[] out){
        ВычислительныйBackend.require(a.length==out.length&&Double.isFinite(alpha));
        if(!vector(alpha,a,null,out))cpu.scaleInto(alpha,a,out);
    }
    @Override public void addScaledInto(double[] a,double alpha,double[] b,double[] out){
        ВычислительныйBackend.require(a.length==b.length&&a.length==out.length&&Double.isFinite(alpha));
        if(!vector(alpha,a,b,out))cpu.addScaledInto(a,alpha,b,out);
    }
    @Override public void axpyInto(double alpha,double[] x,double[] y){
        ВычислительныйBackend.require(x.length==y.length&&Double.isFinite(alpha));
        if(!vector(alpha,y,x,y))cpu.axpyInto(alpha,x,y);
    }

    @Override public double[] multiply(int rows,int inner,int cols,double[] a,double[] b){
        ВычислительныйBackend.require(rows>0&&inner>0&&cols>0&&a.length==Math.multiplyExact(rows,inner)
            &&b.length==Math.multiplyExact(inner,cols));
        double[] out=new double[Math.multiplyExact(rows,cols)];
        multiplyInto(rows,inner,cols,a,b,out);
        return out;
    }
    @Override public void multiplyInto(int rows,int inner,int cols,double[] a,double[] b,double[] out){
        ВычислительныйBackend.require(rows>0&&inner>0&&cols>0&&a.length==Math.multiplyExact(rows,inner)
            &&b.length==Math.multiplyExact(inner,cols)&&out.length==Math.multiplyExact(rows,cols));
        lock.readLock().lock();
        try{
            if(library==null||(long)out.length*inner<minMatrixWork||8L*(a.length+(long)b.length+out.length)>maxNativeBytes){
                cpu.multiplyInto(rows,inner,cols,a,b,out);return;
            }
            cancel();
            try(Arena arena=Arena.ofConfined()){
                var aa=nativeCopy(arena,a);var bb=nativeCopy(arena,b);
                var oo=arena.allocate(8L*out.length,8);
                multiply.invokeExact(rows,inner,cols,aa,bb,oo);
                cancel();
                MemorySegment.ofArray(out).copyFrom(oo);
                completed.increment();
            }
        }catch(Throwable t){throw invocation(t);}
        finally{lock.readLock().unlock();}
    }

    @Override public double[] periodicLaplacian(double[] a,int[] shape,double[] spacing){
        double[] out=new double[a.length];periodicLaplacianInto(a,shape,spacing,out);return out;
    }
    @Override public void periodicLaplacianInto(double[] a,int[] shape,double[] spacing,double[] out){
        ВычислительныйBackend.require(Сетка.size(shape)==a.length&&spacing.length==shape.length&&out.length==a.length);
        for(double h:spacing)ВычислительныйBackend.require(h>0&&Double.isFinite(h));
        ВычислительныйBackend.finite(a);
        lock.readLock().lock();
        try{
            if(library==null||a.length<minElements||16L*a.length+12L*shape.length>maxNativeBytes){
                cpu.periodicLaplacianInto(a,shape,spacing,out);return;
            }
            cancel();
            double[] inv=new double[spacing.length];
            for(int i=0;i<inv.length;i++)inv[i]=1.0/spacing[i]/spacing[i];
            try(Arena arena=Arena.ofConfined()){
                var aa=nativeCopy(arena,a);var ii=nativeCopy(arena,inv);
                var ss=arena.allocate(4L*shape.length,4);ss.copyFrom(MemorySegment.ofArray(shape));
                var oo=arena.allocate(8L*out.length,8);
                lap.invokeExact(a.length,shape.length,aa,ss,ii,oo);
                cancel();
                MemorySegment.ofArray(out).copyFrom(oo);
                completed.increment();
            }
        }catch(Throwable t){throw invocation(t);}
        finally{lock.readLock().unlock();}
    }
    @Override public void close(){
        lock.writeLock().lock();
        try{
            if(library!=null){try{library.close();}finally{library=null;}}
            if(temporary!=null){try{Files.deleteIfExists(temporary);}catch(IOException e){temporary.toFile().deleteOnExit();}temporary=null;}
        }finally{lock.writeLock().unlock();}
    }
}
