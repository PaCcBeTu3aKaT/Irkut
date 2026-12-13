package иркут.математика;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.transform.*;
public final class Спектр {
    private Спектр(){}
    public static double[][] fft(double[] a){Complex[] z=new FastFourierTransformer(DftNormalization.STANDARD).transform(a,TransformType.FORWARD);return parts(z);}
    public static double[][] обратное_fft(double[] re,double[] im){if(re.length!=im.length)throw new IllegalArgumentException();Complex[] z=new Complex[re.length];for(int i=0;i<z.length;i++)z[i]=new Complex(re[i],im[i]);return parts(new FastFourierTransformer(DftNormalization.STANDARD).transform(z,TransformType.INVERSE));}
    private static double[][] parts(Complex[] z){double[][] v=new double[2][z.length];for(int i=0;i<z.length;i++){v[0][i]=z[i].getReal();v[1][i]=z[i].getImaginary();}return v;}

    public static double[][] быстрое_преобразование_фурье(double[] a){return fft(a);}
    public static double[][] ifft(double[] re, double[] im){return обратное_fft(re,im);}
}
