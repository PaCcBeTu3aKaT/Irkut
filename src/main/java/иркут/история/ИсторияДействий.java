package иркут.история;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * Стек истории действий (Undo/Redo) с ограничением глубины, слиянием правок, точкой сохранения и слушателями.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.история")
public final class ИсторияДействий {
    private final int maxDepth;
    private final long budget;
    private final Deque<Long> undoWeights=new ArrayDeque<>(), redoWeights=new ArrayDeque<>();
    private long weight;
    private final Deque<ДействиеИстории> undoStack = new ArrayDeque<>();
    private final Deque<ДействиеИстории> redoStack = new ArrayDeque<>();
    private final List<Runnable> listeners = new ArrayList<>();
    private final Deque<Long> undoBefore = new ArrayDeque<>();
    private final Deque<Long> redoAfter = new ArrayDeque<>();
    private long nextState, currentState, savedState;
    private boolean busy;

    public ИсторияДействий() {
        this(256);
    }

    public ИсторияДействий(int макс_глубина) {
        this(макс_глубина,Long.MAX_VALUE);
    }

    public ИсторияДействий(int макс_глубина,long бюджет_байтов) {
        if (бюджет_байтов<1) throw new IllegalArgumentException("Бюджет истории");
        this.budget=бюджет_байтов;
        if (макс_глубина < 1) {
            throw new IllegalArgumentException("Максимальная глубина истории >= 1: " + макс_глубина);
        }
        this.maxDepth = макс_глубина;
    }

    public int макс_глубина() { return maxDepth; }
    public long бюджет_байтов(){return budget;}
    public long оценка_байтов(){return weight;}
    public long номер_состояния(){return currentState;}
    public boolean доступно_состояние(long номер){return номер==currentState||undoBefore.contains(номер)||redoAfter.contains(номер);}
    public boolean перейти_к_состоянию(long номер){if(busy)throw new IllegalStateException("История занята");if(!доступно_состояние(номер))return false;while(currentState!=номер){if(undoBefore.contains(номер))отменить();else повторить();}return true;}
    public boolean удалить_слушатель(Runnable слушатель){return listeners.remove(Objects.requireNonNull(слушатель));}


    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИсторияДействий при_изменении(Runnable слушатель) {
        listeners.add(Objects.requireNonNull(слушатель, "слушатель"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИсторияДействий выполнить(ДействиеИстории действие) {
        Objects.requireNonNull(действие, "действие");
        begin();
        try {
            boolean merge = currentState != savedState && !undoStack.isEmpty()
                    && undoStack.peek().может_объединить(действие);
            ДействиеИстории combined = merge ? Objects.requireNonNull(undoStack.peek().объединить(действие)) : действие;
            long w=combined.оценка_байтов();if(w<0)throw new IllegalArgumentException("Отрицательная оценка действия");
            if(nextState==Long.MAX_VALUE)throw new IllegalStateException("Исчерпаны номера состояний");
            действие.выполнить();
            for(long rw:redoWeights)weight-=rw;
            redoStack.clear();redoAfter.clear();redoWeights.clear();
            if(merge){undoStack.pop();weight-=undoWeights.pop();}else{undoBefore.push(currentState);}
            if(w>budget){undoStack.clear();undoBefore.clear();undoWeights.clear();weight=0;}
            else {
                while(!undoStack.isEmpty()&&(undoStack.size()>=maxDepth||weight>budget-w)){undoStack.removeLast();undoBefore.removeLast();weight-=undoWeights.removeLast();}
                undoStack.push(combined);undoWeights.push(w);weight+=w;
            }
            currentState = ++nextState;
            уведомить();
        } finally { busy = false; }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИсторияДействий выполнить(String название, Runnable сделать, Runnable отменить) {
        return выполнить(new ФункциональноеДействие(название, сделать, отменить));
    }

    public boolean можно_отменить() { return !undoStack.isEmpty(); }
    public boolean можно_повторить() { return !redoStack.isEmpty(); }
    public int глубина_отмены() { return undoStack.size(); }
    public int глубина_повтора() { return redoStack.size(); }

    public boolean отменить() {
        begin();
        try {
            if (undoStack.isEmpty()) return false;
            var action = undoStack.peek();
            action.отменить();
            redoStack.push(undoStack.pop());
            redoAfter.push(currentState);
            redoWeights.push(undoWeights.pop());
            currentState = undoBefore.pop();
            уведомить();
            return true;
        } finally { busy = false; }
    }

    public boolean повторить() {
        begin();
        try {
            if (redoStack.isEmpty()) return false;
            var action = redoStack.peek();
            action.выполнить();
            undoStack.push(redoStack.pop());
            undoBefore.push(currentState);
            undoWeights.push(redoWeights.pop());
            currentState = redoAfter.pop();
            уведомить();
            return true;
        } finally { busy = false; }
    }

    public void отметить_сохранение() {
        if (busy) throw new IllegalStateException("История занята");
        savedState = currentState;
    }

    public boolean есть_несохранённые_изменения() { return currentState != savedState; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> названия_отмены() {
        List<String> list = new ArrayList<>(undoStack.size());
        for (ДействиеИстории a : undoStack) {
            list.add(a.название());
        }
        return List.copyOf(list);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> названия_повтора() {
        List<String> list = new ArrayList<>(redoStack.size());
        for (ДействиеИстории a : redoStack) {
            list.add(a.название());
        }
        return List.copyOf(list);
    }

    public void очистить() {
        begin();
        try { undoStack.clear(); redoStack.clear(); undoBefore.clear(); redoAfter.clear(); undoWeights.clear();redoWeights.clear();weight=0; уведомить(); }
        finally { busy = false; }
    }

    private void begin() {
        if (busy) throw new IllegalStateException("Повторный вход в историю");
        busy = true;
    }

    private void уведомить() {
        for (Runnable l : List.copyOf(listeners)) {
            try { l.run(); } catch (RuntimeException ex) { System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING, "Ошибка слушателя истории", ex); }
        }
    }
}
