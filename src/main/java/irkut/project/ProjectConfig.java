package irkut.project;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record ProjectConfig(Path root, String name, String version, String kind,
                            String target, int jvmTarget, String entry, List<Path> dependencies,
                            String sourceLanguage, String diagnosticsLanguage, String languagePack, String languageSha256,
                            String modulePath, String addModules, List<String> jvmArgs,
                            String executionProfile, List<String> features) {
    public enum ExecutionProfile {
        AUTO("auto"),
        JVM("jvm"),
        BALANCED("balanced"),
        PERFORMANCE("performance");

        private final String id;
        ExecutionProfile(String id) { this.id = id; }
        public String id() { return id; }

        public static ExecutionProfile parse(String raw) {
            if (raw == null || raw.isBlank()) return AUTO;
            for (ExecutionProfile p : values()) {
                if (p.id.equals(raw)) return p;
            }
            throw new IllegalArgumentException("ИРК-КОНФ-0001: Неизвестный профиль исполнения: " + raw + " (допустимо: auto, jvm, balanced, performance)");
        }
    }

    public enum FeatureFlag {
        STRICT_METADATA("strict-metadata", true),
        MIR_SCALAR_NULLABLE("mir-scalar-nullable", true),
        MIR_GENERIC_SPECIALIZATION("mir-generic-specialization", true),
        MIR_GENERIC_CLASSES("mir-generic-classes", true),
        MIR_GENERIC_NOMINAL_SRA("mir-generic-nominal-sra", true),
        MIR_GENERIC_NOMINAL_STORAGE("mir-generic-nominal-storage", true),
        MIR_GENERIC_NOMINAL_FUNCTIONS("mir-generic-nominal-functions", true),
        MIR_GENERIC_NESTED_SRA("mir-generic-nested-sra", true),
        MIR_GENERIC_NESTED_MUTABLE("mir-generic-nested-mutable", true),
        MIR_GENERIC_STORAGE("mir-generic-storage", true),
        MIR_GENERIC_STORAGE_COMPACT("mir-generic-storage-compact", true),
        MIR_GENERIC_STORAGE_FINAL("mir-generic-storage-final", true),
        MIR_GENERIC_STORAGE_COST("mir-generic-storage-cost", true),
        MIR_GENERIC_STORAGE_MULTI("mir-generic-storage-multi", true),
        MIR_GENERIC_STORAGE_EXTENDED("mir-generic-storage-extended", true),
        MIR_GENERIC_STORAGE_POLY("mir-generic-storage-poly", true),
        MIR_GENERIC_MUTABLE_SRA("mir-generic-mutable-sra", true),
        MIR_GENERIC_MUTABLE_CFG("mir-generic-mutable-cfg", true),
        MIR_GENERIC_MUTABLE_IPA("mir-generic-mutable-ipa", true),
        MIR_GENERIC_MUTABLE_LIVENESS("mir-generic-mutable-liveness", true),
        MIR_GENERIC_STORAGE_MUTABLE_INITIAL("mir-generic-storage-mutable-initial", true),
        MIR_AGGREGATE_IPA("mir-aggregate-ipa", true),
        MIR_EXACT_INLINE("mir-exact-inline", true),
        MIR_EXACT_HIERARCHY("mir-exact-hierarchy", true),
        MIR_PROJECT_IPA("mir-project-ipa", true),
        MIR_PROJECT_RTA("mir-project-rta", true),
        MIR_PROJECT_RTA_INLINE("mir-project-rta-inline", true),
        MIR_TOTAL_CALLS("mir-total-calls", true),
        MIR_READONLY_CALLS("mir-readonly-calls", true),
        MIR_MUTUAL_TAIL_MEMORY("mir-mutual-tail-memory", true),
        MIR_SHARED_TAIL_DISPATCH("mir-shared-tail-dispatch", true),
        MIR_TAIL_COMPUTED_DEFAULTS("mir-tail-computed-defaults", true),
        MIR_TAIL_RICH_DEFAULTS("mir-tail-rich-defaults", true),
        MIR_TAIL_CFG_DEFAULTS("mir-tail-cfg-defaults", true),
        MIR_TAIL_NULLABLE_BANK("mir-tail-nullable-bank", true),
        MIR_TAIL_DEBUG_BINDINGS("mir-tail-debug-bindings", true),
        MIR_TAIL_REFERENCE_DEFAULTS("mir-tail-reference-defaults", true),
        MIR_TAIL_PROTECTED_BODY("mir-tail-protected-body", true),
        MIR_MUTUAL_TAIL_PROTECTED("mir-mutual-tail-protected", true),
        MIR_MUTUAL_TAIL_LOCAL_CALLS("mir-mutual-tail-local-calls", true),
        MIR_TAIL_TRANSITIVE_CALLS("mir-tail-transitive-calls", true),
        MIR_TAIL_REFERENCE_CALLS("mir-tail-reference-calls", true),
        MIR_TAIL_ARRAY_WRITE_CALLS("mir-tail-array-write-calls", true),
        MIR_TAIL_GENERIC_ALPHA("mir-tail-generic-alpha", true),
        MIR_TAIL_DISPATCH_COST("mir-tail-dispatch-cost", true),
        MIR_TAIL_GENERIC_OWNERS("mir-tail-generic-owners", true),
        MIR_TAIL_LARGE_GROUPS("mir-tail-large-groups", true),
        MIR_MUTUAL_TAIL_EFFECTS("mir-mutual-tail-effects", true),
        MIR_MUTUAL_TAIL_MEMBERS("mir-mutual-tail-members", true),
        MIR_TAIL_DEFAULTS("mir-tail-defaults", true),
        MIR_MUTUAL_TAIL("mir-mutual-tail", true),
        MIR_EXTENDED_TAIL("mir-extended-tail", true),
        MIR_TAIL_RECURSION("mir-tail-recursion", true),
        MIR_CFG_INLINE("mir-cfg-inline", true),
        MIR_CFG_INLINE_COST("mir-cfg-inline-cost", true),
        MIR_SCALAR_CLOSURES("mir-scalar-closures", true),
        MIR_HIGHER_ORDER_CLOSURES("mir-higher-order-closures", true),
        MIR_HIGHER_ORDER_CFG("mir-higher-order-cfg", true),
        MIR_HIGHER_ORDER_MEMORY("mir-higher-order-memory", true),
        MIR_HIGHER_ORDER_WRITES("mir-higher-order-writes", true),
        MIR_GENERIC_COMPOSITION("mir-generic-composition", true),
        MIR_ARRAY_MAP_REDUCE_FUSION("mir-array-map-reduce-fusion", true),
        MIR_VALUE_NUMBERING("mir-value-numbering", true),
        MIR_INTEGER_RANGES("mir-integer-ranges", true),
        MIR_LICM("mir-licm", true),
        MIR_STRENGTH_REDUCTION("mir-strength-reduction", true),
        MIR_BCE("mir-bce", true),
        MIR_CFG_CLEANUP("mir-cfg-cleanup", true),
        MIR_CHECK_REUSE("mir-check-reuse", true),
        MIR_LOCAL_MEMORY("mir-local-memory", true),
        MIR_ARRAY_SCALARIZATION("mir-array-scalarization", true),
        MIR_ARRAY_MEMORY_FLOW("mir-array-memory-flow", true),
        MIR_ARRAY_ALIASES("mir-array-aliases", true),
        MIR_MEMORY_JOINS("mir-memory-joins", true),
        MIR_MEMORY_LICM("mir-memory-licm", true),
        MIR_ARRAY_INDEX_DOMAINS("mir-array-index-domains", true),
        MIR_ARRAY_DSE("mir-array-dse", true),
        MIR_POST_DSE_SRA("mir-post-dse-sra", true),
        MIR_COUNTED_LOOPS("mir-counted-loops", true),
        MIR_SLICE_KIND_REUSE("mir-slice-kind-reuse", true),
        JVM_SLOT_COALESCING("jvm-slot-coalescing", true),
        MIR_DEAD_CONTROL("mir-dead-control", true),
        MIR_CALLGRAPH("mir-callgraph", true),
        MIR_PRIMITIVE_LISTS("mir-primitive-lists", true),
        MIR_PRIMITIVE_HASHES("mir-primitive-hashes", true),
        SWITCH_OPT("switch-opt", true),
        CONDY_CONSTANTS("condy-constants", true),
        DEBUG_SCOPES("debug-scopes", true),
        PREVIEW_FFM("preview-ffm", false),
        PREVIEW_SIMD("preview-simd", false),
        PREVIEW_LLVM("preview-llvm", false),
        PREVIEW_GPU("preview-gpu", false);

        private final String id;
        private final boolean supportedInBlock1;
        FeatureFlag(String id, boolean supportedInBlock1) {
            this.id = id;
            this.supportedInBlock1 = supportedInBlock1;
        }
        public String id() { return id; }
        public boolean supportedInBlock1() { return supportedInBlock1; }

        public static FeatureFlag parse(String raw) {
            for (FeatureFlag f : values()) {
                if (f.id.equals(raw)) return f;
            }
            throw new IllegalArgumentException("ИРК-КОНФ-0002: Неизвестный флаг расширенных возможностей: " + raw);
        }
    }

    public static void validateProfileAndFeatures(String profileRaw, List<String> featuresRaw) {
        ExecutionProfile profile = ExecutionProfile.parse(profileRaw);
        if (featuresRaw == null || featuresRaw.isEmpty()) return;
        java.util.Set<FeatureFlag> seen = new java.util.LinkedHashSet<>();
        for (String raw : featuresRaw) {
            FeatureFlag flag = FeatureFlag.parse(featureKey(raw));
            if (!seen.add(flag)) {
                throw new IllegalArgumentException("ИРК-КОНФ-0002: Повторный флаг возможностей: " + raw);
            }
            if (profile == ExecutionProfile.JVM && (flag == FeatureFlag.PREVIEW_LLVM || flag == FeatureFlag.PREVIEW_GPU)) {
                throw new IllegalArgumentException("ИРК-КОНФ-0003: Флаг " + raw + " несовместим с профилем jvm");
            }
            if (!flag.supportedInBlock1()) {
                throw new IllegalArgumentException("ИРК-КОНФ-0004: Флаг " + raw + " относится к последующим блокам Иркут 2.0 и недоступен в Блоке 1");
            }
        }
    }

    public static String featureKey(String raw) { return raw.startsWith("no-") ? raw.substring(3) : raw; }
    public static boolean featureEnabled(String profile, List<String> features, String id) {
        if (features.contains("no-" + id)) return false;
        if ((id.equals("mir-generic-mutable-cfg") || id.equals("mir-generic-mutable-ipa"))
                && !featureEnabled(profile, features, "mir-generic-mutable-sra")) return false;
        if (id.equals("mir-generic-mutable-liveness")
                && !featureEnabled(profile, features, "mir-generic-mutable-cfg")) return false;
        if (id.equals("mir-cfg-inline-cost") && !featureEnabled(profile, features, "mir-cfg-inline")) return false;
        if (id.equals("mir-readonly-calls") && !featureEnabled(profile, features, "mir-value-numbering")) return false;
        if (id.equals("mir-exact-hierarchy") && !featureEnabled(profile, features, "mir-exact-inline")) return false;
        if (id.equals("mir-higher-order-closures") && !featureEnabled(profile, features, "mir-scalar-closures")) return false;
        if (id.equals("mir-higher-order-cfg") && !featureEnabled(profile, features, "mir-higher-order-closures")) return false;
        if (id.equals("mir-higher-order-memory") && !featureEnabled(profile, features, "mir-higher-order-cfg")) return false;
        if (id.equals("mir-higher-order-writes") && !featureEnabled(profile, features, "mir-higher-order-memory")) return false;
        if (id.equals("mir-generic-nested-sra") && !featureEnabled(profile, features, "mir-generic-classes")) return false;
        if (id.equals("mir-generic-nominal-sra") && !featureEnabled(profile, features, "mir-generic-nested-sra")) return false;
        if (id.equals("mir-generic-nested-mutable") && (!featureEnabled(profile, features, "mir-generic-nested-sra") || !featureEnabled(profile, features, "mir-generic-mutable-sra"))) return false;
        if (id.equals("mir-project-rta-inline") && (!featureEnabled(profile, features, "mir-project-rta") || !featureEnabled(profile, features, "mir-exact-hierarchy"))) return false;
        if (id.equals("mir-project-rta") && !featureEnabled(profile, features, "mir-project-ipa")) return false;
        if (features.contains(id)) return true;
        if (id.equals("mir-generic-mutable-sra") || id.equals("mir-generic-mutable-cfg")
                || id.equals("mir-generic-mutable-liveness") || id.equals("mir-generic-mutable-ipa"))
            return "performance".equals(profile);
        return !id.equals("mir-project-rta-inline") && !id.equals("mir-project-rta") && !id.equals("mir-project-ipa") && !id.equals("mir-generic-nominal-functions") && !id.equals("mir-generic-nominal-storage") && !id.equals("mir-generic-nominal-sra") && !id.equals("mir-generic-nested-mutable") && !id.equals("mir-generic-nested-sra") && !id.equals("mir-generic-storage-extended") && !id.equals("mir-generic-composition") && !id.equals("mir-array-map-reduce-fusion") && !id.equals("mir-higher-order-writes") && !id.equals("mir-higher-order-memory") && !id.equals("mir-higher-order-cfg") && !id.equals("mir-higher-order-closures") && !id.equals("mir-scalar-closures") && !id.equals("mir-cfg-inline-cost") && !id.equals("mir-readonly-calls") && !id.equals("mir-total-calls") && !id.equals("mir-exact-hierarchy") && !id.equals("strict-metadata") && !id.equals("mir-generic-storage") && !id.equals("mir-generic-storage-compact") && !id.equals("mir-generic-storage-final") && !id.equals("mir-generic-storage-cost") && !id.equals("mir-generic-storage-multi") && !id.equals("mir-generic-storage-poly") && !id.equals("mir-generic-storage-mutable-initial") && !(id.equals("debug-scopes") && profile.equals("performance"));
    }

    public ProjectConfig(Path root, String name, String version, String kind,
                         String target, int jvmTarget, String entry, List<Path> dependencies,
                         String sourceLanguage, String diagnosticsLanguage, String languagePack, String languageSha256) {
        this(root, name, version, kind, target, jvmTarget, entry, dependencies,
                sourceLanguage, diagnosticsLanguage, languagePack, languageSha256, null, null, List.of(), "auto", List.of());
    }
    public ProjectConfig(Path root, String name, String version, String kind,
                         String target, int jvmTarget, String entry, List<Path> dependencies,
                         String sourceLanguage, String diagnosticsLanguage, String languagePack, String languageSha256,
                         String modulePath, String addModules, List<String> jvmArgs) {
        this(root, name, version, kind, target, jvmTarget, entry, dependencies,
                sourceLanguage, diagnosticsLanguage, languagePack, languageSha256, modulePath, addModules, jvmArgs, "auto", List.of());
    }
    public static ProjectConfig load(Path directory) throws IOException {return load(directory,null,null);}
    public static ProjectConfig load(Path directory,String selectedEntry) throws IOException {return load(directory,selectedEntry,null);}
    public static ProjectConfig load(Path directory,String selectedEntry,String selectedTarget) throws IOException {
        Path root=directory.toAbsolutePath().normalize();
        Path manifest=root.resolve("irk.toml");
        if(!Files.isRegularFile(manifest))throw new IllegalArgumentException("Файл irk.toml не найден: "+manifest);
        boolean gradleProject=Files.exists(root.resolve("build.gradle.kts")) || Files.exists(root.resolve("build.gradle"));
        Map<String,String> values=readManifest(manifest);
        String gradleIntegration=values.get("build.gradle_integration");
        if(gradleIntegration!=null && !gradleIntegration.equals("managed"))
            throw new IllegalArgumentException("irk.toml: build.gradle_integration поддерживает только значение managed");
        if(gradleProject && !"managed".equals(gradleIntegration))
            throw new IllegalArgumentException("Gradle и irk.toml требуют явного build.gradle_integration = \"managed\"");
        if(!gradleProject && gradleIntegration!=null)
            throw new IllegalArgumentException("irk.toml: build.gradle_integration = managed требует build.gradle(.kts)");
        if(gradleProject && Files.exists(root.resolve("irk.lock")))
            throw new IllegalArgumentException("Gradle управляет зависимостями: одновременный irk.lock запрещён");
        String name=required(values,"project.name");
        String version=required(values,"project.version");
        String kind=required(values,"project.kind");
        String target=required(values,"build.target");
        if(selectedTarget!=null)target=selectedTarget;
        String jvm=required(values,"build.jvm_target");
        if(name.isBlank() || version.isBlank())throw new IllegalArgumentException("Имя и версия проекта не должны быть пустыми");
        if(!kind.equals("application") && !kind.equals("library"))throw new IllegalArgumentException("Неизвестный project.kind: "+kind);
        if(!target.equals("jvm"))throw new IllegalArgumentException("Неподдерживаемая build.target: "+target);
        int jvmTarget;
        try {jvmTarget=Integer.parseInt(jvm);} catch(NumberFormatException ex) {
            throw new IllegalArgumentException("build.jvm_target должен быть числом: "+jvm);
        }
        if(jvmTarget!=27)throw new IllegalArgumentException("Иркут 2.0 поддерживает build.jvm_target = 27");
        String entry=values.get("build.entry");
        if(kind.equals("library") && (entry!=null || selectedEntry!=null))
            throw new IllegalArgumentException("Для library запрещён build.entry и --entry");
        if(entry!=null) {
            if(entry.isBlank())throw new IllegalArgumentException("build.entry не может быть пустым");
            Path path=root.resolve(entry).normalize();
            if(!path.startsWith(root))throw new IllegalArgumentException("build.entry выходит за пределы проекта");
            if(!path.toString().endsWith(".irk"))throw new IllegalArgumentException("build.entry должен указывать на файл .irk");
        }
        int sourceCount=0;
        Path sources=Files.isDirectory(root.resolve("src/main/irk"))?root.resolve("src/main/irk"):root;
        try(var stream=Files.walk(sources)) {
            sourceCount=(int)stream.filter(p->Files.isRegularFile(p)&&p.toString().endsWith(".irk") &&
                !p.startsWith(root.resolve("build")) && !p.startsWith(root.resolve("tests"))).count();
        }
        if(kind.equals("application") && sourceCount>1 && entry==null && selectedEntry==null)
            throw new IllegalArgumentException("В многoфайловом приложении требуется build.entry или флаг --entry");
        String modulePath=values.get("build.module_path");
        String addModules=values.get("build.add_modules");
        List<String> jvmArgs=parseTokens(values.get("build.jvm_args"));
        String profile=values.getOrDefault("build.profile","auto");
        List<String> features=parseTokens(values.get("build.features"));
        validateProfileAndFeatures(profile,features);
        return new ProjectConfig(root,name,version,kind,target,jvmTarget,entry,readLock(root),
                values.getOrDefault("project.language","ru"),values.getOrDefault("diagnostics.language","ru"),
                values.get("project.language_pack"),values.get("project.language_sha256"),
                modulePath,addModules,jvmArgs,profile,features);
    }

    private static List<String> parseTokens(String raw) {
        if(raw==null || raw.isBlank())return List.of();
        List<String> out=new ArrayList<>();
        for(String token:raw.trim().split("\\s+")) if(!token.isBlank()) out.add(token);
        return List.copyOf(out);
    }

    private static String required(Map<String,String> values,String name) {
        String value=values.get(name);
        if(value==null)throw new IllegalArgumentException("В irk.toml отсутствует обязательное поле "+name);
        return value;
    }

    private static Map<String,String> readManifest(Path file) throws IOException {
        Map<String,String> values=new LinkedHashMap<>();
        Set<String> supported=Set.of("project.name","project.version","project.kind", "build.target","build.jvm_target","build.entry",
                "project.language","project.language_pack","project.language_sha256","diagnostics.language","build.gradle_integration",
                "build.module_path","build.add_modules","build.jvm_args","build.profile","build.features");
        String section="";
        Set<String> sections=new java.util.HashSet<>();
        List<String> lines=Files.readAllLines(file,StandardCharsets.UTF_8);
        for(int i=0;i<lines.size();i++) {
            String line=uncomment(lines.get(i)).trim();
            if(i==0 && line.startsWith("\uFEFF"))line=line.substring(1);
            if(line.isEmpty())continue;
            if(line.startsWith("[") && line.endsWith("]")) {
                section=line.substring(1,line.length()-1).trim();
                if(!section.equals("project") && !section.equals("build") && !section.equals("diagnostics"))
                    throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": неподдерживаемая секция "+section);
                if(!sections.add(section))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": повторная секция "+section);
                continue;
            }
            int pos=line.indexOf('=');
            if(pos<1)throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": ожидалось имя = значение");
            String name=section+"."+line.substring(0,pos).trim();
            if(!supported.contains(name))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": неподдерживаемое поле "+name);
            if(values.containsKey(name))throw new IllegalArgumentException("irk.toml, строка "+(i+1)+": повторное поле "+name);
            String raw=line.substring(pos+1).trim();
            if(name.equals("build.jvm_target") && raw.matches("[0-9]+")) values.put(name,raw);
            else if((name.equals("build.jvm_args") || name.equals("build.features")) && raw.startsWith("[") && raw.endsWith("]"))
                values.put(name,stringArray(raw,"irk.toml, строка "+(i+1)));
            else values.put(name,quoted(raw,"irk.toml, строка "+(i+1)));
        }
        return values;
    }

    private static String stringArray(String raw,String location) {
        String inner=raw.substring(1,raw.length()-1).trim();
        if(inner.isEmpty())return "";
        List<String> items=new ArrayList<>();
        for(String part:inner.split(",")) {
            String trimmed=part.trim();
            if(trimmed.isEmpty())continue;
            items.add(quoted(trimmed,location));
        }
        return String.join(" ",items);
    }

    private static String uncomment(String source) {
        boolean quoted=false;
        boolean escaped=false;
        for(int i=0;i<source.length();i++) {
            char ch=source.charAt(i);
            if(escaped){escaped=false;continue;}
            if(quoted && ch=='\\'){escaped=true;continue;}
            if(ch=='"')quoted=!quoted;
            if(ch=='#' && !quoted)return source.substring(0,i);
        }
        return source;
    }

    private static String quoted(String raw,String location) {
        if(raw.length()<2 || !raw.startsWith("\"") || !raw.endsWith("\""))
            throw new IllegalArgumentException(location+": требуется строка в двойных кавычках");
        String body=raw.substring(1,raw.length()-1);
        if(body.indexOf('"')>=0 || body.indexOf('\\')>=0)
            throw new IllegalArgumentException(location+": экранированные строки в этом профиле TOML не поддерживаются");
        return body;
    }

    private static List<Path> readLock(Path root) throws IOException {
        Path lock=root.resolve("irk.lock");
        if(!Files.exists(lock))return List.of();
        List<String> lines=Files.readAllLines(lock,StandardCharsets.UTF_8);
        List<Map<String,String>> artifacts=new ArrayList<>();
        Map<String,String> current=null;
        boolean versionSeen=false;
        for(int i=0;i<lines.size();i++) {
            String line=uncomment(lines.get(i)).trim();
            if(i==0 && line.startsWith("\uFEFF"))line=line.substring(1);
            if(line.isEmpty())continue;
            if(line.equals("[[artifact]]")) {
                current=new LinkedHashMap<>();artifacts.add(current);continue;
            }
            int sep=line.indexOf('=');
            if(sep<1)throw new IllegalArgumentException("irk.lock, строка "+(i+1)+": ожидалось имя = значение");
            String key=line.substring(0,sep).trim(),val=line.substring(sep+1).trim();
            if(current==null) {
                if(!key.equals("lock_version") || versionSeen || !val.equals("1"))
                    throw new IllegalArgumentException("irk.lock: ожидается lock_version = 1 до [[artifact]]");
                versionSeen=true;
            } else {
                if(!Set.of("path","version","sha256").contains(key) || current.containsKey(key))
                    throw new IllegalArgumentException("irk.lock: неизвестное или повторное поле "+key);
                current.put(key,quoted(val,"irk.lock, строка "+(i+1)));
            }
        }
        if(!versionSeen)throw new IllegalArgumentException("irk.lock: отсутствует lock_version = 1");
        List<Path> resolved=new ArrayList<>();
        for(Map<String,String> values:artifacts) {
            String filename=required(values,"path");
            String ver=required(values,"version");
            String digest=required(values,"sha256");
            if(ver.isBlank() || !digest.matches("[0-9a-fA-F]{64}"))
                throw new IllegalArgumentException("irk.lock: обязательны версия и SHA-256 (64 hex-символа)");
            Path path=root.resolve(filename).normalize();
            if(!path.startsWith(root) || !filename.endsWith(".jar"))
                throw new IllegalArgumentException("irk.lock: разрешены только локальные JAR внутри проекта: "+filename);
            if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Зависимость из irk.lock отсутствует: "+path);
            if(!path.toRealPath().startsWith(root.toRealPath()))
                throw new IOException("Путь зависимости выходит за пределы проекта: "+path);
            String actual;
            try {
                MessageDigest sha=MessageDigest.getInstance("SHA-256");
                try(var input=Files.newInputStream(path)) {
                    byte[] buffer=new byte[8192];int len;
                    while((len=input.read(buffer))!=-1)sha.update(buffer,0,len);
                }
                actual=HexFormat.of().formatHex(sha.digest());
            } catch(NoSuchAlgorithmException ex) {throw new IllegalStateException(ex);}
            if(!actual.equalsIgnoreCase(digest))throw new IOException("Неверная контрольная сумма JAR: "+path);
            resolved.add(path);
        }
        return List.copyOf(resolved);
    }
}
