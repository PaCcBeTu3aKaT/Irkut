package иркут.наука.внутреннее;
import java.util.ArrayList;
public final class ЯдроОТО {
private ЯдроОТО(){}
    public static double det(double[][] g){return g[0][0]*(g[1][1]*g[2][2]-g[1][2]*g[2][1])-g[0][1]*(g[1][0]*g[2][2]-g[1][2]*g[2][0])+g[0][2]*(g[1][0]*g[2][1]-g[1][1]*g[2][0]);}
    public static double[][] inverse(double[][] g){for(int i=0;i<3;i++)for(int j=0;j<3;j++)if(!Double.isFinite(g[i][j])||g[i][j]!=g[j][i])throw new IllegalArgumentException("Метрика");double det=det(g);if(!(g[0][0]>0&&g[0][0]*g[1][1]-g[0][1]*g[0][1]>0&&det>0&&Double.isFinite(det)))throw new IllegalArgumentException("Метрика не положительна");double[][] q=new double[3][3];for(int i=0;i<3;i++)for(int j=0;j<3;j++){int a=(i+1)%3,b=(i+2)%3,c=(j+1)%3,d=(j+2)%3;q[j][i]=(g[a][c]*g[b][d]-g[a][d]*g[b][c])/det;}return q;}
private static double[] eos(double h,double k,double gamma){if(h<=0)return new double[3];double rho=Math.pow(Math.expm1(h)*(gamma-1)/(gamma*k),1/(gamma-1)),p=k*Math.pow(rho,gamma);return new double[]{rho,p,rho+p/(gamma-1)};}
private static double[] rhs(double r,double m,double h,double k,double gamma){double[] e=eos(h,k,gamma);if(!(r>2*m&&Double.isFinite(m+h)))throw new ArithmeticException("Horizon or nonfinite state");return new double[]{4*Math.PI*r*r*e[2],-(m+4*Math.PI*r*r*r*e[1])/(r*(r-2*m))};}
private static double[] step(double r,double m,double h,double d,double k,double g){double[] a=rhs(r,m,h,k,g),b=rhs(r+d/2,m+d*a[0]/2,h+d*a[1]/2,k,g),c=rhs(r+d/2,m+d*b[0]/2,h+d*b[1]/2,k,g),e=rhs(r+d,m+d*c[0],h+d*c[1],k,g);return new double[]{m+d*(a[0]+2*b[0]+2*c[0]+e[0])/6,h+d*(a[1]+2*b[1]+2*c[1]+e[1])/6};}
public static double[][] tov(double rho,double k,double g,double dr,int limit){if(!(rho>0&&k>0&&g>1&&g<=2&&dr>0&&Double.isFinite(rho+k+g+dr))||limit<1)throw new IllegalArgumentException();double h0=Math.log1p(g*k*Math.pow(rho,g-1)/(g-1));double[] e=eos(h0,k,g);double r=dr/16,m=4*Math.PI*e[2]*r*r*r/3,h=h0-2*Math.PI*(e[2]/3+e[1])*r*r;if(!(h>0&&r>2*m))throw new IllegalArgumentException("Reduce step");ArrayList<double[]> a=new ArrayList<>();a.add(new double[]{0,0,e[1],rho,h0});for(int i=0;i<limit;i++){Ядро.cancel();e=eos(h,k,g);a.add(new double[]{r,m,e[1],e[0],h});double[] q=step(r,m,h,dr,k,g);if(q[1]<=0){double lo=0,hi=dr;for(int j=0;j<52;j++){double mid=(lo+hi)/2;if(step(r,m,h,mid,k,g)[1]>0)lo=mid;else hi=mid;}double d=(lo+hi)/2;q=step(r,m,h,d,k,g);a.add(new double[]{r+d,q[0],0,0,0});return a.toArray(double[][]::new);}r+=dr;m=q[0];h=q[1];}throw new ArithmeticException("Surface not reached");}
public static double detFlat(double[] g){if(g.length!=9)throw new IllegalArgumentException();return g[0]*(g[4]*g[8]-g[5]*g[7])-g[1]*(g[3]*g[8]-g[5]*g[6])+g[2]*(g[3]*g[7]-g[4]*g[6]);}
public static double[] inverseFlat(double[] g){if(g.length!=9)throw new IllegalArgumentException();double[] q=new double[9];invSym9(g,q);return q;}
public static double[] tovFlat(double rho,double k,double g,double dr,int limit){if(!(rho>0&&k>0&&g>1&&g<=2&&dr>0&&Double.isFinite(rho+k+g+dr))||limit<1)throw new IllegalArgumentException();double h0=Math.log1p(g*k*Math.pow(rho,g-1)/(g-1));double[] e=eos(h0,k,g);double r=dr/16,m=4*Math.PI*e[2]*r*r*r/3,h=h0-2*Math.PI*(e[2]/3+e[1])*r*r;if(!(h>0&&r>2*m))throw new IllegalArgumentException("Reduce step");int cap=Math.min(Math.max(16,limit+2),4096)*5,len=0;double[] out=new double[cap];out[0]=0;out[1]=0;out[2]=e[1];out[3]=rho;out[4]=h0;len=5;for(int i=0;i<limit;i++){Ядро.cancel();e=eos(h,k,g);if(len+10>out.length)out=java.util.Arrays.copyOf(out,Math.multiplyExact(out.length,2));out[len]=r;out[len+1]=m;out[len+2]=e[1];out[len+3]=e[0];out[len+4]=h;len+=5;double[] q=step(r,m,h,dr,k,g);if(q[1]<=0){double lo=0,hi=dr;for(int j=0;j<52;j++){double mid=(lo+hi)/2;if(step(r,m,h,mid,k,g)[1]>0)lo=mid;else hi=mid;}double d=(lo+hi)/2;q=step(r,m,h,d,k,g);out[len]=r+d;out[len+1]=q[0];out[len+2]=0;out[len+3]=0;out[len+4]=0;len+=5;return java.util.Arrays.copyOf(out,len);}r+=dr;m=q[0];h=q[1];}throw new ArithmeticException("Surface not reached");}
public static double[] conformal(double[] source,int[] sh,double[] dx,double tol,int limit){if(sh.length!=3||dx.length!=3||Сетка.size(sh)!=source.length||!(tol>0&&Double.isFinite(tol))||limit<1)throw new IllegalArgumentException();int[] st=Сетка.stride(sh);double[] w=new double[3];double den=0;for(int i=0;i<3;i++){if(sh[i]<3||!(dx[i]>0&&Double.isFinite(dx[i])))throw new IllegalArgumentException();w[i]=1/dx[i]/dx[i];den+=2*w[i];}if(!(den>0&&Double.isFinite(den)))throw new IllegalArgumentException();double[] u=new double[source.length];java.util.Arrays.fill(u,1);for(double z:source)if(!(z>=0&&Double.isFinite(z)))throw new IllegalArgumentException();for(int it=0;it<limit;it++){Ядро.cancel();for(int i=0;i<u.length;i++){if(boundary(i,sh,st))continue;double q=2*Math.PI*source[i];for(int k=0;k<3;k++)q+=w[k]*(u[i-st[k]]+u[i+st[k]]);u[i]=q/den;}double err=0;for(int i=0;i<u.length;i++){if(boundary(i,sh,st))continue;double q=2*Math.PI*source[i]-den*u[i];for(int k=0;k<3;k++)q+=w[k]*(u[i-st[k]]+u[i+st[k]]);err=Math.max(err,Math.abs(q));}if(err<=tol)return u;}throw new ArithmeticException("Poisson did not converge");}
private static boolean boundary(int i,int[] sh,int[] st){for(int k=0;k<3;k++){int q=i/st[k]%sh[k];if(q==0||q==sh[k]-1)return true;}return false;}

private static final int[] ADM_I20={0,1,2,0,0,1},ADM_J20={0,1,2,1,2,2};
    private static final int[] SYM_3X3={0,3,4,3,1,5,4,5,2};

    private static void symInto9(double[] src,int off,double[] out9){
        for(int k=0;k<6;k++){int i=ADM_I20[k],j=ADM_J20[k];double v=src[off+k];out9[3*i+j]=v;out9[3*j+i]=v;}
    }

    private static void invSym9(double[] g,double[] inv){
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)if(!Double.isFinite(g[3*i+j])||g[3*i+j]!=g[3*j+i])throw new IllegalArgumentException("Метрика");
        double g00=g[0],g01=g[1],g02=g[2],g10=g[3],g11=g[4],g12=g[5],g20=g[6],g21=g[7],g22=g[8];
        double det=g00*(g11*g22-g12*g21)-g01*(g10*g22-g12*g20)+g02*(g10*g21-g11*g20);
        if(!(g00>0&&g00*g11-g01*g01>0&&det>0&&Double.isFinite(det)))throw new IllegalArgumentException("Метрика не положительна");
        double id=1.0/det;
        inv[0]=(g11*g22-g12*g21)*id; inv[1]=(g02*g21-g01*g22)*id; inv[2]=(g01*g12-g02*g11)*id;
        inv[3]=(g12*g20-g10*g22)*id; inv[4]=(g00*g22-g02*g20)*id; inv[5]=(g02*g10-g00*g12)*id;
        inv[6]=(g10*g21-g11*g20)*id; inv[7]=(g01*g20-g00*g21)*id; inv[8]=(g00*g11-g01*g10)*id;
    }

    private static double derivFlat(double[] a,int stride,int c,int col,int axis,int[] sh,int[] st,double[] dx){
        int p=Сетка.neighbor(c,axis,1,sh,st),m=Сетка.neighbor(c,axis,-1,sh,st);
        return (a[p*stride+col]-a[m*stride+col])/(2*dx[axis]);
    }

    private static double d2Flat(double[] a,int stride,int c,int col,int i,int j,int[] sh,int[] st,double[] dx){
        int p=Сетка.neighbor(c,i,1,sh,st),m=Сетка.neighbor(c,i,-1,sh,st);
        if(i==j)return (a[p*stride+col]-2*a[c*stride+col]+a[m*stride+col])/(dx[i]*dx[i]);
        return (derivFlat(a,stride,p,col,j,sh,st,dx)-derivFlat(a,stride,m,col,j,sh,st,dx))/(2*dx[i]);
    }

    private static void validateFlatGrid(double[] a,double[] matter,int[] sh,int[] st,double[] dx,int cols){
        int n=Сетка.size(sh);
        if(sh.length!=3||st.length!=3||dx.length!=3||a.length!=Math.multiplyExact(n,cols)||matter.length!=Math.multiplyExact(n,10)||!java.util.Arrays.equals(st,Сетка.stride(sh)))throw new IllegalArgumentException("Grid");
        for(double q:dx)if(!(q>0&&Double.isFinite(q)))throw new IllegalArgumentException();
        for(double v:matter)if(!Double.isFinite(v))throw new IllegalArgumentException("Matter");
    }

    private static int gridBlock(int n,int maximum){return n<128?maximum:Math.min(maximum,Math.max(32,(n-1)/Math.max(1,ПараллельныеВычисления.parallelism()*2)+1));}

    public static double[] admRhsFlat(double[] a,double[] matter,int[] sh,int[] st,double[] dx){
        validateFlatGrid(a,matter,sh,st,dx,16);
        int n=Сетка.size(sh);
        double[] flatGamma=new double[n*27],mixed=new double[n*10],out=new double[n*16];
        double[] giAll=new double[n*9];
        ПараллельныеВычисления.forBlocks(n,gridBlock(n,256),(lo,hi)->{
            double[] g9=new double[9],gi9=new double[9],k9=new double[9],dg27=new double[27];
            for(int c=lo;c<hi;c++){Ядро.cancel();
            int off=c*16;
            for(int q=0;q<16;q++)if(!Double.isFinite(a[off+q]))throw new IllegalArgumentException();
            if(!(a[off+12]>0))throw new IllegalArgumentException("Lapse");
            symInto9(a,off,g9);invSym9(g9,gi9);symInto9(a,off+6,k9);
            System.arraycopy(gi9,0,giAll,c*9,9);
            int go=c*9,mo=c*10,fg=c*27;
            for(int d=0;d<3;d++){
                int p=Сетка.neighbor(c,d,1,sh,st),m=Сетка.neighbor(c,d,-1,sh,st);
                double inv2dx=0.5/dx[d];
                for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];double v=(a[p*16+l]-a[m*16+l])*inv2dx;dg27[9*d+3*i+j]=v;dg27[9*d+3*j+i]=v;}
            }
            double tr=0;
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                for(int l=0;l<3;l++){
                    double v=0;
                    for(int q=0;q<3;q++)v+=0.5*giAll[go+3*i+q]*(dg27[9*j+3*q+l]+dg27[9*l+3*q+j]-dg27[9*q+3*j+l]);
                    flatGamma[fg+9*i+3*j+l]=v;
                }
                double mv=0;
                for(int l=0;l<3;l++)mv+=giAll[go+3*i+l]*k9[3*l+j];
                mixed[mo+3*i+j]=mv;
                if(i==j)tr+=mv;
            }
            mixed[mo+9]=tr;
        }
        });
        ПараллельныеВычисления.forBlocks(n,gridBlock(n,128),(lo,hi)->{
            double[] ricci9=new double[9],stress9=new double[9],da3=new double[3],db9=new double[9],g9=new double[9],k9=new double[9];
            int[] plus=new int[3],minus=new int[3];
            for(int c=lo;c<hi;c++){Ядро.cancel();
            int off=c*16,matOff=c*10,go=c*9,mo=c*10,fg=c*27;
            symInto9(matter,matOff+4,stress9);symInto9(a,off,g9);symInto9(a,off+6,k9);
            for(int d=0;d<3;d++){
                plus[d]=Сетка.neighbor(c,d,1,sh,st);minus[d]=Сетка.neighbor(c,d,-1,sh,st);
                for(int q=0;q<3;q++)db9[3*d+q]=(a[plus[d]*16+13+q]-a[minus[d]*16+13+q])/(2*dx[d]);
            }
            double trace=mixed[mo+9],R=0,kk=0,S=0,alpha=a[off+12],E=matter[matOff];
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                double v=0;
                for(int l=0;l<3;l++){
                    v+=(flatGamma[plus[l]*27+9*l+3*i+j]-flatGamma[minus[l]*27+9*l+3*i+j])/(2*dx[l])-(flatGamma[plus[j]*27+9*l+3*i+l]-flatGamma[minus[j]*27+9*l+3*i+l])/(2*dx[j]);
                    for(int q=0;q<3;q++)v+=flatGamma[fg+9*l+3*i+j]*flatGamma[fg+9*q+3*l+q]-flatGamma[fg+9*l+3*i+q]*flatGamma[fg+9*q+3*j+l];
                }
                ricci9[3*i+j]=v;
                R+=giAll[go+3*i+j]*v;
                kk+=mixed[mo+3*i+j]*mixed[mo+3*j+i];
                S+=giAll[go+3*i+j]*stress9[3*i+j];
            }
            for(int i=0;i<3;i++)da3[i]=derivFlat(a,16,c,12,i,sh,st,dx);
            for(int l=0;l<6;l++){
                int i=ADM_I20[l],j=ADM_J20[l];
                double hess=d2Flat(a,16,c,12,i,j,sh,st,dx);
                double k2=0,lieG=0,lieK=0;
                for(int q=0;q<3;q++){
                    hess-=flatGamma[fg+9*q+3*i+j]*da3[q];
                    k2+=k9[3*i+q]*mixed[mo+3*q+j];
                    double dbi=db9[3*i+q],dbj=db9[3*j+q];
                    lieG+=a[off+13+q]*derivFlat(a,16,c,l,q,sh,st,dx)+g9[3*i+q]*dbj+g9[3*q+j]*dbi;
                    lieK+=a[off+13+q]*derivFlat(a,16,c,6+l,q,sh,st,dx)+k9[3*i+q]*dbj+k9[3*q+j]*dbi;
                }
                out[off+l]=-2*alpha*k9[3*i+j]+lieG;
                out[off+6+l]=-hess+alpha*(0.5*(ricci9[3*i+j]+ricci9[3*j+i])+trace*k9[3*i+j]-2*k2-8*Math.PI*(stress9[3*i+j]-0.5*g9[3*i+j]*(S-E)))+lieK;
            }
            out[off+12]=R+trace*trace-kk-16*Math.PI*E;
            for(int i=0;i<3;i++){
                double v=-derivFlat(mixed,10,c,9,i,sh,st,dx)-8*Math.PI*matter[matOff+1+i];
                for(int j=0;j<3;j++){
                    v+=derivFlat(mixed,10,c,3*j+i,j,sh,st,dx);
                    for(int q=0;q<3;q++)v+=flatGamma[fg+9*j+3*j+q]*mixed[mo+3*q+i]-flatGamma[fg+9*q+3*j+i]*mixed[mo+3*j+q];
                }
                out[off+13+i]=v;
            }
            for(int q=0;q<16;q++)if(!Double.isFinite(out[off+q]))throw new ArithmeticException("ADM");
        }
        });
        return out;
    }

    public static double[] bssnRhsFlat(double[] a,double[] matter,int[] sh,int[] st,double[] dx,boolean gauge){
        validateFlatGrid(a,matter,sh,st,dx,18);
        int n=Сетка.size(sh);
        double[] out=new double[n*18];
ПараллельныеВычисления.forBlocks(n,gridBlock(n,64),(lo,hi)->{
            double[] g9=new double[9],gi9=new double[9],a9=new double[9],au9=new double[9],am9=new double[9],s9=new double[9];
        double[] hphi9=new double[9],hAlpha9=new double[9],ric9=new double[9],z9=new double[9];
        double[] dg27=new double[27],g27=new double[27],gl27=new double[27];
        double[] dp3=new double[3],da3=new double[3],dK3=new double[3],dGamma9=new double[9],dMetric54=new double[54];
            for(int c=lo;c<hi;c++){Ядро.cancel();
            int off=c*18,matOff=c*10;
            for(int q=0;q<18;q++)if(!Double.isFinite(a[off+q]))throw new ArithmeticException();
            double alpha=a[off+17],K=a[off+1],phi=a[off],fac=Math.exp(-4*phi),rho=matter[matOff];
            if(!(alpha>0&&fac>0&&Double.isFinite(fac)))throw new ArithmeticException();
            symInto9(a,off+2,g9);invSym9(g9,gi9);symInto9(a,off+8,a9);symInto9(matter,matOff+4,s9);
            for(int k=0;k<3;k++){
                int p=Сетка.neighbor(c,k,1,sh,st),m=Сетка.neighbor(c,k,-1,sh,st);
                double inv2dx=0.5/dx[k];
                dp3[k]=(a[p*18]-a[m*18])*inv2dx;
                da3[k]=(a[p*18+17]-a[m*18+17])*inv2dx;
                dK3[k]=(a[p*18+1]-a[m*18+1])*inv2dx;
                for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];double v=(a[p*18+2+l]-a[m*18+2+l])*inv2dx;dg27[9*k+3*i+j]=v;dg27[9*k+3*j+i]=v;}
            }
            double Asq=0,Str=0;
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                double amv=0,auv=0;
                for(int k=0;k<3;k++){
                    gl27[9*i+3*j+k]=0.5*(dg27[9*j+3*i+k]+dg27[9*k+3*i+j]-dg27[9*i+3*j+k]);
                    amv+=gi9[3*i+k]*a9[3*k+j];
                    for(int l=0;l<3;l++)auv+=gi9[3*i+k]*gi9[3*j+l]*a9[3*k+l];
                }
                am9[3*i+j]=amv;au9[3*i+j]=auv;
                Asq+=a9[3*i+j]*auv;Str+=fac*gi9[3*i+j]*s9[3*i+j];
            }
            for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++){
                double gv=0;for(int l=0;l<3;l++)gv+=gi9[3*i+l]*gl27[9*l+3*j+k];
                g27[9*i+3*j+k]=gv;
            }
            double dot=0,lapPhi=0,gradPhi=0,lapAlpha=0;
            for(int i=0;i<3;i++)for(int j=0;j<3;j++)dot+=gi9[3*i+j]*dp3[i]*da3[j];
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                double hp=d2Flat(a,18,c,0,i,j,sh,st,dx);
                double ha=d2Flat(a,18,c,17,i,j,sh,st,dx)-2*(dp3[i]*da3[j]+dp3[j]*da3[i])+2*g9[3*i+j]*dot;
                for(int k=0;k<3;k++){double gkij=g27[9*k+3*i+j];hp-=gkij*dp3[k];ha-=gkij*da3[k];}
                hphi9[3*i+j]=hp;hAlpha9[3*i+j]=ha;
                lapPhi+=gi9[3*i+j]*hp;gradPhi+=gi9[3*i+j]*dp3[i]*dp3[j];lapAlpha+=fac*gi9[3*i+j]*ha;
            }
            for(int k=0;k<3;k++)for(int l=0;l<3;l++){
                dGamma9[3*k+l]=derivFlat(a,18,c,14+k,l,sh,st,dx);
                for(int q=0;q<6;q++)dMetric54[9*q+3*k+l]=d2Flat(a,18,c,2+q,k,l,sh,st,dx);
            }
            double tr=0;
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                double r=0;
                for(int k=0;k<3;k++){
                    r+=0.5*(g9[3*k+i]*dGamma9[3*k+j]+g9[3*k+j]*dGamma9[3*k+i])+a[off+14+k]*0.5*(gl27[9*i+3*j+k]+gl27[9*j+3*i+k]);
                    for(int l=0;l<3;l++){
                        double gkl=gi9[3*k+l];
                        r-=0.5*gkl*dMetric54[9*SYM_3X3[3*i+j]+3*k+l];
                        for(int m=0;m<3;m++)r+=gkl*(g27[9*m+3*k+i]*gl27[9*j+3*m+l]+g27[9*m+3*k+j]*gl27[9*i+3*m+l]+g27[9*m+3*i+l]*gl27[9*m+3*k+j]);
                    }
                }
                double ric=r-2*hphi9[3*i+j]-2*g9[3*i+j]*lapPhi+4*dp3[i]*dp3[j]-4*g9[3*i+j]*gradPhi;
                ric9[3*i+j]=ric;
                double zv=-hAlpha9[3*i+j]+alpha*(ric-8*Math.PI*s9[3*i+j]);
                z9[3*i+j]=zv;tr+=gi9[3*i+j]*zv;
            }
            out[off]=-alpha*K/6;
            out[off+1]=-lapAlpha+alpha*(Asq+K*K/3+4*Math.PI*(rho+Str));
            for(int k=0;k<6;k++){
                int i=ADM_I20[k],j=ADM_J20[k];
                double a2=0;for(int l=0;l<3;l++)a2+=a9[3*i+l]*am9[3*l+j];
                out[off+2+k]=-2*alpha*a9[3*i+j];
                out[off+8+k]=fac*(0.5*(z9[3*i+j]+z9[3*j+i])-g9[3*i+j]*tr/3)+alpha*(K*a9[3*i+j]-2*a2);
            }
            for(int i=0;i<3;i++){
                double v=0;
                for(int j=0;j<3;j++){
                    v+=-2*au9[3*i+j]*da3[j]+2*alpha*(-2.0/3*gi9[3*i+j]*dK3[j]+6*au9[3*i+j]*dp3[j]-8*Math.PI*gi9[3*i+j]*matter[matOff+1+j]);
                    for(int k=0;k<3;k++)v+=2*alpha*g27[9*i+3*j+k]*au9[3*j+k];
                }
                out[off+14+i]=v;
            }
            out[off+17]=gauge?-2*alpha*K:0;
            for(int q=0;q<18;q++)if(!Double.isFinite(out[off+q]))throw new ArithmeticException("BSSN");
        }
        });
        return out;
    }

    private static double[] flatten(double[][] rows,int cols){
        double[] flat=new double[Math.multiplyExact(rows.length,cols)];
        for(int i=0;i<rows.length;i++)System.arraycopy(rows[i],0,flat,i*cols,cols);
        return flat;
    }

    private static double[][] unflatten(double[] flat,int rows,int cols){
        double[][] out=new double[rows][cols];
        for(int i=0;i<rows;i++)System.arraycopy(flat,i*cols,out[i],0,cols);
        return out;
    }
    public static double admDerivative20(double[][] a,int c,int column,int axis,int[] sh,int[] st,double[] dx){return (a[Сетка.neighbor(c,axis,1,sh,st)][column]-a[Сетка.neighbor(c,axis,-1,sh,st)][column])/(2*dx[axis]);}
    public static double[][] bssnSym20(double[] a,int start){double[][] g=new double[3][3];for(int k=0;k<6;k++)g[ADM_I20[k]][ADM_J20[k]]=g[ADM_J20[k]][ADM_I20[k]]=a[start+k];return g;}
    public static void bssnProject20(double[][] a){for(double[] row:a){for(double v:row)if(!Double.isFinite(v))throw new ArithmeticException("BSSN");if(!(row[17]>0))throw new ArithmeticException("Lapse");double[][] g=bssnSym20(row,2),A=bssnSym20(row,8),gi=inverse(g);double tr=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++)tr+=gi[i][j]*A[i][j];double f=Math.pow(det(g),-1.0/3);for(int k=0;k<6;k++){row[k+8]=f*(row[k+8]-row[k+2]*tr/3);row[k+2]*=f;}}}
    public static double bssnD220(double[][] a,int c,int col,int i,int j,int[] sh,int[] st,double[] dx){int p=Сетка.neighbor(c,i,1,sh,st),m=Сетка.neighbor(c,i,-1,sh,st);if(i==j)return (a[p][col]-2*a[c][col]+a[m][col])/(dx[i]*dx[i]);return (admDerivative20(a,p,col,j,sh,st,dx)-admDerivative20(a,m,col,j,sh,st,dx))/(2*dx[i]);}
    public static int symCol20(int i,int j){if(i==j)return i;if(i+j==1)return 3;if(i+j==2)return 4;return 5;}
    public static double[][] z4Rhs21(double[][] a,int[] sh,int[] st,double[] dx,double damp){double[][] r=new double[a.length][4];for(int c=0;c<a.length;c++){r[c][0]=-damp*a[c][0];for(int j=0;j<3;j++){r[c][0]+=admDerivative20(a,c,j+1,j,sh,st,dx);r[c][j+1]=admDerivative20(a,c,0,j,sh,st,dx)-damp*a[c][j+1];}}return r;}
public static double[][] admRhs(double[][] a,double[][] matter,int[] sh,int[] st,double[] dx){validateGrid(a,matter,sh,st,dx,16);return unflatten(admRhsFlat(flatten(a,16),flatten(matter,10),sh,st,dx),a.length,16);}
private static void validateGrid(double[][] a,double[][] matter,int[] sh,int[] st,double[] dx,int cols){if(sh.length!=3||st.length!=3||dx.length!=3||Сетка.size(sh)!=a.length||matter.length!=a.length||!java.util.Arrays.equals(st,Сетка.stride(sh)))throw new IllegalArgumentException("Grid");for(double q:dx)if(!(q>0&&Double.isFinite(q)))throw new IllegalArgumentException();for(int i=0;i<a.length;i++){if(a[i].length!=cols||matter[i].length!=10)throw new IllegalArgumentException("State shape");for(double v:matter[i])if(!Double.isFinite(v))throw new IllegalArgumentException("Matter");}}
    public static double[][] bssnRhs(double[][] a,double[][] matter,int[] sh,int[] st,double[] dx,boolean gauge){validateGrid(a,matter,sh,st,dx,18);return unflatten(bssnRhsFlat(flatten(a,18),flatten(matter,10),sh,st,dx,gauge),a.length,18);}
    public static double[][] shiftRhs(double[][] a,double[][] matter,int[] sh,int[] st,double[] dx,double eta){validateGrid(a,matter,sh,st,dx,24);double[][] b=new double[a.length][18];for(int i=0;i<a.length;i++)System.arraycopy(a[i],0,b[i],0,18);double[][] base=bssnRhs(b,matter,sh,st,dx,true),out=new double[a.length][24];for(int c=0;c<a.length;c++){System.arraycopy(base[c],0,out[c],0,18);double[][] dg=new double[3][3],g=bssnSym20(a[c],2),A=bssnSym20(a[c],8),gi=inverse(g);double div=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++){dg[i][j]=admDerivative20(a,c,18+j,i,sh,st,dx);if(i==j)div+=dg[i][j];}for(int col=0;col<18;col++)for(int k=0;k<3;k++)out[c][col]+=a[c][18+k]*admDerivative20(a,c,col,k,sh,st,dx);out[c][0]+=div/6;for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];out[c][2+l]-=2*g[i][j]*div/3;out[c][8+l]-=2*A[i][j]*div/3;for(int k=0;k<3;k++){out[c][2+l]+=g[k][j]*dg[i][k]+g[i][k]*dg[j][k];out[c][8+l]+=A[k][j]*dg[i][k]+A[i][k]*dg[j][k];}}for(int i=0;i<3;i++){out[c][14+i]+=2*a[c][14+i]*div/3;for(int j=0;j<3;j++){out[c][14+i]-=a[c][14+j]*dg[j][i];for(int k=0;k<3;k++)out[c][14+i]+=gi[j][k]*bssnD220(a,c,18+i,j,k,sh,st,dx)+gi[i][j]*bssnD220(a,c,18+k,j,k,sh,st,dx)/3;}out[c][18+i]=.75*a[c][21+i];out[c][21+i]=out[c][14+i]-eta*a[c][21+i];}}return out;}
    public static double[][] z4Rhs(double[][] a,double[][] matter,int[] sh,int[] st,double[] dx,double k1,double k2){validateGrid(a,matter,sh,st,dx,20);int n=a.length;double[][] adm=new double[n][16];for(int c=0;c<n;c++){System.arraycopy(a[c],0,adm[c],0,16);for(double v:a[c])if(!Double.isFinite(v))throw new IllegalArgumentException();}double[][] base=admRhs(adm,matter,sh,st,dx);double[][] out=new double[n][20];for(int c=0;c<n;c++){double[][] g=bssnSym20(a[c],0),gi=inverse(g),K=bssnSym20(a[c],6),dZ=new double[3][3];double[][][] dg=new double[3][3][3];for(int d=0;d<3;d++)for(int l=0;l<6;l++)dg[d][ADM_I20[l]][ADM_J20[l]]=dg[d][ADM_J20[l]][ADM_I20[l]]=admDerivative20(a,c,l,d,sh,st,dx);double trace=0,divZ=0,zDa=0,alpha=a[c][12],theta=a[c][16];for(int i=0;i<3;i++)for(int j=0;j<3;j++){trace+=gi[i][j]*K[i][j];dZ[i][j]=admDerivative20(a,c,17+j,i,sh,st,dx);for(int l=0;l<3;l++)for(int q=0;q<3;q++)dZ[i][j]-=.5*gi[l][q]*(dg[i][q][j]+dg[j][q][i]-dg[q][i][j])*a[c][17+l];divZ+=gi[i][j]*dZ[i][j];zDa+=gi[i][j]*a[c][17+j]*admDerivative20(a,c,12,i,sh,st,dx);}for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];out[c][l]=base[c][l];out[c][6+l]=base[c][6+l]+alpha*(dZ[i][j]+dZ[j][i]-2*theta*K[i][j]-k1*(1+k2)*theta*g[i][j]);}out[c][12]=-2*alpha*(trace-2*theta);out[c][16]=.5*alpha*(base[c][12]+2*divZ-2*theta*trace-2*zDa/alpha-2*k1*(2+k2)*theta);for(int i=0;i<3;i++){out[c][12]+=a[c][13+i]*admDerivative20(a,c,12,i,sh,st,dx);out[c][16]+=a[c][13+i]*admDerivative20(a,c,16,i,sh,st,dx);double f=base[c][13+i]+admDerivative20(a,c,16,i,sh,st,dx)-theta*admDerivative20(a,c,12,i,sh,st,dx)/alpha-k1*a[c][17+i];for(int j=0;j<3;j++)for(int l=0;l<3;l++)f-=2*K[i][l]*gi[l][j]*a[c][17+j];out[c][17+i]=alpha*f;for(int j=0;j<3;j++)out[c][17+i]+=a[c][13+j]*admDerivative20(a,c,17+i,j,sh,st,dx)+a[c][17+j]*admDerivative20(a,c,13+j,i,sh,st,dx);}for(double q:out[c])if(!Double.isFinite(q))throw new ArithmeticException("Z4");}return out;}
    private static double[] mul3(double[][] a,double[] b){double[] c=new double[3];for(int i=0;i<3;i++)for(int j=0;j<3;j++)c[i]+=a[i][j]*b[j];return c;}
    private static double[] recoverFluid(double[] u,double volume,double[][] gi,double gamma){
        double d=u[18]/volume,e=u[22]/volume;
        double[] s={u[19]/volume,u[20]/volume,u[21]/volume},su=mul3(gi,s);
        double ss=Ядро.dot(s,su);
        if(!(d>0&&ss>=0&&e>Math.hypot(d,Math.sqrt(ss))&&Double.isFinite(e)))throw new ArithmeticException("Nonphysical GRHD");
        double q=Math.sqrt(ss),lo=0,hi=(gamma-1)*e;
        for(int i=0;i<85;i++){double p=(lo+hi)/2,v=q/(e+p),w=1/Math.sqrt((1-v)*(1+v)),rho=d/w,f=(rho+gamma*p/(gamma-1))*w*w-e-p;if(f>0)hi=p;else lo=p;}
        double p=(lo+hi)/2,v=q/(e+p);return new double[]{d*Math.sqrt((1-v)*(1+v)),su[0]/(e+p),su[1]/(e+p),su[2]/(e+p),p};
    }
    private static double[][] physicalMetric(double[] row){double[][] g=bssnSym20(row,2);double f=Math.exp(4*row[0]);for(int i=0;i<3;i++)for(int j=0;j<3;j++)g[i][j]*=f;return g;}
    private static void fluidGamma(double gamma){if(!(gamma>1&&gamma<=2&&Double.isFinite(gamma)))throw new IllegalArgumentException("Gamma");}
    public static double[][] coupledInitial(double[][] geom,double[][] prim,double gamma){
        fluidGamma(gamma);if(geom.length!=prim.length||geom.length==0)throw new IllegalArgumentException();double[][] a=new double[geom.length][23];
        for(int c=0;c<a.length;c++){if(geom[c].length!=18||prim[c].length!=5)throw new IllegalArgumentException();System.arraycopy(geom[c],0,a[c],0,18);}
        bssnProject20(a);
        for(int c=0;c<a.length;c++){double[][] g=physicalMetric(a[c]);inverse(g);double vol=Math.sqrt(det(g));double rho=prim[c][0],p=prim[c][4];double[] v={prim[c][1],prim[c][2],prim[c][3]},vl=mul3(g,v);double v2=Ядро.dot(v,vl);if(!(rho>0&&p>0&&v2>=0&&v2<1&&Double.isFinite(rho+p)))throw new IllegalArgumentException("Primitive state");double w2=1/(1-v2),h=(rho+gamma*p/(gamma-1))*w2;a[c][18]=vol*rho*Math.sqrt(w2);for(int j=0;j<3;j++)a[c][19+j]=vol*h*vl[j];a[c][22]=vol*(h-p);for(double z:a[c])if(!Double.isFinite(z))throw new ArithmeticException();}return a;
    }
    public static double[][] coupledPrimitive(double[][] state,double gamma){fluidGamma(gamma);double[][] out=new double[state.length][5];for(int c=0;c<state.length;c++){if(state[c].length!=23)throw new IllegalArgumentException();double[][] g=physicalMetric(state[c]);out[c]=recoverFluid(state[c],Math.sqrt(det(g)),inverse(g),gamma);}return out;}
    private static double[][] coupledRhs(double[][] a,int[] sh,int[] st,double[] dx,double gamma,boolean gauge,double dt){
        int n=a.length;double[][] geom=new double[n][18],matter=new double[n][10],out=new double[n][23],primitive=coupledPrimitive(a,gamma);double[][][] g=new double[n][][],gi=new double[n][][],stress=new double[n][3][3],flux=new double[3][n][5];double[][] momentum=new double[n][3],speeds=new double[n][3];double[] vol=new double[n];
        for(int c=0;c<n;c++){System.arraycopy(a[c],0,geom[c],0,18);double alpha=a[c][17];if(!(alpha>0&&Double.isFinite(alpha)))throw new ArithmeticException();g[c]=physicalMetric(a[c]);gi[c]=inverse(g[c]);vol[c]=Math.sqrt(det(g[c]));double[] p=primitive[c],v={p[1],p[2],p[3]},vl=mul3(g[c],v);double h=(p[0]+gamma*p[4]/(gamma-1))/(1-Ядро.dot(v,vl));matter[c][0]=h-p[4];for(int i=0;i<3;i++){matter[c][1+i]=h*vl[i];momentum[c][i]=h*v[i];speeds[c][i]=alpha*Math.sqrt(gi[c][i][i]);for(int j=0;j<3;j++)stress[c][i][j]=h*v[i]*v[j]+p[4]*gi[c][i][j];flux[i][c][0]=alpha*v[i]*a[c][18];for(int j=0;j<3;j++)flux[i][c][1+j]=alpha*(v[i]*a[c][19+j]+(i==j?vol[c]*p[4]:0));flux[i][c][4]=alpha*vol[c]*momentum[c][i];}for(int k=0;k<6;k++){int i=ADM_I20[k],j=ADM_J20[k];matter[c][4+k]=h*vl[i]*vl[j]+p[4]*g[c][i][j];}double cfl=0;for(int k=0;k<3;k++)cfl+=speeds[c][k]/dx[k];if(Math.abs(dt)*cfl>.35)throw new IllegalArgumentException("Coupled GRHD CFL");}
        double[][] gr=bssnRhs(geom,matter,sh,st,dx,gauge);
        for(int c=0;c<n;c++){System.arraycopy(gr[c],0,out[c],0,18);double alpha=a[c][17],factor=Math.exp(4*a[c][0]),K=a[c][1];double[][] k=bssnSym20(a[c],8);for(int i=0;i<3;i++)for(int j=0;j<3;j++)k[i][j]=factor*k[i][j]+g[c][i][j]*K/3;
            for(int axis=0;axis<3;axis++){int next=Сетка.neighbor(c,axis,1,sh,st),prev=Сетка.neighbor(c,axis,-1,sh,st);double sr=Math.max(speeds[c][axis],speeds[next][axis]),sl=Math.max(speeds[c][axis],speeds[prev][axis]);for(int j=0;j<5;j++){double fr=.5*(flux[axis][c][j]+flux[axis][next][j]-sr*(a[next][18+j]-a[c][18+j]));double fl=.5*(flux[axis][prev][j]+flux[axis][c][j]-sl*(a[c][18+j]-a[prev][18+j]));out[c][18+j]-=(fr-fl)/dx[axis];}
                double da=(a[next][17]-a[prev][17])/(2*dx[axis]),metricSource=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++)metricSource+=stress[c][i][j]*(g[next][i][j]-g[prev][i][j])/(2*dx[axis]);out[c][19+axis]+=vol[c]*(.5*alpha*metricSource-matter[c][0]*da);out[c][22]-=vol[c]*momentum[c][axis]*da;}
            double e=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++)e+=stress[c][i][j]*k[i][j];out[c][22]+=alpha*vol[c]*e;for(double z:out[c])if(!Double.isFinite(z))throw new ArithmeticException();}
        return out;
    }
    public static double[][] coupledEvolve(double[][] initial,int[] sh,double[] dx,double gamma,boolean gauge,double dt,int steps){
        fluidGamma(gamma);if(sh.length!=3||dx.length!=3||Сетка.size(sh)!=initial.length||!(dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException();for(double h:dx)if(!(h>0&&Double.isFinite(h)))throw new IllegalArgumentException();int[] st=Сетка.stride(sh);double[][] a=new double[initial.length][];for(int i=0;i<a.length;i++){if(initial[i].length!=23)throw new IllegalArgumentException();a[i]=initial[i].clone();}bssnProject20(a);coupledPrimitive(a,gamma);for(int it=0;it<steps;it++){Ядро.cancel();double[][] f=coupledRhs(a,sh,st,dx,gamma,gauge,dt),b=new double[a.length][23];for(int i=0;i<a.length;i++)for(int j=0;j<23;j++)b[i][j]=a[i][j]+dt*f[i][j];bssnProject20(b);double[][] h=coupledRhs(b,sh,st,dx,gamma,gauge,dt);for(int i=0;i<a.length;i++)for(int j=0;j<23;j++)a[i][j]=.5*(a[i][j]+b[i][j]+dt*h[i][j]);bssnProject20(a);coupledPrimitive(a,gamma);}return a;
    }

    private static double det9(double[] g){return g[0]*(g[4]*g[8]-g[5]*g[7])-g[1]*(g[3]*g[8]-g[5]*g[6])+g[2]*(g[3]*g[7]-g[4]*g[6]);}
    private static void mul3Flat(double[] a9,double[] b,int bOff,double[] c){for(int i=0;i<3;i++)c[i]=a9[3*i]*b[bOff]+a9[3*i+1]*b[bOff+1]+a9[3*i+2]*b[bOff+2];}
    public static void bssnProjectFlat(double[] a,int n,int stride){
        double[] g=new double[9],A=new double[9],gi=new double[9];
        for(int c=0;c<n;c++){
            int off=c*stride;
            for(int q=0;q<18;q++)if(!Double.isFinite(a[off+q]))throw new ArithmeticException("BSSN");
            if(!(a[off+17]>0))throw new ArithmeticException("Lapse");
            symInto9(a,off+2,g);symInto9(a,off+8,A);invSym9(g,gi);
            double tr=0;for(int i=0;i<9;i++)tr+=gi[i]*A[i];
            double f=Math.pow(det9(g),-1.0/3);
            for(int k=0;k<6;k++){a[off+k+8]=f*(a[off+k+8]-a[off+k+2]*tr/3);a[off+k+2]*=f;}
        }
    }
    public static double[] shiftRhsFlat(double[] a,double[] matter,int[] sh,int[] st,double[] dx,double eta){
        int n=Сетка.size(sh);validateFlatGrid(a,matter,sh,st,dx,24);
        double[] geom=new double[n*18];for(int c=0;c<n;c++)System.arraycopy(a,c*24,geom,c*18,18);
        double[] base=bssnRhsFlat(geom,matter,sh,st,dx,true),out=new double[n*24];
        double[] g9=new double[9],a9=new double[9],gi9=new double[9],dg9=new double[9];
        for(int c=0;c<n;c++){
            int o24=c*24,o18=c*18;System.arraycopy(base,o18,out,o24,18);
            symInto9(a,o24+2,g9);symInto9(a,o24+8,a9);invSym9(g9,gi9);
            double div=0;for(int i=0;i<3;i++)for(int j=0;j<3;j++){double d=derivFlat(a,24,c,18+j,i,sh,st,dx);dg9[3*i+j]=d;if(i==j)div+=d;}
            for(int col=0;col<18;col++)for(int k=0;k<3;k++)out[o24+col]+=a[o24+18+k]*derivFlat(a,24,c,col,k,sh,st,dx);
            out[o24]+=div/6;
            for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];out[o24+2+l]-=2*g9[3*i+j]*div/3;out[o24+8+l]-=2*a9[3*i+j]*div/3;for(int k=0;k<3;k++){out[o24+2+l]+=g9[3*k+j]*dg9[3*i+k]+g9[3*i+k]*dg9[3*j+k];out[o24+8+l]+=a9[3*k+j]*dg9[3*i+k]+a9[3*i+k]*dg9[3*j+k];}}
            for(int i=0;i<3;i++){
                out[o24+14+i]+=2*a[o24+14+i]*div/3;
                for(int j=0;j<3;j++){out[o24+14+i]-=a[o24+14+j]*dg9[3*j+i];for(int k=0;k<3;k++)out[o24+14+i]+=gi9[3*j+k]*d2Flat(a,24,c,18+i,j,k,sh,st,dx)+gi9[3*i+j]*d2Flat(a,24,c,18+k,j,k,sh,st,dx)/3;}
                out[o24+18+i]=.75*a[o24+21+i];out[o24+21+i]=out[o24+14+i]-eta*a[o24+21+i];
            }
        }
        return out;
    }
    public static double[] z4Rhs21Flat(double[] a,int[] sh,int[] st,double[] dx,double damp){
        int n=Сетка.size(sh);double[] r=new double[n*4];
        for(int c=0;c<n;c++){int o=c*4;r[o]=-damp*a[o];for(int j=0;j<3;j++){r[o]+=derivFlat(a,4,c,j+1,j,sh,st,dx);r[o+j+1]=derivFlat(a,4,c,0,j,sh,st,dx)-damp*a[o+j+1];}}
        return r;
    }
    public static double[] z4RhsFlat(double[] a,double[] matter,int[] sh,int[] st,double[] dx,double k1,double k2){
        int n=Сетка.size(sh);validateFlatGrid(a,matter,sh,st,dx,20);
        double[] adm=new double[n*16];
        for(int c=0;c<n;c++){System.arraycopy(a,c*20,adm,c*16,16);for(int q=0;q<20;q++)if(!Double.isFinite(a[c*20+q]))throw new IllegalArgumentException();}
        double[] base=admRhsFlat(adm,matter,sh,st,dx),out=new double[n*20];
        double[] g9=new double[9],gi9=new double[9],k9=new double[9],dZ9=new double[9],dg27=new double[27];
        for(int c=0;c<n;c++){
            int o20=c*20,o16=c*16;symInto9(a,o20,g9);invSym9(g9,gi9);symInto9(a,o20+6,k9);
            for(int d=0;d<3;d++)for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];double v=derivFlat(a,20,c,l,d,sh,st,dx);dg27[9*d+3*i+j]=dg27[9*d+3*j+i]=v;}
            double trace=0,divZ=0,zDa=0,alpha=a[o20+12],theta=a[o20+16];
            for(int i=0;i<3;i++)for(int j=0;j<3;j++){
                trace+=gi9[3*i+j]*k9[3*i+j];double dz=derivFlat(a,20,c,17+j,i,sh,st,dx);
                for(int l=0;l<3;l++)for(int q=0;q<3;q++)dz-=.5*gi9[3*l+q]*(dg27[9*i+3*q+j]+dg27[9*j+3*q+i]-dg27[9*q+3*i+j])*a[o20+17+l];
                dZ9[3*i+j]=dz;divZ+=gi9[3*i+j]*dz;zDa+=gi9[3*i+j]*a[o20+17+j]*derivFlat(a,20,c,12,i,sh,st,dx);
            }
            for(int l=0;l<6;l++){int i=ADM_I20[l],j=ADM_J20[l];out[o20+l]=base[o16+l];out[o20+6+l]=base[o16+6+l]+alpha*(dZ9[3*i+j]+dZ9[3*j+i]-2*theta*k9[3*i+j]-k1*(1+k2)*theta*g9[3*i+j]);}
            out[o20+12]=-2*alpha*(trace-2*theta);
            out[o20+16]=.5*alpha*(base[o16+12]+2*divZ-2*theta*trace-2*zDa/alpha-2*k1*(2+k2)*theta);
            for(int i=0;i<3;i++){
                out[o20+12]+=a[o20+13+i]*derivFlat(a,20,c,12,i,sh,st,dx);
                out[o20+16]+=a[o20+13+i]*derivFlat(a,20,c,16,i,sh,st,dx);
                double f=base[o16+13+i]+derivFlat(a,20,c,16,i,sh,st,dx)-theta*derivFlat(a,20,c,12,i,sh,st,dx)/alpha-k1*a[o20+17+i];
                for(int j=0;j<3;j++)for(int l=0;l<3;l++)f-=2*k9[3*i+l]*gi9[3*l+j]*a[o20+17+j];
                out[o20+17+i]=alpha*f;
                for(int j=0;j<3;j++)out[o20+17+i]+=a[o20+13+j]*derivFlat(a,20,c,17+i,j,sh,st,dx)+a[o20+17+j]*derivFlat(a,20,c,13+j,i,sh,st,dx);
            }
            for(int q=0;q<20;q++)if(!Double.isFinite(out[o20+q]))throw new ArithmeticException("Z4");
        }
        return out;
    }
    private static void physicalMetricFlat(double[] a,int off,double[] g9){symInto9(a,off+2,g9);double f=Math.exp(4*a[off]);for(int i=0;i<9;i++)g9[i]*=f;}
    private static void recoverFluidFlat(double[] u,int off,double volume,double[] gi9,double gamma,double[] out,int outOff,double[] sTmp,double[] suTmp){
        double d=u[off+18]/volume,e=u[off+22]/volume;
        sTmp[0]=u[off+19]/volume;sTmp[1]=u[off+20]/volume;sTmp[2]=u[off+21]/volume;
        mul3Flat(gi9,sTmp,0,suTmp);
        double ss=sTmp[0]*suTmp[0]+sTmp[1]*suTmp[1]+sTmp[2]*suTmp[2];
        if(!(d>0&&ss>=0&&e>Math.hypot(d,Math.sqrt(ss))&&Double.isFinite(e)))throw new ArithmeticException("Nonphysical GRHD");
        double q=Math.sqrt(ss),lo=0,hi=(gamma-1)*e;
        for(int i=0;i<85;i++){double p=(lo+hi)/2,v=q/(e+p),w=1/Math.sqrt((1-v)*(1+v)),rho=d/w,f=(rho+gamma*p/(gamma-1))*w*w-e-p;if(f>0)hi=p;else lo=p;}
        double p=(lo+hi)/2,v=q/(e+p);
        out[outOff]=d*Math.sqrt((1-v)*(1+v));out[outOff+1]=suTmp[0]/(e+p);out[outOff+2]=suTmp[1]/(e+p);out[outOff+3]=suTmp[2]/(e+p);out[outOff+4]=p;
    }
    public static double[] coupledInitialFlat(double[] geom,double[] prim,int n,double gamma){
        fluidGamma(gamma);if(n==0||geom.length!=Math.multiplyExact(n,18)||prim.length!=Math.multiplyExact(n,5))throw new IllegalArgumentException();
        double[] a=new double[Math.multiplyExact(n,23)];
        for(int c=0;c<n;c++)System.arraycopy(geom,c*18,a,c*23,18);
        bssnProjectFlat(a,n,23);
        double[] g9=new double[9],gi9=new double[9],vl=new double[3];
        for(int c=0;c<n;c++){
            int o=c*23,po=c*5;physicalMetricFlat(a,o,g9);invSym9(g9,gi9);double vol=Math.sqrt(det9(g9));
            double rho=prim[po],p=prim[po+4];mul3Flat(g9,prim,po+1,vl);
            double v2=prim[po+1]*vl[0]+prim[po+2]*vl[1]+prim[po+3]*vl[2];
            if(!(rho>0&&p>0&&v2>=0&&v2<1&&Double.isFinite(rho+p)))throw new IllegalArgumentException("Primitive state");
            double w2=1/(1-v2),h=(rho+gamma*p/(gamma-1))*w2;
            a[o+18]=vol*rho*Math.sqrt(w2);for(int j=0;j<3;j++)a[o+19+j]=vol*h*vl[j];a[o+22]=vol*(h-p);
            for(int q=0;q<23;q++)if(!Double.isFinite(a[o+q]))throw new ArithmeticException();
        }
        return a;
    }
    public static double[] coupledPrimitiveFlat(double[] state,int n,double gamma){
        fluidGamma(gamma);if(state.length!=Math.multiplyExact(n,23))throw new IllegalArgumentException();
        double[] out=new double[Math.multiplyExact(n,5)],g9=new double[9],gi9=new double[9],sTmp=new double[3],suTmp=new double[3];
        for(int c=0;c<n;c++){physicalMetricFlat(state,c*23,g9);invSym9(g9,gi9);recoverFluidFlat(state,c*23,Math.sqrt(det9(g9)),gi9,gamma,out,c*5,sTmp,suTmp);}
        return out;
    }
    private static double[] coupledRhsFlat(double[] a,int n,int[] sh,int[] st,double[] dx,double gamma,boolean gauge,double dt){
        double[] geom=new double[n*18],matter=new double[n*10],out=new double[n*23],primitive=coupledPrimitiveFlat(a,n,gamma);
        double[] g=new double[n*9],gi=new double[n*9],stress=new double[n*9],flux=new double[3*n*5],momentum=new double[n*3],speeds=new double[n*3],vol=new double[n],vl=new double[3],k9=new double[9],gTmp=new double[9],giTmp=new double[9];
        for(int c=0;c<n;c++){
            int o=c*23,mo=c*10,po=c*5,gOff=c*9;
            System.arraycopy(a,o,geom,c*18,18);
            double alpha=a[o+17];if(!(alpha>0&&Double.isFinite(alpha)))throw new ArithmeticException();
            physicalMetricFlat(a,o,gTmp);invSym9(gTmp,giTmp);
            System.arraycopy(gTmp,0,g,gOff,9);System.arraycopy(giTmp,0,gi,gOff,9);
            vol[c]=Math.sqrt(det9(gTmp));
            mul3Flat(gTmp,primitive,po+1,vl);
            double vdot=primitive[po+1]*vl[0]+primitive[po+2]*vl[1]+primitive[po+3]*vl[2];
            double h=(primitive[po]+gamma*primitive[po+4]/(gamma-1))/(1-vdot);
            matter[mo]=h-primitive[po+4];
            for(int i=0;i<3;i++){
                double vi=primitive[po+1+i];matter[mo+1+i]=h*vl[i];momentum[c*3+i]=h*vi;
                speeds[c*3+i]=alpha*Math.sqrt(giTmp[3*i+i]);
                for(int j=0;j<3;j++)stress[gOff+3*i+j]=h*vi*primitive[po+1+j]+primitive[po+4]*giTmp[3*i+j];
                int fOff=(i*n+c)*5;
                flux[fOff]=alpha*vi*a[o+18];
                for(int j=0;j<3;j++)flux[fOff+1+j]=alpha*(vi*a[o+19+j]+(i==j?vol[c]*primitive[po+4]:0));
                flux[fOff+4]=alpha*vol[c]*momentum[c*3+i];
            }
            for(int k=0;k<6;k++){int i=ADM_I20[k],j=ADM_J20[k];matter[mo+4+k]=h*vl[i]*vl[j]+primitive[po+4]*gTmp[3*i+j];}
            double cfl=0;for(int k=0;k<3;k++)cfl+=speeds[c*3+k]/dx[k];if(Math.abs(dt)*cfl>.35)throw new IllegalArgumentException("Coupled GRHD CFL");
        }
        double[] gr=bssnRhsFlat(geom,matter,sh,st,dx,gauge);
        for(int c=0;c<n;c++){
            int o=c*23,gOff=c*9;System.arraycopy(gr,c*18,out,o,18);
            double alpha=a[o+17],factor=Math.exp(4*a[o]),K=a[o+1];
            symInto9(a,o+8,k9);
            for(int i=0;i<9;i++)k9[i]=factor*k9[i]+g[gOff+i]*K/3;
            for(int axis=0;axis<3;axis++){
                int next=Сетка.neighbor(c,axis,1,sh,st),prev=Сетка.neighbor(c,axis,-1,sh,st);
                double sr=Math.max(speeds[c*3+axis],speeds[next*3+axis]),sl=Math.max(speeds[c*3+axis],speeds[prev*3+axis]);
                int fcOff=(axis*n+c)*5,fnOff=(axis*n+next)*5,fpOff=(axis*n+prev)*5,no=next*23,po=prev*23;
                for(int j=0;j<5;j++){
                    double fr=.5*(flux[fcOff+j]+flux[fnOff+j]-sr*(a[no+18+j]-a[o+18+j]));
                    double fl=.5*(flux[fpOff+j]+flux[fcOff+j]-sl*(a[o+18+j]-a[po+18+j]));
                    out[o+18+j]-=(fr-fl)/dx[axis];
                }
                double da=(a[no+17]-a[po+17])/(2*dx[axis]),metricSource=0;
                for(int i=0;i<9;i++)metricSource+=stress[gOff+i]*(g[next*9+i]-g[prev*9+i])/(2*dx[axis]);
                out[o+19+axis]+=vol[c]*(.5*alpha*metricSource-matter[c*10]*da);
                out[o+22]-=vol[c]*momentum[c*3+axis]*da;
            }
            double e=0;for(int i=0;i<9;i++)e+=stress[gOff+i]*k9[i];
            out[o+22]+=alpha*vol[c]*e;
            for(int q=0;q<23;q++)if(!Double.isFinite(out[o+q]))throw new ArithmeticException();
        }
        return out;
    }
    public static double[] coupledEvolveFlat(double[] initial,int[] sh,double[] dx,double gamma,boolean gauge,double dt,int steps){
        fluidGamma(gamma);if(sh.length!=3||dx.length!=3)throw new IllegalArgumentException();
        int n=Сетка.size(sh);if(initial.length!=Math.multiplyExact(n,23)||!(dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException();
        for(double h:dx)if(!(h>0&&Double.isFinite(h)))throw new IllegalArgumentException();
        int[] st=Сетка.stride(sh);double[] a=initial.clone(),b=new double[a.length];
        bssnProjectFlat(a,n,23);coupledPrimitiveFlat(a,n,gamma);
        for(int it=0;it<steps;it++){
            Ядро.cancel();
            double[] f=coupledRhsFlat(a,n,sh,st,dx,gamma,gauge,dt);
            for(int i=0;i<a.length;i++)b[i]=a[i]+dt*f[i];
            bssnProjectFlat(b,n,23);
            double[] h=coupledRhsFlat(b,n,sh,st,dx,gamma,gauge,dt);
            for(int i=0;i<a.length;i++)a[i]=.5*(a[i]+b[i]+dt*h[i]);
            bssnProjectFlat(a,n,23);coupledPrimitiveFlat(a,n,gamma);
        }
        return a;
    }
}
