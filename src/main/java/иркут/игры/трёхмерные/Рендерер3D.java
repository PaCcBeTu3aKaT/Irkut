package иркут.игры.трёхмерные;

import иркут.графика.Холст;
import иркут.изображения.Изображение;
import java.util.Arrays;
import иркут.математика.Вектор3;
import иркут.математика.Вектор4;
import иркут.математика.Матрица4;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Программный 3D-рендерер на {@link Холст} (буфер глубины, отсечение в однородных координатах, локальное освещение).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Рендерер3D {
    private static final class Треугольник {
        final double depth;
        final double[] xy;
        final Цвет fill;
        final Цвет edge;
        final double[] z;
        final double[][] uvw;
        final int[] tex;
        final int tw,th;
        final double[] light;
        final РежимАдресацииТекстуры wrapU,wrapV;
        final ФильтрацияТекстуры3D filter;

        Треугольник(double depth, double[] xy, double[] z, Цвет fill, Цвет edge,double[][] uvw,int[] tex,int tw,int th,double[] light,Материал3D mat) {
            this.depth = depth;
            this.xy = xy;
            this.z = z;
            this.fill = fill;
            this.edge = edge;
            this.uvw=uvw;this.tex=tex;this.tw=tw;this.th=th;this.light=light;this.wrapU=mat.адресация_горизонтальная();this.wrapV=mat.адресация_вертикальная();this.filter=mat.фильтрация();
        }
    }

    private boolean wireframe;
    private double ambient = 0.25;

    public boolean каркас() { return wireframe; }
    public void каркас(boolean значение) { this.wireframe = значение; }

    public double фоновый_свет() { return ambient; }
    public void фоновый_свет(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Фоновый свет должен быть в [0, 1]");
        }
        this.ambient = значение;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отрисовать(
            Холст холст,
            Камера3D камера,
            List<Модель3D> модели,
            List<ИсточникСвета3D> источники_света,
            int ширина,
            int высота) {
        Objects.requireNonNull(холст, "холст");
        Objects.requireNonNull(камера, "камера");
        Objects.requireNonNull(модели, "модели");
        Objects.requireNonNull(источники_света, "источники_света");
        if (ширина <= 0 || высота <= 0) {
            throw new IllegalArgumentException("Размеры экрана должны быть положительными");
        }

        if ((long) ширина * высота > Изображение.МАКСИМУМ_ПИКСЕЛЕЙ) throw new IllegalArgumentException("Слишком большой кадр");
        List<Треугольник> queue = new ArrayList<>();
        Матрица4 vp = камера.матрица_камеры();
        for (Модель3D model : модели) {
            if (!model.видима()) continue;
            Матрица4 modelMat = model.преобразование().мировая_матрица();
            float[] verts = model.сетка().rawPositions();
            int[] idx = model.сетка().rawIndices();
            Цвет base = model.материал().цвет();
            boolean doubleSided = model.материал().двусторонний();
            float[] uv=model.сетка().rawUV();
            Изображение texture=uv.length==0?null:model.материал().rawTexture();
            int[] tex=texture==null?null:texture.в_argb();
            int tw=texture==null?0:texture.ширина(),th=texture==null?0:texture.высота();

            for (int i = 0; i < idx.length; i += 3) {
                Вектор3 w0 = transformPoint(modelMat, verts, idx[i]);
                Вектор3 w1 = transformPoint(modelMat, verts, idx[i + 1]);
                Вектор3 w2 = transformPoint(modelMat, verts, idx[i + 2]);

                Вектор3 normal = w1.вычесть(w0).векторное(w2.вычесть(w0)).нормализовать();
                if(normal.длина()==0f) continue;
                Вектор3 center=w0.сложить(w1).сложить(w2).умножить(1f/3f);
                Вектор3 view=камера.позиция().вычесть(center).нормализовать();
                if(doubleSided && normal.скалярное(view)<0) normal=normal.умножить(-1f);
                double[] light=lighting(model.материал(),normal,center,view,источники_света);
                Цвет lit=Цвет.из_argb8888(shaded(base.argb8888(),0xffffffff,light));
                List<double[]> poly=List.of(clipPoint(vp,w0,uv,idx[i]),clipPoint(vp,w1,uv,idx[i+1]),clipPoint(vp,w2,uv,idx[i+2]));
                for(int plane=0;plane<6&&!poly.isEmpty();plane++)poly=clip(poly,plane);
                for(int k=1;k+1<poly.size();k++){
                    double[][] v={poly.get(0),poly.get(k),poly.get(k+1)};
                    if(v[0][3]<=1e-12||v[1][3]<=1e-12||v[2][3]<=1e-12)continue;
                    double[] xy=new double[6],z=new double[3];
                    double[][] uvw=new double[3][3];
                    for(int j=0;j<3;j++){
                        xy[j*2]=(v[j][0]/v[j][3]*.5+.5)*ширина;
                        xy[j*2+1]=(.5-v[j][1]/v[j][3]*.5)*высота;
                        z[j]=v[j][2]/v[j][3];
                        uvw[j][0]=1/v[j][3];uvw[j][1]=v[j][4]*uvw[j][0];uvw[j][2]=v[j][5]*uvw[j][0];
                    }
                    double area=edge(xy[0],xy[1],xy[2],xy[3],xy[4],xy[5]);
                    if(!Double.isFinite(area)||Math.abs(area)<1e-10||(!doubleSided&&area>=0))continue;
                    queue.add(new Треугольник((z[0]+z[1]+z[2])/3,xy,z,lit,base,uvw,tex,tw,th,light,model.материал()));
                }
            }
        }
        if(wireframe){
            queue.sort(Comparator.<Треугольник>comparingDouble(t->t.depth).reversed());
            for(var t:queue)холст.многоугольник(t.xy,t.edge,1.0);
            return;
        }
        int[] pixels=new int[Math.multiplyExact(ширина,высота)];
        double[] depth=new double[pixels.length];Arrays.fill(depth,Double.POSITIVE_INFINITY);
        for(var t:queue)if(t.fill.альфа()==255)raster(t,pixels,depth,ширина,высота,true);
        queue.sort(Comparator.<Треугольник>comparingDouble(t->t.depth).reversed());
        for(var t:queue)if(t.fill.альфа()>0&&(t.fill.альфа()<255||t.tex!=null))raster(t,pixels,depth,ширина,высота,false);
        холст.рисовать_изображение(Изображение.из_argb(ширина,высота,pixels),0,0,ширина,высота);
    }
    static double[] clipPoint(Матрица4 m,Вектор3 p,float[] uv,int i){
        Вектор4 v=m.преобразовать(new Вектор4(p.getX(),p.getY(),p.getZ(),1));
        return new double[]{v.getX(),v.getY(),v.getZ(),v.getW(),uv.length==0?0:uv[2*i],uv.length==0?0:uv[2*i+1]};
    }
    private static double distance(double[] v,int p){return v[3]+(p%2==0?v[p/2]:-v[p/2]);}
    static List<double[]> clip(List<double[]> in,int p){
        List<double[]> out=new ArrayList<>();double[] prev=in.getLast();double dp=distance(prev,p);
        for(double[] cur:in){double dc=distance(cur,p);
            if((dp>=0)!=(dc>=0)){double t=dp/(dp-dc);double[] q=new double[6];for(int j=0;j<6;j++)q[j]=prev[j]+t*(cur[j]-prev[j]);out.add(q);}
            if(dc>=0)out.add(cur);prev=cur;dp=dc;
        }return out;
    }
    private static double edge(double ax,double ay,double bx,double by,double x,double y){return (bx-ax)*(y-ay)-(by-ay)*(x-ax);}
    private static boolean inside(double e,double ax,double ay,double bx,double by){return e>0||(e==0&&(by<ay||(by==ay&&bx>ax)));}
    private static void raster(Треугольник t,int[] pixels,double[] depth,int w,int h,boolean opaque){
        double[] p=t.xy,z=t.z;int a=0,b=1,c=2;
        if(edge(p[0],p[1],p[2],p[3],p[4],p[5])<0){b=2;c=1;}
        double ax=p[2*a],ay=p[2*a+1],bx=p[2*b],by=p[2*b+1],cx=p[2*c],cy=p[2*c+1],area=edge(ax,ay,bx,by,cx,cy);
        int x0=Math.max(0,(int)Math.floor(Math.min(ax,Math.min(bx,cx)))),x1=Math.min(w-1,(int)Math.ceil(Math.max(ax,Math.max(bx,cx))));
        int y0=Math.max(0,(int)Math.floor(Math.min(ay,Math.min(by,cy)))),y1=Math.min(h-1,(int)Math.ceil(Math.max(ay,Math.max(by,cy))));
        int color=t.fill.argb8888();
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++){
            double e0=edge(bx,by,cx,cy,x+.5,y+.5),e1=edge(cx,cy,ax,ay,x+.5,y+.5),e2=edge(ax,ay,bx,by,x+.5,y+.5);
            if(!inside(e0,bx,by,cx,cy)||!inside(e1,cx,cy,ax,ay)||!inside(e2,ax,ay,bx,by))continue;
            double d=(e0*z[a]+e1*z[b]+e2*z[c])/area;int i=y*w+x;
            if(d>=depth[i])continue;
            if(t.tex!=null){
                double[][] q=t.uvw;
                double den=e0*q[a][0]+e1*q[b][0]+e2*q[c][0];
                double u=(e0*q[a][1]+e1*q[b][1]+e2*q[c][1])/den,v=(e0*q[a][2]+e1*q[b][2]+e2*q[c][2])/den;
                color=shaded(t.edge.argb8888(),sample(t,u,1-v),t.light);
            }
            int alpha=color>>>24;
            if(opaque){if(alpha==255){depth[i]=d;pixels[i]=color;}}else if(alpha>0&&alpha<255)pixels[i]=over(color,pixels[i]);
        }
    }
    private static double wrapped(double x,РежимАдресацииТекстуры mode){return switch(mode){case КРАЙ->Math.max(0,Math.min(1,x));case ПОВТОР->x-Math.floor(x);case ОТРАЖЕНИЕ->{double t=x-2*Math.floor(x/2);yield t<=1?t:2-t;}};}
    private static int address(int x,int n,РежимАдресацииТекстуры mode){return switch(mode){case КРАЙ->Math.max(0,Math.min(n-1,x));case ПОВТОР->Math.floorMod(x,n);case ОТРАЖЕНИЕ->{int t=Math.floorMod(x,2*n);yield t<n?t:2*n-1-t;}};}
    private static int sample(Треугольник t,double u,double v){
        u=wrapped(u,t.wrapU);v=wrapped(v,t.wrapV);
        if(t.filter==ФильтрацияТекстуры3D.БЛИЖАЙШАЯ){int x=address((int)Math.floor(u*t.tw),t.tw,t.wrapU),y=address((int)Math.floor(v*t.th),t.th,t.wrapV);return t.tex[y*t.tw+x];}
        double x=u*t.tw-.5,y=v*t.th-.5;int x0=(int)Math.floor(x),y0=(int)Math.floor(y);double fx=x-x0,fy=y-y0;
        int ax=address(x0,t.tw,t.wrapU),bx=address(x0+1,t.tw,t.wrapU),ay=address(y0,t.th,t.wrapV),by=address(y0+1,t.th,t.wrapV);
        int a=t.tex[ay*t.tw+ax],b=t.tex[ay*t.tw+bx],c=t.tex[by*t.tw+ax],d=t.tex[by*t.tw+bx],result=0;
        for(int shift=0;shift<=24;shift+=8){double p=(a>>>shift)&255,q=(b>>>shift)&255,r=(c>>>shift)&255,s=(d>>>shift)&255;if(shift!=24){p=linear((int)p);q=linear((int)q);r=linear((int)r);s=linear((int)s);}double value=(p*(1-fx)+q*fx)*(1-fy)+(r*(1-fx)+s*fx)*fy;if(shift!=24)value=255*srgb(value);result|=(int)Math.round(value)<<shift;}return result;
    }
    private static int over(int src,int dst){double a=(src>>>24)/255.0,b=(dst>>>24)/255.0,o=a+b*(1-a);if(o==0)return 0;int r=(int)Math.round(o*255)<<24;for(int s=0;s<=16;s+=8)r|=(int)Math.round((((src>>>s)&255)*a+((dst>>>s)&255)*b*(1-a))/o)<<s;return r;}

    static Вектор3 transformPoint(Матрица4 m, float[] v, int index) {
        int o = index * 3;
        Вектор4 r = m.преобразовать(new Вектор4(v[o], v[o + 1], v[o + 2], 1.0f));
        return new Вектор3(r.getX(), r.getY(), r.getZ());
    }

    private static double linear(int c){double s=c/255.0;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
    private static double srgb(double v){v=Math.max(0,Math.min(1,v));return v<=.0031308?12.92*v:1.055*Math.pow(v,1/2.4)-.055;}
    double[] lighting(Материал3D mat,Вектор3 normal,Вектор3 pos,Вектор3 view,List<ИсточникСвета3D> lights){
        Цвет base=mat.цвет(),em=mat.свечение();double metal=mat.металличность(),rough=Math.max(.045,mat.шероховатость());
        double[] coeff={linear(em.красный()),linear(em.зелёный()),linear(em.синий()),ambient*(1-metal),ambient*(1-metal),ambient*(1-metal),0,0,0};
        double nv=Math.max(0,normal.скалярное(view));
        for(var light:lights){
            Вектор3 l=light.направленный_ли()?light.направление().умножить(-1f).нормализовать():light.позиция().вычесть(pos).нормализовать();
            double nl=Math.max(0,normal.скалярное(l));if(nl<=0||nv<=0)continue;
            Вектор3 half=l.сложить(view).нормализовать();double nh=Math.max(0,normal.скалярное(half)),vh=Math.max(0,view.скалярное(half));
            double a2=Math.pow(rough,4),den=nh*nh*(a2-1)+1,D=a2/(Math.PI*den*den),k=(rough+1)*(rough+1)/8,G=nv/(nv*(1-k)+k)*nl/(nl*(1-k)+k);
            double[] lc={linear(light.цвет().красный()),linear(light.цвет().зелёный()),linear(light.цвет().синий())};
            double p=Math.pow(1-vh,5),fc=p+.04*(1-metal)*(1-p),fa=metal*(1-p),spec=D*G/Math.max(1e-8,4*nv*nl),diff=(1-metal)/Math.PI;
            for(int i=0;i<3;i++){double factor=lc[i]*light.интенсивность()*nl;coeff[i]+=spec*fc*factor;coeff[i+3]+=(diff*(1-fc)+spec*fa)*factor;coeff[i+6]-=diff*fa*factor;}
        }
        return coeff;
    }
    static int shaded(int base,int tex,double[] coeff){
        int result=((int)Math.round((base>>>24)*(tex>>>24)/255.0))<<24;
        for(int i=0;i<3;i++){
            int shift=16-i*8;double a=linear((base>>>shift)&255)*linear((tex>>>shift)&255);
            result|=((int)Math.round(255*srgb(coeff[i]+coeff[i+3]*a+coeff[i+6]*a*a)))<<shift;
        }
        return result;
    }
}
