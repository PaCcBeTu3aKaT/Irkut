package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
@FunctionalInterface public interface ОбработчикЗвука {void обработать(float[] буфер,int смещение,int кадры);}
