package иркут.физика;

public final class ЯдернаяФизика {
    private ЯдернаяФизика(){}
    public static double распад(double количество,double время,double полупериод){return Физика.неотрицательное(количество)*Math.exp(-Math.log(2)*Физика.неотрицательное(время)/Физика.положительное(полупериод));}
    public static double активность(double количество,double полупериод){return Math.log(2)*Физика.неотрицательное(количество)/Физика.положительное(полупериод);}
    public static double энергия_связи(double дефект_массы){return Относительность.энергия_покоя(дефект_массы);}


    public static double decay(double количество, double время, double полупериод){return распад(количество,время,полупериод);}
    public static double activity(double количество, double полупериод){return активность(количество,полупериод);}
    public static double bindingEnergy(double дефект_массы){return энергия_связи(дефект_массы);}
}
