package иркут.время;

import java.time.Duration;
import java.util.Objects;

public final class Длительность {
    private final Duration duration;
    private Длительность(Duration duration) {this.duration=Objects.requireNonNull(duration);}
    public static Длительность из_миллисекунд(long число) {return new Длительность(Duration.ofMillis(число));}
    public long миллисекунд() {return duration.toMillis();}
    @Override public String toString() {return duration.toString();}
    @Override public boolean equals(Object o) {return o instanceof Длительность d && duration.equals(d.duration);}
    @Override public int hashCode() {return duration.hashCode();}
}
