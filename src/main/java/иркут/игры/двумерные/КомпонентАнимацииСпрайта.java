package иркут.игры.двумерные;

import иркут.анимация.ПроигрывательАнимации;
import иркут.анимация.РежимАнимации;
import иркут.анимация.СпрайтоваяАнимация;
import иркут.графика.Холст;
import иркут.игры.ВремяКадра;
import иркут.игры.Компонент;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Компонент покадровой анимации спрайта поверх {@link СпрайтоваяАнимация}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class КомпонентАнимацииСпрайта extends Компонент {
    private СпрайтоваяАнимация animation;
    private ПроигрывательАнимации player;
    private final Спрайт sprite;

    public КомпонентАнимацииСпрайта(СпрайтоваяАнимация анимация) {
        this(анимация, РежимАнимации.ЦИКЛ);
    }

    public КомпонентАнимацииСпрайта(СпрайтоваяАнимация анимация, РежимАнимации режим) {
        this.animation = Objects.requireNonNull(анимация, "анимация");
        Objects.requireNonNull(режим, "режим");
        if (анимация.количество() == 0) {
            throw new IllegalArgumentException("Анимация не содержит кадров");
        }
        this.player = new ПроигрывательАнимации(Math.max(1e-9, анимация.длительность()), режим);
        this.sprite = new Спрайт(анимация.кадр(0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static КомпонентАнимацииСпрайта из_атласа(
            АтласТекстур атлас,
            double длительность_кадра,
            РежимАнимации режим) {
        Objects.requireNonNull(атлас, "атлас");
        if (атлас.кадров() == 0) {
            throw new IllegalArgumentException("Атлас не содержит кадров");
        }
        СпрайтоваяАнимация anim = СпрайтоваяАнимация.создать();
        for (ОбластьТекстуры r : атлас.кадры()) {
            anim = anim.с_кадром(r.изображение(), длительность_кадра);
        }
        return new КомпонентАнимацииСпрайта(anim, режим);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Спрайт спрайт() { return sprite; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПроигрывательАнимации проигрыватель() { return player; }

    public int текущий_кадр() {
        return animation.индекс(player.время());
    }

    public void запустить() { player.запустить(); }
    public void играть() { player.запустить(); }
    public void пауза() { player.пауза(); }
    public void остановить() { player.остановить(); }
    public void стоп() { player.остановить(); }

    public void скорость(double множитель) {
        player.скорость(множитель);
    }

    public void анимация(СпрайтоваяАнимация новая, РежимАнимации режим) {
        Objects.requireNonNull(новая, "новая");
        Objects.requireNonNull(режим, "режим");
        if (новая.количество() == 0) {
            throw new IllegalArgumentException("Анимация не содержит кадров");
        }
        this.animation = новая;
        this.player = new ПроигрывательАнимации(Math.max(1e-9, новая.длительность()), режим);
        this.sprite.область(ОбластьТекстуры.из_изображения(новая.кадр(0)));
    }

    @Override
    public void при_обновлении(ВремяКадра время) {
        player.обновить(время.дельта());
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_отрисовке(Холст холст) {
        ОбластьТекстуры frame = ОбластьТекстуры.из_изображения(animation.изображение(player.время()));
        sprite.область(frame);
        sprite.рисовать(холст);
    }
}
