package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.Матрица;
import иркут.математика.Вектор;
import иркут.математика.Комплексное;

public final class КвантоваяДинамика2D {
    private КвантоваяДинамика2D() {}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Матрица potential, double mass, double dx, double dy, double dt, int steps) {
        return КвантоваяДинамика3D.solve(initial,potential.data(),new int[]{potential.cols(),potential.rows()},new double[]{dx,dy},mass,dt,steps);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Матрица potential, double mass, double dx, double dy, double dt, int steps) { return эволюция(initial, potential, mass, dx, dy, dt, steps); }
    public static double норма(Матрица state, double dx, double dy) {
        if(state.cols()!=2)throw new IllegalArgumentException("Две компоненты волновой функции");Физика.положительное(dx);Физика.положительное(dy);double sum=0,sx=Math.sqrt(dx),sy=Math.sqrt(dy);for(int i=0;i<state.rows();i++){double r=Физика.конечное(state.get(i,0)),q=Физика.конечное(state.get(i,1));sum=Math.hypot(sum,weighted(r,sx,sy,1));sum=Math.hypot(sum,weighted(q,sx,sy,1));}return Физика.конечное(sum*sum);
    }
    public static double norm(Матрица state, double dx, double dy) { return норма(state, dx, dy); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция_во_времени(Матрица initial,java.util.function.DoubleFunction<Вектор> potential,int nx,int ny,double mass,double dx,double dy,double t0,double dt,int steps){java.util.Objects.requireNonNull(potential);return КвантоваяДинамика3D.solveTime(initial,null,potential,new int[]{nx,ny},new double[]{dx,dy},mass,t0,dt,steps);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolveTime(Матрица initial,java.util.function.DoubleFunction<Вектор> potential,int nx,int ny,double mass,double dx,double dy,double t0,double dt,int steps){return эволюция_во_времени(initial,potential,nx,ny,mass,dx,dy,t0,dt,steps);}

    static double weighted(double x,double a,double b,double c){double v=((x*a)*b)*c;if(x!=0&&(!Double.isFinite(v)||v==0||Math.abs(x*a)<Double.MIN_NORMAL||Math.abs(x*a*b)<Double.MIN_NORMAL))v=new java.math.BigDecimal(x).multiply(new java.math.BigDecimal(a)).multiply(new java.math.BigDecimal(b)).multiply(new java.math.BigDecimal(c)).doubleValue();return Физика.конечное(v);}
}
