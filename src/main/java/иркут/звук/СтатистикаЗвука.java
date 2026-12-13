package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class СтатистикаЗвука {
    private final long frames,missing;private final int buffered;private final boolean eof;private final String error;
    СтатистикаЗвука(long f,long m,int b,boolean e,String s){frames=f;missing=m;buffered=b;eof=e;error=s;}
    public long кадры(){return frames;} public long недогрузка(){return missing;} public int в_буфере(){return buffered;} public boolean конец(){return eof;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String ошибка(){return error;}
}
