package иркут.звук;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.звук")
public final class ФорматЗвука {
    private final int rate, channels;
    public ФорматЗвука(int rate,int channels){if(rate<8000||rate>192000||channels<1||channels>2)throw new IllegalArgumentException("Частота 8000–192000 Гц, один или два канала");this.rate=rate;this.channels=channels;}
    public int частота(){return rate;} public int каналы(){return channels;}
    public boolean стерео(){return channels==2;}
    public double длительность(int frames){if(frames<0)throw new IllegalArgumentException("Кадры");return frames/(double)rate;}
    public int кадры(double seconds){if(!Double.isFinite(seconds)||seconds<0||seconds*rate>Integer.MAX_VALUE)throw new IllegalArgumentException("Длительность");return (int)Math.round(seconds*rate);}
    @Override public boolean equals(Object o){return o instanceof ФорматЗвука f&&f.rate==rate&&f.channels==channels;}
    @Override public int hashCode(){return 31*rate+channels;}
    @Override public String toString(){return rate+" Гц, каналов: "+channels;}
}
