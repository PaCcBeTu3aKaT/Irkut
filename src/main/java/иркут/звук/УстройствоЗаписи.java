package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class УстройствоЗаписи {
    final javax.sound.sampled.Mixer.Info info;
    УстройствоЗаписи(javax.sound.sampled.Mixer.Info info){this.info=info;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return info.getName();}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String описание(){return info.getDescription();}
    public boolean поддерживает(ФорматЗвука f){return javax.sound.sampled.AudioSystem.getMixer(info).isLineSupported(new javax.sound.sampled.DataLine.Info(javax.sound.sampled.TargetDataLine.class,ФорматыЗвука.pcm(f)));}
}
