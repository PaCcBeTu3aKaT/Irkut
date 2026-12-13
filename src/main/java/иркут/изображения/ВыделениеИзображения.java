package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Операции над масками выделения; прямоугольник и эллипс с дискретным покрытием по центру пикселя. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ВыделениеИзображения {
    private ВыделениеИзображения(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения прямоугольник(int ширина,int высота,int x,int y,int w,int h){Изображение.validateSize(ширина,высота);if(w<0||h<0)throw new IllegalArgumentException("Размер области");byte[] b=new byte[ширина*высота];int x0=Math.max(0,x),x1=(int)Math.min(ширина,(long)x+w),y0=Math.max(0,y),y1=(int)Math.min(высота,(long)y+h);if(x0<x1&&y0<y1)for(int j=y0;j<y1;j++)java.util.Arrays.fill(b,j*ширина+x0,j*ширина+x1,(byte)255);return new МаскаИзображения(ширина,высота,b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения эллипс(int ширина,int высота,double x,double y,double rx,double ry){Изображение.validateSize(ширина,высота);if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(rx)||!Double.isFinite(ry)||rx<=0||ry<=0)throw new IllegalArgumentException("Геометрия эллипса");byte[] b=new byte[ширина*высота];for(int j=0;j<высота;j++)for(int i=0;i<ширина;i++){double dx=(i+.5-x)/rx,dy=(j+.5-y)/ry;if(dx*dx+dy*dy<=1)b[j*ширина+i]=(byte)255;}return new МаскаИзображения(ширина,высота,b);}
    private static МаскаИзображения объединить(МаскаИзображения a,МаскаИзображения b,int операция){if(a.ширина()!=b.ширина()||a.высота()!=b.высота())throw new IllegalArgumentException("Размер маски");byte[] out=new byte[a.ширина()*a.высота()];for(int i=0;i<out.length;i++){int x=a.покрытие(i),y=b.покрытие(i);out[i]=(byte)(операция==0?Math.max(x,y):операция==1?Math.min(x,y):Math.max(0,x-y));}return new МаскаИзображения(a.ширина(),a.высота(),out);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения объединение(МаскаИзображения первая,МаскаИзображения вторая){return объединить(первая,вторая,0);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения пересечение(МаскаИзображения первая,МаскаИзображения вторая){return объединить(первая,вторая,1);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения вычитание(МаскаИзображения первая,МаскаИзображения вторая){return объединить(первая,вторая,2);}
}
