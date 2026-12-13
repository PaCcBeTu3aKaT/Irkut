package иркут.графика.vulkan;
import иркут.рантайм.IrkutMetadata;
import иркут.графика.шейдеры.КомпиляторШейдеров;
import иркут.графика.шейдеры.ВидШейдера;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
/** Ограниченный фрагментный шейдер: выражение GLSL типа vec4 с фиксированным входом texel, color, uv. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика.vulkan")
public final class ФрагментныйШейдерVulkan {
    private static final Pattern TOKEN=Pattern.compile("(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?|[A-Za-z_][A-Za-z_0-9]*|[+*/(),.\\-]");
    private static final Set<String> WORDS=Set.of("texel","color","uv","vec2","vec3","vec4","float","abs","min","max","clamp","mix","step","smoothstep","floor","ceil","fract","sqrt","pow","sin","cos","dot","length","normalize","mod","sign");
    private final byte[] code;
    private ФрагментныйШейдерVulkan(byte[] code){this.code=code.clone();}
    byte[] код(){return code.clone();}
    /** Компилирует выражение, не допускающее операторов присваивания, директив, циклов и дополнительных ресурсов. */
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static ФрагментныйШейдерVulkan скомпилировать(КомпиляторШейдеров компилятор,String выражение){
        Objects.requireNonNull(компилятор);Objects.requireNonNull(выражение);
        if(выражение.isBlank()||выражение.length()>4096||выражение.contains("++")||выражение.contains("--"))throw new IllegalArgumentException("Размер выражения шейдера");
        var matcher=TOKEN.matcher(выражение);StringBuilder normalized=new StringBuilder();int end=0,depth=0,count=0;boolean member=false;
        while(matcher.find()){
            if(!выражение.substring(end,matcher.start()).isBlank()||++count>512)throw new IllegalArgumentException("Недопустимый токен шейдера");
            String token=matcher.group();end=matcher.end();
            if(member&&!token.matches("(?:[xyzw]{1,4}|[rgba]{1,4}|[stpq]{1,4})"))throw new IllegalArgumentException("Недопустимый компонент");
            if(Character.isLetter(token.charAt(0))||token.charAt(0)=='_'){if(!member&&!WORDS.contains(token))throw new IllegalArgumentException("Недопустимое имя в выражении: "+token);}
            if(token.equals("(")&&++depth>32)throw new IllegalArgumentException("Глубина выражения");
            if(token.equals(")")&&--depth<0)throw new IllegalArgumentException("Несогласованные скобки");
            member=token.equals(".");normalized.append(token).append(' ');
        }
        if(depth!=0||member||count==0||!выражение.substring(end).isBlank())throw new IllegalArgumentException("Некорректное выражение");
        String source="""
                #version 450
                layout(set=0,binding=0) uniform sampler2D imageSampler;
                layout(location=0) in vec4 color;
                layout(location=1) in vec2 uv;
                layout(location=0) out vec4 outputColor;
                void main(){vec4 texel=texture(imageSampler,uv);outputColor=
                """+normalized+";}\n";
        return new ФрагментныйШейдерVulkan(компилятор.скомпилировать(source,ВидШейдера.ФРАГМЕНТНЫЙ));
    }
}
