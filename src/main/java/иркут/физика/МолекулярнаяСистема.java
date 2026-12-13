package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.Матрица;
import иркут.математика.Вектор;

public final class МолекулярнаяСистема {
    private МолекулярнаяСистема() {}
    static double wrap(double x,double box){double r=x%box;if(r<0)r+=box;return r==box?0:r;}
    private static double lj(double r,double sig,double eps){double s=Math.pow(sig/r,6);return 4*eps*s*(s-1);}
    private static double force(double r,double sig,double eps){double s=Math.pow(sig/r,6);return 24*eps*s*(2*s-1)/r;}
    static double[] validateFlat(Матрица state,Матрица params,double box,double cutoff){Физика.положительное(box);Физика.положительное(cutoff);if(cutoff>box/2||state.cols()!=6||params.cols()!=3||state.rows()!=params.rows())throw new IllegalArgumentException("Параметры частиц или отсечения");double[] a=state.data();int n=state.rows();for(int i=0;i<n;i++){int o=i*6;for(int k=0;k<6;k++)Физика.конечное(a[o+k]);for(int k=0;k<3;k++)a[o+k]=Физика.конечное(wrap(a[o+k],box));Физика.положительное(params.get(i,0));Физика.неотрицательное(params.get(i,1));Физика.положительное(params.get(i,2));}return a;}
    private static int cell(double x,double box,int count){return Math.min(count-1,Math.max(0,(int)(x/box*count)));}
    private static int slot(int x,int y,int z,int[] heads,int[] xs,int[] ys,int[] zs){
        int h=x*0x9E3779B9^Integer.rotateLeft(y*0x85EBCA6B,11)^Integer.rotateLeft(z*0xC2B2AE35,22);h^=h>>>16;h*=0x7FEB352D;h^=h>>>15;int mask=heads.length-1,k=h&mask;
        while(heads[k]>=0&&(xs[k]!=x||ys[k]!=y||zs[k]!=z))k=(k+1)&mask;return k;
    }
    static double interactionsFlat(double[] a,int countParticles,Матрица p,double box,double cutoff,double[] f){
        int count=Math.max(2,(int)Math.min(Integer.MAX_VALUE,Math.floor(box/cutoff)));
        int capacity=2;while(capacity/2<countParticles)capacity=Math.multiplyExact(capacity,2);
        int[] heads=new int[capacity],xs=new int[capacity],ys=new int[capacity],zs=new int[capacity],next=new int[countParticles],visited=new int[27],candidates=new int[countParticles];
        java.util.Arrays.fill(heads,-1);
        for(int i=countParticles-1;i>=0;i--){int o=i*6,x=cell(a[o],box,count),y=cell(a[o+1],box,count),z=cell(a[o+2],box,count),k=slot(x,y,z,heads,xs,ys,zs);if(heads[k]<0){xs[k]=x;ys[k]=y;zs[k]=z;}next[i]=heads[k];heads[k]=i;}
        double potential=0;
        for(int i=0;i<countParticles;i++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            int oi=i*6,cx=cell(a[oi],box,count),cy=cell(a[oi+1],box,count),cz=cell(a[oi+2],box,count),vcount=0,n=0;
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
                int k=slot(Math.floorMod(cx+x,count),Math.floorMod(cy+y,count),Math.floorMod(cz+z,count),heads,xs,ys,zs);if(heads[k]<0)continue;boolean duplicate=false;for(int u=0;u<vcount;u++)if(visited[u]==k){duplicate=true;break;}if(duplicate)continue;visited[vcount++]=k;for(int j=heads[k];j>=0;j=next[j])if(j>i)candidates[n++]=j;
            }
            java.util.Arrays.sort(candidates,0,n);
            for(int j0=0;j0<n;j0++){int j=candidates[j0],oj=j*6;double x=a[oi]-a[oj],y=a[oi+1]-a[oj+1],z=a[oi+2]-a[oj+2];x-=box*Math.rint(x/box);y-=box*Math.rint(y/box);z-=box*Math.rint(z/box);double r=Math.hypot(Math.hypot(x,y),z);if(r>=cutoff)continue;double eps=Math.sqrt(p.get(i,1))*Math.sqrt(p.get(j,1)),sig=.5*p.get(i,2)+.5*p.get(j,2);if(eps==0)continue;if(r==0)throw new ArithmeticException("Совпадающие частицы");double fc=force(cutoff,sig,eps),k=(force(r,sig,eps)-fc)/r;potential+=lj(r,sig,eps)-lj(cutoff,sig,eps)+(r-cutoff)*fc;if(f!=null){int fi=i*3,fj=j*3;double fx=Физика.конечное(k*x),fy=Физика.конечное(k*y),fz=Физика.конечное(k*z);f[fi]+=fx;f[fj]-=fx;f[fi+1]+=fy;f[fj+1]-=fy;f[fi+2]+=fz;f[fj+2]-=fz;}}
        }return Физика.конечное(potential);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица верле(Матрица initial, Матрица params, double box, double cutoff, double dt, int steps) {
        Физика.конечное(dt);if(steps<0)throw new IllegalArgumentException("Число шагов");int n=initial.rows();double[] a=validateFlat(initial,params,box,cutoff),f=new double[n*3];interactionsFlat(a,n,params,box,cutoff,f);
        for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6,fo=i*3;double m=params.get(i,0);for(int k=0;k<3;k++){a[o+k+3]+=dt*.5*f[fo+k]/m;a[o+k]=Физика.конечное(wrap(a[o+k]+dt*a[o+k+3],box));f[fo+k]=0;}}interactionsFlat(a,n,params,box,cutoff,f);for(int i=0;i<n;i++){int o=i*6,fo=i*3;double m=params.get(i,0);for(int k=0;k<3;k++)a[o+k+3]=Физика.конечное(a[o+k+3]+dt*.5*f[fo+k]/m);}}return new Матрица(n,6,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица verlet(Матрица initial, Матрица params, double box, double cutoff, double dt, int steps) { return верле(initial, params, box, cutoff, dt, steps); }
    public static double энергия(Матрица state, Матрица params, double box, double cutoff) {
        int n=state.rows();double[] a=validateFlat(state,params,box,cutoff);double sum=interactionsFlat(a,n,params,box,cutoff,null);for(int i=0;i<n;i++){int o=i*6;double m=params.get(i,0);for(int k=3;k<6;k++)sum+=.5*m*a[o+k]*a[o+k];}return Физика.конечное(sum);
    }
    public static double energy(Матрица state, Матрица params, double box, double cutoff) { return энергия(state, params, box, cutoff); }
}
