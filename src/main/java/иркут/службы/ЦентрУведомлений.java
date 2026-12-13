package иркут.службы;

import иркут.рантайм.IrkutMetadata;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Потокобезопасный центр прикладных уведомлений с ограниченной историей, подпиской
 * и безопасной опциональной интеграцией с системным треем (SystemTray).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public final class ЦентрУведомлений implements AutoCloseable {
    private final int максЗаписей;
    private final Deque<Уведомление> журнал = new ArrayDeque<>();
    private final AtomicLong счётчик = new AtomicLong(1);
    private final List<Consumer<Уведомление>> слушатели = new CopyOnWriteArrayList<>();
    private TrayIcon иконкаТрея;

    private ЦентрУведомлений(int максЗаписей) {
        if (максЗаписей <= 0) throw new IllegalArgumentException("Лимит истории должен быть > 0");
        this.максЗаписей = максЗаписей;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ЦентрУведомлений создать() {
        return new ЦентрУведомлений(200);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ЦентрУведомлений с_лимитом(int максЗаписей) {
        return new ЦентрУведомлений(максЗаписей);
    }

    /** Проверяет, доступен ли графический системный трей в текущей среде выполнения. */
    public static boolean системный_трей_доступен() {
        try {
            return !GraphicsEnvironment.isHeadless() && SystemTray.isSupported();
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Подключает отображение всплывающих уведомлений через системный трей ОС.
     * В headless-режиме или при отсутствии поддержки возвращает false без исключений.
     */
    public synchronized boolean включить_системный_трей(String подсказка) {
        if (иконкаТрея != null) return true;
        if (!системный_трей_доступен()) return false;
        try {
            Image img = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            TrayIcon icon = new TrayIcon(img, Objects.requireNonNullElse(подсказка, "Иркут"));
            icon.setImageAutoSize(true);
            SystemTray.getSystemTray().add(icon);
            this.иконкаТрея = icon;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public synchronized boolean системный_трей_подключён() {
        return иконкаТрея != null;
    }

    public synchronized void отключить_системный_трей() {
        if (иконкаТрея != null) {
            try {
                SystemTray.getSystemTray().remove(иконкаТрея);
            } catch (Throwable ignored) {
                // Best-effort cleanup on shutdown.
            } finally {
                иконкаТрея = null;
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Уведомление отправить(String заголовок, String текст, УровеньУведомления уровень) {
        Objects.requireNonNull(заголовок, "заголовок");
        Objects.requireNonNull(текст, "текст");
        Objects.requireNonNull(уровень, "уровень");
        Уведомление item = new Уведомление(счётчик.getAndIncrement(), заголовок, текст, уровень, System.currentTimeMillis(), false);
        TrayIcon iconSnapshot;
        synchronized (this) {
            журнал.addLast(item);
            while (журнал.size() > максЗаписей) {
                журнал.removeFirst();
            }
            iconSnapshot = иконкаТрея;
        }
        if (iconSnapshot != null) {
            TrayIcon.MessageType mt = switch (уровень) {
                case ОШИБКА -> TrayIcon.MessageType.ERROR;
                case ПРЕДУПРЕЖДЕНИЕ -> TrayIcon.MessageType.WARNING;
                case ИНФО, УСПЕХ -> TrayIcon.MessageType.INFO;
            };
            try {
                iconSnapshot.displayMessage(заголовок, текст, mt);
            } catch (Throwable ignored) {
                // Non-fatal UI tray notification delivery error.
            }
        }
        for (Consumer<Уведомление> l : слушатели) {
            l.accept(item);
        }
        return item;
    }

    public void подписаться(Consumer<Уведомление> слушатель) {
        слушатели.add(Objects.requireNonNull(слушатель, "слушатель"));
    }

    public synchronized boolean отметить_прочитанным(long идентификатор) {
        List<Уведомление> updated = new ArrayList<>(журнал.size());
        boolean found = false;
        for (Уведомление n : журнал) {
            if (n.идентификатор() == идентификатор && !n.прочитано()) {
                updated.add(n.какПрочитанное());
                found = true;
            } else {
                updated.add(n);
            }
        }
        if (found) {
            журнал.clear();
            журнал.addAll(updated);
        }
        return found;
    }

    public synchronized int отметить_все_прочитанными() {
        List<Уведомление> updated = new ArrayList<>(журнал.size());
        int count = 0;
        for (Уведомление n : журнал) {
            if (!n.прочитано()) count++;
            updated.add(n.какПрочитанное());
        }
        журнал.clear();
        журнал.addAll(updated);
        return count;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized List<Уведомление> история() {
        return List.copyOf(журнал);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized List<Уведомление> непрочитанные() {
        List<Уведомление> out = new ArrayList<>();
        for (Уведомление n : журнал) {
            if (!n.прочитано()) out.add(n);
        }
        return List.copyOf(out);
    }

    public synchronized void очистить() {
        журнал.clear();
    }

    @Override
    public void close() {
        отключить_системный_трей();
    }
}
