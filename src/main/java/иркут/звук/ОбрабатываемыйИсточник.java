package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ОбрабатываемыйИсточник implements ИсточникЗвука {
    private final ИсточникЗвука source;private final ОбработчикЗвука[] effects;
    public ОбрабатываемыйИсточник(ИсточникЗвука source,ОбработчикЗвука... effects){this(source,java.util.List.of(effects));}
    public ОбрабатываемыйИсточник(ИсточникЗвука source,java.util.List<ОбработчикЗвука> effects){this.source=java.util.Objects.requireNonNull(source);this.effects=effects.toArray(ОбработчикЗвука[]::new);for(var e:this.effects)java.util.Objects.requireNonNull(e);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматЗвука формат(){return source.формат();}public long длина(){return source.длина();}
    public int читать(float[] out,int off,int n)throws java.io.IOException{int k=source.читать(out,off,n);if(k>0){for(var e:effects)e.обработать(out,off,k);int c=формат().каналы();for(int i=off*c;i<(off+k)*c;i++)out[i]=Аудиоданные.clip(out[i]);}return k;}
    public void close()throws java.io.IOException{source.close();}
}
