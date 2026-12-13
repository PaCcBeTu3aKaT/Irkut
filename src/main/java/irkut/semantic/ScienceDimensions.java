package irkut.semantic;

import irkut.ast.Ast;
import java.util.Arrays;

final class ScienceDimensions {
    private ScienceDimensions() {}
    private static int[] dim(int l,int m,int t,int i,int temp,int mol,int cd){return new int[]{l,m,t,i,temp,mol,cd};}
    private static final int[] LENGTH=dim(1,0,0,0,0,0,0), MASS=dim(0,1,0,0,0,0,0), TIME=dim(0,0,1,0,0,0,0), SPEED=dim(1,0,-1,0,0,0,0), ACC=dim(1,0,-2,0,0,0,0), ENERGY=dim(2,1,-2,0,0,0,0), FORCE=dim(1,1,-2,0,0,0,0), TEMP=dim(0,0,0,0,1,0,0), PRESSURE=dim(-1,1,-2,0,0,0,0), POWER=dim(2,1,-3,0,0,0,0), CURRENT=dim(0,0,0,1,0,0,0), AMOUNT=dim(0,0,0,0,0,1,0);
    private static String unitName(String name){return switch(name){
        case "m"->"МЕТР";
        case "km"->"КИЛОМЕТР";
        case "cm"->"САНТИМЕТР";
        case "mm"->"МИЛЛИМЕТР";
        case "mi"->"МИЛЯ";
        case "kg"->"КИЛОГРАММ";
        case "g"->"ГРАММ";
        case "s"->"СЕКУНДА";
        case "min"->"МИНУТА";
        case "h"->"ЧАС";
        case "m_s"->"МЕТР_В_СЕКУНДУ";
        case "km_h"->"КИЛОМЕТР_В_ЧАС";
        case "K"->"КЕЛЬВИН";
        case "dK"->"ПЕРЕПАД_КЕЛЬВИН";
        case "dC"->"ПЕРЕПАД_ЦЕЛЬСИЙ";
        case "degC"->"ЦЕЛЬСИЙ";
        case "degF"->"ФАРЕНГЕЙТ";
        case "N"->"НЬЮТОН";
        case "J"->"ДЖОУЛЬ";
        case "Pa"->"ПАСКАЛЬ";
        case "W"->"ВАТТ";
        case "A"->"АМПЕР";
        case "mol"->"МОЛЬ";
        case "eV"->"ЭЛЕКТРОНВОЛЬТ";
        case "cd"->"КАНДЕЛА";
        case "Hz"->"ГЕРЦ";
        case "C"->"КУЛОН";
        case "V"->"ВОЛЬТ";
        case "Ohm"->"ОМ";
        case "F"->"ФАРАД";
        case "H"->"ГЕНРИ";
        case "Wb"->"ВЕБЕР";
        case "T"->"ТЕСЛА";
        case "L"->"ЛИТР";
        case "bar"->"БАР";
        case "atm"->"АТМОСФЕРА";
        case "t"->"ТОННА";
        case "kWh"->"КИЛОВАТТ_ЧАС";
        case "kn"->"УЗЕЛ";
        case "m_s2"->"МЕТР_В_СЕКУНДУ_КВАДРАТ";
        case "m2"->"КВАДРАТНЫЙ_МЕТР";
        case "m3"->"КУБИЧЕСКИЙ_МЕТР";
        case "um"->"МИКРОМЕТР";
        case "nm"->"НАНОМЕТР";
        case "ms"->"МИЛЛИСЕКУНДА";
        case "us"->"МИКРОСЕКУНДА";
        case "ns"->"НАНОСЕКУНДА";
        case "kPa"->"КИЛОПАСКАЛЬ";
        case "MPa"->"МЕГАПАСКАЛЬ";
        case "kW"->"КИЛОВАТТ";
        case "MW"->"МЕГАВАТТ";
        case "kJ"->"КИЛОДЖОУЛЬ";
        case "MJ"->"МЕГАДЖОУЛЬ";
        default->name;
    };}
    private static String methodName(String name){return switch(name){
        case "meters"->"метры";
        case "kmValue"->"километры";
        case "kgValue"->"килограммы";
        case "seconds"->"секунды";
        case "kmhValue"->"километры_в_час";
        case "value"->"значение";
        case "add"->"сложить";
        case "sub"->"вычесть";
        case "mul"->"умножить";
        case "div"->"разделить";
        case "to"->"в";
        case "force"->"сила";
        case "kineticEnergy"->"кинетическая_энергия";
        default->name;
    };}
    private static int[] unit(Ast.Expr e){
        if(e instanceof Ast.Member m && m.javaField!=null && m.javaField.isStatic() && m.javaField.owner().equals("иркут/физика/Единицы")){
            return switch(unitName(m.javaField.name())){
                case "МЕТР","КИЛОМЕТР","САНТИМЕТР","МИЛЛИМЕТР","МИЛЯ"->LENGTH;
                case "КИЛОГРАММ","ГРАММ","ТОННА"->MASS;
                case "СЕКУНДА","МИНУТА","ЧАС"->TIME;
                case "МЕТР_В_СЕКУНДУ","КИЛОМЕТР_В_ЧАС","УЗЕЛ"->SPEED;
                case "КЕЛЬВИН","ЦЕЛЬСИЙ","ФАРЕНГЕЙТ","ПЕРЕПАД_КЕЛЬВИН","ПЕРЕПАД_ЦЕЛЬСИЙ"->TEMP;
                case "НЬЮТОН"->FORCE;case "ДЖОУЛЬ","ЭЛЕКТРОНВОЛЬТ","КИЛОВАТТ_ЧАС"->ENERGY;case "ПАСКАЛЬ","БАР","АТМОСФЕРА"->PRESSURE;case "ВАТТ"->POWER;case "АМПЕР"->CURRENT;case "МОЛЬ"->AMOUNT;
                case "МЕТР_В_СЕКУНДУ_КВАДРАТ"->ACC;
                case "КАНДЕЛА"->dim(0,0,0,0,0,0,1);
                case "ГЕРЦ"->dim(0,0,-1,0,0,0,0);
                case "КУЛОН"->dim(0,0,1,1,0,0,0);
                case "ВОЛЬТ"->dim(2,1,-3,-1,0,0,0);
                case "ОМ"->dim(2,1,-3,-2,0,0,0);
                case "ФАРАД"->dim(-2,-1,4,2,0,0,0);
                case "ГЕНРИ"->dim(2,1,-2,-2,0,0,0);
                case "ВЕБЕР"->dim(2,1,-2,-1,0,0,0);
                case "ТЕСЛА"->dim(0,1,-2,-1,0,0,0);
                case "ЛИТР"->dim(3,0,0,0,0,0,0);
                case "КВАДРАТНЫЙ_МЕТР"->dim(2,0,0,0,0,0,0);
                case "КУБИЧЕСКИЙ_МЕТР"->dim(3,0,0,0,0,0,0);
                case "МИКРОМЕТР"->LENGTH;
                case "НАНОМЕТР"->LENGTH;
                case "МИЛЛИСЕКУНДА"->TIME;
                case "МИКРОСЕКУНДА"->TIME;
                case "НАНОСЕКУНДА"->TIME;
                case "КИЛОПАСКАЛЬ"->PRESSURE;
                case "МЕГАПАСКАЛЬ"->PRESSURE;
                case "КИЛОВАТТ"->POWER;
                case "МЕГАВАТТ"->POWER;
                case "КИЛОДЖОУЛЬ"->ENERGY;
                case "МЕГАДЖОУЛЬ"->ENERGY;
                default->null;
            };
        }
        return null;
    }
    private static int[] combine(int[] a,int[] b,int sign){
        if(a==null||b==null)return null;
        int[] r=new int[7];
        try{for(int j=0;j<7;j++)r[j]=sign==1?Math.addExact(a[j],b[j]):Math.subtractExact(a[j],b[j]);}catch(ArithmeticException ignored){return null;}
        return r;
    }
    private static int[] operate(String name,Ast.Expr a,Ast.Expr b){
        int[] left=of(a),right=of(b);
        if(name.equals("сложить")||name.equals("вычесть"))return left!=null&&right!=null&&Arrays.equals(left,right)?left:null;
        if(name.equals("умножить")&&b.type!=null&&b.type.numeric())return left;
        if(name.equals("умножить"))return combine(left,right,1);
        if(name.equals("разделить"))return combine(left,right,-1);
        return null;
    }
    static int[] of(Ast.Expr e){
        if(e instanceof Ast.Name n && n.symbol!=null&&!n.symbol.mutable)return n.symbol.scienceDimension;
        if(e instanceof Ast.Binary b && b.libraryOperator!=null && b.libraryOperator.javaMethod!=null&&b.libraryOperator.javaMethod.owner().equals("иркут/физика/Величина"))return operate(b.libraryOperator.name,b.left,b.right);
        if(e instanceof Ast.MethodCall c && c.javaMethod!=null){
            String owner=c.javaMethod.owner(),name=methodName(c.name);
            if(owner.equals("иркут/физика/Единицы"))return switch(name){case "метры","километры"->LENGTH;case "килограммы"->MASS;case "секунды"->TIME;case "километры_в_час"->SPEED;default->null;};
            if(owner.equals("иркут/физика/Единица")&&name.equals("значение"))return unit(c.object);
            if(owner.equals("иркут/физика/Величина")&&c.arguments.size()==1)return operate(name,c.object,c.arguments.getFirst().value());
            if(owner.equals("иркут/физика/Механика")&&c.javaMethod.result().getName().equals("иркут.физика.Величина"))return switch(name){case "сила"->FORCE;case "кинетическая_энергия","кинетическаяЭнергия"->ENERGY;default->null;};
        }
        return null;
    }
    private static boolean different(int[] a,int[] b){return a!=null&&b!=null&&!Arrays.equals(a,b);}
    static boolean incompatible(Ast.Expr a,Ast.Expr b){return different(of(a),of(b));}
    static String callError(Ast.MethodCall c){
        if(c.javaMethod==null)return null;
        String owner=c.javaMethod.owner();
        if(owner.equals("иркут/физика/Величина")&&c.arguments.size()==1){
            Ast.Expr arg=c.arguments.getFirst().value();
            if((methodName(c.name).equals("сложить")||methodName(c.name).equals("вычесть"))&&incompatible(c.object,arg))return "Несовместимые физические размерности";
            if(methodName(c.name).equals("в")&&different(of(c.object),unit(arg)))return "Единица измерения имеет другую размерность";
        }
        if(owner.equals("иркут/физика/Механика")&&c.arguments.size()==2&&c.javaMethod.result().getName().equals("иркут.физика.Величина")){
            if(methodName(c.name).equals("сила")&&(different(of(c.arguments.get(0).value()),MASS)||different(of(c.arguments.get(1).value()),ACC)))return "Сила требует массу и ускорение";
            if((methodName(c.name).equals("кинетическая_энергия")||methodName(c.name).equals("кинетическаяЭнергия"))&&(different(of(c.arguments.get(0).value()),MASS)||different(of(c.arguments.get(1).value()),SPEED)))return "Кинетическая энергия требует массу и скорость";
        }
        return null;
    }
}
