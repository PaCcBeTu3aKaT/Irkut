package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import javax.imageio.*;
import javax.imageio.stream.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class ФорматыИзображений {
    private ФорматыИзображений(){}
    private static String format(String s){String f=s.toLowerCase(java.util.Locale.ROOT);if(f.equals("jpg"))f="jpeg";if(f.equals("tif"))f="tiff";if(!java.util.Set.of("png","jpeg","bmp","gif","tiff").contains(f))throw new IllegalArgumentException("Неподдерживаемый формат: "+s);return f;}
    private static Изображение decodeStream(ImageInputStream stream) throws IOException{if(stream==null)throw new IOException("Не удалось открыть поток");var readers=ImageIO.getImageReaders(stream);if(!readers.hasNext())throw new IOException("Неизвестный формат изображения");ImageReader reader=readers.next();try{String f=format(reader.getFormatName());reader.setInput(stream,true,true);Изображение.validateSize(reader.getWidth(0),reader.getHeight(0));return Изображение.из_awt(reader.read(0));}finally{reader.dispose();}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение читать(String path) throws IOException{try(ImageInputStream in=ImageIO.createImageInputStream(Path.of(path).toFile())){return decodeStream(in);}}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Изображение декодировать(byte[] data) throws IOException{try(var in=new MemoryCacheImageInputStream(new ByteArrayInputStream(data))){return decodeStream(in);}}
    
    private static BufferedImage opaque(Изображение src,Цвет bg){if(bg.альфа()!=255)throw new IllegalArgumentException("Фон должен быть непрозрачным");BufferedImage out=new BufferedImage(src.ширина(),src.высота(),BufferedImage.TYPE_INT_RGB);int[] a=src.raw(),b=((DataBufferInt)out.getRaster().getDataBuffer()).getData();for(int i=0;i<a.length;i++){int p=a[i];b[i]=(p>>>24)==255?p:Цвет.из_argb8888(p).поверх(bg).argb8888();}return out;}
    private static void encodeStream(Изображение src,ImageOutputStream stream,String f,double quality,Цвет background) throws IOException{if(stream==null)throw new IOException("Не удалось открыть поток");f=format(f);if(!(quality>=0&&quality<=1))throw new IllegalArgumentException("Качество 0–1");var writers=ImageIO.getImageWritersByFormatName(f);if(!writers.hasNext())throw new IOException("Нет кодировщика "+f);ImageWriter writer=writers.next();try{writer.setOutput(stream);ImageWriteParam param=writer.getDefaultWriteParam();if(f.equals("jpeg")){param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);param.setCompressionQuality((float)quality);}BufferedImage b=f.equals("jpeg")||f.equals("bmp")?opaque(src,background):src.копия_awt();writer.write(null,new IIOImage(b,null,null),param);stream.flush();}finally{writer.dispose();}}
    private static void save(Изображение src,String path,String f,double q,Цвет bg) throws IOException{Path target=Path.of(path).toAbsolutePath();Path tmp=Files.createTempFile(target.getParent(),".irk-image-",".tmp");try{try(var out=ImageIO.createImageOutputStream(tmp.toFile())){encodeStream(src,out,f,q,bg);}try{Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}}
    public static void записать(Изображение src,String path,String f) throws IOException{save(src,path,f,.92,Цвета.БЕЛЫЙ);}
    
    public static void записать_jpeg(Изображение src,String path,double quality,Цвет background) throws IOException{save(src,path,"jpeg",quality,background);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static byte[] кодировать(Изображение src,String f) throws IOException{var bytes=new ByteArrayOutputStream();try(var stream=new MemoryCacheImageOutputStream(bytes)){encodeStream(src,stream,f,.92,Цвета.БЕЛЫЙ);}return bytes.toByteArray();}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static String[] форматы(){return new String[]{"png","jpeg","bmp","gif","tiff"};}
    
}
