package иркут.цвета;

import иркут.рантайм.IrkutMetadata;

/** Детерминированная взвешенная median-cut квантизация RGB по 5-битным корзинам; полностью прозрачные пиксели игнорируются. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.цвета")
public final class КвантизацияЦветов {
    private КвантизацияЦветов(){}
    private record Корзина(long вес,long r,long g,long b){int канал(int c){return (int)((c==0?r:c==1?g:b)/вес);}}
    private static final class Блок {
        final java.util.List<Корзина> данные; final long вес; final int канал,размах;
        Блок(java.util.List<Корзина> данные){this.данные=данные;long sum=0;int[] min={255,255,255},max={0,0,0};for(var b:данные){sum+=b.вес;for(int c=0;c<3;c++){int v=b.канал(c);min[c]=Math.min(min[c],v);max[c]=Math.max(max[c],v);}}вес=sum;int c=0;for(int i=1;i<3;i++)if(max[i]-min[i]>max[c]-min[c])c=i;канал=c;размах=max[c]-min[c];}
        long оценка(){return данные.size()<2?0:вес*размах;}
        Цвет цвет(){long r=0,g=0,b=0;for(var q:данные){r+=q.r;g+=q.g;b+=q.b;}return Цвет.из_rgb((int)((r+вес/2)/вес),(int)((g+вес/2)/вес),(int)((b+вес/2)/вес));}
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Палитра из_argb(int[] пиксели,int количество){if(количество<1||количество>256||пиксели.length==0||пиксели.length>32_000_000)throw new IllegalArgumentException("Пиксели 1–32000000; цвета 1–256");long[][] h=new long[4][32768];for(int p:пиксели){int a=p>>>24;if(a==0)continue;int r=p>>>16&255,g=p>>>8&255,b=p&255,i=(r>>>3)<<10|(g>>>3)<<5|b>>>3;h[0][i]+=a;h[1][i]+=(long)a*r;h[2][i]+=(long)a*g;h[3][i]+=(long)a*b;}var список=new java.util.ArrayList<Корзина>();for(int i=0;i<32768;i++)if(h[0][i]>0)список.add(new Корзина(h[0][i],h[1][i],h[2][i],h[3][i]));if(список.isEmpty())return new Палитра(new Цвет[]{Цвет.из_rgba(0,0,0,0)});var блоки=new java.util.ArrayList<Блок>();блоки.add(new Блок(список));while(блоки.size()<количество){int k=0;for(int i=1;i<блоки.size();i++)if(блоки.get(i).оценка()>блоки.get(k).оценка())k=i;var x=блоки.get(k);if(x.данные.size()<2||x.оценка()==0)break;var d=new java.util.ArrayList<>(x.данные);d.sort(java.util.Comparator.comparingInt(q->q.канал(x.канал)));long sum=0;int cut=1;for(int i=0;i<d.size()-1;i++){sum+=d.get(i).вес;cut=i+1;if(sum*2>=x.вес)break;}блоки.set(k,new Блок(d.subList(0,cut)));блоки.add(new Блок(d.subList(cut,d.size())));}блоки.sort(java.util.Comparator.comparingLong((Блок x)->x.вес).reversed());return new Палитра(блоки.stream().map(Блок::цвет).toArray(Цвет[]::new));}
}
