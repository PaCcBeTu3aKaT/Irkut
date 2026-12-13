package иркут.графика.vulkan;
import иркут.рантайм.IrkutMetadata;
/** Свойства устройства, возвращённые Vulkan Loader. Индекс действителен только при неизменном наборе драйверов. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public record УстройствоVulkan(int индекс, int код_типа, int версия_api, int изготовитель, int идентификатор, String название) {
    /** Признак типа устройства Vulkan, а не гарантия наличия физического GPU. */
    public boolean графическое(){return код_типа==1||код_типа==2;}
    public boolean программное(){return код_типа==4;}
    public String версия(){return ((версия_api>>>22)&127)+"."+((версия_api>>>12)&1023)+"."+(версия_api&4095);}
}
