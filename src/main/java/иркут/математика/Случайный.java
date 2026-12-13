package иркут.математика;

import java.util.Random;

public final class Случайный {
    private final Random generator;
    public Случайный() { generator=new Random(); }
    public Случайный(long зерно) { generator=new Random(зерно); }
    public int целое_от_до(int нижняя,int верхняя) {
        if(нижняя>верхняя)throw new IllegalArgumentException("Нижняя граница превышает верхнюю");
        return (int)generator.nextLong((long)нижняя,(long)верхняя+1L);
    }

    public int randInt(int нижняя, int верхняя){return целое_от_до(нижняя,верхняя);}
}
