package иркут.физика;

public final class СтатистическаяФизика {
    private СтатистическаяФизика(){}
    public static double[] больцман(double[] энергии,double температура){if(энергии.length==0)throw new IllegalArgumentException();double kt=Физика.ПОСТОЯННАЯ_БОЛЬЦМАНА*Физика.положительное(температура);if(!(kt>0&&Double.isFinite(kt)))throw new IllegalArgumentException("Температура вне численного диапазона");double min=Double.POSITIVE_INFINITY;for(double e:энергии)min=Math.min(min,Физика.конечное(e));double[] p=new double[энергии.length];double sum=0;for(int i=0;i<p.length;i++){p[i]=Math.exp(-(энергии[i]-min)/kt);sum+=p[i];}for(int i=0;i<p.length;i++)p[i]/=sum;return p;}
    public static double ферми_дирак(double энергия,double потенциал,double температура){double k=Физика.ПОСТОЯННАЯ_БОЛЬЦМАНА*Физика.положительное(температура);if(!(k>0))throw new IllegalArgumentException();double z=(Физика.конечное(энергия)-Физика.конечное(потенциал))/k;if(z>=0){double a=Math.exp(-z);return a/(1+a);}return 1/(1+Math.exp(z));}
    public static double бозе_эйнштейн(double энергия,double потенциал,double температура){double k=Физика.ПОСТОЯННАЯ_БОЛЬЦМАНА*Физика.положительное(температура);if(!(k>0))throw new IllegalArgumentException();double d=Физика.конечное(энергия)-Физика.конечное(потенциал);if(!(d>0))throw new IllegalArgumentException("Энергия должна превышать химический потенциал");return 1/Math.expm1(d/k);}

    public static double[] boltzmann(double[] энергии, double температура){return больцман(энергии,температура);}
    public static double fermiDirac(double энергия, double потенциал, double температура){return ферми_дирак(энергия,потенциал,температура);}
    public static double boseEinstein(double энергия, double потенциал, double температура){return бозе_эйнштейн(энергия,потенциал,температура);}
}
