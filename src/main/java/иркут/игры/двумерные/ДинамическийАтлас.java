package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import иркут.изображения.Изображение;
import java.util.Objects;

/** Добавляемый атлас с полочным размещением и дублированием граничных пикселей. Уже выданные области не перемещаются. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.двумерные")
public final class ДинамическийАтлас {
    private final АтласТекстур atlas;
    private final int padding;
    private int x,y,rowHeight;
    public ДинамическийАтлас(int ширина,int высота,int отступ){
        if(ширина<=0||высота<=0||(long)ширина*высота>4_000_000||отступ<0||отступ>16)throw new IllegalArgumentException("Размер атласа или отступ");
        atlas=new АтласТекстур(new Изображение(ширина,высота));padding=отступ;
    }
    public int ширина(){return atlas.источник().ширина();}
    public int высота(){return atlas.источник().высота();}
    public int кадров(){return atlas.кадров();}
    public boolean есть(String имя){return atlas.есть(имя);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ОбластьТекстуры область(String имя){return atlas.область(имя);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public Изображение снимок(){return atlas.источник().копия();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ОбластьТекстуры добавить(String имя,Изображение изображение){
        if(Objects.requireNonNull(имя).isBlank()||atlas.есть(имя)||atlas.кадров()>=16384)throw new IllegalArgumentException("Имя или лимит кадров");
        Objects.requireNonNull(изображение);int w=изображение.ширина(),h=изображение.высота(),pw=w+2*padding,ph=h+2*padding;
        if(pw>ширина()||ph>высота())throw new IllegalArgumentException("Изображение больше атласа");
        int nx=x,ny=y,nr=rowHeight;if(nx+pw>ширина()){nx=0;ny+=nr;nr=0;}if(ny+ph>высота())throw new IllegalStateException("Атлас заполнен");
        int[] pixels=изображение.в_argb(),out=new int[pw*ph];
        for(int j=0;j<ph;j++){int sy=Math.max(0,Math.min(h-1,j-padding));for(int i=0;i<pw;i++)out[j*pw+i]=pixels[sy*w+Math.max(0,Math.min(w-1,i-padding))];}
        atlas.источник().вставить(Изображение.из_argb(pw,ph,out),nx,ny);
        var result=atlas.добавить(имя,nx+padding,ny+padding,w,h);x=nx+pw;y=ny;rowHeight=Math.max(nr,ph);return result;
    }
}
