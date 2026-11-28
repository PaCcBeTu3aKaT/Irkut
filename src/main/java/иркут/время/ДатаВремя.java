package иркут.время;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Objects;

public final class ДатаВремя {
    private final ZonedDateTime value;
    private ДатаВремя(ZonedDateTime value) {this.value=Objects.requireNonNull(value);}
    public static ДатаВремя сейчас() {
        ZoneId selected=ZoneId.systemDefault();
        return new ДатаВремя(ZonedDateTime.ofInstant(Instant.now(),selected));
    }
    public static ДатаВремя из_момента(String время,String зона) {
        return new ДатаВремя(ZonedDateTime.ofInstant(Instant.parse(время),ZoneId.of(зона)));
    }
    public String момент() {return value.toInstant().toString();}
    public String часовой_пояс() {return value.getZone().getId();}
    @Override public String toString() {return value.toString();}
}
