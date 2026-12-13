package иркут.игры.двумерные;

import иркут.графика.vulkan.*;
import иркут.цвета.Цвет;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.двумерные")
public final class Рендерер2DVulkan implements AutoCloseable {
    private static final Цвет WHITE=new Цвет(255,255,255);
    private final ГрафическийКонтекстVulkan context;
    private Изображение source;
    private int atlasWidth=1,atlasHeight=1;
    private double whiteU=0.5,whiteV=0.5;
    private int width,height;
    private Thread owner;

    public Рендерер2DVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота){
        this(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,false);
    }

    public Рендерер2DVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота,boolean окно){
        context=new ГрафическийКонтекстVulkan(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,окно);
        try{
            context.смешивание_2D(true);
            context.загрузить_текстуру(new Изображение(1,1,WHITE),РежимФильтрацииVulkan.БЛИЖАЙШАЯ,РежимАдресацииVulkan.КРАЙ);
        }catch(RuntimeException|Error e){try{context.close();}catch(RuntimeException|Error x){e.addSuppressed(x);}throw e;}
    }

    private void idle(){
        if(!context.открыт())throw new IllegalStateException("Рендерер закрыт");
        if(owner!=null)throw new IllegalStateException("Кадр уже начат");
    }

    private void frame(){
        if(!context.открыт()||owner!=Thread.currentThread())throw new IllegalStateException("Нет кадра текущего потока");
    }

    private static void finite(double... values){
        for(double v:values)if(!Double.isFinite(v)||Math.abs(v)>1e12)throw new IllegalArgumentException("Координата вне диапазона");
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void загрузить_атлас(АтласТекстур атлас){загрузить_атлас(Objects.requireNonNull(атлас).источник());}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void загрузить_атлас(Изображение изображение){
        idle();Objects.requireNonNull(изображение);
        int w=изображение.ширина(),h=изображение.высота();
        boolean row=w<=h;
        int aw=w+(row?0:1),ah=h+(row?1:0);
        if((long)aw*ah>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер атласа с резервным белым пикселем");
        var packed=new Изображение(aw,ah,WHITE);
        packed.вставить(изображение,0,0);
        context.загрузить_текстуру(packed,РежимФильтрацииVulkan.БЛИЖАЙШАЯ,РежимАдресацииVulkan.КРАЙ);
        source=изображение;atlasWidth=aw;atlasHeight=ah;
        whiteU=(row?0.5:w+0.5)/aw;whiteV=(row?h+0.5:0.5)/ah;
    }

    public synchronized boolean открыт(){return context.открыт();}
    public boolean оконный(){return context.оконный();}
    public synchronized boolean кадр_начат(){return context.кадр_начат();}
    public synchronized int ширина(){return context.ширина();}
    public synchronized int высота(){return context.высота();}
    public synchronized int вершин_в_кадре(){return context.вершин_в_кадре();}
    public synchronized long память_байт(){return context.память_байт();}
    public synchronized long кадров_показано(){return context.кадров_показано();}
    public synchronized long кадров_получено(){return context.кадров_получено();}
    public synchronized boolean окно_открыто(){return context.окно_открыто();}
    public synchronized boolean обновить_окно(){idle();return context.обновить_окно();}
    public synchronized void размер(int ширина,int высота){idle();context.размер(ширина,высота);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void начать_кадр(Цвет фон){
        idle();Objects.requireNonNull(фон);
        if(фон.альфа()!=255)throw new IllegalArgumentException("Фон 2D должен быть непрозрачным");
        int w=context.ширина(),h=context.высота();
        if(w<=0||h<=0)throw new IllegalStateException("Нет доступной кадровой цели");
        context.начать_текстурированный_кадр(фон);width=w;height=h;owner=Thread.currentThread();
    }

    private static List<double[]> clip(List<double[]> vertices,int axis,double bound,boolean lower){
        var result=new ArrayList<double[]>();
        if(vertices.isEmpty())return result;
        var a=vertices.getLast();
        boolean aInside=lower?a[axis]>=bound:a[axis]<=bound;
        for(var b:vertices){
            boolean bInside=lower?b[axis]>=bound:b[axis]<=bound;
            if(aInside!=bInside){
                double t=(bound-a[axis])/(b[axis]-a[axis]);
                var q=new double[4];
                for(int i=0;i<4;i++)q[i]=a[i]+(b[i]-a[i])*t;
                q[axis]=bound;result.add(q);
            }
            if(bInside)result.add(b);
            a=b;aInside=bInside;
        }
        return result;
    }

    private ВершинаТекстурыVulkan vertex(double[] v,Цвет color){
        return new ВершинаТекстурыVulkan(Math.clamp(v[0]/width,0,1),Math.clamp(v[1]/height,0,1),0,color,v[2],v[3]);
    }

    private void polygon(List<ВершинаТекстурыVulkan> batch,Цвет color,double[]... vertices){
        if(color.альфа()==0)return;
        List<double[]> v=List.of(vertices);
        v=clip(v,0,0,true);v=clip(v,0,width,false);v=clip(v,1,0,true);v=clip(v,1,height,false);
        int count=Math.max(0,v.size()-2)*3;
        if(count>ГрафическийКонтекстVulkan.МАКСИМУМ_ВЕРШИН-context.вершин_в_кадре()-batch.size())throw new IllegalArgumentException("Слишком много вершин кадра");
        for(int i=1;i+1<v.size();i++){
            batch.add(vertex(v.getFirst(),color));batch.add(vertex(v.get(i),color));batch.add(vertex(v.get(i+1),color));
        }
    }

    private void append(List<ВершинаТекстурыVulkan> batch){
        if(!batch.isEmpty())context.добавить_текстурированные_треугольники(batch.toArray(ВершинаТекстурыVulkan[]::new));
    }

    private void rect(List<ВершинаТекстурыVulkan> batch,double x,double y,double w,double h,double u0,double v0,double u1,double v1,Цвет color){
        finite(x,y,w,h,x+w,y+h);
        if(w<=0||h<=0)throw new IllegalArgumentException("Размер прямоугольника");
        polygon(batch,color,new double[]{x,y,u0,v0},new double[]{x+w,y,u1,v0},new double[]{x+w,y+h,u1,v1},new double[]{x,y+h,u0,v1});
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void прямоугольник(double x,double y,double ширина,double высота,Цвет цвет){
        frame();var batch=new ArrayList<ВершинаТекстурыVulkan>();
        rect(batch,x,y,ширина,высота,whiteU,whiteV,whiteU,whiteV,Objects.requireNonNull(цвет));append(batch);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void треугольник(double x1,double y1,double x2,double y2,double x3,double y3,Цвет цвет){
        frame();finite(x1,y1,x2,y2,x3,y3);
        var batch=new ArrayList<ВершинаТекстурыVulkan>();
        polygon(batch,Objects.requireNonNull(цвет),new double[]{x1,y1,whiteU,whiteV},new double[]{x2,y2,whiteU,whiteV},new double[]{x3,y3,whiteU,whiteV});append(batch);
    }

    private void region(List<ВершинаТекстурыVulkan> batch,ОбластьТекстуры r,double x,double y,double w,double h,boolean flipX,boolean flipY,Цвет tint){
        Objects.requireNonNull(r);
        if(source==null||r.источник()!=source)throw new IllegalArgumentException("Область не принадлежит загруженному атласу");
        double u0=(double)r.координата_х()/atlasWidth,v0=(double)r.координата_у()/atlasHeight;
        double u1=(double)(r.координата_х()+r.ширина())/atlasWidth,v1=(double)(r.координата_у()+r.высота())/atlasHeight;
        rect(batch,x,y,w,h,flipX?u1:u0,flipY?v1:v0,flipX?u0:u1,flipY?v0:v1,tint);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void рисовать(ОбластьТекстуры область,double x,double y,double ширина,double высота,Цвет множитель){
        frame();var batch=new ArrayList<ВершинаТекстурыVulkan>();
        region(batch,область,x,y,ширина,высота,false,false,Objects.requireNonNull(множитель));append(batch);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void рисовать(ОбластьТекстуры область,double x,double y,double ширина,double высота){
        рисовать(область,x,y,ширина,высота,WHITE);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void рисовать(Спрайт спрайт,double x,double y){
        frame();Objects.requireNonNull(спрайт);finite(x,y);
        double w=спрайт.ширина(),h=спрайт.высота();
        boolean fx=спрайт.отражение_х(),fy=спрайт.отражение_у();
        x+=(fx?спрайт.якорь_х()-1:-спрайт.якорь_х())*w;
        y+=(fy?спрайт.якорь_у()-1:-спрайт.якорь_у())*h;
        var batch=new ArrayList<ВершинаТекстурыVulkan>();
        region(batch,спрайт.область(),x,y,w,h,fx,fy,new Цвет(255,255,255,(int)Math.round(255*спрайт.непрозрачность())));append(batch);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void рисовать(ПлиточнаяКарта карта,double x,double y,double масштаб){
        frame();Objects.requireNonNull(карта);finite(x,y,масштаб);
        if(масштаб<=0)throw new IllegalArgumentException("Масштаб карты");
        var tiles=карта.набор();
        if(source==null||tiles.атлас().источник()!=source)throw new IllegalArgumentException("Карта не принадлежит загруженному атласу");
        double w=tiles.ширина_плитки()*масштаб,h=tiles.высота_плитки()*масштаб;
        finite(w,h);if(w<=0||h<=0)throw new IllegalArgumentException("Размер плитки");
        int x0=(int)Math.clamp(Math.floor(-x/w),0,карта.ширина_в_плитках()),x1=(int)Math.clamp(Math.ceil((width-x)/w),0,карта.ширина_в_плитках());
        int y0=(int)Math.clamp(Math.floor(-y/h),0,карта.высота_в_плитках()),y1=(int)Math.clamp(Math.ceil((height-y)/h),0,карта.высота_в_плитках());
        var batch=new ArrayList<ВершинаТекстурыVulkan>();
        for(var layer:карта.слои()){
            if(!layer.видим()||layer.прозрачность()==0)continue;
            var tint=new Цвет(255,255,255,(int)Math.round(255*layer.прозрачность()));
            for(int j=y0;j<y1;j++)for(int i=x0;i<x1;i++){
                int id=layer.плитка(i,j);
                if(id!=0)region(batch,tiles.область(id),x+i*w,y+j*h,w,h,false,false,tint);
            }
        }
        append(batch);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение получить_кадр(){
        frame();if(context.оконный())throw new IllegalStateException("Оконный кадр необходимо показать");
        try{return context.получить_кадр();}finally{owner=null;}
    }

    public synchronized boolean показать_кадр(){
        frame();if(!context.оконный())throw new IllegalStateException("Нет окна");
        try{return context.показать_кадр();}finally{owner=null;}
    }

    public synchronized void отменить_кадр(){frame();context.отменить_кадр();owner=null;}
    public void закрыть(){close();}
    @Override public synchronized void close(){owner=null;source=null;context.close();}
}
