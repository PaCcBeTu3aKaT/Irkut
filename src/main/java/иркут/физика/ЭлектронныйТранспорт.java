package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ЭлектронныйТранспорт {
    private ЭлектронныйТранспорт() {}

    public static double conductance(Вектор transmission, int degeneracy) { if(degeneracy<1)throw new IllegalArgumentException();double s=0;for(double t:transmission.data()){if(!(t>=0&&t<=1))throw new IllegalArgumentException();s+=t;}return degeneracy*Физика.e*Физика.e/Физика.h*s; }
    public static double проводимость(Вектор transmission, int degeneracy) { return conductance(transmission, degeneracy); }
    public static double thermalNoise(double conductance, double temperature) { return 4*Физика.kB*Физика.неотрицательное(temperature)*Физика.неотрицательное(conductance); }
    public static double тепловой_шум(double conductance, double temperature) { return thermalNoise(conductance, temperature); }
}
