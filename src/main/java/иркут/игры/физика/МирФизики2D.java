package иркут.игры.физика;

import иркут.игры.Прямоугольник;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Симулятор 2D-физики твёрдых тел: гравитация, коллизии круг/коробка, импульсы, трение, триггеры и лучи.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class МирФизики2D {
    private final List<ТвёрдоеТело2D> тела = new ArrayList<>();
    private final List<КонтактКоллизии> контакты = new ArrayList<>();
    private final List<Consumer<КонтактКоллизии>> слушатели_столкновений = new ArrayList<>();
    private final List<Consumer<КонтактКоллизии>> слушатели_триггеров = new ArrayList<>();

    private final List<Пружина2D> springs=new ArrayList<>();
    private final List<ДистанционныйСустав2D> joints=new ArrayList<>();
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public МирФизики2D добавить_пружину(Пружина2D п){Objects.requireNonNull(п);if(!содержит(п.тело_а())||!содержит(п.тело_б()))throw new IllegalArgumentException("Тела вне мира");if(!springs.contains(п))springs.add(п);return this;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public МирФизики2D добавить_сустав(ДистанционныйСустав2D с){Objects.requireNonNull(с);if(!содержит(с.тело_а())||!содержит(с.тело_б()))throw new IllegalArgumentException("Тела вне мира");if(!joints.contains(с))joints.add(с);return this;}
    public boolean удалить_пружину(Пружина2D п){return springs.remove(п);}
    public boolean удалить_сустав(ДистанционныйСустав2D с){return joints.remove(с);}
    private double гравитация_х;
    private double гравитация_у;

    public МирФизики2D() {
        this(0.0, 980.0);
    }

    public МирФизики2D(double гравитация_х, double гравитация_у) {
        гравитация(гравитация_х, гравитация_у);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public МирФизики2D(Вектор2 гравитация) {
        Objects.requireNonNull(гравитация, "гравитация");
        гравитация(гравитация.getX(), гравитация.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 гравитация() {
        return new Вектор2((float) гравитация_х, (float) гравитация_у);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public МирФизики2D гравитация(double гравитация_х, double гравитация_у) {
        if (!Double.isFinite(гравитация_х) || !Double.isFinite(гравитация_у)) {
            throw new IllegalArgumentException("Неконечная гравитация: " + гравитация_х + ", " + гравитация_у);
        }
        this.гравитация_х = гравитация_х;
        this.гравитация_у = гравитация_у;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МирФизики2D гравитация(Вектор2 гравитация) {
        Objects.requireNonNull(гравитация, "гравитация");
        return гравитация(гравитация.getX(), гравитация.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МирФизики2D добавить(ТвёрдоеТело2D тело) {
        Objects.requireNonNull(тело, "тело");
        if (!тела.contains(тело)) {
            тела.add(тело);
        }
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean удалить(ТвёрдоеТело2D тело) {
        Objects.requireNonNull(тело, "тело");
        springs.removeIf(p->p.тело_а()==тело||p.тело_б()==тело);
        joints.removeIf(p->p.тело_а()==тело||p.тело_б()==тело);
        return тела.remove(тело);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean содержит(ТвёрдоеТело2D тело) {
        Objects.requireNonNull(тело, "тело");
        return тела.contains(тело);
    }

    public void очистить() {
        springs.clear(); joints.clear();
        тела.clear();
        контакты.clear();
    }

    public int количество_тел() {
        return тела.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ТвёрдоеТело2D> тела() {
        return Collections.unmodifiableList(тела);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<КонтактКоллизии> последние_контакты() {
        return Collections.unmodifiableList(контакты);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МирФизики2D при_столкновении(Consumer<КонтактКоллизии> слушатель) {
        слушатели_столкновений.add(Objects.requireNonNull(слушатель, "слушатель"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public МирФизики2D при_триггере(Consumer<КонтактКоллизии> слушатель) {
        слушатели_триггеров.add(Objects.requireNonNull(слушатель, "слушатель"));
        return this;
    }

    public void шаг(double дт) {
        if (!Double.isFinite(дт) || дт < 0.0) {
            throw new IllegalArgumentException("Шаг времени должен быть >= 0: " + дт);
        }
        контакты.clear();
        if (дт == 0.0) {
            return;
        }

        for(var p:springs)p.приложить();
        List<ТвёрдоеТело2D> снимок = new ArrayList<>(тела);
        for (ТвёрдоеТело2D тело : снимок) {
            тело.интегрировать(дт, гравитация_х, гравитация_у);
        }

        for(int iteration=0;iteration<8;iteration++)for(var joint:joints)joint.решить();
        int count = снимок.size();
        for (int i = 0; i < count; i++) {
            ТвёрдоеТело2D a = снимок.get(i);
            if (!a.активно()) {
                continue;
            }
            for (int j = i + 1; j < count; j++) {
                ТвёрдоеТело2D b = снимок.get(j);
                if (!b.активно()) {
                    continue;
                }
                if (!совместимые_слои(a, b)) {
                    continue;
                }
                if (a.тип() == ТипТела.СТАТИЧЕСКОЕ && b.тип() == ТипТела.СТАТИЧЕСКОЕ) {
                    continue;
                }
                КонтактКоллизии контакт = обнаружить_контакт(a, b);
                if (контакт == null) {
                    continue;
                }
                контакты.add(контакт);
                if (контакт.триггерный()) {
                    уведомить_триггер(контакт);
                } else {
                    разрешить_контакт(контакт);
                    уведомить_столкновение(контакт);
                }
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<ТвёрдоеТело2D> в_области(Прямоугольник область) {
        Objects.requireNonNull(область, "область");
        List<ТвёрдоеТело2D> result = new ArrayList<>();
        for (ТвёрдоеТело2D тело : тела) {
            if (!тело.активно()) {
                continue;
            }
            if (тело.границы().пересекает(область)) {
                result.add(тело);
            }
        }
        return result;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ТвёрдоеТело2D> в_точке(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Неконечная точка: " + x + ", " + y);
        }
        List<ТвёрдоеТело2D> result = new ArrayList<>();
        for (ТвёрдоеТело2D тело : тела) {
            if (тело.активно() && тело.содержит_точку(x, y)) {
                result.add(тело);
            }
        }
        return result;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Optional<ЛучПопадание2D> бросить_луч(Вектор2 начало, Вектор2 направление, double макс_расстояние) {
        return бросить_луч(начало, направление, макс_расстояние, -1);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Optional<ЛучПопадание2D> бросить_луч(Вектор2 начало, Вектор2 направление, double макс_расстояние, int маска_слоёв) {
        List<ЛучПопадание2D> hits = пересечения_луча(начало, направление, макс_расстояние, маска_слоёв);
        return hits.isEmpty() ? Optional.empty() : Optional.of(hits.get(0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<ЛучПопадание2D> пересечения_луча(Вектор2 начало, Вектор2 направление, double макс_расстояние) {
        return пересечения_луча(начало, направление, макс_расстояние, -1);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<ЛучПопадание2D> пересечения_луча(Вектор2 начало, Вектор2 направление, double макс_расстояние, int маска_слоёв) {
        Objects.requireNonNull(начало, "начало");
        Objects.requireNonNull(направление, "направление");
        if (!Double.isFinite(макс_расстояние) || макс_расстояние < 0.0) {
            throw new IllegalArgumentException("Максимальное расстояние луча должно быть >= 0: " + макс_расстояние);
        }
        double dx = направление.getX();
        double dy = направление.getY();
        double len = Math.hypot(dx, dy);
        if (len < 1e-9) {
            throw new IllegalArgumentException("Нулевое направление луча");
        }
        dx /= len;
        dy /= len;

        List<ЛучПопадание2D> hits = new ArrayList<>();
        for (ТвёрдоеТело2D тело : тела) {
            if (!тело.активно() || (тело.слой() & маска_слоёв) == 0) {
                continue;
            }
            ЛучПопадание2D hit = пересечение_с_телом(тело, начало.getX(), начало.getY(), dx, dy, макс_расстояние);
            if (hit != null) {
                hits.add(hit);
            }
        }
        hits.sort(Comparator.comparingDouble(ЛучПопадание2D::расстояние));
        return hits;
    }

    private static boolean совместимые_слои(ТвёрдоеТело2D a, ТвёрдоеТело2D b) {
        return (a.слой() & b.маска_слоёв()) != 0 && (b.слой() & a.маска_слоёв()) != 0;
    }

    private static КонтактКоллизии обнаружить_контакт(ТвёрдоеТело2D a, ТвёрдоеТело2D b) {
        ФормаКоллизии fa = a.форма();
        ФормаКоллизии fb = b.форма();
        double ax = a.координата_х() + fa.смещение_х();
        double ay = a.координата_у() + fa.смещение_у();
        double bx = b.координата_х() + fb.смещение_х();
        double by = b.координата_у() + fb.смещение_у();

        if(fa.многоугольник_ли()||fb.многоугольник_ли())return контакт_sat(a,b,ax,ay,bx,by);
        if (fa.это_круг() && fb.это_круг()) {
            return контакт_круг_круг(a, ax, ay, fa.радиус(), b, bx, by, fb.радиус());
        }
        if (fa.это_коробка() && fb.это_коробка()) {
            return контакт_коробка_коробка(a, ax, ay, fa.ширина(), fa.высота(), b, bx, by, fb.ширина(), fb.высота());
        }
        if (fa.это_круг()) {
            return контакт_круг_коробка(a, ax, ay, fa.радиус(), b, bx, by, fb.ширина(), fb.высота(), false);
        }
        return контакт_круг_коробка(b, bx, by, fb.радиус(), a, ax, ay, fa.ширина(), fa.высота(), true);
    }

    private static КонтактКоллизии контакт_круг_круг(
            ТвёрдоеТело2D a, double ax, double ay, double ra,
            ТвёрдоеТело2D b, double bx, double by, double rb) {
        double dx = bx - ax;
        double dy = by - ay;
        double rSum = ra + rb;
        double distSq = dx * dx + dy * dy;
        if (distSq >= rSum * rSum) {
            return null;
        }
        double dist = Math.sqrt(distSq);
        double nx;
        double ny;
        double cx;
        double cy;
        if (dist > 1e-8) {
            nx = dx / dist;
            ny = dy / dist;
            cx = ax + nx * ra;
            cy = ay + ny * ra;
        } else {
            nx = 1.0;
            ny = 0.0;
            cx = ax;
            cy = ay;
        }
        return new КонтактКоллизии(
                a, b,
                new Вектор2((float) nx, (float) ny),
                rSum - dist,
                new Вектор2((float) cx, (float) cy)
        );
    }

    private static КонтактКоллизии контакт_коробка_коробка(
            ТвёрдоеТело2D a, double ax, double ay, double wa, double ha,
            ТвёрдоеТело2D b, double bx, double by, double wb, double hb) {
        double hxA = wa * 0.5;
        double hyA = ha * 0.5;
        double hxB = wb * 0.5;
        double hyB = hb * 0.5;
        double dx = bx - ax;
        double dy = by - ay;
        double overlapX = hxA + hxB - Math.abs(dx);
        double overlapY = hyA + hyB - Math.abs(dy);
        if (overlapX <= 0.0 || overlapY <= 0.0) {
            return null;
        }
        if (overlapX < overlapY) {
            double nx = dx >= 0.0 ? 1.0 : -1.0;
            double minY = Math.max(ay - hyA, by - hyB);
            double maxY = Math.min(ay + hyA, by + hyB);
            return new КонтактКоллизии(
                    a, b,
                    new Вектор2((float) nx, 0.0f),
                    overlapX,
                    new Вектор2((float) (ax + nx * hxA), (float) ((minY + maxY) * 0.5))
            );
        }
        double ny = dy >= 0.0 ? 1.0 : -1.0;
        double minX = Math.max(ax - hxA, bx - hxB);
        double maxX = Math.min(ax + hxA, bx + hxB);
        return new КонтактКоллизии(
                a, b,
                new Вектор2(0.0f, (float) ny),
                overlapY,
                new Вектор2((float) ((minX + maxX) * 0.5), (float) (ay + ny * hyA))
        );
    }

    private static КонтактКоллизии контакт_круг_коробка(
            ТвёрдоеТело2D circleBody, double cx, double cy, double r,
            ТвёрдоеТело2D boxBody, double bx, double by, double w, double h,
            boolean swapped) {
        double hw = w * 0.5;
        double hh = h * 0.5;
        double minX = bx - hw;
        double maxX = bx + hw;
        double minY = by - hh;
        double maxY = by + hh;

        double closestX = Math.max(minX, Math.min(cx, maxX));
        double closestY = Math.max(minY, Math.min(cy, maxY));
        double dx = closestX - cx;
        double dy = closestY - cy;
        double distSq = dx * dx + dy * dy;

        double nx;
        double ny;
        double depth;
        double contactX;
        double contactY;

        if (distSq > 1e-12) {
            if (distSq >= r * r) {
                return null;
            }
            double dist = Math.sqrt(distSq);
            nx = dx / dist;
            ny = dy / dist;
            depth = r - dist;
            contactX = closestX;
            contactY = closestY;
        } else {
            double toLeft = cx - minX;
            double toRight = maxX - cx;
            double toTop = cy - minY;
            double toBottom = maxY - cy;
            double minDist = Math.min(Math.min(toLeft, toRight), Math.min(toTop, toBottom));
            depth = r + minDist;
            if (minDist == toLeft) {
                nx = 1.0;
                ny = 0.0;
                contactX = minX;
                contactY = cy;
            } else if (minDist == toRight) {
                nx = -1.0;
                ny = 0.0;
                contactX = maxX;
                contactY = cy;
            } else if (minDist == toTop) {
                nx = 0.0;
                ny = 1.0;
                contactX = cx;
                contactY = minY;
            } else {
                nx = 0.0;
                ny = -1.0;
                contactX = cx;
                contactY = maxY;
            }
        }

        if (swapped) {
            return new КонтактКоллизии(
                    boxBody, circleBody,
                    new Вектор2((float) (-nx), (float) (-ny)),
                    depth,
                    new Вектор2((float) contactX, (float) contactY)
            );
        }
        return new КонтактКоллизии(
                circleBody, boxBody,
                new Вектор2((float) nx, (float) ny),
                depth,
                new Вектор2((float) contactX, (float) contactY)
        );
    }

    private static void разрешить_контакт(КонтактКоллизии контакт) {
        ТвёрдоеТело2D a = контакт.тело_а();
        ТвёрдоеТело2D b = контакт.тело_б();
        double invA = a.обратная_масса();
        double invB = b.обратная_масса();
        double invSum = invA + invB;
        if (invSum <= 0.0) {
            return;
        }

        double nx = контакт.нормаль().getX();
        double ny = контакт.нормаль().getY();
        double depth = контакт.глубина();

        double corr = depth / invSum;
        if (invA > 0.0) {
            a.сместить_позицию(-corr * invA * nx, -corr * invA * ny);
        }
        if (invB > 0.0) {
            b.сместить_позицию(corr * invB * nx, corr * invB * ny);
        }

        double rvx = b.скорость_х() - a.скорость_х();
        double rvy = b.скорость_у() - a.скорость_у();
        double velAlongNormal = rvx * nx + rvy * ny;
        if (velAlongNormal > 0.0) {
            return;
        }

        double e = Math.min(a.упругость(), b.упругость());
        double j = -(1.0 + e) * velAlongNormal / invSum;
        if (invA > 0.0) {
            a.изменить_скорость(-j * invA * nx, -j * invA * ny);
        }
        if (invB > 0.0) {
            b.изменить_скорость(j * invB * nx, j * invB * ny);
        }

        rvx = b.скорость_х() - a.скорость_х();
        rvy = b.скорость_у() - a.скорость_у();
        double rvN = rvx * nx + rvy * ny;
        double tx = rvx - rvN * nx;
        double ty = rvy - rvN * ny;
        double tLen = Math.hypot(tx, ty);
        if (tLen > 1e-8) {
            tx /= tLen;
            ty /= tLen;
            double jt = -(rvx * tx + rvy * ty) / invSum;
            double mu = Math.sqrt(a.трение() * b.трение());
            double friction = Math.max(-j * mu, Math.min(j * mu, jt));
            if (invA > 0.0) {
                a.изменить_скорость(-friction * invA * tx, -friction * invA * ty);
            }
            if (invB > 0.0) {
                b.изменить_скорость(friction * invB * tx, friction * invB * ty);
            }
        }
    }

    private static ЛучПопадание2D пересечение_с_телом(
            ТвёрдоеТело2D тело, double ox, double oy, double dx, double dy, double maxDist) {
        ФормаКоллизии форма = тело.форма();
        double cx = тело.координата_х() + форма.смещение_х();
        double cy = тело.координата_у() + форма.смещение_у();
        if(форма.многоугольник_ли())return луч_многоугольник(тело,ox,oy,dx,dy,maxDist,cx,cy,форма.polygon());
        if (форма.это_круг()) {
            return луч_круг(тело, ox, oy, dx, dy, maxDist, cx, cy, форма.радиус());
        }
        return луч_коробка(тело, ox, oy, dx, dy, maxDist, cx, cy, форма.ширина(), форма.высота());
    }

    private static ЛучПопадание2D луч_круг(
            ТвёрдоеТело2D тело, double ox, double oy, double dx, double dy, double maxDist,
            double cx, double cy, double r) {
        double fx = ox - cx;
        double fy = oy - cy;
        double b = 2.0 * (fx * dx + fy * dy);
        double c = fx * fx + fy * fy - r * r;
        double disc = b * b - 4.0 * c;
        if (disc < 0.0) {
            return null;
        }
        double sqrtDisc = Math.sqrt(disc);
        double t = (-b - sqrtDisc) * 0.5;
        if (t < 0.0) {
            t = (-b + sqrtDisc) * 0.5;
        }
        if (t < 0.0 || t > maxDist) {
            return null;
        }
        double hx = ox + dx * t;
        double hy = oy + dy * t;
        double nx = hx - cx;
        double ny = hy - cy;
        double nLen = Math.hypot(nx, ny);
        if (nLen > 1e-8) {
            nx /= nLen;
            ny /= nLen;
        } else {
            nx = -dx;
            ny = -dy;
        }
        return new ЛучПопадание2D(тело, new Вектор2((float) hx, (float) hy), new Вектор2((float) nx, (float) ny), t);
    }

    private static ЛучПопадание2D луч_коробка(
            ТвёрдоеТело2D тело, double ox, double oy, double dx, double dy, double maxDist,
            double cx, double cy, double w, double h) {
        double minX = cx - w * 0.5;
        double maxX = cx + w * 0.5;
        double minY = cy - h * 0.5;
        double maxY = cy + h * 0.5;

        double tMin = 0.0;
        double tMax = maxDist;
        double hitNx = -dx;
        double hitNy = -dy;

        if (Math.abs(dx) < 1e-9) {
            if (ox < minX || ox > maxX) {
                return null;
            }
        } else {
            double inv = 1.0 / dx;
            double t1 = (minX - ox) * inv;
            double t2 = (maxX - ox) * inv;
            double n1x = -1.0;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
                n1x = 1.0;
            }
            if (t1 > tMin) {
                tMin = t1;
                hitNx = n1x;
                hitNy = 0.0;
            }
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) {
                return null;
            }
        }

        if (Math.abs(dy) < 1e-9) {
            if (oy < minY || oy > maxY) {
                return null;
            }
        } else {
            double inv = 1.0 / dy;
            double t1 = (minY - oy) * inv;
            double t2 = (maxY - oy) * inv;
            double n1y = -1.0;
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
                n1y = 1.0;
            }
            if (t1 > tMin) {
                tMin = t1;
                hitNx = 0.0;
                hitNy = n1y;
            }
            tMax = Math.min(tMax, t2);
            if (tMin > tMax) {
                return null;
            }
        }

        if (tMin < 0.0 || tMin > maxDist) {
            return null;
        }
        double hx = ox + dx * tMin;
        double hy = oy + dy * tMin;
        return new ЛучПопадание2D(тело, new Вектор2((float) hx, (float) hy), new Вектор2((float) hitNx, (float) hitNy), tMin);
    }

    private void уведомить_столкновение(КонтактКоллизии контакт) {
        if (слушатели_столкновений.isEmpty()) {
            return;
        }
        for (Consumer<КонтактКоллизии> слушатель : new ArrayList<>(слушатели_столкновений)) {
            слушатель.accept(контакт);
        }
    }

    private void уведомить_триггер(КонтактКоллизии контакт) {
        if (слушатели_триггеров.isEmpty()) {
            return;
        }
        for (Consumer<КонтактКоллизии> слушатель : new ArrayList<>(слушатели_триггеров)) {
            слушатель.accept(контакт);
        }
    }
    private static double[] vertices(ФормаКоллизии f){if(f.это_круг())return null;if(f.многоугольник_ли())return f.polygon();double x=f.ширина()/2,y=f.высота()/2;return new double[]{-x,-y,x,-y,x,y,-x,y};}
    private static void axes(List<double[]> out,double[] p){if(p==null)return;for(int i=0;i<p.length;i+=2){int j=(i+2)%p.length;double x=p[j+1]-p[i+1],y=p[i]-p[j],l=Math.hypot(x,y);out.add(new double[]{x/l,y/l});}}
    private static double[] projection(ФормаКоллизии f,double[] p,double x,double y,double nx,double ny){double c=x*nx+y*ny;if(p==null)return new double[]{c-f.радиус(),c+f.радиус()};double min=Double.POSITIVE_INFINITY,max=Double.NEGATIVE_INFINITY;for(int i=0;i<p.length;i+=2){double v=c+p[i]*nx+p[i+1]*ny;min=Math.min(min,v);max=Math.max(max,v);}return new double[]{min,max};}
    private static double[] support(ФормаКоллизии f,double[] p,double x,double y,double nx,double ny){if(p==null)return new double[]{x+f.радиус()*nx,y+f.радиус()*ny};int best=0;double max=Double.NEGATIVE_INFINITY;for(int i=0;i<p.length;i+=2){double d=p[i]*nx+p[i+1]*ny;if(d>max){best=i;max=d;}}return new double[]{x+p[best],y+p[best+1]};}
    private static КонтактКоллизии контакт_sat(ТвёрдоеТело2D a,ТвёрдоеТело2D b,double ax,double ay,double bx,double by){
        var fa=a.форма();var fb=b.форма();double[] pa=vertices(fa),pb=vertices(fb);List<double[]> axes=new ArrayList<>();axes(axes,pa);axes(axes,pb);
        if(pa==null||pb==null){double[] p=pa==null?pb:pa;double x=pa==null?ax-bx:bx-ax,y=pa==null?ay-by:by-ay;int near=0;double dist=Double.POSITIVE_INFINITY;for(int i=0;i<p.length;i+=2){double d=Math.hypot(p[i]-x,p[i+1]-y);if(d<dist){dist=d;near=i;}}if(dist>0)axes.add(new double[]{(p[near]-x)/dist,(p[near+1]-y)/dist});}
        double depth=Double.POSITIVE_INFINITY,nx=0,ny=0;
        // Work relative to A's center to reduce cancellation at large world coordinates.
        for(double[] axis:axes){double x=axis[0],y=axis[1];double[] u=projection(fa,pa,0,0,x,y),v=projection(fb,pb,bx-ax,by-ay,x,y);double pos=u[1]-v[0],neg=v[1]-u[0];if(pos<=0||neg<=0)return null;if(Math.min(pos,neg)<depth){depth=Math.min(pos,neg);double sign=pos<=neg?1:-1;nx=x*sign;ny=y*sign;}}
        double[] sa=support(fa,pa,ax,ay,nx,ny),sb=support(fb,pb,bx,by,-nx,-ny);return new КонтактКоллизии(a,b,new Вектор2((float)nx,(float)ny),depth,new Вектор2((float)((sa[0]+sb[0])/2),(float)((sa[1]+sb[1])/2)));
    }
    private static ЛучПопадание2D луч_многоугольник(ТвёрдоеТело2D body,double ox,double oy,double dx,double dy,double max,double cx,double cy,double[] p){
        double enter=0,exit=max,nx=-dx,ny=-dy;double x=ox-cx,y=oy-cy;
        for(int i=0;i<p.length;i+=2){int j=(i+2)%p.length;double ex=p[j+1]-p[i+1],ey=p[i]-p[j],l=Math.hypot(ex,ey);ex/=l;ey/=l;double num=(p[i]-x)*ex+(p[i+1]-y)*ey,den=dx*ex+dy*ey;if(Math.abs(den)<1e-14){if(num<0)return null;continue;}double t=num/den;if(den<0){if(t>enter){enter=t;nx=ex;ny=ey;}}else exit=Math.min(exit,t);if(enter>exit)return null;}
        return new ЛучПопадание2D(body,new Вектор2((float)(ox+dx*enter),(float)(oy+dy*enter)),new Вектор2((float)nx,(float)ny),enter);
    }
}
