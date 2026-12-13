package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.image.*;
import java.util.Objects;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class Изображение {
    private final BufferedImage image;
    public static final int МАКСИМУМ_ПИКСЕЛЕЙ=32_000_000;
    static void validateSize(int w,int h){if(w<=0||h<=0||(long)w*h>МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер изображения вне допустимого диапазона");}
    public Изображение(int w,int h){validateSize(w,h);image=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);}
    public Изображение(int w,int h,Цвет background){this(w,h);залить(background);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение создать(int w,int h){return new Изображение(w,h);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение создать(int w,int h,Цвет c){return new Изображение(w,h,c);}
    
    public int ширина(){return image.getWidth();} private int width(){return ширина();}
    public int высота(){return image.getHeight();} private int height(){return высота();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РазмерИзображения размер(){return new РазмерИзображения(width(),height());}
    
    private void check(int x,int y){if(x<0||y<0||x>=width()||y>=height())throw new IndexOutOfBoundsException("Пиксель вне изображения");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет пиксель(int x,int y){check(x,y);return Цвет.из_argb8888(image.getRGB(x,y));}
    
    public void установить_пиксель(int x,int y,Цвет c){check(x,y);image.setRGB(x,y,c.argb8888());}
    private void setPixel(int x,int y,Цвет c){установить_пиксель(x,y,c);}
    public void установить(Пиксель p){setPixel(p.х(),p.у(),p.цвет());}
    public void залить(Цвет c){java.util.Arrays.fill(raw(),c.argb8888());}
    
    int[] raw(){return ((DataBufferInt)image.getRaster().getDataBuffer()).getData();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public int[] в_argb(){return raw().clone();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение из_argb(int w,int h,int[] data){validateSize(w,h);if(data.length!=w*h)throw new IllegalArgumentException("Размер буфера");Изображение out=new Изображение(w,h);System.arraycopy(data,0,out.raw(),0,data.length);return out;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение копия(){return из_argb(width(),height(),raw());}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение обрезать(int x,int y,int w,int h){validateSize(w,h);if(x<0||y<0||(long)x+w>width()||(long)y+h>height())throw new IndexOutOfBoundsException("Область вне изображения");Изображение out=new Изображение(w,h);for(int j=0;j<h;j++)System.arraycopy(raw(),(y+j)*width()+x,out.raw(),j*w,w);return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") private Изображение crop(int x,int y,int w,int h){return обрезать(x,y,w,h);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение обрезать(ОбластьИзображения a){return crop(a.х(),a.у(),a.ширина(),a.высота());}
    public void вставить(Изображение src,int x,int y){transfer(src,x,y,false);}
    
    public void наложить(Изображение src,int x,int y){transfer(src,x,y,true);}
    
    private void transfer(Изображение src,int x,int y,boolean blend){int[] from=src==this?в_argb():src.raw(),to=raw();int x0=(int)Math.max(0L,x),y0=(int)Math.max(0L,y),x1=(int)Math.min(width(),(long)x+src.width()),y1=(int)Math.min(height(),(long)y+src.height());if(x0>=x1||y0>=y1)return;for(int j=y0;j<y1;j++){int si=(j-y)*src.width()+x0-x,di=j*width()+x0;if(!blend)System.arraycopy(from,si,to,di,x1-x0);else for(int k=0;k<x1-x0;k++){int s=from[si+k];if((s>>>24)==255)to[di+k]=s;else if((s>>>24)!=0)to[di+k]=Цвет.из_argb8888(s).поверх(Цвет.из_argb8888(to[di+k])).argb8888();}}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изменить_размер(int w,int h){return ПреобразованияИзображений.масштабировать(this,w,h,"билинейный");}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение повернуть(double degrees){return ПреобразованияИзображений.повернуть(this,degrees);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение отразить(boolean horizontal,boolean vertical){return ПреобразованияИзображений.отразить(this,horizontal,vertical);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение открыть(String path) throws java.io.IOException{return ФорматыИзображений.читать(path);}
    
    public void сохранить_png(String path) throws java.io.IOException{ФорматыИзображений.записать(this,path,"png");}
    
    public void сохранить_jpeg(String path,double quality,Цвет background) throws java.io.IOException{ФорматыИзображений.записать_jpeg(this,path,quality,background);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public BufferedImage копия_awt(){BufferedImage b=new BufferedImage(width(),height(),BufferedImage.TYPE_INT_ARGB);b.setRGB(0,0,width(),height(),raw(),0,width());return b;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") private BufferedImage toBufferedImage(){return копия_awt();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение из_awt(BufferedImage b){validateSize(b.getWidth(),b.getHeight());return из_argb(b.getWidth(),b.getHeight(),b.getRGB(0,0,b.getWidth(),b.getHeight(),null,0,b.getWidth()));}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Graphics2D графический_контекст(){return image.createGraphics();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") private Graphics2D createGraphics(){return графический_контекст();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private byte[] rgbaBytes(){int[] a=raw();byte[] b=new byte[Math.multiplyExact(a.length,4)];for(int i=0;i<a.length;i++){int p=a[i];b[4*i]=(byte)(p>>>16);b[4*i+1]=(byte)(p>>>8);b[4*i+2]=(byte)p;b[4*i+3]=(byte)(p>>>24);}return b;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public byte[] в_rgba(){return rgbaBytes();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    private static Изображение fromRgba(int w,int h,byte[] b){validateSize(w,h);if(b.length!=4L*w*h)throw new IllegalArgumentException("Размер RGBA");Изображение out=new Изображение(w,h);int[] a=out.raw();for(int i=0;i<a.length;i++)a[i]=((b[4*i+3]&255)<<24)|((b[4*i]&255)<<16)|((b[4*i+1]&255)<<8)|(b[4*i+2]&255);return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение из_rgba(int w,int h,byte[] b){return fromRgba(w,h,b);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public java.awt.image.BufferedImage в_BufferedImage(){return toBufferedImage();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public java.awt.Graphics2D создать_графику(){return createGraphics();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изменить_размер(int w,int h,РежимМасштабирования mode){return ПреобразованияИзображений.масштабировать(this,w,h,mode);}

}
