package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class ЕстественныеПреобразования {
    private ЕстественныеПреобразования() {}
    public static boolean проверить(Матрица a, Вектор ai, Матрица ac, Матрица b, Вектор bi, Матрица bc, Вектор fo, Вектор fm, Вектор go, Вектор gm, Вектор eta) {
        if(!Функторы.validate(a,ai,ac,b,bi,bc,fo,fm)||!Функторы.validate(a,ai,ac,b,bi,bc,go,gm))return false;
        if(eta.size()!=ai.size())throw new IllegalArgumentException("Размер преобразования");
        for(int i=0;i<eta.size();i++){double v=eta.get(i);if(v<0||v>=b.rows()||v!=Math.rint(v))throw new IllegalArgumentException("Индекс морфизма");int e=(int)v;if(b.get(e,0)!=fo.get(i)||b.get(e,1)!=go.get(i))return false;}
        for(int k=0;k<a.rows();k++){int x=(int)a.get(k,0),y=(int)a.get(k,1);if(bc.get((int)fm.get(k),(int)eta.get(y))!=bc.get((int)eta.get(x),(int)gm.get(k)))return false;}return true;
    }
    public static boolean validate(Матрица a, Вектор ai, Матрица ac, Матрица b, Вектор bi, Матрица bc, Вектор fo, Вектор fm, Вектор go, Вектор gm, Вектор eta) { return проверить(a, ai, ac, b, bi, bc, fo, fm, go, gm, eta); }

}
