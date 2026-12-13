package иркут.данные;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Безопасный разбор и сериализация XML с запретом внешних сущностей (XXE).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public final class ФорматXml {
    private ФорматXml() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЭлементXml разобрать(String xml) {
        Objects.requireNonNull(xml, "xml");
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(null);
            Document doc = builder.parse(new InputSource(new StringReader(xml)));
            return convert(doc.getDocumentElement());
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw new IllegalArgumentException("Ошибка разбора XML: " + e.getMessage(), e);
        }
    }

    private static ЭлементXml convert(Element dom) {
        ЭлементXml el = new ЭлементXml(dom.getTagName());
        NamedNodeMap attrs = dom.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node attr = attrs.item(i);
            el.установить_атрибут(attr.getNodeName(), attr.getNodeValue());
        }
        StringBuilder textBuf = new StringBuilder();
        NodeList kids = dom.getChildNodes();
        for (int i = 0; i < kids.getLength(); i++) {
            Node child = kids.item(i);
            short type = child.getNodeType();
            if (type == Node.ELEMENT_NODE) {
                el.добавить(convert((Element) child));
            } else if (type == Node.TEXT_NODE || type == Node.CDATA_SECTION_NODE) {
                textBuf.append(child.getNodeValue());
            }
        }
        String trimmed = textBuf.toString().trim();
        if (!trimmed.isEmpty()) {
            el.текст(trimmed);
        }
        return el;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String записать(ЭлементXml корень) {
        return write(корень, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String записать_красиво(ЭлементXml корень) {
        return write(корень, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЭлементXml читать(Path путь) throws IOException {
        Objects.requireNonNull(путь, "путь");
        return разобрать(Files.readString(путь, StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void сохранить(ЭлементXml корень, Path путь, boolean красиво) throws IOException {
        Objects.requireNonNull(корень, "корень");
        Objects.requireNonNull(путь, "путь");
        Path parent = путь.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(путь, красиво ? записать_красиво(корень) : записать(корень), StandardCharsets.UTF_8);
    }

    private static String write(ЭлементXml root, boolean pretty) {
        Objects.requireNonNull(root, "корень");
        StringBuilder sb = new StringBuilder();
        writeElement(sb, root, pretty, 0);
        return sb.toString();
    }

    private static void writeElement(StringBuilder sb, ЭлементXml el, boolean pretty, int depth) {
        if (pretty && depth > 0) {
            sb.append('\n');
            for (int i = 0; i < depth; i++) sb.append("  ");
        }
        sb.append('<').append(el.имя());
        for (Map.Entry<String, String> a : el.rawAttributes().entrySet()) {
            sb.append(' ').append(a.getKey()).append("=\"");
            escapeXml(sb, a.getValue());
            sb.append('"');
        }
        var children = el.rawChildren();
        String text = el.текст();
        if (children.isEmpty() && text.isEmpty()) {
            sb.append("/>");
            return;
        }
        sb.append('>');
        if (!text.isEmpty()) {
            escapeXml(sb, text);
        }
        for (ЭлементXml child : children) {
            writeElement(sb, child, pretty, depth + 1);
        }
        if (pretty && !children.isEmpty()) {
            sb.append('\n');
            for (int i = 0; i < depth; i++) sb.append("  ");
        }
        sb.append("</").append(el.имя()).append('>');
    }

    private static void escapeXml(StringBuilder sb, String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&apos;");
                default -> sb.append(c);
            }
        }
    }
}
