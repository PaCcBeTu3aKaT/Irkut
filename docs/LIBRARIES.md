# Библиотеки Иркута 2.2.0

В программах используйте `подключить` для нужных пакетов. Стандартные классы доступны без ручной установки патчей. Не добавляйте старые `irkut-base-core.jar` и `irkut-science-core.jar` поверх 2.2.0. Они дублируют классы встроенной библиотеки.

| Возможность | Комплект | Внешние требования |
| --- | --- | --- |
| Базовые библиотеки | 44 пакета, включая графику, ввод, звук, игры, данные, сеть, документы и интерфейс | Для отдельных функций нужны устройства, внешние программы или графическая среда |
| Научные расчёты | 241 математический тип и 250 физических типов в основном JAR | CPU доступен по умолчанию |
| Ещё 9 типов математики | `lib/irkut-science-commons.jar` | Apache Commons Math 3.6.1 включён в архив |
| AWT и FFmpeg | Адаптеры в основном JAR | Совместимая графическая среда и внешние FFmpeg/FFprobe для соответствующих сценариев. Отключённый системный нативный декодер не включался |
| libGDX | `lib/irkut-base-gdx.jar` | gdx-1.14.2.jar и зависимости приложения |
| JavaFX | `lib/irkut-base-javafx.jar` | JavaFX SDK 27 для своей платформы |
| Графический Vulkan | `lib/irkut-vulkan-java.jar`, `lib/lwjgl/` | Драйвер Vulkan. В архиве нативные компоненты LWJGL для Linux и Windows x64 |
| Вычисления FP64 | SIMD, LLVM AOT и Vulkan Compute | См. ниже |

CLI автоматически ищет три адаптера и `commons-math3-3.6.1.jar` в каталоге `lib` рядом с `dist`. Сохраняйте структуру поставки. Внешние зависимости передавайте через `--classpath` или `--module-path`. При запуске приложения напрямую через Java включите нужные адаптеры и сторонние библиотеки в его classpath самостоятельно. Для JavaFX задайте путь к каталогу lib соответствующего SDK.

```bash
./irkut run examples/libraries/optional.irk
./irkut run examples/libraries/optional-extension.irk
./irkut run examples/libraries/vulkan-session.irk
```

Первые два примера работают с комплектной библиотекой Commons Math. Для третьего CLI устанавливает свойство `irkut.vulkan.helper` с путём к помощнику. Собственный путь можно передать флагом `--jvm-arg -Dirkut.vulkan.helper=/path/to/irkut-vulkan-java.jar`. При пользовательской компиляции GLSL потребуются glslangValidator и spirv-val.

## Ускорение научных операций

При запуске через CLI подключается доступный модуль `jdk.incubator.vector`. Научные функции могут использовать SIMD. Для запуска собранных классов через Java добавьте `--add-modules jdk.incubator.vector`, если требуется этот режим.

```bash
./irkut run examples/libraries/science.irk --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Dirkut.science.backend=llvm
./irkut run examples/libraries/science.irk --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Dirkut.science.backend=vulkan
```

LLVM AOT поставляется для Linux x86-64 с glibc. Научный Vulkan требует загрузчик Vulkan 1.1 и устройство с FP64. Он рассчитан на Linux и Windows x64. Доступны умножение матриц, масштабирование, AXPY, сумма с масштабированием и периодический лапласиан. На небольших данных библиотека может остаться на CPU. Выбор режима сам по себе не подтверждает запуск на ускорителе.

При недоступности ускорителя предусмотрен CPU-путь. Для диагностики передайте дополнительно `--jvm-arg -Dirkut.science.llvm.strict=true` либо `--jvm-arg -Dirkut.science.vulkan.strict=true`.

## Справочники

- [Сигнатуры базовых библиотек](libraries/base/PUBLIC-API.txt)
- [Сигнатуры научного пакета](libraries/science/PUBLIC-API.txt)

## Сторонние компоненты

Условия Apache Commons Math находятся в `lib/licenses/commons-math3`, LWJGL и его зависимостей — в `lib/lwjgl/licenses`. FFmpeg и FFprobe запускаются как внешние процессы. Измеренные аудиоданные HRTF в поставку не входят.
