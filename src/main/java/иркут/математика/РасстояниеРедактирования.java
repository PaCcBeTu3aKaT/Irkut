package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class РасстояниеРедактирования {
    private РасстояниеРедактирования() {}

    public static int левенштейн(String a, String b) { int[] x=a.codePoints().toArray(),y=b.codePoints().toArray();if(y.length>x.length){int[] t=x;x=y;y=t;}int[] d=new int[y.length+1];for(int j=0;j<d.length;j++)d[j]=j;for(int i=0;i<x.length;i++){int prev=d[0];d[0]=i+1;for(int j=1;j<d.length;j++){int old=d[j];d[j]=Math.min(Math.min(d[j]+1,d[j-1]+1),prev+(x[i]==y[j-1]?0:1));prev=old;}}return d[y.length]; }
    public static int levenshtein(String a, String b) { return левенштейн(a, b); }
}
