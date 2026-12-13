package иркут.математика;

import java.util.Arrays;

public final class РазреженнаяМатрица {
    private final int r,c;private final int[] rows,cols;private final double[] data;
    public РазреженнаяМатрица(int строки,int столбцы,int[] указатели,int[] индексы,double[] значения){
        if(строки<=0||столбцы<=0||указатели.length!=(long)строки+1||индексы.length!=значения.length)throw new IllegalArgumentException("Размер CSR");
        r=строки;c=столбцы;rows=указатели.clone();cols=индексы.clone();data=значения.clone();
        if(rows[0]!=0||rows[r]!=data.length)throw new IllegalArgumentException("Указатели CSR");
        for(int i=0;i<r;i++){if(rows[i]<0||rows[i]>rows[i+1]||rows[i+1]>data.length)throw new IllegalArgumentException("Указатели CSR");int prev=-1;for(int j=rows[i];j<rows[i+1];j++){if(cols[j]<=prev||cols[j]>=c||!Double.isFinite(data[j]))throw new IllegalArgumentException("Столбцы CSR должны быть упорядочены, уникальны и допустимы");prev=cols[j];}}
    }
    public int строки(){return r;}public int столбцы(){return c;}public int элементов(){return data.length;}
    public double получить(int i,int j){java.util.Objects.checkIndex(i,r);java.util.Objects.checkIndex(j,c);int p=Arrays.binarySearch(cols,rows[i],rows[i+1],j);return p<0?0:data[p];}
    public double[] умножить(double[] x){if(x.length!=c)throw new IllegalArgumentException("Размер вектора");double[] y=new double[r];multiply(x,y);return y;}
    private void multiply(double[] x,double[] y){for(int i=0;i<r;i++){double sum=0;for(int k=rows[i];k<rows[i+1];k++)sum+=data[k]*x[cols[k]];y[i]=sum;}}
    private static double dot(double[] a,double[] b){double s=0;for(int i=0;i<a.length;i++)s+=a[i]*b[i];if(!Double.isFinite(s))throw new ArithmeticException("Неконечное скалярное произведение");return s;}
    private void multiplyScaled(double[] x,double[] y,double[] scaled){for(int i=0;i<r;i++){double sum=0;for(int k=rows[i];k<rows[i+1];k++)sum=Math.fma(scaled[k],x[cols[k]],sum);y[i]=sum;}}
    private static double[] rescale(double[] x,double b,double a){double q=b/a;for(int i=0;i<x.length;i++){if(!Double.isFinite(x[i]))throw new ArithmeticException("Неконечное решение");double v=x[i]*q;if(x[i]==0){x[i]=0;continue;}if(!Double.isFinite(v)||q<Double.MIN_NORMAL||v==0){v=new java.math.BigDecimal(x[i]).multiply(new java.math.BigDecimal(b)).divide(new java.math.BigDecimal(a),java.math.MathContext.DECIMAL128).doubleValue();}if(!Double.isFinite(v))throw new ArithmeticException("Неконечное решение");x[i]=v;}return x;}
    public double[] сопряжённые_градиенты(double[] b,double точность,int максимум){
        if(r!=c||b.length!=r||!(точность>0&&Double.isFinite(точность))||максимум<=0)throw new IllegalArgumentException("Параметры решения");
        double as=0,bs=0;for(int i=0;i<r;i++)for(int k=rows[i];k<rows[i+1];k++){if(data[k]!=получить(cols[k],i))throw new IllegalArgumentException("Матрица должна быть симметричной");as=Math.max(as,Math.abs(data[k]));}for(double v:b){if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечная правая часть");bs=Math.max(bs,Math.abs(v));}
        double[] x=new double[r];if(bs==0)return x;if(as==0)throw new ArithmeticException("Нулевая матрица");double[] scaled=as==1?data:data.clone();if(as!=1)for(int i=0;i<scaled.length;i++)scaled[i]/=as;double[] rhs=b.clone();for(int i=0;i<r;i++)rhs[i]/=bs;double[] res=rhs.clone(),p=res.clone(),ap=new double[r];double rr=dot(res,res),target=точность*Math.sqrt(rr);
        for(int k=0;k<максимум;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();multiplyScaled(p,ap,scaled);double den=dot(p,ap);if(!(den>0))throw new ArithmeticException("Матрица не положительно определена либо потеряна точность");double alpha=rr/den;for(int i=0;i<r;i++){x[i]+=alpha*p[i];res[i]-=alpha*ap[i];}double next=dot(res,res);if(Math.sqrt(next)<=target){multiplyScaled(x,ap,scaled);for(int i=0;i<r;i++)res[i]=rhs[i]-ap[i];next=dot(res,res);if(Math.sqrt(next)<=target)return rescale(x,bs,as);System.arraycopy(res,0,p,0,r);rr=next;continue;}double beta=next/rr;for(int i=0;i<r;i++)p[i]=res[i]+beta*p[i];rr=next;}
        throw new ArithmeticException("Не достигнута относительная точность");
    }

    public int rows(){return строки();}
    public int cols(){return столбцы();}
    public int nnz(){return элементов();}
    public double get(int i, int j){return получить(i,j);}
    public double[] mul(double[] x){return умножить(x);}
    public double[] cg(double[] b, double точность, int максимум){return сопряжённые_градиенты(b,точность,максимум);}

    int[] rowPointers(){return rows.clone();}
    int[] columnIndices(){return cols.clone();}
    double[] valuesCopy(){return data.clone();}
    double maxAbs(){double m=0;for(double v:data)m=Math.max(m,Math.abs(v));return m;}
    double[] mulDivided(double[] x,double scale,double[] diagonal){if(x.length!=c)throw new IllegalArgumentException("Размер");double[] y=new double[r];for(int i=0;i<r;i++){double sum=0;for(int k=rows[i];k<rows[i+1];k++){int j=cols[k];sum=Math.fma(data[k]/(diagonal==null?scale:diagonal[j]),x[j],sum);}y[i]=sum;}return y;}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static РазреженнаяМатрица из_троек(int r,int c,Матрица entries){
        if(r<1||c<1||entries.cols()!=3)throw new IllegalArgumentException("Размер CSR");
        var rows=new java.util.TreeMap<Long,Double>();var duplicate=new java.util.HashMap<Long,java.math.BigDecimal>();for(int i=0;i<entries.rows();i++){double x=entries.get(i,0),y=entries.get(i,1),v=entries.get(i,2);if(!(x>=0&&x<r&&x==Math.rint(x)&&y>=0&&y<c&&y==Math.rint(y)&&Double.isFinite(v)))throw new IllegalArgumentException("Тройка CSR");long key=(long)(int)x*c+(int)y;Double first=rows.putIfAbsent(key,v);if(first!=null){java.math.BigDecimal sum=duplicate.get(key);if(sum==null)sum=new java.math.BigDecimal(first);duplicate.put(key,sum.add(new java.math.BigDecimal(v)));}}
        duplicate.forEach((key,sum)->rows.put(key,sum.doubleValue()));rows.values().removeIf(x->x==0);int[] ptr=new int[Math.addExact(r,1)],col=new int[rows.size()];double[] values=new double[rows.size()];int k=0,ri=0;for(var e:rows.entrySet()){int row=(int)(e.getKey()/c);while(ri<row)ptr[++ri]=k;col[k]=(int)(e.getKey()%c);values[k++]=e.getValue();}while(ri<r)ptr[++ri]=k;return new РазреженнаяМатрица(r,c,ptr,col,values);
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static РазреженнаяМатрица ofTriplets(int r,int c,Матрица entries){return из_троек(r,c,entries);}

    private static double[] diagonal(РазреженнаяМатрица a){double[] d=new double[a.r];for(int i=0;i<d.length;i++){d[i]=a.get(i,i);if(!(d[i]>0&&Double.isFinite(d[i])))throw new ArithmeticException("AMG: неположительная диагональ");}return d;}
    private static int[] aggregates(РазреженнаяМатрица a){int[] g=new int[a.r];Arrays.fill(g,-1);int groups=0;for(int i=0;i<a.r;i++)if(g[i]<0){int j=-1;double best=0;for(int k=a.rows[i];k<a.rows[i+1];k++){int c=a.cols[k];if(c!=i&&g[c]<0&&Math.abs(a.data[k])>best){best=Math.abs(a.data[k]);j=c;}}g[i]=groups;if(j>=0)g[j]=groups;groups++;}return g;}
    private static РазреженнаяМатрица coarsen(РазреженнаяМатрица a,int[] g,int n){var map=new java.util.TreeMap<Long,Double>();for(int i=0;i<a.r;i++)for(int k=a.rows[i];k<a.rows[i+1];k++){long key=(long)g[i]*n+g[a.cols[k]];map.merge(key,a.data[k],Double::sum);}for(var e:map.entrySet()){long k=e.getKey(),t=(k%n)*n+k/n;if(k<t){double q=.5*e.getValue()+.5*map.getOrDefault(t,0.0);e.setValue(q);if(map.containsKey(t))map.put(t,q);}}int[] ptr=new int[Math.addExact(n,1)],col=new int[map.size()];double[] v=new double[map.size()];int i=0,k=0;for(var e:map.entrySet()){int row=(int)(e.getKey()/n);while(i<row)ptr[++i]=k;col[k]=(int)(e.getKey()%n);v[k++]=e.getValue();}while(i<n)ptr[++i]=k;return new РазреженнаяМатрица(n,n,ptr,col,v);}
    private static void smooth(РазреженнаяМатрица a,double[] d,double w,double[] b,double[] x){double[] q=a.mul(x);for(int i=0;i<x.length;i++)x[i]+=w*(b[i]-q[i])/d[i];}
    private static double[] cycle(java.util.List<РазреженнаяМатрица> levels,java.util.List<int[]> groups,java.util.List<double[]> diagonals,java.util.List<Double> omega,int level,double[] b){РазреженнаяМатрица a=levels.get(level);double[] d=diagonals.get(level),x=new double[b.length];if(level+1==levels.size()){if(b.length<=24){double[][] dense=new double[b.length][b.length];for(int i=0;i<b.length;i++)for(int k=a.rows[i];k<a.rows[i+1];k++)dense[i][a.cols[k]]=a.data[k];return СистемыУравнений.gauss(dense,b.clone());}for(int i=0;i<b.length;i++)x[i]=b[i]/d[i];return x;}
        double w=omega.get(level);for(int k=0;k<2;k++)smooth(a,d,w,b,x);double[] ax=a.mul(x),coarse=new double[levels.get(level+1).r];int[] g=groups.get(level);for(int i=0;i<b.length;i++)coarse[g[i]]+=b[i]-ax[i];double[] correction=cycle(levels,groups,diagonals,omega,level+1,coarse);for(int i=0;i<x.length;i++)x[i]+=correction[g[i]];for(int k=0;k<2;k++)smooth(a,d,w,b,x);return x;}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор многосеточный(Вектор b,int restart,int max,double tol){if(r!=c||b.size()!=r||restart<1||max<1||!(tol>0&&tol<1))throw new IllegalArgumentException("Параметры AMG");double as=maxAbs(),bs=0;for(double v:b.data()){if(!Double.isFinite(v))throw new IllegalArgumentException("Правая часть");bs=Math.max(bs,Math.abs(v));}if(!(as>0))throw new ArithmeticException("Нулевая матрица");for(int i=0;i<r;i++)for(int k=rows[i];k<rows[i+1];k++)if(data[k]!=get(cols[k],i))throw new IllegalArgumentException("Симметричная матрица");if(bs==0)return new Вектор(new double[r]);double[] v=data.clone(),rhs=b.data();for(int k=0;k<v.length;k++)v[k]/=as;for(int i=0;i<r;i++)rhs[i]/=bs;var levels=new java.util.ArrayList<РазреженнаяМатрица>();var groups=new java.util.ArrayList<int[]>();var diagonals=new java.util.ArrayList<double[]>();var omega=new java.util.ArrayList<Double>();РазреженнаяМатрица a=new РазреженнаяМатрица(r,c,rows,cols,v),fine=a;
        while(true){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();levels.add(a);double[] d=diagonal(a);diagonals.add(d);double bound=1;for(int i=0;i<a.r;i++){double sum=0;for(int k=a.rows[i];k<a.rows[i+1];k++)sum+=Math.abs(a.data[k]/d[i]);bound=Math.max(bound,sum);}omega.add(.8/bound);if(a.r<=24)break;int[] g=aggregates(a);int count=0;for(int q:g)count=Math.max(count,q+1);if(count==a.r)break;groups.add(g);a=coarsen(a,g,count);}
        double[] z=МетодGMRES.run(x->fine.mul(cycle(levels,groups,diagonals,omega,0,x)),rhs,restart,max,tol),x=cycle(levels,groups,diagonals,omega,0,z),check=fine.mul(x);double nr=0,nb=0;for(int i=0;i<r;i++){nr=Math.hypot(nr,check[i]-rhs[i]);nb=Math.hypot(nb,rhs[i]);}if(!(nr/nb<=tol))throw new ArithmeticException("AMG: невязка");return new Вектор(rescale(x,bs,as));}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Вектор amg(Вектор b,int restart,int max,double tol){return многосеточный(b,restart,max,tol);}
}
