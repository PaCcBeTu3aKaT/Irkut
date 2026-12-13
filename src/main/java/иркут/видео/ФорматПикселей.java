package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public enum ФорматПикселей {
 RGBA8(4, false,8), NV12(1,true,8), P010(2,true,10);
 private final int bytes,depth; private final boolean planar;
 ФорматПикселей(int bytes,boolean planar,int depth){this.bytes=bytes;this.planar=planar;this.depth=depth;}
 public int глубина(){return depth;} public boolean двухплоскостный(){return planar;}
 public int минимальная_строка(int w){if(w<1||(planar&&(w&1)!=0))throw new IllegalArgumentException("Ширина");return Math.multiplyExact(w,bytes);}
 public long размер(int w,int h,int stride){if(h<1||stride<минимальная_строка(w)||(planar&&((h&1)!=0||stride%bytes!=0)))throw new IllegalArgumentException("Размер/stride");return Math.multiplyExact((long)stride,planar?Math.addExact((long)h,h/2L):h);}
}
