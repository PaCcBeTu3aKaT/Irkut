package иркут.игры.сцены;

import иркут.графика.Холст;
import иркут.игры.ВремяКадра;
import иркут.игры.Игра;
import иркут.игры.ИгровойКонтекст;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Стек и диспетчер игровых сцен с поддержкой наложений и визуальных переходов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сцены")
public final class МенеджерСцен implements Игра, AutoCloseable {
    private enum РежимПерехода { ЗАМЕНА, НАЛОЖЕНИЕ, ВОЗВРАТ }

    private static final class АктивныйПереход {
        final ПереходСцены spec;
        final РежимПерехода mode;
        final Сцена outgoing;
        final Сцена incoming;
        double elapsed;
        boolean swapped;
        boolean incomingInStack;

        АктивныйПереход(ПереходСцены spec, РежимПерехода mode, Сцена outgoing, Сцена incoming) {
            this.spec = spec;
            this.mode = mode;
            this.outgoing = outgoing;
            this.incoming = incoming;
        }
    }

    private final Map<String, Supplier<? extends Сцена>> factories = new LinkedHashMap<>();
    private final Deque<Сцена> stack = new ArrayDeque<>();
    private ИгровойКонтекст context;
    private Сцена initialScene;
    private АктивныйПереход transition;

    public МенеджерСцен() {}

    public МенеджерСцен(Сцена начальная_сцена) {
        this.initialScene = Objects.requireNonNull(начальная_сцена, "начальная_сцена");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void зарегистрировать(String имя, Supplier<? extends Сцена> фабрика) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя сцены");
        }
        factories.put(имя, Objects.requireNonNull(фабрика, "фабрика"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Сцена создать_сцену(String имя) {
        Objects.requireNonNull(имя, "имя");
        Supplier<? extends Сцена> factory = factories.get(имя);
        if (factory == null) {
            throw new NoSuchElementException("Сцена не зарегистрирована: " + имя);
        }
        return Objects.requireNonNull(factory.get(), "Фабрика сцены вернула null: " + имя);
    }

    public int глубина() { return stack.size(); }
    public boolean переход_активен() { return transition != null; }

    public double прогресс_перехода() {
        return transition == null ? 1.0 : transition.spec.прогресс(transition.elapsed);
    }

    public Сцена найти_текущую() {
        return stack.peek();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Сцена текущая() {
        Сцена top = stack.peek();
        if (top == null) {
            throw new NoSuchElementException("Стек сцен пуст");
        }
        return top;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void перейти(String имя) {
        перейти(создать_сцену(имя), ПереходСцены.мгновенный());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void перейти(String имя, ПереходСцены переход) {
        перейти(создать_сцену(имя), переход);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void перейти(Сцена сцена) {
        перейти(сцена, ПереходСцены.мгновенный());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void перейти(Сцена сцена, ПереходСцены переход) {
        Objects.requireNonNull(сцена, "сцена");
        Objects.requireNonNull(переход, "переход");
        if (context == null) {
            initialScene = сцена;
            return;
        }
        finalizeActiveTransition();
        Сцена current = stack.peek();
        if (current == null || переход.вид() == ВидПерехода.МГНОВЕННЫЙ || переход.длительность() <= 0.0) {
            replaceAllWith(сцена);
            return;
        }
        startTransition(переход, РежимПерехода.ЗАМЕНА, current, сцена);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void открыть_поверх(String имя) {
        открыть_поверх(создать_сцену(имя));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void открыть_поверх(Сцена сцена) {
        Objects.requireNonNull(сцена, "сцена");
        if (context == null) {
            initialScene = сцена;
            return;
        }
        finalizeActiveTransition();
        Сцена current = stack.peek();
        if (current != null) {
            pauseScene(current);
        }
        pushAndEnter(сцена);
    }

    public boolean назад() {
        return назад(ПереходСцены.мгновенный());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean назад(ПереходСцены переход) {
        Objects.requireNonNull(переход, "переход");
        if (context == null || stack.size() <= 1) {
            return false;
        }
        finalizeActiveTransition();
        Сцена current = stack.peek();
        if (переход.вид() == ВидПерехода.МГНОВЕННЫЙ || переход.длительность() <= 0.0) {
            popAndResume();
            return true;
        }
        Сцена below = peekSecond();
        startTransition(переход, РежимПерехода.ВОЗВРАТ, current, below);
        return true;
    }

    private Сцена peekSecond() {
        var it = stack.iterator();
        if (!it.hasNext()) {
            return null;
        }
        it.next();
        return it.hasNext() ? it.next() : null;
    }

    private void startTransition(ПереходСцены spec, РежимПерехода mode, Сцена outgoing, Сцена incoming) {
        transition = new АктивныйПереход(spec, mode, outgoing, incoming);
        if (spec.вид() != ВидПерехода.ЗАТЕМНЕНИЕ) {
            // Для сдвига новая сцена сразу создаётся и входит, чтобы обе сцены можно было рисовать в движении.
            if (mode == РежимПерехода.ЗАМЕНА) {
                incoming.bindManager(this);
                createScene(incoming);
                enterScene(incoming);
            } else if (mode == РежимПерехода.ВОЗВРАТ && incoming != null) {
                resumeScene(incoming);
            }
            transition.swapped = true;
        }
    }

    private void finalizeActiveTransition() {
        if (transition == null) {
            return;
        }
        АктивныйПереход active = transition;
        transition = null;
        completeTransition(active);
    }

    private void completeTransition(АктивныйПереход active) {
        if (active.mode == РежимПерехода.ЗАМЕНА) {
            if (!active.swapped) {
                replaceAllWith(active.incoming);
            } else if (!active.incomingInStack) {
                closeAllInStack();
                stack.push(active.incoming);
                active.incomingInStack = true;
            }
        } else if (active.mode == РежимПерехода.ВОЗВРАТ) {
            if (!active.swapped) {
                popAndResume();
            } else if (!active.incomingInStack) {
                Сцена top = stack.poll();
                if (top != null) {
                    exitAndClose(top);
                }
                Сцена nextTop = stack.peek();
                if (nextTop != null && nextTop.состояние() == СостояниеСцены.ПРИОСТАНОВЛЕНА) {
                    resumeScene(nextTop);
                }
                active.incomingInStack = true;
            }
        }
    }

    private void replaceAllWith(Сцена next) {
        closeAllInStack();
        pushAndEnter(next);
    }

    private void closeAllInStack() {
        while (!stack.isEmpty()) {
            exitAndClose(stack.pop());
        }
    }

    private void pushAndEnter(Сцена scene) {
        scene.bindManager(this);
        stack.push(scene);
        createScene(scene);
        enterScene(scene);
    }

    private void popAndResume() {
        Сцена top = stack.poll();
        if (top != null) {
            exitAndClose(top);
        }
        Сцена next = stack.peek();
        if (next != null) {
            resumeScene(next);
        }
    }

    private void createScene(Сцена scene) {
        scene.при_изменении_размера(context, context.ширина_окна(), context.высота_окна());
        scene.при_создании(context);
    }

    private void enterScene(Сцена scene) {
        scene.setState(СостояниеСцены.ВХОД);
        scene.при_входе(context);
        if (scene.состояние() == СостояниеСцены.ВХОД) {
            scene.setState(СостояниеСцены.АКТИВНА);
        }
    }

    private void pauseScene(Сцена scene) {
        if (scene.состояние() == СостояниеСцены.АКТИВНА) {
            scene.setState(СостояниеСцены.ПРИОСТАНОВЛЕНА);
            scene.при_паузе(context);
        }
    }

    private void resumeScene(Сцена scene) {
        if (scene.состояние() == СостояниеСцены.ПРИОСТАНОВЛЕНА) {
            scene.setState(СостояниеСцены.АКТИВНА);
            scene.при_возобновлении(context);
        }
    }

    private void exitAndClose(Сцена scene) {
        scene.setState(СостояниеСцены.ВЫХОД);
        scene.при_выходе(context);
        scene.setState(СостояниеСцены.ЗАКРЫТА);
        scene.при_закрытии(context);
        scene.bindManager(null);
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_запуске(ИгровойКонтекст контекст) {
        this.context = Objects.requireNonNull(контекст, "контекст");
        if (initialScene != null) {
            Сцена start = initialScene;
            initialScene = null;
            pushAndEnter(start);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_обновлении(ИгровойКонтекст контекст, ВремяКадра время) {
        if (transition != null) {
            updateTransition(время);
            return;
        }
        for (Сцена scene : collectUpdatableScenes()) {
            scene.при_обновлении(контекст, время);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_фиксированном_обновлении(ИгровойКонтекст контекст, double шаг) {
        if (transition != null) {
            return;
        }
        for (Сцена scene : collectUpdatableScenes()) {
            scene.при_фиксированном_обновлении(контекст, шаг);
        }
    }

    private List<Сцена> collectUpdatableScenes() {
        if (stack.isEmpty()) {
            return List.of();
        }
        List<Сцена> activeChain = new ArrayList<>();
        for (Сцена scene : stack) {
            activeChain.add(scene);
            if (scene.блокирует_обновление()) {
                break;
            }
        }
        java.util.Collections.reverse(activeChain);
        return activeChain;
    }

    private void updateTransition(ВремяКадра время) {
        АктивныйПереход active = transition;
        active.elapsed += время.немасштабированная_дельта();
        double p = active.spec.прогресс(active.elapsed);

        if (active.spec.вид() == ВидПерехода.ЗАТЕМНЕНИЕ && !active.swapped && p >= 0.5) {
            active.swapped = true;
            active.incomingInStack = true;
            if (active.mode == РежимПерехода.ЗАМЕНА) {
                replaceAllWith(active.incoming);
            } else if (active.mode == РежимПерехода.ВОЗВРАТ) {
                popAndResume();
            }
        }
        if (p >= 1.0 && transition == active) {
            transition = null;
            completeTransition(active);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_отрисовке(ИгровойКонтекст контекст, Холст холст) {
        if (transition != null) {
            renderTransition(контекст, холст, transition);
            return;
        }
        renderStack(контекст, холст);
    }

    private void renderStack(ИгровойКонтекст контекст, Холст холст) {
        if (stack.isEmpty()) {
            return;
        }
        List<Сцена> visible = new ArrayList<>();
        for (Сцена scene : stack) {
            visible.add(scene);
            if (!scene.прозрачная()) {
                break;
            }
        }
        for (int i = visible.size() - 1; i >= 0; i--) {
            visible.get(i).при_отрисовке(контекст, холст);
        }
    }

    private void renderTransition(ИгровойКонтекст контекст, Холст холст, АктивныйПереход active) {
        double p = active.spec.прогресс(active.elapsed);
        if (active.spec.вид() == ВидПерехода.ЗАТЕМНЕНИЕ) {
            renderStack(контекст, холст);
            double alpha = p < 0.5 ? (p * 2.0) : ((1.0 - p) * 2.0);
            int a = (int) Math.round(Math.max(0.0, Math.min(1.0, alpha)) * 255.0);
            холст.заливка_прямоугольника(0, 0, контекст.ширина_окна(), контекст.высота_окна(), active.spec.цвет().с_альфой(a));
            return;
        }
        double w = контекст.ширина_окна();
        double h = контекст.высота_окна();
        double ox = 0.0;
        double oy = 0.0;
        double ix = 0.0;
        double iy = 0.0;
        switch (active.spec.вид()) {
            case СДВИГ_ВЛЕВО -> { ox = -w * p; ix = w * (1.0 - p); }
            case СДВИГ_ВПРАВО -> { ox = w * p; ix = -w * (1.0 - p); }
            case СДВИГ_ВВЕРХ -> { oy = -h * p; iy = h * (1.0 - p); }
            case СДВИГ_ВНИЗ -> { oy = h * p; iy = -h * (1.0 - p); }
            default -> {}
        }
        if (active.outgoing != null) {
            renderShifted(active.outgoing, контекст, холст, ox, oy);
        }
        if (active.incoming != null) {
            renderShifted(active.incoming, контекст, холст, ix, iy);
        }
    }

    private static void renderShifted(Сцена scene, ИгровойКонтекст context, Холст canvas, double dx, double dy) {
        canvas.сохранить();
        try {
            canvas.перенос(dx, dy);
            scene.при_отрисовке(context, canvas);
        } finally {
            canvas.восстановить();
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_изменении_размера(ИгровойКонтекст контекст, int ширина, int высота) {
        for (Сцена scene : stack) {
            scene.при_изменении_размера(контекст, ширина, высота);
        }
        if (transition != null && transition.incoming != null && !stack.contains(transition.incoming)) {
            transition.incoming.при_изменении_размера(контекст, ширина, высота);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_паузе(ИгровойКонтекст контекст) {
        Сцена top = stack.peek();
        if (top != null) {
            pauseScene(top);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_возобновлении(ИгровойКонтекст контекст) {
        Сцена top = stack.peek();
        if (top != null) {
            resumeScene(top);
        }
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_завершении(ИгровойКонтекст контекст) {
        close();
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        transition = null;
        closeAllInStack();
        context = null;
    }
}
