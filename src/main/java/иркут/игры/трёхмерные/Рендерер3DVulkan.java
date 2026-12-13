package иркут.игры.трёхмерные;

import иркут.графика.vulkan.*;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.трёхмерные")
public final class Рендерер3DVulkan implements AutoCloseable {
    private static final int ATLAS_LIMIT=2048;
    private final ГрафическийКонтекстVulkan context;
    private final Рендерер3D lighting=new Рендерер3D();
    private List<Изображение> resident=List.of();
    private boolean uploaded;
    private int triangles;

    public Рендерер3DVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота){this(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,false);}
    public Рендерер3DVulkan(String путь,int индекс,boolean требовать_графическое,int таймаут_мс,int ширина,int высота,boolean окно){context=new ГрафическийКонтекстVulkan(путь,индекс,требовать_графическое,таймаут_мс,ширина,высота,окно);}
    public synchronized boolean открыт(){if(context.открыт())return true;resident=List.of();uploaded=false;triangles=0;return false;}
    public boolean оконный(){return context.оконный();}
    public synchronized int ширина(){return context.ширина();}
    public synchronized int высота(){return context.высота();}
    public synchronized void размер(int ширина,int высота){context.размер(ширина,высота);}
    public synchronized boolean обновить_окно(){return context.обновить_окно();}
    public synchronized boolean окно_открыто(){return context.окно_открыто();}
    public synchronized boolean окно_видимо(){return context.окно_видимо();}
    public synchronized long кадров_показано(){return context.кадров_показано();}
    public synchronized long кадров_получено(){return context.кадров_получено();}
    public synchronized int треугольников_в_кадре(){return triangles;}
    public synchronized long память_байт(){return context.память_байт();}
    public synchronized double фоновый_свет(){return lighting.фоновый_свет();}
    public synchronized void фоновый_свет(double значение){lighting.фоновый_свет(значение);}
    public synchronized void освободить_кэш(){try{context.освободить_кэш();}finally{resident=List.of();uploaded=false;}}

    private static double unit(double v){return Math.max(0,Math.min(1,v));}
    private static boolean same(List<Изображение> a,List<Изображение> b){if(a.size()!=b.size())return false;for(int i=0;i<a.size();i++)if(a.get(i)!=b.get(i))return false;return true;}
    private static double area(double[] a,double[] b,double[] c){return (b[0]/b[3]-a[0]/a[3])*(c[1]/c[3]-a[1]/a[3])-(b[1]/b[3]-a[1]/a[3])*(c[0]/c[3]-a[0]/a[3]);}
    private static boolean finite(double[] v){for(double x:v)if(!Double.isFinite(x))return false;return true;}
    private void requireTarget(boolean window){if(!открыт())throw new IllegalStateException("Рендерер Vulkan закрыт");if(context.оконный()!=window)throw new IllegalStateException("Несовместимый тип графической цели");}

    private ВершинаПерспективыVulkan[] prepare(Камера3D camera,List<Модель3D> models,List<ИсточникСвета3D> lights,Цвет background){
        Objects.requireNonNull(camera);Objects.requireNonNull(background);
        Objects.requireNonNull(models);Objects.requireNonNull(lights);
        if(models.size()>100000||lights.size()>1024)throw new IllegalArgumentException("Слишком большая сцена");
        models=List.copyOf(models);lights=List.copyOf(lights);
        if(background.альфа()!=255)throw new IllegalArgumentException("Фон должен быть непрозрачным");
        var textures=new ArrayList<Изображение>();var regions=new IdentityHashMap<Изображение,int[]>();
        int x=1,y=0,row=1,aw=1,ah=1;long sourceTriangles=0;
        for(var model:models){
            if(!model.видима())continue;
            var mesh=model.сетка();var mat=model.материал();
            if((sourceTriangles+=mesh.треугольников())>100000)throw new IllegalArgumentException("Слишком много исходных треугольников");
            if(mat.цвет().альфа()!=255)throw new IllegalArgumentException("Прозрачные 3D-материалы пока не поддерживаются");
            var tex=mat.rawTexture();if(tex==null)continue;
            if(!mesh.есть_текстурные_координаты())throw new IllegalArgumentException("Текстура без UV");
            if(mat.фильтрация()!=ФильтрацияТекстуры3D.БЛИЖАЙШАЯ||mat.адресация_горизонтальная()!=РежимАдресацииТекстуры.КРАЙ||mat.адресация_вертикальная()!=РежимАдресацииТекстуры.КРАЙ)throw new IllegalArgumentException("3D-атлас поддерживает ближайшую фильтрацию и адресацию КРАЙ");
            for(float uv:mesh.rawUV())if(!(uv>=0&&uv<=1))throw new IllegalArgumentException("UV 3D-атласа вне 0–1");
            if(regions.containsKey(tex))continue;
            int tw=tex.ширина(),th=tex.высота();
            if(tw>ATLAS_LIMIT-2||th>ATLAS_LIMIT-2)throw new IllegalArgumentException("Текстура не помещается в 3D-атлас с защитной каймой");
            if(x+tw+2>ATLAS_LIMIT){x=0;y+=row;row=0;}
            if(y+th+2>ATLAS_LIMIT)throw new IllegalArgumentException("3D-атлас заполнен");
            regions.put(tex,new int[]{x+1,y+1,tw,th});textures.add(tex);
            x+=tw+2;row=Math.max(row,th+2);aw=Math.max(aw,x);ah=Math.max(ah,y+row);
        }
        var batch=new ArrayList<ВершинаПерспективыVulkan>();var vp=camera.матрица_камеры();
        for(var model:models){
            if(!model.видима())continue;
            var mesh=model.сетка();var mat=model.материал();var transform=model.преобразование().мировая_матрица();
            var positions=mesh.rawPositions();var indices=mesh.rawIndices();var uv=mesh.rawUV();var tex=mat.rawTexture();
            int[] region=regions.get(tex);boolean doubleSided=mat.двусторонний();
            for(int i=0;i<indices.length;i+=3){
                var p0=Рендерер3D.transformPoint(transform,positions,indices[i]);var p1=Рендерер3D.transformPoint(transform,positions,indices[i+1]);var p2=Рендерер3D.transformPoint(transform,positions,indices[i+2]);
                var normal=p1.вычесть(p0).векторное(p2.вычесть(p0)).нормализовать();if(normal.длина()==0f)continue;
                var center=p0.сложить(p1).сложить(p2).умножить(1f/3f);var view=camera.позиция().вычесть(center).нормализовать();
                if(doubleSided&&normal.скалярное(view)<0)normal=normal.умножить(-1f);
                var coeff=lighting.lighting(mat,normal,center,view,lights);for(double c:coeff)if(!Double.isFinite(c))throw new IllegalArgumentException("Неконечное освещение");
                var color=Цвет.из_argb8888(Рендерер3D.shaded(mat.цвет().argb8888(),0xffffffff,coeff));
                List<double[]> polygon=List.of(Рендерер3D.clipPoint(vp,p0,uv,indices[i]),Рендерер3D.clipPoint(vp,p1,uv,indices[i+1]),Рендерер3D.clipPoint(vp,p2,uv,indices[i+2]));
                for(var v:polygon)if(!finite(v))throw new IllegalArgumentException("Неконечная вершина сцены");
                for(int plane=0;plane<6&&!polygon.isEmpty();plane++)polygon=Рендерер3D.clip(polygon,plane);
                for(int k=1;k+1<polygon.size();k++){
                    double[] a=polygon.get(0),b=polygon.get(k),c=polygon.get(k+1);
                    if(a[3]<1e-12||b[3]<1e-12||c[3]<1e-12)continue;
                    double face=area(a,b,c);if(!Double.isFinite(face)||Math.abs(face)<1e-12||(!doubleSided&&face<=0))continue;
                    if(batch.size()>ГрафическийКонтекстVulkan.МАКСИМУМ_ВЕРШИН-3)throw new IllegalArgumentException("Слишком много вершин после отсечения");
                    for(var v:new double[][]{a,b,c}){
                        double u=region==null?.5/aw:(region[0]+unit(v[4])*region[2])/aw;
                        double t=region==null?.5/ah:(region[1]+(1-unit(v[5]))*region[3])/ah;
                        batch.add(new ВершинаПерспективыVulkan(unit(v[0]/v[3]*.5+.5),unit(.5-v[1]/v[3]*.5),unit(v[2]/v[3]*.5+.5),color,u,t,v[3]));
                    }
                }
            }
        }
        if(!uploaded||!same(resident,textures)||!context.есть_текстура()){
            int[] pixels=new int[aw*ah];Arrays.fill(pixels,0xffffffff);
            for(var tex:textures){
                int[] region=regions.get(tex);int tw=region[2],th=region[3];var src=tex.в_argb();
                for(int pixel:src)if((pixel>>>24)!=255)throw new IllegalArgumentException("Прозрачные 3D-текстуры пока не поддерживаются");
                for(int j=-1;j<=th;j++)for(int i=-1;i<=tw;i++)pixels[(region[1]+j)*aw+region[0]+i]=src[Math.max(0,Math.min(th-1,j))*tw+Math.max(0,Math.min(tw-1,i))];
            }
            context.загрузить_текстуру(Изображение.из_argb(aw,ah,pixels),РежимФильтрацииVulkan.БЛИЖАЙШАЯ,РежимАдресацииVulkan.КРАЙ);
            resident=List.copyOf(textures);uploaded=true;
        }
        triangles=batch.size()/3;
        if(batch.isEmpty()){var v=new ВершинаПерспективыVulkan(0,0,1,Цвета.БЕЛЫЙ,.5/aw,.5/ah,1);return new ВершинаПерспективыVulkan[]{v,v,v};}
        return batch.toArray(ВершинаПерспективыVulkan[]::new);
    }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull;return=nonnull")
    public synchronized Изображение отрисовать(Камера3D камера,List<Модель3D> модели,List<ИсточникСвета3D> источники_света,Цвет фон){requireTarget(false);try{return context.перспективный_кадр(фон,prepare(камера,модели,источники_света,фон));}catch(RuntimeException e){открыт();throw e;}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public synchronized boolean показать(Камера3D камера,List<Модель3D> модели,List<ИсточникСвета3D> источники_света,Цвет фон){requireTarget(true);try{return context.показать_перспективный_кадр(фон,prepare(камера,модели,источники_света,фон));}catch(RuntimeException e){открыт();throw e;}}
    public void закрыть(){close();}
    @Override public synchronized void close(){try{context.close();}finally{resident=List.of();uploaded=false;triangles=0;}}
}
