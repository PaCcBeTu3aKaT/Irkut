package иркут.математика;

import java.util.*;

public final class Топология {
    private Топология() {}
    private static long edge(int a,int b){return ((long)Math.min(a,b)<<32)|(Math.max(a,b)&0xffffffffL);}
    public static int[] числа_бетти(int vertices,int[][] edges,int[][] triangles){
        if(vertices<0||vertices>100_000||edges==null||triangles==null||edges.length>20_000||triangles.length>20_000||(long)edges.length*triangles.length>100_000_000L)throw new IllegalArgumentException("Размер комплекса");
        int[] parent=new int[vertices],size=new int[vertices];for(int i=0;i<vertices;i++){parent[i]=i;size[i]=1;}
        Map<Long,Integer> ids=new HashMap<>();int components=vertices;
        for(int i=0;i<edges.length;i++){int[] e=edges[i];if(e==null||e.length!=2||e[0]<0||e[0]>=vertices||e[1]<0||e[1]>=vertices||e[0]==e[1]||ids.putIfAbsent(edge(e[0],e[1]),i)!=null)throw new IllegalArgumentException("Некорректное ребро");int a=root(parent,e[0]),b=root(parent,e[1]);if(a!=b){if(size[a]<size[b]){int z=a;a=b;b=z;}parent[b]=a;size[a]+=size[b];components--;}}
        BitSet[] pivots=new BitSet[edges.length];Set<String> seen=new HashSet<>();int rank=0;
        for(int[] input:triangles){if(input==null||input.length!=3)throw new IllegalArgumentException("Треугольник");int[] t=input.clone();Arrays.sort(t);if(t[0]<0||t[2]>=vertices||t[0]==t[1]||t[1]==t[2]||!seen.add(Arrays.toString(t)))throw new IllegalArgumentException("Некорректный треугольник");Integer a=ids.get(edge(t[0],t[1])),b=ids.get(edge(t[1],t[2])),c=ids.get(edge(t[0],t[2]));if(a==null||b==null||c==null)throw new IllegalArgumentException("Отсутствует грань");BitSet v=new BitSet(edges.length);v.set(a);v.set(b);v.set(c);while(!v.isEmpty()){int j=v.length()-1;if(pivots[j]==null){pivots[j]=v;rank++;break;}v.xor(pivots[j]);}}
        return new int[]{components,edges.length-vertices+components-rank,triangles.length-rank};
    }
    private static int root(int[] p,int x){while(p[x]!=x){p[x]=p[p[x]];x=p[x];}return x;}
    public static int[] betti(int vertices,int[][] edges,int[][] triangles){return числа_бетти(vertices,edges,triangles);}
    public static long эйлерова_характеристика(int vertices,int edges,int triangles){if(vertices<0||edges<0||triangles<0)throw new IllegalArgumentException("Количество симплексов");return (long)vertices-edges+triangles;}
    public static long eulerCharacteristic(int vertices,int edges,int triangles){return эйлерова_характеристика(vertices,edges,triangles);}
    private static int prime(int p){if(p<2)throw new IllegalArgumentException("Характеристика поля");for(int i=2;i<=p/i;i++)if(p%i==0)throw new IllegalArgumentException("Требуется простое число");return p;}
    private static int mod(long x,int p){return (int)Math.floorMod(x,(long)p);}
    private static int inverse(int a,int p){long x=1,b=a;for(int e=p-2;e>0;e>>>=1){if((e&1)!=0)x=x*b%p;b=b*b%p;}return (int)x;}
    private static String key(int[] a){return Arrays.toString(a);}
    private static int[][] ordered(int[][] simplices){
        Objects.requireNonNull(simplices);int[][] out=new int[simplices.length][];
        for(int i=0;i<out.length;i++){int[] a=Objects.requireNonNull(simplices[i]).clone();Arrays.sort(a);if(a.length==0||a[0]<0)throw new IllegalArgumentException("Симплекс");for(int j=1;j<a.length;j++)if(a[j]==a[j-1])throw new IllegalArgumentException("Повтор вершины");out[i]=a;}
        return out;
    }
    private static int[] face(int[] a,int skip){int[] f=new int[a.length-1];System.arraycopy(a,0,f,0,skip);System.arraycopy(a,skip+1,f,skip,a.length-skip-1);return f;}
    private static int[] reduce(int[][] a,double[] times,int p){
        prime(p);Integer[] order=new Integer[a.length];Map<String,Integer> ids=new HashMap<>();
        for(int i=0;i<a.length;i++){if(!Double.isFinite(times[i])||ids.putIfAbsent(key(a[i]),i)!=null)throw new IllegalArgumentException("Дубликат или неконечная фильтрация");order[i]=i;}
        Arrays.sort(order,Comparator.<Integer>comparingDouble(i->times[i]).thenComparingInt(i->a[i].length).thenComparingInt(i->i));
        int[] index=new int[a.length],pair=new int[a.length];Arrays.fill(pair,-2);for(int i=0;i<a.length;i++)index[order[i]]=i;
        Map<Integer,TreeMap<Integer,Integer>> pivots=new HashMap<>();
        for(int j=0;j<a.length;j++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            int[] simplex=a[order[j]];TreeMap<Integer,Integer> col=new TreeMap<>();
            if(simplex.length>1)for(int k=0;k<simplex.length;k++){Integer f=ids.get(key(face(simplex,k)));if(f==null||index[f]>=j)throw new IllegalArgumentException("Нарушена замкнутость или порядок фильтрации");col.put(index[f],k%2==0?1:p-1);}
            while(!col.isEmpty()){
                int pivot=col.lastKey();TreeMap<Integer,Integer> previous=pivots.get(pivot);
                if(previous==null){int scale=inverse(col.get(pivot),p);col.replaceAll((k,v)->mod((long)v*scale,p));pivots.put(pivot,col);pair[order[pivot]]=order[j];break;}
                int scale=col.get(pivot);for(var e:previous.entrySet()){int k=e.getKey(),v=mod((long)col.getOrDefault(k,0)-(long)scale*e.getValue(),p);if(v==0)col.remove(k);else col.put(k,v);}
            }
            if(col.isEmpty())pair[order[j]]=-1;
        }
        return pair;
    }
    public static int[] числа_бетти(int[][] simplices,int characteristic){int[][] a=ordered(simplices);int[] pair=reduce(a,new double[a.length],characteristic);int max=0;for(int[] s:a)max=Math.max(max,s.length);int[] b=new int[max];for(int i=0;i<a.length;i++)if(pair[i]==-1)b[a[i].length-1]++;return b;}
    public static int[] betti(int[][] simplices,int characteristic){return числа_бетти(simplices,characteristic);}
    public static double[][] персистентные_гомологии(int[][] simplices,double[] filtration,int characteristic){int[][] a=ordered(simplices);Objects.requireNonNull(filtration);if(filtration.length!=a.length)throw new IllegalArgumentException("Размер фильтрации");double[] t=filtration.clone();for(int i=0;i<t.length;i++)if(t[i]==0)t[i]=0;int[] pair=reduce(a,t,characteristic);ArrayList<double[]> result=new ArrayList<>();for(int i=0;i<a.length;i++){if(pair[i]==-1)result.add(new double[]{a[i].length-1,t[i],Double.POSITIVE_INFINITY});else if(pair[i]>=0&&t[pair[i]]>t[i])result.add(new double[]{a[i].length-1,t[i],t[pair[i]]});}result.sort(Comparator.<double[]>comparingDouble(v->v[0]).thenComparingDouble(v->v[1]).thenComparingDouble(v->v[2]));return result.toArray(double[][]::new);}
    public static double[][] persistence(int[][] simplices,double[] filtration,int characteristic){return персистентные_гомологии(simplices,filtration,characteristic);}
    public static long эйлерова_характеристика(int[][] simplices){int[][] a=ordered(simplices);reduce(a,new double[a.length],2);long sum=0;for(int[] s:a)sum+=s.length%2==0?-1:1;return sum;}
    public static long eulerCharacteristic(int[][] simplices){return эйлерова_характеристика(simplices);}
    private static ArrayList<ArrayList<int[]>> levels(int[][] simplices){
        int[][] a=ordered(simplices);ArrayList<ArrayList<int[]>> levels=new ArrayList<>();Map<String,Boolean> seen=new HashMap<>();
        for(int[] simplex:a){if(seen.putIfAbsent(key(simplex),true)!=null)throw new IllegalArgumentException("Дубликат симплекса");while(levels.size()<simplex.length)levels.add(new ArrayList<>());levels.get(simplex.length-1).add(simplex);}
        for(int[] simplex:a)if(simplex.length>1)for(int j=0;j<simplex.length;j++)if(!seen.containsKey(key(face(simplex,j))))throw new IllegalArgumentException("Отсутствует грань");return levels;
    }
    static java.math.BigInteger[] smith(java.math.BigInteger[][] a,int cols){
        int rows=a.length;ArrayList<java.math.BigInteger> diagonal=new ArrayList<>();
        for(int k=0;k<Math.min(rows,cols);k++){
            int r=-1,c=-1;for(int i=k;i<rows&&r<0;i++)for(int j=k;j<cols;j++)if(a[i][j].signum()!=0){r=i;c=j;break;}if(r<0)break;
            var tmp=a[k];a[k]=a[r];a[r]=tmp;swapColumns(a,k,c);
            while(true){
                if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
                boolean restart=false;
                for(int i=k+1;i<rows;i++)if(a[i][k].signum()!=0){var q=a[i][k].divide(a[k][k]);for(int j=k;j<cols;j++)a[i][j]=a[i][j].subtract(q.multiply(a[k][j]));if(a[i][k].signum()!=0){tmp=a[k];a[k]=a[i];a[i]=tmp;restart=true;break;}}
                if(restart)continue;
                for(int j=k+1;j<cols;j++)if(a[k][j].signum()!=0){var q=a[k][j].divide(a[k][k]);for(int i=k;i<rows;i++)a[i][j]=a[i][j].subtract(q.multiply(a[i][k]));if(a[k][j].signum()!=0){swapColumns(a,k,j);restart=true;break;}}
                if(restart)continue;
                int bad=-1;for(int i=k+1;i<rows&&bad<0;i++)for(int j=k+1;j<cols;j++)if(a[i][j].remainder(a[k][k]).signum()!=0){bad=i;break;}
                if(bad<0)break;for(int j=k;j<cols;j++)a[k][j]=a[k][j].add(a[bad][j]);
            }
            diagonal.add(a[k][k].abs());
        }
        return diagonal.toArray(java.math.BigInteger[]::new);
    }
    private static void swapColumns(java.math.BigInteger[][] a,int c,int d){if(c!=d)for(var row:a){var t=row[c];row[c]=row[d];row[d]=t;}}
    public static java.math.BigInteger[][] целочисленные_гомологии(int[][] simplices){
        var levels=levels(simplices);int n=levels.size();if(n==0)return new java.math.BigInteger[0][];java.math.BigInteger[][] diagonals=new java.math.BigInteger[n+1][];diagonals[0]=new java.math.BigInteger[0];diagonals[n]=new java.math.BigInteger[0];
        for(int k=1;k<n;k++){var lower=levels.get(k-1);var upper=levels.get(k);Map<String,Integer> ids=new HashMap<>();for(int i=0;i<lower.size();i++)ids.put(key(lower.get(i)),i);var a=new java.math.BigInteger[lower.size()][upper.size()];for(var row:a)Arrays.fill(row,java.math.BigInteger.ZERO);for(int j=0;j<upper.size();j++)for(int i=0;i<=k;i++)a[ids.get(key(face(upper.get(j),i)))][j]=i%2==0?java.math.BigInteger.ONE:java.math.BigInteger.ONE.negate();diagonals[k]=smith(a,upper.size());}
        var out=new java.math.BigInteger[n][];for(int k=0;k<n;k++){ArrayList<java.math.BigInteger> group=new ArrayList<>();group.add(java.math.BigInteger.valueOf(levels.get(k).size()-diagonals[k].length-diagonals[k+1].length));for(var d:diagonals[k+1])if(d.compareTo(java.math.BigInteger.ONE)>0)group.add(d);out[k]=group.toArray(java.math.BigInteger[]::new);}return out;
    }
    public static java.math.BigInteger[][] integerHomology(int[][] simplices){return целочисленные_гомологии(simplices);}
    public static int[] рациональные_числа_бетти(int[][] simplices){var groups=целочисленные_гомологии(simplices);int[] b=new int[groups.length];for(int i=0;i<b.length;i++)b[i]=groups[i][0].intValueExact();return b;}
    public static int[] rationalBetti(int[][] simplices){return рациональные_числа_бетти(simplices);}
    private static int[][] fromList(иркут.коллекции.Список<?> input){int[][] a=new int[input.размер()][];for(int i=0;i<a.length;i++){if(!(input.получить(i) instanceof иркут.коллекции.Список<?> row))throw new IllegalArgumentException("Симплекс должен быть списком");a[i]=new int[row.размер()];for(int j=0;j<a[i].length;j++){Object v=row.получить(j);if(v instanceof Integer k)a[i][j]=k;else if(v instanceof Long k)a[i][j]=Math.toIntExact(k);else throw new IllegalArgumentException("Номер вершины должен быть целым");}}return a;}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.коллекции.Список<Integer> числа_бетти(иркут.коллекции.Список<?> simplices,int characteristic){var result=new иркут.коллекции.Список<Integer>();for(int x:числа_бетти(fromList(simplices),characteristic))result.добавить(x);return result;}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.коллекции.Список<Integer> betti(иркут.коллекции.Список<?> simplices,int characteristic){return числа_бетти(simplices,characteristic);}
    public static long эйлерова_характеристика(иркут.коллекции.Список<?> simplices){return эйлерова_характеристика(fromList(simplices));}
    public static long eulerCharacteristic(иркут.коллекции.Список<?> simplices){return эйлерова_характеристика(simplices);}
}
