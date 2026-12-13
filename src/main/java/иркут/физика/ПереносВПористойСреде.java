package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПереносВПористойСреде {
    private ПереносВПористойСреде() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double поток(Вектор permeability, Вектор thickness, double viscosity, double pressureDrop) {
        finite(viscosity,pressureDrop);require(viscosity>0&&permeability.size()==thickness.size());double r=0;for(int i=0;i<permeability.size();i++){double k=permeability.get(i),l=thickness.get(i);finite(k,l);require(k>0&&l>0);r+=l/k;}return pressureDrop/viscosity/r;
    }
    public static double flux(Вектор permeability, Вектор thickness, double viscosity, double pressureDrop) { return поток(permeability, thickness, viscosity, pressureDrop); }

}
