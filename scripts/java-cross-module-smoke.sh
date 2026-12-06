#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/java" "$TMP/proj/src/main/irk" "$TMP/src/probe" "$TMP/src/other"
cat > "$TMP/src/probe/Item.java" <<'JAVA'
package probe;
public class Item {
    public final int value;
    public Item(int value) { this.value = value; }
    public int read() { return value; }
}
JAVA
cat > "$TMP/src/other/Item.java" <<'JAVA'
package other;
public class Item { public int read() { return -1; } }
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$TMP/src/probe/Item.java" "$TMP/src/other/Item.java"
cat > "$TMP/proj/irk.toml" <<'TOML'
[project]
name = "CrossModule"
version = "1.0.0"
kind = "library"
[build]
target = "jvm"
jvm_target = 27
gradle_integration = "managed"
TOML
touch "$TMP/proj/build.gradle.kts"
cat > "$TMP/proj/src/main/irk/Provider.irk" <<'IRK'
модуль provider
подключить probe.Item
класс Provider {
    свойство item: Item пусть = новый Item(42)
    функция value(): Item { вернуть item }
    функция inferred() = item
    функция accept(v: Item): Item = v
    функция nullable(): Item? = пусто
}
класс Reader {
    свойство n: целое32 пусть
    создать(v: Item) { это.n = v.read() }
}
функция factory(): Item = новый Item(43)
функция identity(v: Item): Item = v
IRK
cat > "$TMP/proj/src/main/irk/Consumer.irk" <<'IRK'
модуль consumer
подключить provider.*
класс Consumer {
    функция run(): логическое {
        пусть p = новый Provider()
        вернуть p.value().read() == 42 и p.inferred().read() == 42 и p.accept(p.item).read() == 42 и (новый Reader(p.value())).n == 42 и factory().read() == 43 и identity(p.value()).read() == 42 и p.nullable() == пусто
    }
}
IRK
cat > "$TMP/proj/src/main/irk/Collision.irk" <<'IRK'
модуль collision
подключить provider.Provider
подключить other.Item
класс Collision {
    функция run(): логическое {
        пусть p = новый Provider()
        пусть i = новый Item()
        вернуть p.value().read() == 42 и i.read() == -1
    }
}
IRK
cat > "$TMP/Probe.java" <<'JAVA'
public class Probe {
    public static void main(String[] args) {
        if (!new consumer.Consumer().run() || !new collision.Collision().run()) throw new AssertionError("cross-module");
        System.out.println("OK cross-module");
    }
}
JAVA
for mode in opt no-opt; do
    flags=(); [[ "$mode" == opt ]] || flags+=(--no-opt)
    out="$TMP/out-$mode"
    "$ROOT/irkut" build --project "$TMP/proj" --output "$out" --gradle-classes --classpath "$TMP/java" "${flags[@]}"
    javac --release 27 -encoding UTF-8 -cp "$out:$TMP/java" -d "$out" "$TMP/Probe.java"
    java -Xverify:all -cp "$out:$TMP/java" Probe
    printf 'OK module signatures/%s\n' "$mode"
done
