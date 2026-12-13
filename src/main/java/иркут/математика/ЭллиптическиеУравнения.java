package иркут.математика;

public final class ЭллиптическиеУравнения {
    private ЭллиптическиеУравнения(){}
    public static double[] пуассон(int nx,int ny,double hx,double hy,double[] источник,double[] граница,double omega,double точность,int лимит){
        long n=(long)nx*ny;
        if(nx<3||ny<3||n>1_000_000||источник.length!=n||граница.length!=n||!(hx>0&&hy>0&&Double.isFinite(hx)&&Double.isFinite(hy)&&omega>0&&omega<2&&точность>0&&Double.isFinite(точность)&&лимит>0))throw new IllegalArgumentException("Параметры сетки или решателя");
        double ax=1/hx/hx,ay=1/hy/hy,den=2*(ax+ay);
        if(!(ax>0&&ay>0&&Double.isFinite(den)))throw new IllegalArgumentException("Масштаб сетки");
        double[] u=граница.clone();
        for(int j=0;j<ny;j++)for(int i=0;i<nx;i++){int k=j*nx+i;if(!Double.isFinite(источник[k])||!Double.isFinite(u[k]))throw new IllegalArgumentException("Неконечные данные");if(j>0&&j<ny-1&&i>0&&i<nx-1)u[k]=0;}
        for(int it=0;it<лимит;it++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int j=1;j<ny-1;j++)for(int i=1;i<nx-1;i++){int k=j*nx+i;double v=(ax/den)*(u[k-1]+u[k+1])+(ay/den)*(u[k-nx]+u[k+nx])-источник[k]/den;u[k]+=omega*(v-u[k]);if(!Double.isFinite(u[k]))throw new ArithmeticException("Расходимость");}
            double max=0;
            for(int j=1;j<ny-1;j++)for(int i=1;i<nx-1;i++){int k=j*nx+i;double r=ax*((u[k-1]-u[k])+(u[k+1]-u[k]))+ay*((u[k-nx]-u[k])+(u[k+nx]-u[k]))-источник[k];if(!Double.isFinite(r))throw new ArithmeticException("Неконечная невязка");max=Math.max(max,Math.abs(r));}
            if(max<=точность)return u;
        }
        throw new ArithmeticException("Решатель Пуассона: превышен лимит итераций");
    }
    public static double[] poisson(int nx,int ny,double hx,double hy,double[] source,double[] boundary,double omega,double tolerance,int limit){return пуассон(nx,ny,hx,hy,source,boundary,omega,tolerance,limit);}
}
