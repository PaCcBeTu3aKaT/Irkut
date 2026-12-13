package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Парсер аргументов командной строки (флаги, опции {@code --имя=знач}, подкоманды, {@code --}, {@code --помощь}).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class РазборАргументов {
    private РазборАргументов() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатКоманды разобрать(КомандаТерминала корневая, String... аргументы) {
        Objects.requireNonNull(аргументы, "аргументы");
        return разобрать(корневая, Arrays.asList(аргументы));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатКоманды разобрать(КомандаТерминала корневая, List<String> аргументы) {
        Objects.requireNonNull(корневая, "корневая");
        Objects.requireNonNull(аргументы, "аргументы");

        КомандаТерминала current = корневая;
        List<String> cmdPath = new ArrayList<>();
        cmdPath.add(корневая.имя());
        Set<String> flags = new LinkedHashSet<>();
        Map<String, String> values = new LinkedHashMap<>();
        List<String> positionals = new ArrayList<>();
        boolean helpRequested = false;
        boolean onlyPositionals = false;

        int i = 0;
        while (i < аргументы.size()) {
            String arg = Objects.requireNonNull(аргументы.get(i), "аргумент");
            if (onlyPositionals) {
                positionals.add(arg);
                i++;
                continue;
            }
            if ("--".equals(arg)) {
                onlyPositionals = true;
                i++;
                continue;
            }
            if (positionals.isEmpty() && flags.isEmpty() && values.isEmpty()) {
                КомандаТерминала sub = current.найти_подкоманду(arg);
                if (sub != null) {
                    current = sub;
                    cmdPath.add(sub.имя());
                    i++;
                    continue;
                }
            }
            if (arg.startsWith("--")) {
                String body = arg.substring(2);
                int eq = body.indexOf('=');
                String name = eq >= 0 ? body.substring(0, eq) : body;
                String inlineVal = eq >= 0 ? body.substring(eq + 1) : null;
                if (("помощь".equals(name) || "help".equals(name)) && inlineVal == null && current.найти_длинный(name) == null) {
                    helpRequested = true;
                    i++;
                    continue;
                }
                ПараметрКоманды p = findParamInHierarchy(cmdPath, корневая, name, true);
                if (p == null) {
                    throw new IllegalArgumentException("Неизвестный параметр: --" + name);
                }
                if (p.это_флаг()) {
                    if (inlineVal != null) {
                        throw new IllegalArgumentException("Флаг --" + name + " не принимает значение");
                    }
                    flags.add(p.длинное_имя());
                    i++;
                } else {
                    String val = inlineVal;
                    if (val == null) {
                        if (i + 1 >= аргументы.size()) {
                            throw new IllegalArgumentException("Для параметра --" + name + " не указано значение");
                        }
                        val = аргументы.get(++i);
                    }
                    values.put(p.длинное_имя(), val);
                    i++;
                }
                continue;
            }
            if (arg.startsWith("-") && arg.length() > 1) {
                String chars = arg.substring(1);
                if (("h".equals(chars) || "?".equals(chars)) && current.найти_короткий(chars) == null) {
                    helpRequested = true;
                    i++;
                    continue;
                }
                int eq = chars.indexOf('=');
                if (eq == 1) {
                    String sName = chars.substring(0, 1);
                    String val = chars.substring(2);
                    ПараметрКоманды p = findParamInHierarchy(cmdPath, корневая, sName, false);
                    if (p == null || p.это_флаг()) {
                        throw new IllegalArgumentException("Некорректный короткий параметр: -" + sName);
                    }
                    values.put(p.длинное_имя(), val);
                    i++;
                    continue;
                }
                for (int k = 0; k < chars.length(); k++) {
                    String sName = chars.substring(k, k + 1);
                    ПараметрКоманды p = findParamInHierarchy(cmdPath, корневая, sName, false);
                    if (p == null) {
                        throw new IllegalArgumentException("Неизвестный короткий флаг: -" + sName);
                    }
                    if (p.это_флаг()) {
                        flags.add(p.длинное_имя());
                    } else {
                        if (k + 1 < chars.length()) {
                            values.put(p.длинное_имя(), chars.substring(k + 1));
                            break;
                        }
                        if (i + 1 >= аргументы.size()) {
                            throw new IllegalArgumentException("Для параметра -" + sName + " не указано значение");
                        }
                        values.put(p.длинное_имя(), аргументы.get(++i));
                    }
                }
                i++;
                continue;
            }
            positionals.add(arg);
            i++;
        }

        if (!helpRequested) {
            applyDefaultsAndValidate(cmdPath, корневая, values);
        }
        return new РезультатКоманды(current, cmdPath, flags, values, positionals, helpRequested);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатКоманды выполнить(
            КомандаТерминала корневая,
            List<String> аргументы,
            Consumer<String> вывод_справки) {
        Objects.requireNonNull(вывод_справки, "вывод_справки");
        РезультатКоманды res = разобрать(корневая, аргументы);
        if (res.запрошена_справка()) {
            вывод_справки.accept(res.команда().справка());
            return res;
        }
        Consumer<РезультатКоманды> action = res.команда().обработчик();
        if (action != null) {
            action.accept(res);
        }
        return res;
    }

    private static ПараметрКоманды findParamInHierarchy(List<String> path, КомандаТерминала root, String key, boolean isLong) {
        КомандаТерминала cur = root;
        ПараметрКоманды found = isLong ? cur.найти_длинный(key) : cur.найти_короткий(key);
        for (int idx = 1; idx < path.size(); idx++) {
            cur = cur.найти_подкоманду(path.get(idx));
            if (cur == null) break;
            ПараметрКоманды subFound = isLong ? cur.найти_длинный(key) : cur.найти_короткий(key);
            if (subFound != null) found = subFound;
        }
        return found;
    }

    private static void applyDefaultsAndValidate(List<String> path, КомандаТерминала root, Map<String, String> values) {
        КомандаТерминала cur = root;
        for (int idx = 0; idx < path.size(); idx++) {
            if (idx > 0) cur = cur.найти_подкоманду(path.get(idx));
            if (cur == null) break;
            for (ПараметрКоманды p : cur.параметры()) {
                if (!p.это_флаг() && !values.containsKey(p.длинное_имя())) {
                    if (!p.по_умолчанию().isEmpty()) {
                        values.put(p.длинное_имя(), p.по_умолчанию());
                    } else if (p.обязательный()) {
                        throw new IllegalArgumentException("Отсутствует обязательный параметр: --" + p.длинное_имя());
                    }
                }
            }
        }
    }
}
