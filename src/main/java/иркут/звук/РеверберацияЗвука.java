package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class РеверберацияЗвука implements ОбработчикЗвука {
    private final int c;private final double[][][] lines;private final int[] cursor=new int[4],length=new int[4];private final double[] feedback=new double[4];private final double wet;private final double[] a=new double[4];
    public РеверберацияЗвука(ФорматЗвука f,double rt60,double wet){ЗвуковыеЭффекты.finite(rt60,.05,30);ЗвуковыеЭффекты.finite(wet,0,1);c=f.каналы();this.wet=wet;lines=new double[c][4][];double[] ms={29.7,37.1,41.1,43.7};for(int k=0;k<4;k++){length[k]=Math.max(1,(int)Math.round(ms[k]*f.частота()/1000));feedback[k]=Math.pow(10,-3*length[k]/(rt60*f.частота()));for(int j=0;j<c;j++)lines[j][k]=new double[length[k]];}}
    public void сбросить(){for(double[][] ch:lines)for(double[] l:ch)java.util.Arrays.fill(l,0);java.util.Arrays.fill(cursor,0);}
    public void обработать(float[] block,int off,int frames){if(off<0||frames<0||((long)off+frames)*c>block.length)throw new IndexOutOfBoundsException();for(int i=off;i<off+frames;i++){for(int ch=0;ch<c;ch++){double x=block[i*c+ch];if(!Double.isFinite(x))throw new IllegalArgumentException("PCM");for(int k=0;k<4;k++)a[k]=lines[ch][k][cursor[k]];double sum=a[0]+a[1]+a[2]+a[3];for(int k=0;k<4;k++)lines[ch][k][cursor[k]]=.5*x+feedback[k]*(.5*sum-a[k]);block[i*c+ch]=(float)((1-wet)*x+wet*.5*sum);}for(int k=0;k<4;k++)if(++cursor[k]==length[k])cursor[k]=0;}}
}
