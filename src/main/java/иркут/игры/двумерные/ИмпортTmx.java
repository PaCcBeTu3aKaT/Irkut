package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.игры.Прямоугольник;
import иркут.цвета.Цвет;

/** Импорт конечных ортогональных TMX-карт с одним предоставленным набором плиток и CSV-слоями. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ИмпортTmx {
    private ИмпортTmx(){}
    private static int integer(org.w3c.dom.Element e,String n){return Integer.parseInt(e.getAttribute(n));}
    private static List<org.w3c.dom.Element> children(org.w3c.dom.Element e){var out=new ArrayList<org.w3c.dom.Element>();for(var n=e.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof org.w3c.dom.Element el)out.add(el);return out;}
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull") public static ПлиточнаяКарта читать(String xml,НаборПлиток набор){
        Objects.requireNonNull(xml);Objects.requireNonNull(набор);if(xml.length()>16_000_000)throw new IllegalArgumentException("Размер TMX");
        try{
            var f=javax.xml.parsers.DocumentBuilderFactory.newInstance();f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD,"");f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");f.setAttribute("jdk.xml.maxElementDepth",64);f.setAttribute("jdk.xml.elementAttributeLimit",64);f.setXIncludeAware(false);f.setExpandEntityReferences(false);var builder=f.newDocumentBuilder();builder.setErrorHandler(new org.xml.sax.helpers.DefaultHandler(){@Override public void fatalError(org.xml.sax.SAXParseException e)throws org.xml.sax.SAXException{throw e;}});
            var root=builder.parse(new org.xml.sax.InputSource(new java.io.StringReader(xml))).getDocumentElement();
            if(!root.getTagName().equals("map")||!root.getAttribute("orientation").equals("orthogonal")||!(root.getAttribute("infinite").isEmpty()||root.getAttribute("infinite").equals("0")))throw new IllegalArgumentException("Только конечная ортогональная карта");
            int w=integer(root,"width"),h=integer(root,"height");if(w<=0||h<=0||(long)w*h>1_000_000||integer(root,"tilewidth")!=набор.ширина_плитки()||integer(root,"tileheight")!=набор.высота_плитки())throw new IllegalArgumentException("Размер карты или плитки");
            var items=children(root);int first=0,count=0;for(var e:items)if(e.getTagName().equals("tileset")){if(first!=0)throw new IllegalArgumentException("Один набор плиток");first=integer(e,"firstgid");if(first<=0)throw new IllegalArgumentException("firstgid");}else if(e.getTagName().equals("layer"))count++;else if(!e.getTagName().equals("properties"))throw new IllegalArgumentException("Неподдерживаемый элемент карты: "+e.getTagName());
            if(first==0||count==0||count>16||(long)w*h*count>4_000_000)throw new IllegalArgumentException("Слои или набор плиток");
            var map=new ПлиточнаяКарта(набор,w,h);
            for(var e:items)if(e.getTagName().equals("layer")){
                if(e.hasAttribute("tintcolor")||e.hasAttribute("blendmode")&&!e.getAttribute("blendmode").equals("normal"))throw new IllegalArgumentException("Режим оформления слоя");
                if(integer(e,"width")!=w||integer(e,"height")!=h)throw new IllegalArgumentException("Размер слоя");for(String attr:List.of("x","y","offsetx","offsety"))if(e.hasAttribute(attr)&&Double.parseDouble(e.getAttribute(attr))!=0)throw new IllegalArgumentException("Смещение слоя");
                for(String attr:List.of("parallaxx","parallaxy"))if(e.hasAttribute(attr)&&Double.parseDouble(e.getAttribute(attr))!=1)throw new IllegalArgumentException("Параллакс слоя");
                var layer=map.добавить_слой(e.getAttribute("name"));if(e.hasAttribute("visible")){String v=e.getAttribute("visible");if(!v.equals("0")&&!v.equals("1"))throw new IllegalArgumentException("Видимость");layer.видим(v.equals("1"));}if(e.hasAttribute("opacity"))layer.прозрачность(Double.parseDouble(e.getAttribute("opacity")));
                org.w3c.dom.Element data=null;for(var child:children(e))if(child.getTagName().equals("data")&&data==null)data=child;else if(!child.getTagName().equals("properties"))throw new IllegalArgumentException("Элемент слоя");
                if(data==null||!data.getAttribute("encoding").equals("csv")||!data.getAttribute("compression").isEmpty()||!children(data).isEmpty())throw new IllegalArgumentException("Только CSV");
                String[] ids=data.getTextContent().trim().split(",",-1);if(ids.length!=w*h)throw new IllegalArgumentException("Число ячеек");for(int i=0;i<ids.length;i++){long gid=Long.parseLong(ids[i].trim());long id=gid==0?0:gid-first+1;if(gid<0||gid>=0x10000000L||gid!=0&&(id<=0||id>набор.количество()))throw new IllegalArgumentException("GID или флаги преобразования");layer.установить(i%w,i/w,(int)id);}
            }
            return map;
        }catch(javax.xml.parsers.ParserConfigurationException|org.xml.sax.SAXException|java.io.IOException e){throw new IllegalArgumentException("Некорректный TMX",e);}
    }
}
