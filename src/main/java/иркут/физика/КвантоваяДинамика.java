package иркут.физика;

import иркут.математика.Комплексное;

public final class КвантоваяДинамика {
    private КвантоваяДинамика(){}
    public static double норма(double dx,Комплексное[] psi){double h=Math.sqrt(Физика.положительное(dx)),s=0;for(Комплексное z:psi){s=Math.hypot(s,КвантоваяДинамика2D.weighted(Физика.конечное(z.re()),h,1,1));s=Math.hypot(s,КвантоваяДинамика2D.weighted(Физика.конечное(z.im()),h,1,1));}return Физика.конечное(s*s);}
    public static Комплексное[] эволюция(double масса,double dx,double dt,double[] потенциал,Комплексное[] начальное,int шагов){
        int n=начальное.length;
        if(n<1||потенциал.length!=n||шагов<0)throw new IllegalArgumentException("Размер сетки или число шагов");
        double h=Физика.hbar;
        double k=h/Физика.положительное(масса)/Физика.положительное(dx)/dx*Физика.конечное(dt)/4;
        if(!Double.isFinite(k))throw new IllegalArgumentException("Масштаб шага");
        Комплексное[] p=начальное.clone(),d=new Комплексное[n],c=new Комплексное[n],inv=new Комплексное[n],rhs=new Комплексное[n];
        Комплексное off=new Комплексное(0,-k),offR=new Комплексное(0,k),one=new Комплексное(1,0);
        for(int i=0;i<n;i++){
            Физика.конечное(p[i].re());Физика.конечное(p[i].im());
            double q=2*k+Физика.конечное(потенциал[i])/h*(dt/2);
            if(!Double.isFinite(q))throw new IllegalArgumentException("Масштаб потенциала");
            d[i]=new Комплексное(1,-q);
            Комплексное pivot=new Комплексное(1,q);if(i>0)pivot=pivot.sub(off.mul(c[i-1]));
            inv[i]=one.div(pivot);c[i]=off.mul(inv[i]);
        }
        for(int step=0;step<шагов;step++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int i=0;i<n;i++){
                Комплексное r=d[i].mul(p[i]);if(i>0)r=r.add(offR.mul(p[i-1]));if(i+1<n)r=r.add(offR.mul(p[i+1]));
                if(i>0)r=r.sub(off.mul(rhs[i-1]));rhs[i]=r.mul(inv[i]);
            }
            for(int i=n-1;i>=0;i--){p[i]=i+1==n?rhs[i]:rhs[i].sub(c[i].mul(p[i+1]));if(!Double.isFinite(p[i].re())||!Double.isFinite(p[i].im()))throw new ArithmeticException("Неконечная волновая функция");}
        }
        return p;
    }
    public static double norm(double dx,Комплексное[] psi){return норма(dx,psi);}
    public static Комплексное[] evolve(double mass,double dx,double dt,double[] potential,Комплексное[] initial,int steps){return эволюция(mass,dx,dt,potential,initial,steps);}
}
