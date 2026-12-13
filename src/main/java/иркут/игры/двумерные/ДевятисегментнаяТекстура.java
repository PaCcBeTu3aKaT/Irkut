package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Масштабирует центральную часть и края, сохраняя размер углов, если позволяет целевой размер. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ДевятисегментнаяТекстура {
    private final ОбластьТекстуры region;private final int l,t,r,b;
    public ДевятисегментнаяТекстура(ОбластьТекстуры область,int лево,int верх,int право,int низ){region=Objects.requireNonNull(область);if(лево<0||верх<0||право<0||низ<0||(long)лево+право>=region.ширина()||(long)верх+низ>=region.высота())throw new IllegalArgumentException("Границы текстуры");l=лево;t=верх;r=право;b=низ;}
    public void рисовать(Холст холст,double x,double y,double ширина,double высота){
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(ширина)||!Double.isFinite(высота)||ширина<0||высота<0||!Double.isFinite(x+ширина)||!Double.isFinite(y+высота))throw new IllegalArgumentException("Размер текстуры");Objects.requireNonNull(холст);
        double sx=l+r==0?1:Math.min(1,ширина/(l+r)),sy=t+b==0?1:Math.min(1,высота/(t+b));
        int[] ix={0,l,region.ширина()-r,region.ширина()},iy={0,t,region.высота()-b,region.высота()};double[] dx={0,l*sx,Math.max(l*sx,ширина-r*sx),ширина},dy={0,t*sy,Math.max(t*sy,высота-b*sy),высота};
        for(int j=0;j<3;j++)for(int i=0;i<3;i++)if(ix[i+1]>ix[i]&&iy[j+1]>iy[j]&&dx[i+1]>dx[i]&&dy[j+1]>dy[j])region.вырезать(ix[i],iy[j],ix[i+1]-ix[i],iy[j+1]-iy[j]).рисовать(холст,x+dx[i],y+dy[j],dx[i+1]-dx[i],dy[j+1]-dy[j]);
    }
}
