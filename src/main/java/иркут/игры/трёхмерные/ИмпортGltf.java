package иркут.игры.трёхмерные;

import иркут.данные.*;
import иркут.цвета.Цвет;
import иркут.изображения.Изображение;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.*;
import иркут.рантайм.IrkutMetadata;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Ограниченный импорт статических треугольных примитивов glTF 2.0. Внешние URI не открываются. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.игры.трёхмерные")
public final class ИмпортGltf {
    private static final int LIMIT=64*1024*1024, COUNT=1_000_000;
    private ИмпортGltf() {}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Модель3D разобрать(String json, byte[] буфер, int сетка, int примитив) {
        if(json.length()>LIMIT || буфер.length>LIMIT) throw bad();
        return primitive(ФорматJson.разобрать(json),буфер,сетка,примитив);
    }
    private static Модель3D primitive(УзелДанных root,byte[] буфер,int сетка,int примитив){
        if(!root.поле("asset").поле("version").строка().equals("2.0") || root.есть("extensionsRequired") && root.поле("extensionsRequired").размер()!=0) throw bad();
        var buffers=root.поле("buffers"); if(buffers.размер()!=1) throw bad();
        int size=integer(buffers.элемент(0),"byteLength",-1); if(size<0 || size>буфер.length || буфер.length-size>3) throw bad();
        var p=root.поле("meshes").элемент(сетка).поле("primitives").элемент(примитив);
        if(integer(p,"mode",4)!=4 || p.есть("extensions") || p.есть("targets")) throw bad();
        var at=p.поле("attributes");
        for(String key:at.ключи())if(!java.util.Set.of("POSITION","NORMAL","TEXCOORD_0").contains(key))throw bad();
        float[] pos=vector(root,буфер,size,integer(at,"POSITION",-1),3);
        float[] uv=at.есть("TEXCOORD_0")?vector(root,буфер,size,integer(at,"TEXCOORD_0",-1),2):new float[0];
        // glTF UV origin is upper left; renderer uses OBJ convention (v=0 at bottom).
        for(int i=1;i<uv.length;i+=2) uv[i]=1-uv[i];
        int[] ix;
        if(p.есть("indices")) {
            var a=root.поле("accessors").элемент(integer(p,"indices",-1)); int c=integer(a,"componentType",-1);
            int bytes=switch(c){case 5121->1;case 5123->2;case 5125->4;default->throw bad();};
            var slice=access(root,буфер,size,a,"SCALAR",bytes,bytes);
            ix=new int[slice[2]]; var b=ByteBuffer.wrap(буфер).order(ByteOrder.LITTLE_ENDIAN);
            for(int i=0;i<ix.length;i++){int off=slice[0]+i*slice[1]; ix[i]=switch(bytes){case 1->Byte.toUnsignedInt(b.get(off));case 2->Short.toUnsignedInt(b.getShort(off));default->b.getInt(off);};}
        } else {ix=new int[pos.length/3];for(int i=0;i<ix.length;i++)ix[i]=i;}
        if(ix.length%3!=0) throw bad(); for(int i:ix) if(i<0||i>=pos.length/3)throw bad();
        float[] normals=at.есть("NORMAL")?vector(root,буфер,size,integer(at,"NORMAL",-1),3):normals(pos,ix);
        var material=new Материал3D().шероховатость(1).металличность(1);
        if(p.есть("material")) {
            var m=root.поле("materials").элемент(integer(p,"material",-1));
            if(m.есть("extensions")||m.есть("normalTexture")||m.есть("occlusionTexture")||m.есть("emissiveTexture")||(m.есть("alphaMode")&&!m.поле("alphaMode").строка().equals("OPAQUE"))) throw bad();
            material.двусторонний(m.есть("doubleSided")&&m.поле("doubleSided").логическое());
            if(m.есть("emissiveFactor")) material.свечение(color(m.поле("emissiveFactor"),3));
            if(m.есть("pbrMetallicRoughness")) {var f=m.поле("pbrMetallicRoughness"); if(f.есть("metallicRoughnessTexture"))throw bad();
                if(f.есть("baseColorTexture")){if(uv.length==0)throw bad();texture(root,буфер,size,f.поле("baseColorTexture"),material);}
                material.металличность(number(f,"metallicFactor",1)).шероховатость(number(f,"roughnessFactor",1));
                if(f.есть("baseColorFactor")) material.цвет(color(f.поле("baseColorFactor"),4));}
        }
        return new Модель3D(new Сетка3D(pos,normals,ix,uv),material);
    }
    /** GLB 2.0 с одним JSON и одним BIN блоком. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Модель3D из_glb(byte[] данные,int сетка,int примитив) {
        var pair=glb(данные);return primitive(pair.root(),pair.bytes(),сетка,примитив);
    }
    private record Binary(УзелДанных root,byte[] bytes) {}
    private static Binary glb(byte[] данные){
        if(данные.length<28||данные.length>LIMIT)throw bad();var b=ByteBuffer.wrap(данные).order(ByteOrder.LITTLE_ENDIAN);
        if(b.getInt()!=0x46546c67||b.getInt()!=2||b.getInt()!=данные.length)throw bad();
        int n=b.getInt();if(n<=0||n%4!=0||n>b.remaining()-4||b.getInt()!=0x4e4f534a)throw bad();byte[] j=new byte[n];b.get(j);
        if(b.remaining()<8)throw bad();n=b.getInt();if(n<0||n%4!=0||b.getInt()!=0x004e4942||n!=b.remaining())throw bad();byte[] data=new byte[n];b.get(data);
        String json=new String(j,StandardCharsets.UTF_8);var root=ФорматJson.разобрать(json);if(root.поле("buffers").элемент(0).есть("uri"))throw bad();return new Binary(root,data);
    }
    /** JSON glTF с единственным встроенным base64-буфером. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Модель3D из_gltf(String json,int сетка,int примитив) {
        var pair=embedded(json);return primitive(pair.root(),pair.bytes(),сетка,примитив);
    }
    private static Binary embedded(String json){
        if(json.length()>LIMIT)throw bad();var root=ФорматJson.разобрать(json);String uri=root.поле("buffers").элемент(0).поле("uri").строка();
        String prefix="data:application/octet-stream;base64,"; if(!uri.startsWith(prefix)){prefix="data:application/gltf-buffer;base64,";if(!uri.startsWith(prefix))throw bad();}
        return new Binary(root,Base64.getDecoder().decode(uri.substring(prefix.length())));
    }
    /** Статическая сцена glTF: иерархия TRS и все треугольные примитивы выбранной сцены. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static List<Модель3D> сцена_gltf(String json,int сцена){var p=embedded(json);return scene(p.root(),p.bytes(),сцена);}
    /** Статическая сцена GLB. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static List<Модель3D> сцена_glb(byte[] данные,int сцена){var p=glb(данные);return scene(p.root(),p.bytes(),сцена);}
    /** Статическая сцена с отдельно переданным бинарным буфером. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static List<Модель3D> разобрать_сцену(String json,byte[] буфер,int сцена){if(json.length()>LIMIT||буфер.length>LIMIT)throw bad();return scene(ФорматJson.разобрать(json),буфер,сцена);}
    private static List<Модель3D> scene(УзелДанных root,byte[] data,int index){
        if(!root.поле("asset").поле("version").строка().equals("2.0")||root.есть("extensionsRequired")&&root.поле("extensionsRequired").размер()!=0)throw bad();
        var nodes=root.поле("nodes");if(nodes.размер()>4096)throw bad();var seen=new boolean[nodes.размер()];var result=new ArrayList<Модель3D>();var budgets=new long[3];
        for(var id:root.поле("scenes").элемент(index).поле("nodes").элементы())node(root,data,nodes,seen,checkedId(id),null,result,budgets,0);
        return List.copyOf(result);
    }
    private static int checkedId(УзелДанных id){if(!id.целое_ли()||id.целое()<0||id.целое()>Integer.MAX_VALUE)throw bad();return (int)id.целое();}
    private static double[] tuple(УзелДанных n,String key,double... defaults){if(!n.есть(key))return defaults;var a=n.поле(key);if(a.размер()!=defaults.length)throw bad();for(int i=0;i<defaults.length;i++){double x=a.элемент(i).дробное();if(!Double.isFinite(x)||Math.abs(x)>1e12)throw bad();defaults[i]=x;}return defaults;}
    private static void node(УзелДанных root,byte[] data,УзелДанных nodes,boolean[] seen,int id,Преобразование3D parent,List<Модель3D> result,long[] budgets,int depth){
        if(depth>=256||id>=seen.length||seen[id])throw bad();seen[id]=true;var n=nodes.элемент(id);if(n.есть("matrix")||n.есть("skin")||n.есть("weights")||n.есть("extensions"))throw bad();
        var t=new Преобразование3D();t.родитель(parent);double[] pos=tuple(n,"translation",0,0,0),rot=tuple(n,"rotation",0,0,0,1),scale=tuple(n,"scale",1,1,1);t.положение(pos[0],pos[1],pos[2]);double len=Math.hypot(Math.hypot(rot[0],rot[1]),Math.hypot(rot[2],rot[3]));if(Math.abs(len-1)>1e-4)throw bad();t.поворот(new Кватернион(rot[0],rot[1],rot[2],rot[3]));t.масштаб(scale[0],scale[1],scale[2]);
        if(n.есть("mesh")){int mesh=integer(n,"mesh",-1);var primitives=root.поле("meshes").элемент(mesh).поле("primitives");for(int i=0;i<primitives.размер();i++){
            var p=primitives.элемент(i);var accessors=root.поле("accessors");int vertices=integer(accessors.элемент(integer(p.поле("attributes"),"POSITION",-1)),"count",-1),indices=p.есть("indices")?integer(accessors.элемент(integer(p,"indices",-1)),"count",-1):vertices;
            if(vertices<1||indices<1||result.size()>=256||(budgets[0]+=vertices)>2_000_000||(budgets[1]+=indices)>6_000_000)throw bad();
            var model=primitive(root,data,mesh,i);var im=model.материал().rawTexture();if(im!=null&&(budgets[2]+=(long)im.ширина()*im.высота())>16_000_000)throw bad();model.преобразование().родитель(t);result.add(model);
        }}
        if(n.есть("children"))for(var child:n.поле("children").элементы())node(root,data,nodes,seen,checkedId(child),t,result,budgets,depth+1);
    }
    private static РежимАдресацииТекстуры wrap(int value){return switch(value){case 33071->РежимАдресацииТекстуры.КРАЙ;case 10497->РежимАдресацииТекстуры.ПОВТОР;case 33648->РежимАдресацииТекстуры.ОТРАЖЕНИЕ;default->throw bad();};}
    private static void texture(УзелДанных root,byte[] buffer,int size,УзелДанных info,Материал3D material){
        if(integer(info,"texCoord",0)!=0||info.есть("extensions"))throw bad();
        var tex=root.поле("textures").элемент(integer(info,"index",-1));if(tex.есть("extensions"))throw bad();
        var image=root.поле("images").элемент(integer(tex,"source",-1));if(image.есть("extensions"))throw bad();
        byte[] encoded;String mime;
        if(image.есть("bufferView")){
            if(image.есть("uri"))throw bad();var view=root.поле("bufferViews").элемент(integer(image,"bufferView",-1));if(integer(view,"buffer",-1)!=0||view.есть("extensions")||view.есть("byteStride"))throw bad();int offset=integer(view,"byteOffset",0),length=integer(view,"byteLength",-1);if(length<=0||length>16*1024*1024||(long)offset+length>size)throw bad();encoded=Arrays.copyOfRange(buffer,offset,offset+length);mime=image.поле("mimeType").строка();
        }else{
            String uri=image.поле("uri").строка();int comma=uri.indexOf(',');if(comma<0||uri.length()>24*1024*1024)throw bad();String prefix=uri.substring(0,comma);mime=switch(prefix){case "data:image/png;base64"->"image/png";case "data:image/jpeg;base64"->"image/jpeg";default->throw bad();};if(image.есть("mimeType")&&!image.поле("mimeType").строка().equals(mime))throw bad();encoded=Base64.getDecoder().decode(uri.substring(comma+1));
        }
        if(encoded.length>16*1024*1024||encoded.length==0)throw bad();String format=switch(mime){case "image/png"->"png";case "image/jpeg"->"jpeg";default->throw bad();};
        try(var stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(encoded))){var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw bad();var reader=readers.next();try{if(!reader.getFormatName().equalsIgnoreCase(format))throw bad();reader.setInput(stream,true,true);int w=reader.getWidth(0),h=reader.getHeight(0);if(w<1||h<1||(long)w*h>4_000_000)throw bad();var im=reader.read(0);int[] pixels=im.getRGB(0,0,w,h,null,0,w);for(int i=0;i<pixels.length;i++)pixels[i]|=0xff000000;material.текстура(Изображение.из_argb(w,h,pixels));}finally{reader.dispose();}}catch(IOException e){throw new IllegalArgumentException("Некорректная текстура glTF",e);}
        var u=РежимАдресацииТекстуры.ПОВТОР;var v=u;var filter=ФильтрацияТекстуры3D.БИЛИНЕЙНАЯ;
        if(tex.есть("sampler")){var sampler=root.поле("samplers").элемент(integer(tex,"sampler",-1));u=wrap(integer(sampler,"wrapS",10497));v=wrap(integer(sampler,"wrapT",10497));int mag=integer(sampler,"magFilter",9729),min=integer(sampler,"minFilter",9729);if(mag!=9728&&mag!=9729||!Set.of(9728,9729,9984,9985,9986,9987).contains(min))throw bad();filter=mag==9728?ФильтрацияТекстуры3D.БЛИЖАЙШАЯ:ФильтрацияТекстуры3D.БИЛИНЕЙНАЯ;}
        material.адресация(u,v).фильтрация(filter);
    }
    private static IllegalArgumentException bad(){return new IllegalArgumentException("Некорректный или неподдерживаемый glTF 2.0");}
    private static int integer(УзелДанных a,String key,int fallback){if(!a.есть(key))return fallback;var item=a.поле(key);if(!item.целое_ли())throw bad();long v=item.целое();if(v<0||v>Integer.MAX_VALUE)throw bad();return (int)v;}
    private static double number(УзелДанных a,String key,double fallback){return a.есть(key)?a.поле(key).дробное():fallback;}
    private static int[] access(УзелДанных r,byte[] buf,int size,УзелДанных a,String type,int width,int align){
        if(a.есть("sparse")||a.есть("normalized")&&a.поле("normalized").логическое()||!a.поле("type").строка().equals(type))throw bad();
        var v=r.поле("bufferViews").элемент(integer(a,"bufferView",-1));if(integer(v,"buffer",-1)!=0||v.есть("extensions"))throw bad();
        int start=integer(v,"byteOffset",0), length=integer(v,"byteLength",-1), off=integer(a,"byteOffset",0), stride=integer(v,"byteStride",width), count=integer(a,"count",-1);
        if(count<1||count>COUNT||length<0||stride<width||stride>252||stride%align!=0||v.есть("byteStride")&&(off%stride+width>stride)||((long)start+off)%align!=0||(long)start+length>size||(long)off+(long)(count-1)*stride+width>length)throw bad();
        return new int[]{start+off,stride,count};
    }
    private static float[] vector(УзелДанных r,byte[] b,int size,int id,int dim){var a=r.поле("accessors").элемент(id);if(integer(a,"componentType",-1)!=5126)throw bad();int[] s=access(r,b,size,a,"VEC"+dim,dim*4,4);float[] out=new float[s[2]*dim];var bb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN);for(int i=0;i<s[2];i++)for(int j=0;j<dim;j++){float x=bb.getFloat(s[0]+i*s[1]+4*j);if(!Float.isFinite(x))throw bad();out[i*dim+j]=x;}return out;}
    private static float[] normals(float[] p,int[] ix){float[] n=new float[p.length];for(int i=0;i<ix.length;i+=3){int a=ix[i]*3,b=ix[i+1]*3,c=ix[i+2]*3;double x=p[b]-p[a],y=p[b+1]-p[a+1],z=p[b+2]-p[a+2],u=p[c]-p[a],v=p[c+1]-p[a+1],w=p[c+2]-p[a+2];for(int k:new int[]{a,b,c}){n[k]+=(float)(y*w-z*v);n[k+1]+=(float)(z*u-x*w);n[k+2]+=(float)(x*v-y*u);}}for(int i=0;i<n.length;i+=3){double len=Math.hypot(Math.hypot(n[i],n[i+1]),n[i+2]);if(len>0&&Double.isFinite(len)){n[i]/=len;n[i+1]/=len;n[i+2]/=len;}}return n;}
    private static Цвет color(УзелДанных f,int dim){if(f.размер()!=dim)throw bad();double[] v={0,0,0,1};for(int i=0;i<dim;i++){double x=f.элемент(i).дробное();if(!(x>=0&&x<=1))throw bad();v[i]=i==3?x:x<=.0031308?12.92*x:1.055*Math.pow(x,1/2.4)-.055;}return Цвет.из_нормализованного(v[0],v[1],v[2],dim==4?1:v[3]);}
}
