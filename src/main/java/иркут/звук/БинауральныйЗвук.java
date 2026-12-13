package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class БинауральныйЗвук {
    private final НаборHRTF set;private final float[] history;private float[] left,right,oldL,oldR;private int pos,fade,total;
    public БинауральныйЗвук(НаборHRTF set,double az,double el){this.set=java.util.Objects.requireNonNull(set);history=new float[set.длина_фильтра()];left=set.отклик(az,el,true);right=set.отклик(az,el,false);}
    public void направление(double az,double el,int frames){if(frames<0||frames>set.частота())throw new IllegalArgumentException();float[] l=set.отклик(az,el,true),r=set.отклик(az,el,false);if(frames>0){if(fade>0){float t=1-fade/(float)total;for(int i=0;i<left.length;i++){left[i]=oldL[i]*(1-t)+left[i]*t;right[i]=oldR[i]*(1-t)+right[i]*t;}}oldL=left;oldR=right;}else oldL=oldR=null;left=l;right=r;fade=total=frames;}
    public void сбросить(){java.util.Arrays.fill(history,0);pos=fade=0;oldL=oldR=null;}
    public void обработать(float[] mono,int inOffset,float[] stereo,int outOffset,int frames){if(mono==stereo||inOffset<0||outOffset<0||frames<0||(long)inOffset+frames>mono.length||((long)outOffset+frames)*2>stereo.length)throw new IllegalArgumentException();for(int i=0;i<frames;i++){float x=mono[inOffset+i];if(!Float.isFinite(x))throw new IllegalArgumentException("PCM");history[pos]=x;double l=0,r=0;int k=pos;double t=fade>0?1-fade/(double)total:1;for(int j=0;j<history.length;j++){double hl=left[j],hr=right[j];if(fade>0){hl=oldL[j]*(1-t)+hl*t;hr=oldR[j]*(1-t)+hr*t;}l+=history[k]*hl;r+=history[k]*hr;if(--k<0)k=history.length-1;}stereo[(outOffset+i)*2]=(float)l;stereo[(outOffset+i)*2+1]=(float)r;if(++pos==history.length)pos=0;if(fade>0&&--fade==0)oldL=oldR=null;}}
}
