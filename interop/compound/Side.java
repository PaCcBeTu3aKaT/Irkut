package probe;
public class Side {
    public static final long[] a={9000000000L};
    public static final String[] s={"old"};
    public static final int[] i={10};
    public static final float[] f={2.5f};
    public static final double[] d={3.5};
    public static int receivers,indices,calls;
    public static int[] receiver(){receivers++;return i;}
    public static int index(){indices++;return 0;}
    public static int change(){calls++;i[0]=100;return 3;}
    public static int changeLong(){a[0]=100;return 3;}
    public static int changeText(){s[0]="changed";return 3;}
}
