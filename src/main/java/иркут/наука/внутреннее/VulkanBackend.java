package иркут.наука.внутреннее;

public final class VulkanBackend implements ВычислительныйBackend, AutoCloseable {
    private static final double LOW=0x1.0p-400,HIGH=0x1.0p400;
    private static final double[] EMPTY=new double[0];
    private final ВычислительныйBackend cpu;
    private final boolean strict;
    private final long minMatrixWork, minElements;
    private VulkanCompute compute;
    private String failure;
    private long completed;

    public VulkanBackend(){
        this(cpuBackend(),Boolean.getBoolean("irkut.science.vulkan.strict"));
    }
    public VulkanBackend(ВычислительныйBackend cpu,boolean strict){
        this.cpu=java.util.Objects.requireNonNull(cpu);
        this.strict=strict;
        minMatrixWork=Math.max(0,Long.getLong("irkut.science.vulkan.minMatrixWork",16_000_000L));
        minElements=Math.max(0,Long.getLong("irkut.science.vulkan.minElements",262_144L));
        try{compute=new VulkanCompute();}
        catch(RuntimeException | LinkageError e){failure=e.toString();if(strict)throw e;}
    }
    private static ВычислительныйBackend cpuBackend(){
        try{
            if(ModuleLayer.boot().findModule("jdk.incubator.vector").isPresent())
                return (ВычислительныйBackend)Class.forName("иркут.наука.внутреннее.ВекторныйSIMD")
                    .getDeclaredConstructor().newInstance();
        }catch(ReflectiveOperationException|LinkageError ignored){}
        return new ПоследовательныйCPU();
    }
    @Override public synchronized String name(){
        return compute==null?cpu.name()+" (Vulkan unavailable)": "vulkan-fp64/"+compute.deviceName()+" + "+cpu.name();
    }
    public synchronized boolean available(){return compute!=null;}
    public synchronized String failure(){return failure;}
    public synchronized long dispatches(){return completed;}
    @Override public boolean isSimdAvailable(){return cpu.isSimdAvailable();}
    @Override public double dot(double[] a,double[] b){return cpu.dot(a,b);}
    @Override public double dotSimd(double[] a,double[] b){return cpu.dotSimd(a,b);}
    @Override public double normSq(double[] a){return cpu.normSq(a);}
    private static boolean safe(double x){double v=Math.abs(x);return v==0||(v>=LOW&&v<=HIGH);}
    private static boolean safe(double[] a){for(double x:a)if(!safe(x))return false;return true;}
    private static void cancel(){
        if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
    }

    private synchronized double[] gpu(int mode,int rows,int inner,int cols,double alpha,double[] a,double[] b,int n,long work,long threshold){
        if(compute==null||work<threshold||!compute.supports(a.length,b.length,n))return null;
        cancel();
        if(!safe(alpha)||!safe(a)||!safe(b))return null;
        double[] r;
        try{
            r=compute.run(mode,rows,inner,cols,alpha,a,b,n);
        }catch(RuntimeException|LinkageError e){
            failure=e.toString();
            try{compute.close();}catch(RuntimeException|LinkageError cleanup){e.addSuppressed(cleanup);}
            finally{compute=null;}
            if(strict)throw e;
            return null;
        }
        cancel();
        for(double x:r)if(!Double.isFinite(x))return null;
        completed++;
        return r;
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
        double[] r=gpu(0,rows,inner,cols,0,a,b,out.length,(long)out.length*inner,minMatrixWork);
        if(r==null){cpu.multiplyInto(rows,inner,cols,a,b,out);return;}
        for(int i=0;i<r.length;i++)if(r[i]==0)r[i]=0.0;
        System.arraycopy(r,0,out,0,r.length);
    }
    @Override public void scaleInto(double alpha,double[] a,double[] out){
        ВычислительныйBackend.require(a.length==out.length&&Double.isFinite(alpha));
        double[] r=gpu(1,0,0,0,alpha,a,EMPTY,out.length,out.length,minElements);
        if(r==null){cpu.scaleInto(alpha,a,out);return;}
        for(int i=0;i<r.length;i++)if(r[i]==0)r[i]=alpha*a[i];
        System.arraycopy(r,0,out,0,r.length);
    }
    @Override public void addScaledInto(double[] a,double alpha,double[] b,double[] out){
        ВычислительныйBackend.require(a.length==b.length&&a.length==out.length&&Double.isFinite(alpha));
        double[] r=gpu(2,0,0,0,alpha,a,b,out.length,out.length,minElements);
        if(r==null){cpu.addScaledInto(a,alpha,b,out);return;}
        for(int i=0;i<r.length;i++)if(r[i]==0)r[i]=a[i]+alpha*b[i];
        System.arraycopy(r,0,out,0,r.length);
    }
    @Override public void axpyInto(double alpha,double[] x,double[] y){
        ВычислительныйBackend.require(x.length==y.length&&Double.isFinite(alpha));
        double[] r=gpu(2,0,0,0,alpha,y,x,y.length,y.length,minElements);
        if(r==null){cpu.axpyInto(alpha,x,y);return;}
        for(int i=0;i<r.length;i++)if(r[i]==0)r[i]=y[i]+alpha*x[i];
        System.arraycopy(r,0,y,0,r.length);
    }
    @Override public double[] periodicLaplacian(double[] a,int[] shape,double[] spacing){
        double[] out=new double[a.length];
        periodicLaplacianInto(a,shape,spacing,out);
        return out;
    }
    @Override public void periodicLaplacianInto(double[] a,int[] shape,double[] spacing,double[] out){
        int[] stride=Сетка.stride(shape);
        ВычислительныйBackend.require(Сетка.size(shape)==a.length&&spacing.length==shape.length&&out.length==a.length);
        for(double h:spacing)ВычислительныйBackend.require(h>0&&Double.isFinite(h));
        ВычислительныйBackend.finite(a);
        if(shape.length>8){cpu.periodicLaplacianInto(a,shape,spacing,out);return;}
        double[] meta=new double[3*shape.length];
        for(int d=0;d<shape.length;d++){
            meta[3*d]=shape[d];meta[3*d+1]=stride[d];meta[3*d+2]=shape[d]==1?0:1.0/spacing[d]/spacing[d];
        }
        double[] r=gpu(3,shape.length,0,0,0,a,meta,out.length,out.length,minElements);
        if(r==null){cpu.periodicLaplacianInto(a,shape,spacing,out);return;}
        for(int i=0;i<r.length;i++)if(r[i]==0)r[i]=0.0;
        System.arraycopy(r,0,out,0,r.length);
    }
    @Override public synchronized void close(){
        if(compute!=null){try{compute.close();}finally{compute=null;}}
    }
}
