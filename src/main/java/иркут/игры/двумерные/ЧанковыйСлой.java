package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Разреженный слой с целочисленными координатами, включая отрицательные. Пустые чанки освобождаются. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ЧанковыйСлой {
    private static final class Chunk { final int[] cells; int count; Chunk(int size){cells=new int[size*size];} }
    private final Map<Long,Chunk> chunks=new LinkedHashMap<>();
    private final int size, limit;
    private final String name;
    private boolean visible=true, solid;
    private double opacity=1;
    public ЧанковыйСлой(String имя,int размер,int максимум){
        if(Objects.requireNonNull(имя).isBlank()||размер<4||размер>128||максимум<1||(long)размер*размер*максимум>8_000_000) throw new IllegalArgumentException("Бюджет чанков");
        name=имя;size=размер;limit=максимум;
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public String имя(){return name;}
    public int размер_чанка(){return size;}
    public int чанков(){return chunks.size();}
    public boolean видим(){return visible;}
    public void видим(boolean значение){visible=значение;}
    public boolean твёрдый(){return solid;}
    public void твёрдый(boolean значение){solid=значение;}
    public double прозрачность(){return opacity;}
    public void прозрачность(double значение){if(!Double.isFinite(значение)||значение<0||значение>1)throw new IllegalArgumentException("Непрозрачность");opacity=значение;}
    private long key(int x,int y){return ((long)Math.floorDiv(x,size)<<32)|(Math.floorDiv(y,size)&0xffffffffL);}
    private int index(int x,int y){return Math.floorMod(y,size)*size+Math.floorMod(x,size);}
    public int плитка(int x,int y){Chunk c=chunks.get(key(x,y));return c==null?0:c.cells[index(x,y)];}
    public void установить(int x,int y,int id){
        if(id<0)throw new IllegalArgumentException("Идентификатор плитки");
        long k=key(x,y); Chunk c=chunks.get(k);
        if(c==null){if(id==0)return;if(chunks.size()==limit)throw new IllegalStateException("Лимит чанков");c=new Chunk(size);chunks.put(k,c);}
        int i=index(x,y),old=c.cells[i]; if(old==id)return;
        c.cells[i]=id;if(old==0)c.count++;if(id==0)c.count--;if(c.count==0)chunks.remove(k);
    }
    public void очистить(){chunks.clear();}
    void draw(Холст h,НаборПлиток tiles,Прямоугольник area){
        if(!visible||opacity==0||area.пустой())return;
        int tw=tiles.ширина_плитки(),th=tiles.высота_плитки();
        h.сохранить();try{h.непрозрачность(opacity);
            for(var e:chunks.entrySet()){
                long ox=(long)(int)(e.getKey()>>>32)*size,oy=(long)(int)(long)e.getKey()*size;
                if((ox+size)*tw<=area.лево()||ox*tw>=area.право()||(oy+size)*th<=area.верх()||oy*th>=area.низ())continue;
                for(int j=0;j<size;j++)for(int i=0;i<size;i++){
                    int id=e.getValue().cells[j*size+i];double x=(ox+i)*(double)tw,y=(oy+j)*(double)th;
                    if(tiles.есть(id)&&x+tw>area.лево()&&x<area.право()&&y+th>area.верх()&&y<area.низ())tiles.область(id).рисовать(h,x,y,tw,th);
                }
            }
        }finally{h.восстановить();}
    }
}
