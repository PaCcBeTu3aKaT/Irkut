package иркут.звук;
import иркут.рантайм.IrkutMetadata;
import javax.sound.sampled.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class УстройстваЗвука {
    private УстройстваЗвука(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static List<String> устройства(){ArrayList<String> names=new ArrayList<>();for(Mixer.Info m:AudioSystem.getMixerInfo())names.add(m.getName());return List.copyOf(names);}
    public static boolean воспроизведение_доступно(ФорматЗвука f){return AudioSystem.isLineSupported(new DataLine.Info(SourceDataLine.class,ФорматыЗвука.pcm(f)));}
}
