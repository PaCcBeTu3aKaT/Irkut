package иркут.математика;

public final class Информация {
    private Информация(){}
    public static double энтропия(double[] p){double sum=0,h=0;for(double x:p){if(!(x>=0&&x<=1))throw new IllegalArgumentException();sum+=x;if(x>0)h-=x*Math.log(x)/Math.log(2);}if(Math.abs(sum-1)>1e-10)throw new IllegalArgumentException("Вероятности не нормированы");return h;}
    public static double kl(double[] p,double[] q){if(p.length!=q.length)throw new IllegalArgumentException();энтропия(p);энтропия(q);double h=0;for(int i=0;i<p.length;i++)if(p[i]>0)h+=p[i]*Math.log(p[i]/q[i])/Math.log(2);return h;}

    public static double entropy(double[] p){return энтропия(p);}
    public static double дивергенция_кульбака_лейблера(double[] p, double[] q){return kl(p,q);}
}
