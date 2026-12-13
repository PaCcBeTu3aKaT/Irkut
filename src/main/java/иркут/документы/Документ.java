package иркут.документы;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Структурированный документ с конструктором блоков, поиском и экспортом в Markdown/HTML/текст.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public final class Документ {
    private String title = "";
    private final List<УзелДокумента> blocks = new ArrayList<>();

    public Документ() {}

    public Документ(String заголовок) {
        this.title = Objects.requireNonNull(заголовок, "заголовок");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() { return title; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ название(String название) {
        this.title = Objects.requireNonNull(название, "название");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ заголовок(int уровень, String текст) {
        if (уровень < 1 || уровень > 6) {
            throw new IllegalArgumentException("Уровень заголовка должен быть от 1 до 6: " + уровень);
        }
        blocks.add(new УзелДокумента(ТипУзлаДокумента.ЗАГОЛОВОК, уровень, false, Objects.requireNonNull(текст, "текст"), "", List.of(), List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ абзац(String текст) {
        blocks.add(new УзелДокумента(ТипУзлаДокумента.АБЗАЦ, 0, false, Objects.requireNonNull(текст, "текст"), "", List.of(), List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ список(boolean нумерованный, List<String> пункты) {
        Objects.requireNonNull(пункты, "пункты");
        for (String item : пункты) Objects.requireNonNull(item, "пункт");
        blocks.add(new УзелДокумента(ТипУзлаДокумента.СПИСОК, 0, нумерованный, "", "", пункты, List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ код(String язык, String текст) {
        blocks.add(new УзелДокумента(ТипУзлаДокумента.КОД, 0, false, Objects.requireNonNull(текст, "текст"), Objects.requireNonNull(язык, "язык"), List.of(), List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ цитата(String текст) {
        blocks.add(new УзелДокумента(ТипУзлаДокумента.ЦИТАТА, 0, false, Objects.requireNonNull(текст, "текст"), "", List.of(), List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Документ таблица(List<String> заголовки, List<List<String>> строки) {
        Objects.requireNonNull(заголовки, "заголовки");
        Objects.requireNonNull(строки, "строки");
        for (String h : заголовки) Objects.requireNonNull(h, "заголовок");
        for (List<String> r : строки) {
            Objects.requireNonNull(r, "строка");
            for (String cell : r) Objects.requireNonNull(cell, "ячейка");
        }
        blocks.add(new УзелДокумента(ТипУзлаДокумента.ТАБЛИЦА, 0, false, "", "", заголовки, строки));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Документ разделитель() {
        blocks.add(new УзелДокумента(ТипУзлаДокумента.РАЗДЕЛИТЕЛЬ, 0, false, "", "", List.of(), List.of()));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<УзелДокумента> узлы() {
        return List.copyOf(blocks);
    }

    public int количество() { return blocks.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<УзелДокумента> найти_заголовки(String подстрока) {
        Objects.requireNonNull(подстрока, "подстрока");
        List<УзелДокумента> found = new ArrayList<>();
        for (УзелДокумента b : blocks) {
            if (b.тип() == ТипУзлаДокумента.ЗАГОЛОВОК && b.текст().contains(подстрока)) {
                found.add(b);
            }
        }
        return List.copyOf(found);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String в_markdown() { return ФорматMarkdown.записать(this); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String в_html() { return ЭкспортДокумента.в_html(this); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String в_текст() { return ЭкспортДокумента.в_текст(this); }
}
