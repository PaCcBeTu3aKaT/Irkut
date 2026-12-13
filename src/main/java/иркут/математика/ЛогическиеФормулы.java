package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЛогическиеФормулы {

    private ЛогическиеФормулы() {}
    private static int[][] parse(String s,int n){if(s.isBlank())return new int[0][];String[] rows=s.split(";",-1);int[][] a=new int[rows.length][];for(int i=0;i<rows.length;i++){if(rows[i].isBlank()){a[i]=new int[0];continue;}String[] terms=rows[i].trim().split("[ ,]+",-1);a[i]=new int[terms.length];for(int j=0;j<terms.length;j++){int l=Integer.parseInt(terms[j]);if(l==0||Math.abs((long)l)>n)throw new IllegalArgumentException("Литерал SAT");a[i][j]=l;}}return a;}
    private static boolean search(int[][] c,int[] x,int[] budget){if(--budget[0]<0)throw new ArithmeticException("Лимит SAT");if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();boolean changed;do{changed=false;for(int[] row:c){boolean ok=false;int count=0,last=0;for(int l:row){int v=x[Math.abs(l)-1];if(v==Integer.signum(l)){ok=true;break;}if(v==0){count++;last=l;}}if(ok)continue;if(count==0)return false;if(count==1){x[Math.abs(last)-1]=Integer.signum(last);changed=true;}}}while(changed);int k=-1;for(int[] row:c){boolean ok=false;int free=-1;for(int l:row){int v=x[Math.abs(l)-1];if(v==Integer.signum(l)){ok=true;break;}if(v==0)free=Math.abs(l)-1;}if(!ok){k=free;break;}}if(k<0)return true;for(int v:new int[]{1,-1}){int[] y=x.clone();y[k]=v;if(search(c,y,budget)){System.arraycopy(y,0,x,0,x.length);return true;}}return false;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String решить_кнф(String cnf, int variables, int maxNodes) {
        if(variables<1||maxNodes<1)throw new IllegalArgumentException("Параметры SAT");int[][] c=parse(cnf,variables);int[] x=new int[variables];if(!search(c,x,new int[]{maxNodes}))return "UNSAT";StringJoiner s=new StringJoiner(",");for(int v:x)s.add(v==1?"1":"0");return s.toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String solveCNF(String cnf, int variables, int maxNodes) { return решить_кнф(cnf, variables, maxNodes); }
    public static boolean проверить_кнф(String cnf, Вектор assignment) {
        int[] x=new int[assignment.size()];for(int i=0;i<x.length;i++){double v=assignment.get(i);if(v!=0&&v!=1)throw new IllegalArgumentException("Булево значение");x[i]=v==1?1:-1;}for(int[] c:parse(cnf,x.length)){boolean ok=false;for(int l:c)if(x[Math.abs(l)-1]==Integer.signum(l))ok=true;if(!ok)return false;}return true;
    }
    public static boolean checkCNF(String cnf, Вектор assignment) { return проверить_кнф(cnf, assignment); }
}
