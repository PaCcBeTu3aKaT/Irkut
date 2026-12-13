package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ПреобразованияЗвука {
    private ПреобразованияЗвука(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные формат(Аудиоданные a,ФорматЗвука f){if(a.формат().equals(f))return a;int n=f.кадры(a.длительность()),c=f.каналы(),old=a.формат().каналы();float[] out=new float[Аудиоданные.length(f,n)];for(int i=0;i<n;i++){double pos=i*(double)a.формат().частота()/f.частота();int lo=Math.min((int)pos,a.кадры()-1),hi=Math.min(lo+1,a.кадры()-1);double t=pos-Math.floor(pos);for(int j=0;j<c;j++){double x,y;if(old==2&&c==1){x=(a.отсчёт(lo,0)+a.отсчёт(lo,1))*.5;y=(a.отсчёт(hi,0)+a.отсчёт(hi,1))*.5;}else{x=a.отсчёт(lo,old==1?0:j);y=a.отсчёт(hi,old==1?0:j);}out[i*c+j]=Аудиоданные.clip(x+(y-x)*t);}}return Аудиоданные.own(f,out);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные соединить(Аудиоданные a,Аудиоданные b){b=формат(b,a.формат());float[] out=new float[Аудиоданные.length(a.формат(),Math.addExact(a.кадры(),b.кадры()))];System.arraycopy(a.raw(),0,out,0,a.raw().length);System.arraycopy(b.raw(),0,out,a.raw().length,b.raw().length);return Аудиоданные.own(a.формат(),out);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Аудиоданные обратить(Аудиоданные a){float[] out=a.отсчёты();int c=a.формат().каналы();for(int i=0,j=a.кадры()-1;i<j;i++,j--)for(int k=0;k<c;k++){float x=out[i*c+k];out[i*c+k]=out[j*c+k];out[j*c+k]=x;}return Аудиоданные.own(a.формат(),out);}
}
