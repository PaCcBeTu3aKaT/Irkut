package иркут.веб;

import иркут.рантайм.IrkutMetadata;
import иркут.сеть.МетодHttp;
import иркут.сеть.СерверHttp;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Веб-маршрутизатор с поддержкой параметров пути ({@code :имя}, {@code *путь}), групп, посредников и {@link СерверHttp}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
public final class Маршрутизатор {
    private record ЗаписьМаршрута(String method, String[] segments, ОбработчикВеб handler) {}

    private final List<ЗаписьМаршрута> routes = new ArrayList<>();
    private final List<ПосредникВеб> middlewares = new ArrayList<>();
    private ОбработчикВеб notFoundHandler = ctx -> ctx.ответить(404, "Маршрут не найден: " + ctx.путь());

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Маршрутизатор создать() {
        return new Маршрутизатор();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор посредник(ПосредникВеб посредник) {
        middlewares.add(Objects.requireNonNull(посредник, "посредник"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор при_отсутствии(ОбработчикВеб обработчик) {
        this.notFoundHandler = Objects.requireNonNull(обработчик, "обработчик");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор маршрут(МетодHttp метод, String шаблон, ОбработчикВеб обработчик) {
        Objects.requireNonNull(метод, "метод");
        return добавить_сырой(метод.name(), шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор гет(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("GET", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор пост(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("POST", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор пут(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("PUT", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор удалить(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("DELETE", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор пач(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("PATCH", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор все(String шаблон, ОбработчикВеб обработчик) {
        return добавить_сырой("*", шаблон, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Маршрутизатор группа(String префикс, Consumer<Маршрутизатор> настройка) {
        Objects.requireNonNull(префикс, "префикс");
        Objects.requireNonNull(настройка, "настройка");
        Маршрутизатор sub = new Маршрутизатор();
        настройка.accept(sub);
        String cleanPrefix = префикс.endsWith("/") ? префикс.substring(0, префикс.length() - 1) : префикс;
        for (ЗаписьМаршрута r : sub.routes) {
            String joined = cleanPrefix + (r.segments.length == 0 ? "" : "/" + String.join("/", r.segments));
            ОбработчикВеб wrapped = compose(sub.middlewares, r.handler);
            добавить_сырой(r.method, joined.isEmpty() ? "/" : joined, wrapped);
        }
        return this;
    }

    public int количество_маршрутов() {
        return routes.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void диспетчеризовать(КонтекстЗапроса контекст) throws Exception {
        Objects.requireNonNull(контекст, "контекст");
        ОбработчикВеб terminal = ctx -> {
            String[] actual = splitPath(ctx.путь());
            Map<String, String> captured = new LinkedHashMap<>();
            for (ЗаписьМаршрута r : routes) {
                if (!"*".equals(r.method) && !r.method.equalsIgnoreCase(ctx.метод())) {
                    continue;
                }
                captured.clear();
                if (match(r.segments, actual, captured)) {
                    ctx.установить_параметры_пути(captured);
                    r.handler.обработать(ctx);
                    if (ctx.отправлено()) {
                        return;
                    }
                }
            }
            if (!ctx.отправлено()) {
                notFoundHandler.обработать(ctx);
            }
        };
        compose(middlewares, terminal).обработать(контекст);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СерверHttp подключить(СерверHttp сервер) {
        Objects.requireNonNull(сервер, "сервер");
        сервер.маршрут("/", обмен -> {
            КонтекстЗапроса ctx = new КонтекстЗапроса(обмен);
            try {
                диспетчеризовать(ctx);
                if (!ctx.отправлено()) {
                    notFoundHandler.обработать(ctx);
                }
            } catch (IOException ioe) {
                throw new UncheckedIOException(ioe);
            } catch (Exception ex) {
                try {
                    if (!ctx.отправлено()) {
                        ctx.ответить(500, "Ошибка: " + (ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName()));
                    }
                } catch (IOException ioe) {
                    throw new UncheckedIOException(ioe);
                }
            }
        });
        return сервер;
    }

    private Маршрутизатор добавить_сырой(String method, String pattern, ОбработчикВеб handler) {
        Objects.requireNonNull(pattern, "шаблон");
        Objects.requireNonNull(handler, "обработчик");
        routes.add(new ЗаписьМаршрута(method, splitPath(pattern), handler));
        return this;
    }

    private static ОбработчикВеб compose(List<ПосредникВеб> list, ОбработчикВеб terminal) {
        ОбработчикВеб chain = terminal;
        for (int i = list.size() - 1; i >= 0; i--) {
            ПосредникВеб mw = list.get(i);
            ОбработчикВеб next = chain;
            chain = ctx -> mw.применить(ctx, next);
        }
        return chain;
    }

    private static String[] splitPath(String path) {
        String p = path.trim();
        int q = p.indexOf('?');
        if (q >= 0) p = p.substring(0, q);
        while (p.startsWith("/")) p = p.substring(1);
        while (p.endsWith("/")) p = p.substring(0, p.length() - 1);
        if (p.isEmpty()) return new String[0];
        return p.split("/");
    }

    private static boolean match(String[] pattern, String[] actual, Map<String, String> out) {
        int pi = 0;
        int ai = 0;
        while (pi < pattern.length) {
            String pat = pattern[pi];
            if (pat.startsWith("*")) {
                String key = pat.length() > 1 ? pat.substring(1) : "путь";
                StringBuilder rest = new StringBuilder();
                for (int k = ai; k < actual.length; k++) {
                    if (k > ai) rest.append('/');
                    rest.append(actual[k]);
                }
                out.put(key, rest.toString());
                return true;
            }
            if (ai >= actual.length) {
                return false;
            }
            String val = actual[ai];
            if (pat.startsWith(":") && pat.length() > 1) {
                out.put(pat.substring(1), val);
            } else if (pat.startsWith("{") && pat.endsWith("}") && pat.length() > 2) {
                out.put(pat.substring(1, pat.length() - 1), val);
            } else if (!pat.equals(val)) {
                return false;
            }
            pi++;
            ai++;
        }
        return ai == actual.length;
    }
}
