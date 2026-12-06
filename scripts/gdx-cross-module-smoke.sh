#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
GDX="$(realpath "$1")"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/proj/src/main/irk"
cat > "$TMP/proj/irk.toml" <<'TOML'
[project]
name = "CameraTest"
version = "1.0.0"
kind = "library"
[build]
target = "jvm"
jvm_target = 27
gradle_integration = "managed"
TOML
touch "$TMP/proj/build.gradle.kts"
cat > "$TMP/proj/src/main/irk/Camera.irk" <<'IRK'
модуль графика
подключить com.badlogic.gdx.graphics.OrthographicCamera
подключить com.badlogic.gdx.math.Matrix4
класс Камера {
    приватный пусть основа = новый OrthographicCamera()
    функция матрица(): Matrix4 { вернуть основа.combined }
    функция принять(m: Matrix4): Matrix4 = m
    свойство мат: Matrix4 пусть = новый Matrix4()
}
функция фабрика(): Matrix4 = новый Matrix4()
функция обработать(m: Matrix4): Matrix4 = m
IRK
cat > "$TMP/proj/src/main/irk/Game.irk" <<'IRK'
модуль игра
подключить графика.*
подключить com.badlogic.gdx.graphics.g2d.SpriteBatch
класс Игра {
    функция проверка(): логическое {
        пусть к = новый Камера()
        вернуть к.принять(к.матрица()) === к.матрица() и обработать(к.мат) === к.мат и фабрика().val.length == 16
    }
    функция отрисовать(отрисовщик: SpriteBatch, камера: Камера): ничего {
        отрисовщик.setProjectionMatrix(камера.матрица())
    }
}
IRK
cat > "$TMP/Probe.java" <<'JAVA'
public class Probe {
    public static void main(String[] args) {
        if (!new игра.Игра().проверка()) throw new AssertionError("camera");
        System.out.println("OK camera");
    }
}
JAVA
for mode in opt no-opt; do
    flags=(); [[ "$mode" == opt ]] || flags+=(--no-opt)
    out="$TMP/out-$mode"
    "$ROOT/irkut" build --project "$TMP/proj" --output "$out" --gradle-classes --classpath "$GDX" "${flags[@]}"
    javac --release 27 -encoding UTF-8 -cp "$out:$GDX" -d "$out" "$TMP/Probe.java"
    java -Xverify:all -cp "$out:$GDX" Probe
    javap -p -c -classpath "$out:$GDX" игра.Игра > "$TMP/bytecode-$mode.txt"
    grep -q 'SpriteBatch.setProjectionMatrix:(Lcom/badlogic/gdx/math/Matrix4;)V' "$TMP/bytecode-$mode.txt"
    printf 'OK gdx-cross-module/%s\n' "$mode"
done
