package иркут.физика;
import иркут.рантайм.IrkutMetadata;

public final class Единицы {
    private Единицы(){}
    public static final Единица МЕТР=new Единица("м",Размерность.ДЛИНА,1), КИЛОМЕТР=new Единица("км",Размерность.ДЛИНА,1000), САНТИМЕТР=new Единица("см",Размерность.ДЛИНА,0.01), МИЛЛИМЕТР=new Единица("мм",Размерность.ДЛИНА,0.001), МИЛЯ=new Единица("mi",Размерность.ДЛИНА,1609.344), КИЛОГРАММ=new Единица("кг",Размерность.МАССА,1), ГРАММ=new Единица("г",Размерность.МАССА,.001), СЕКУНДА=new Единица("с",Размерность.ВРЕМЯ,1), МИНУТА=new Единица("мин",Размерность.ВРЕМЯ,60), ЧАС=new Единица("ч",Размерность.ВРЕМЯ,3600), МЕТР_В_СЕКУНДУ=new Единица("м/с",Размерность.СКОРОСТЬ,1), КИЛОМЕТР_В_ЧАС=new Единица("км/ч",Размерность.СКОРОСТЬ,1.0/3.6), КЕЛЬВИН=new Единица("K",Размерность.ТЕМПЕРАТУРА,1,0), ПЕРЕПАД_КЕЛЬВИН=new Единица("ΔK",Размерность.ТЕМПЕРАТУРА,1), ПЕРЕПАД_ЦЕЛЬСИЙ=new Единица("Δ°C",Размерность.ТЕМПЕРАТУРА,1), ЦЕЛЬСИЙ=new Единица("°C",Размерность.ТЕМПЕРАТУРА,1,273.15), ФАРЕНГЕЙТ=new Единица("°F",Размерность.ТЕМПЕРАТУРА,5.0/9,273.15-32*5.0/9), НЬЮТОН=new Единица("Н",Размерность.СИЛА,1), ДЖОУЛЬ=new Единица("Дж",Размерность.ЭНЕРГИЯ,1), ПАСКАЛЬ=new Единица("Па",Размерность.ДАВЛЕНИЕ,1), ВАТТ=new Единица("Вт",Размерность.МОЩНОСТЬ,1), АМПЕР=new Единица("А",Размерность.ТОК,1), МОЛЬ=new Единица("моль",Размерность.КОЛИЧЕСТВО,1), ЭЛЕКТРОНВОЛЬТ=new Единица("эВ",Размерность.ЭНЕРГИЯ,Физика.ЭЛЕМЕНТАРНЫЙ_ЗАРЯД);
    public static final Единица КАНДЕЛА=new Единица("кд",new Размерность(0,0,0,0,0,0,1),1),
        ГЕРЦ=new Единица("Гц",Размерность.ВРЕМЯ.степень(-1),1),
        КУЛОН=new Единица("Кл",Размерность.ТОК.умножить(Размерность.ВРЕМЯ),1),
        ВОЛЬТ=new Единица("В",Размерность.МОЩНОСТЬ.разделить(Размерность.ТОК),1),
        ОМ=new Единица("Ом",ВОЛЬТ.размерность().разделить(Размерность.ТОК),1),
        ФАРАД=new Единица("Ф",КУЛОН.размерность().разделить(ВОЛЬТ.размерность()),1),
        ГЕНРИ=new Единица("Гн",ОМ.размерность().умножить(Размерность.ВРЕМЯ),1),
        ВЕБЕР=new Единица("Вб",ВОЛЬТ.размерность().умножить(Размерность.ВРЕМЯ),1),
        ТЕСЛА=new Единица("Тл",ВЕБЕР.размерность().разделить(Размерность.ДЛИНА.степень(2)),1),
        ЛИТР=new Единица("л",Размерность.ДЛИНА.степень(3),0.001),
        БАР=new Единица("бар",Размерность.ДАВЛЕНИЕ,100000),
        АТМОСФЕРА=new Единица("атм",Размерность.ДАВЛЕНИЕ,101325),
        ТОННА=new Единица("т",Размерность.МАССА,1000),
        КИЛОВАТТ_ЧАС=new Единица("кВт·ч",Размерность.ЭНЕРГИЯ,3600000),
        УЗЕЛ=new Единица("уз",Размерность.СКОРОСТЬ,1852.0/3600),
        МЕТР_В_СЕКУНДУ_КВАДРАТ=new Единица("м/с²",Размерность.УСКОРЕНИЕ,1);
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина метры(double x){return МЕТР.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина километры(double x){return КИЛОМЕТР.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина килограммы(double x){return КИЛОГРАММ.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина секунды(double x){return СЕКУНДА.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Величина километры_в_час(double x){return КИЛОМЕТР_В_ЧАС.значение(x);}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина meters(double x){return метры(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина kmValue(double x){return километры(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина kgValue(double x){return килограммы(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина seconds(double x){return секунды(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.физика.Величина kmhValue(double x){return километры_в_час(x);}

    public static final Единица КВАДРАТНЫЙ_МЕТР=new Единица("м²",Размерность.ДЛИНА.степень(2),1);
    public static final Единица КУБИЧЕСКИЙ_МЕТР=new Единица("м³",Размерность.ДЛИНА.степень(3),1);
    public static final Единица МИКРОМЕТР=new Единица("мкм",Размерность.ДЛИНА,1e-06);
    public static final Единица НАНОМЕТР=new Единица("нм",Размерность.ДЛИНА,1e-09);
    public static final Единица МИЛЛИСЕКУНДА=new Единица("мс",Размерность.ВРЕМЯ,0.001);
    public static final Единица МИКРОСЕКУНДА=new Единица("мкс",Размерность.ВРЕМЯ,1e-06);
    public static final Единица НАНОСЕКУНДА=new Единица("нс",Размерность.ВРЕМЯ,1e-09);
    public static final Единица КИЛОПАСКАЛЬ=new Единица("кПа",Размерность.ДАВЛЕНИЕ,1000);
    public static final Единица МЕГАПАСКАЛЬ=new Единица("МПа",Размерность.ДАВЛЕНИЕ,1000000.0);
    public static final Единица КИЛОВАТТ=new Единица("кВт",Размерность.МОЩНОСТЬ,1000);
    public static final Единица МЕГАВАТТ=new Единица("МВт",Размерность.МОЩНОСТЬ,1000000.0);
    public static final Единица КИЛОДЖОУЛЬ=new Единица("кДж",Размерность.ЭНЕРГИЯ,1000);
    public static final Единица МЕГАДЖОУЛЬ=new Единица("МДж",Размерность.ЭНЕРГИЯ,1000000.0);
    public static final Единица m=МЕТР;
    public static final Единица km=КИЛОМЕТР;
    public static final Единица cm=САНТИМЕТР;
    public static final Единица mm=МИЛЛИМЕТР;
    public static final Единица mi=МИЛЯ;
    public static final Единица kg=КИЛОГРАММ;
    public static final Единица g=ГРАММ;
    public static final Единица s=СЕКУНДА;
    public static final Единица min=МИНУТА;
    public static final Единица h=ЧАС;
    public static final Единица m_s=МЕТР_В_СЕКУНДУ;
    public static final Единица km_h=КИЛОМЕТР_В_ЧАС;
    public static final Единица K=КЕЛЬВИН;
    public static final Единица dK=ПЕРЕПАД_КЕЛЬВИН;
    public static final Единица dC=ПЕРЕПАД_ЦЕЛЬСИЙ;
    public static final Единица degC=ЦЕЛЬСИЙ;
    public static final Единица degF=ФАРЕНГЕЙТ;
    public static final Единица N=НЬЮТОН;
    public static final Единица J=ДЖОУЛЬ;
    public static final Единица Pa=ПАСКАЛЬ;
    public static final Единица W=ВАТТ;
    public static final Единица A=АМПЕР;
    public static final Единица mol=МОЛЬ;
    public static final Единица eV=ЭЛЕКТРОНВОЛЬТ;
    public static final Единица cd=КАНДЕЛА;
    public static final Единица Hz=ГЕРЦ;
    public static final Единица C=КУЛОН;
    public static final Единица V=ВОЛЬТ;
    public static final Единица Ohm=ОМ;
    public static final Единица F=ФАРАД;
    public static final Единица H=ГЕНРИ;
    public static final Единица Wb=ВЕБЕР;
    public static final Единица T=ТЕСЛА;
    public static final Единица L=ЛИТР;
    public static final Единица bar=БАР;
    public static final Единица atm=АТМОСФЕРА;
    public static final Единица t=ТОННА;
    public static final Единица kWh=КИЛОВАТТ_ЧАС;
    public static final Единица kn=УЗЕЛ;
    public static final Единица m_s2=МЕТР_В_СЕКУНДУ_КВАДРАТ;
    public static final Единица m2=КВАДРАТНЫЙ_МЕТР;
    public static final Единица m3=КУБИЧЕСКИЙ_МЕТР;
    public static final Единица um=МИКРОМЕТР;
    public static final Единица nm=НАНОМЕТР;
    public static final Единица ms=МИЛЛИСЕКУНДА;
    public static final Единица us=МИКРОСЕКУНДА;
    public static final Единица ns=НАНОСЕКУНДА;
    public static final Единица kPa=КИЛОПАСКАЛЬ;
    public static final Единица MPa=МЕГАПАСКАЛЬ;
    public static final Единица kW=КИЛОВАТТ;
    public static final Единица MW=МЕГАВАТТ;
    public static final Единица kJ=КИЛОДЖОУЛЬ;
    public static final Единица MJ=МЕГАДЖОУЛЬ;
}
