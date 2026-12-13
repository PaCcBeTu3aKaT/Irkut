package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Детерминированный координатный шум и пороговое заполнение плиточных областей. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ГенераторКарт {
    private final long seed;
    public ГенераторКарт(long зерно){seed=зерно;}
    private double sample(long x,long y){long z=seed+x*0x9E3779B97F4A7C15L+y*0xD1B54A32D192ED03L;z=(z^(z>>>30))*0xBF58476D1CE4E5B9L;z=(z^(z>>>27))*0x94D049BB133111EBL;return ((z^(z>>>31))>>>11)*0x1.0p-53;}
    private static double smooth(double t){return t*t*(3-2*t);}
    public double шум(double x,double y){
        if(!Double.isFinite(x)||!Double.isFinite(y)||Math.abs(x)>1e12||Math.abs(y)>1e12)throw new IllegalArgumentException("Координата шума");
        long a=(long)Math.floor(x),b=(long)Math.floor(y);double u=smooth(x-a),v=smooth(y-b);double s=sample(a,b)*(1-u)+sample(a+1,b)*u,t=sample(a,b+1)*(1-u)+sample(a+1,b+1)*u;return s*(1-v)+t*v;
    }
    public void заполнить(СлойПлиток слой,int начало_x,int начало_y,double масштаб,double порог,int низкий,int высокий){
        Objects.requireNonNull(слой);if(!Double.isFinite(масштаб)||масштаб<.01||масштаб>1e9||!Double.isFinite(порог)||порог<0||порог>1||низкий<0||высокий<0||(long)слой.ширина()*слой.высота()>8_000_000)throw new IllegalArgumentException("Параметры генерации");
        for(int y=0;y<слой.высота();y++)for(int x=0;x<слой.ширина();x++)слой.установить(x,y,шум(((long)начало_x+x)/масштаб,((long)начало_y+y)/масштаб)<порог?низкий:высокий);
    }
}
