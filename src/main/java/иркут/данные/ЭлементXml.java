package иркут.данные;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Узел дерева XML-документа с именем тега, атрибутами, текстом и дочерними элементами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public final class ЭлементXml {
    private final String name;
    private String text = "";
    private final Map<String, String> attributes = new LinkedHashMap<>();
    private final List<ЭлементXml> children = new ArrayList<>();

    public ЭлементXml(String имя) {
        this.name = Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя XML-элемента");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() { return text; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЭлементXml текст(String текст) {
        this.text = Objects.requireNonNull(текст, "текст");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть_атрибут(String имя) {
        return attributes.containsKey(Objects.requireNonNull(имя, "имя"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String атрибут(String имя, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return attributes.getOrDefault(Objects.requireNonNull(имя, "имя"), по_умолчанию);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЭлементXml атрибут(String имя, String значение, boolean перезаписать) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(значение, "значение");
        if (перезаписать || !attributes.containsKey(имя)) {
            attributes.put(имя, значение);
        }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЭлементXml установить_атрибут(String имя, String значение) {
        return атрибут(имя, значение, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> атрибуты() {
        return Map.copyOf(attributes);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЭлементXml добавить(ЭлементXml потомок) {
        children.add(Objects.requireNonNull(потомок, "потомок"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ЭлементXml> дочерние() {
        return List.copyOf(children);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<ЭлементXml> дочерние(String имя) {
        Objects.requireNonNull(имя, "имя");
        List<ЭлементXml> out = new ArrayList<>();
        for (ЭлементXml child : children) {
            if (child.name.equals(имя)) {
                out.add(child);
            }
        }
        return List.copyOf(out);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ЭлементXml первый(String имя) {
        Objects.requireNonNull(имя, "имя");
        for (ЭлементXml child : children) {
            if (child.name.equals(имя)) {
                return child;
            }
        }
        return null;
    }

    Map<String, String> rawAttributes() { return attributes; }
    List<ЭлементXml> rawChildren() { return children; }
}
