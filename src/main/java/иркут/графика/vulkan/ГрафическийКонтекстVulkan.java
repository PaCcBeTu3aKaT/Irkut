package иркут.графика.vulkan;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.изображения.Изображение;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public final class ГрафическийКонтекстVulkan implements AutoCloseable {
    public static final int МАКСИМУМ_ВЕРШИН=300000;
    private final СеансVulkan session;
    private final boolean window;
    private final ArrayList<ВершинаVulkan> colored=new ArrayList<>();
    private final ArrayList<ВершинаТекстурыVulkan> textured=new ArrayList<>();
    private int width,height;
    private long frames;
    private boolean closed,textureFrame;
    private Thread owner;
    private Цвет background;

    public ГрафическийКонтекстVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота){
        this(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,false);
    }

    public ГрафическийКонтекстVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота,boolean окно){
        validateSize(ширина,высота,окно);
        window=окно;
        width=ширина;
        height=высота;
        session=окно?new СеансVulkan(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота):new СеансVulkan(путь,индекс,требовать_графическое,таймаут_мс);
    }

    private static void validateSize(int w,int h,boolean window){
        if(w<=0||h<=0||(long)w*h>КонтекстVulkan.МАКСИМУМ_ПИКСЕЛЕЙ||(window&&(w>8192||h>8192)))throw new IllegalArgumentException("Размер графической цели Vulkan");
    }

    private void reset(){
        owner=null;
        background=null;
        textureFrame=false;
        colored.clear();
        textured.clear();
    }

    private void requireOpen(){
        if(!открыт())throw new IllegalStateException("Графический контекст Vulkan закрыт");
    }

    private void requireIdle(){
        requireOpen();
        if(owner!=null)throw new IllegalStateException("Кадр уже начат");
    }

    private void requireFrame(){
        requireOpen();
        if(owner!=Thread.currentThread())throw new IllegalStateException("Нет кадра, принадлежащего текущему потоку");
    }

    private void requireWindow(){
        if(!window)throw new IllegalStateException("Графический контекст не имеет окна");
    }

    private void begin(Цвет color,boolean texture){
        requireIdle();
        Objects.requireNonNull(color);
        if(texture&&!session.есть_текстура())throw new IllegalStateException("Текстура не загружена");
        background=color;
        textureFrame=texture;
        owner=Thread.currentThread();
    }

    public synchronized boolean открыт(){
        if(closed)return false;
        if(!session.открыт()){closed=true;reset();colored.trimToSize();textured.trimToSize();return false;}
        return true;
    }

    public boolean оконный(){return window;}
    public synchronized int ширина(){return window?session.ширина_окна():width;}
    public synchronized int высота(){return window?session.высота_окна():height;}
    public synchronized boolean кадр_начат(){return открыт()&&owner!=null;}
    public synchronized int вершин_в_кадре(){return кадр_начат()?(textureFrame?textured.size():colored.size()):0;}
    public synchronized long память_байт(){return открыт()?session.память_байт():0;}
    public synchronized long идентификатор_процесса(){return session.идентификатор_процесса();}
    public synchronized long кадров_показано(){return session.кадров_показано();}
    public synchronized long кадров_получено(){return frames;}

    public synchronized void размер(int ширина,int высота){
        requireIdle();
        validateSize(ширина,высота,window);
        if(window)session.размер_окна(ширина,высота);
        else{width=ширина;height=высота;}
    }

    public synchronized boolean обновить_окно(){
        requireIdle();
        requireWindow();
        return session.обновить_окно();
    }

    public synchronized boolean окно_открыто(){return открыт()&&window&&session.окно_открыто();}
    public synchronized boolean окно_видимо(){return открыт()&&window&&session.окно_видимо();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void начать_кадр(Цвет фон){begin(фон,false);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void начать_текстурированный_кадр(Цвет фон){begin(фон,true);}

    private static void validateBatch(Object[] vertices,int previous){
        if(vertices.length==0||vertices.length%3!=0||vertices.length>МАКСИМУМ_ВЕРШИН-previous)throw new IllegalArgumentException("Количество вершин кадра вне диапазона");
        for(Object vertex:vertices)Objects.requireNonNull(vertex);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void добавить_треугольники(ВершинаVulkan... вершины){
        requireFrame();
        if(textureFrame)throw new IllegalStateException("Кадр текстурированный");
        var copy=Objects.requireNonNull(вершины).clone();
        validateBatch(copy,colored.size());
        Collections.addAll(colored,copy);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void добавить_текстурированные_треугольники(ВершинаТекстурыVulkan... вершины){
        requireFrame();
        if(!textureFrame)throw new IllegalStateException("Кадр не текстурированный");
        var copy=Objects.requireNonNull(вершины).clone();
        validateBatch(copy,textured.size());
        Collections.addAll(textured,copy);
    }

    private ВершинаVulkan[] colorBatch(){
        if(!colored.isEmpty())return colored.toArray(ВершинаVulkan[]::new);
        var vertex=new ВершинаVulkan(0,0,1,background);
        return new ВершинаVulkan[]{vertex,vertex,vertex};
    }

    private ВершинаТекстурыVulkan[] textureBatch(){
        if(!textured.isEmpty())return textured.toArray(ВершинаТекстурыVulkan[]::new);
        var vertex=new ВершинаТекстурыVulkan(0,0,1,background,0,0);
        return new ВершинаТекстурыVulkan[]{vertex,vertex,vertex};
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public synchronized Изображение получить_кадр(){
        requireFrame();
        if(window)throw new IllegalStateException("Оконный кадр необходимо показать");
        try{
            var result=textureFrame?session.текстурированные_треугольники(width,height,background,textureBatch()):session.треугольники(width,height,background,colorBatch());
            frames++;
            return result;
        }finally{reset();}
    }

    public synchronized boolean показать_кадр(){
        requireFrame();
        requireWindow();
        try{return textureFrame?session.показать_текстурированные_треугольники(background,textureBatch()):session.показать_треугольники(background,colorBatch());}
        finally{reset();}
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull;return=nonnull")
    public synchronized Изображение перспективный_кадр(Цвет фон,ВершинаПерспективыVulkan... вершины){
        requireIdle();if(window)throw new IllegalStateException("Оконный кадр необходимо показать");
        var result=session.перспективные_треугольники(width,height,фон,вершины);frames++;return result;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized boolean показать_перспективный_кадр(Цвет фон,ВершинаПерспективыVulkan... вершины){
        requireIdle();requireWindow();return session.показать_перспективные_треугольники(фон,вершины);
    }

    public synchronized void отменить_кадр(){requireFrame();reset();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void загрузить_текстуру(Изображение изображение,РежимФильтрацииVulkan фильтрация,РежимАдресацииVulkan адресация){
        requireIdle();session.загрузить_текстуру(изображение,фильтрация,адресация);
    }

    public synchronized boolean есть_текстура(){return открыт()&&session.есть_текстура();}
    public synchronized void освободить_текстуру(){requireIdle();session.освободить_текстуру();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized void установить_шейдер(ФрагментныйШейдерVulkan шейдер){requireIdle();session.установить_шейдер(шейдер);}

    public synchronized void стандартный_шейдер(){requireIdle();session.стандартный_шейдер();}
    public synchronized void смешивание_2D(boolean включить){requireIdle();session.смешивание_2D(включить);}
    public synchronized void освободить_кэш(){requireIdle();session.освободить_кэш();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull;return=nonnull")
    public synchronized Изображение обработать(Изображение изображение,ОперацияVulkan операция){requireIdle();return session.обработать(изображение,операция);}

    public void закрыть(){close();}

    @Override public synchronized void close(){
        if(closed)return;
        closed=true;
        reset();
        colored.trimToSize();
        textured.trimToSize();
        session.close();
    }
}
