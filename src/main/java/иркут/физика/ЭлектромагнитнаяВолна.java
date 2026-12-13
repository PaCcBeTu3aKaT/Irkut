package иркут.физика;

public final class ЭлектромагнитнаяВолна {
    private ЭлектромагнитнаяВолна() {}
    public static double[][] эволюция(double[] electric,double[] magnetic,double dx,double dt,int steps){
        int n=electric.length;
        if(n<3||magnetic.length!=n||steps<0)throw new IllegalArgumentException("Размер сетки или число шагов");
        Физика.положительное(dx);Физика.положительное(dt);
        double courant=Физика.c*dt/dx;
        if(!(courant>0&&courant<=1))throw new IllegalArgumentException("Нарушено условие Куранта");
        double ce=Физика.c*courant, cb=courant/Физика.c;
        double[] e=electric.clone(),b=magnetic.clone();
        for(int i=0;i<n;i++){Физика.конечное(e[i]);Физика.конечное(b[i]);}
        for(int k=0;k<steps;k++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int i=0;i<n;i++)b[i]-=cb*(e[i==n-1?0:i+1]-e[i]);
            for(int i=0;i<n;i++){
                e[i]-=ce*(b[i]-b[i==0?n-1:i-1]);
                if(!Double.isFinite(e[i])||!Double.isFinite(b[i]))throw new ArithmeticException("Неконечное поле");
            }
        }
        return new double[][]{e,b};
    }
    public static double[][] evolve(double[] electric,double[] magnetic,double dx,double dt,int steps){return эволюция(electric,magnetic,dx,dt,steps);}
}
