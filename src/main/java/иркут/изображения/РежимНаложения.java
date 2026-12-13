package иркут.изображения;

import иркут.рантайм.IrkutMetadata;

/** Режимы композиции в линейном RGB. Альфа обрабатывается отдельно по source-over. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public enum РежимНаложения {
    ОБЫЧНЫЙ, УМНОЖЕНИЕ, ЭКРАН, ПЕРЕКРЫТИЕ, ЗАТЕМНЕНИЕ, ОСВЕТЛЕНИЕ, РАЗНИЦА, ИСКЛЮЧЕНИЕ, СЛОЖЕНИЕ, ВЫЧИТАНИЕ;
    double смешать(double b,double s){return switch(this){case ОБЫЧНЫЙ->s;case УМНОЖЕНИЕ->b*s;case ЭКРАН->b+s-b*s;case ПЕРЕКРЫТИЕ->b<=.5?2*b*s:1-2*(1-b)*(1-s);case ЗАТЕМНЕНИЕ->Math.min(b,s);case ОСВЕТЛЕНИЕ->Math.max(b,s);case РАЗНИЦА->Math.abs(b-s);case ИСКЛЮЧЕНИЕ->b+s-2*b*s;case СЛОЖЕНИЕ->Math.min(1,b+s);case ВЫЧИТАНИЕ->Math.max(0,b-s);};}
}
