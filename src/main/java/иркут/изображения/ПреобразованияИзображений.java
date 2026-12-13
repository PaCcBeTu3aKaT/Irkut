package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.image.*;
import java.util.Objects;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ПреобразованияИзображений {
    private ПреобразованияИзображений(){}
    static Object interpolation(String mode){return switch(mode.toLowerCase(java.util.Locale.ROOT)){case "ближайший"->RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR;case "билинейный"->RenderingHints.VALUE_INTERPOLATION_BILINEAR;case "бикубический"->RenderingHints.VALUE_INTERPOLATION_BICUBIC;default->throw new IllegalArgumentException("Интерполяция");};}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение масштабировать(Изображение src,int w,int h,String mode){Object hint=interpolation(mode);Изображение out=new Изображение(w,h);if(w==src.ширина()&&h==src.высота())return src.копия();if(hint==RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR){int[] a=src.raw(),b=out.raw();for(int y=0;y<h;y++)for(int x=0;x<w;x++)b[y*w+x]=a[(int)(((2L*y+1)*src.высота())/(2L*h))*src.ширина()+(int)(((2L*x+1)*src.ширина())/(2L*w))];return out;}Graphics2D g=out.графический_контекст();try{g.setComposite(AlphaComposite.Src);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,hint);g.drawImage(src.копия_awt(),0,0,w,h,null);}finally{g.dispose();}return out;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение отразить(Изображение src,boolean horizontal,boolean vertical){int w=src.ширина(),h=src.высота();Изображение out=new Изображение(w,h);for(int y=0;y<h;y++)for(int x=0;x<w;x++)out.raw()[y*w+x]=src.raw()[(vertical?h-1-y:y)*w+(horizontal?w-1-x:x)];return out;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение повернуть_четверть(Изображение src,int turns){int t=Math.floorMod(turns,4),w=src.ширина(),h=src.высота();if(t==0)return src.копия();Изображение out=new Изображение(t%2==0?w:h,t%2==0?h:w);for(int y=0;y<h;y++)for(int x=0;x<w;x++){int u=t==1?h-1-y:t==2?w-1-x:y,v=t==1?x:t==2?h-1-y:w-1-x;out.raw()[v*out.ширина()+u]=src.raw()[y*w+x];}return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") private static Изображение rotateQuarter(Изображение src,int turns){return повернуть_четверть(src,turns);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение повернуть(Изображение src,double degrees){if(!Double.isFinite(degrees))throw new IllegalArgumentException("Угол");double d=degrees%360;if(d%90==0)return rotateQuarter(src,(int)(d/90));double a=Math.toRadians(d),w=src.ширина(),h=src.высота();Изображение out=new Изображение((int)Math.ceil(Math.abs(w*Math.cos(a))+Math.abs(h*Math.sin(a))),(int)Math.ceil(Math.abs(w*Math.sin(a))+Math.abs(h*Math.cos(a))));Graphics2D g=out.графический_контекст();try{g.setComposite(AlphaComposite.Src);g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);g.translate(out.ширина()/2.0,out.высота()/2.0);g.rotate(a);g.translate(-w/2,-h/2);g.drawImage(src.копия_awt(),0,0,null);}finally{g.dispose();}return out;}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение маска(Изображение src,Изображение mask){if(src.ширина()!=mask.ширина()||src.высота()!=mask.высота())throw new IllegalArgumentException("Размер маски");Изображение out=src.копия();int[] a=out.raw(),b=mask.raw();for(int i=0;i<a.length;i++)a[i]=(a[i]&0xffffff)|(((a[i]>>>24)*(b[i]>>>24)+127)/255<<24);return out;}
    

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение масштабировать(Изображение src,int w,int h,РежимМасштабирования mode){return масштабировать(src,w,h,mode.имя());}
}
