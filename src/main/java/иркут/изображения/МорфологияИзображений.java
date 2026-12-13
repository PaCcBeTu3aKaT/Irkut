package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Эрозия и дилатация масок прямоугольным окном с повторением края, два линейных прохода. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class МорфологияИзображений {
    private МорфологияИзображений(){}
    private static byte[] проход(byte[] src,int w,int h,int radius,boolean horizontal,boolean maximum){byte[] dst=new byte[src.length];int lines=horizontal?h:w,len=horizontal?w:h;int[] queue=new int[len];for(int l=0;l<lines;l++){int head=0,tail=0,right=-1;for(int j=0;j<len;j++){int end=Math.min(len-1,j+radius),start=Math.max(0,j-radius);while(head<tail&&queue[head]<start)head++;while(right<end){right++;int v=src[horizontal?l*w+right:right*w+l]&255;while(head<tail){int q=queue[tail-1],prev=src[horizontal?l*w+q:q*w+l]&255;if(maximum?prev>v:prev<v)break;tail--;}queue[tail++]=right;}int q=queue[head];dst[horizontal?l*w+j:j*w+l]=src[horizontal?l*w+q:q*w+l];}}return dst;}
    private static МаскаИзображения выполнить(МаскаИзображения m,int r,boolean max){if(r<0||r>4096)throw new IllegalArgumentException("Радиус 0–4096");if(r==0)return m;int w=m.ширина(),h=m.высота();return new МаскаИзображения(w,h,проход(проход(m.в_массив(),w,h,r,true,max),w,h,r,false,max));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения эрозия(МаскаИзображения маска,int радиус){return выполнить(маска,радиус,false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения дилатация(МаскаИзображения маска,int радиус){return выполнить(маска,радиус,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения открытие(МаскаИзображения маска,int радиус){return дилатация(эрозия(маска,радиус),радиус);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static МаскаИзображения закрытие(МаскаИзображения маска,int радиус){return эрозия(дилатация(маска,радиус),радиус);}
}
