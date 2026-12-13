package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТорсионныеСвязи {

    private ТорсионныеСвязи() {}
    private static Вектор cross(Вектор a,Вектор b){return new Вектор(new double[]{a.get(1)*b.get(2)-a.get(2)*b.get(1),a.get(2)*b.get(0)-a.get(0)*b.get(2),a.get(0)*b.get(1)-a.get(1)*b.get(0)});}

    public static double двугранный_угол(Вектор a, Вектор b, Вектор c, Вектор d) {
        if(a.size()!=3||b.size()!=3||c.size()!=3||d.size()!=3)throw new IllegalArgumentException("3D");Вектор axis=c.sub(b).normalize(),x=a.sub(b),y=d.sub(c);Вектор u=x.sub(axis.mul(x.dot(axis))).normalize(),v=y.sub(axis.mul(y.dot(axis))).normalize();return Math.atan2(cross(axis,u).dot(v),u.dot(v));
    }
    public static double dihedral(Вектор a, Вектор b, Вектор c, Вектор d) { return двугранный_угол(a, b, c, d); }
    public static double энергия(Вектор a, Вектор b, Вектор c, Вектор d, double stiffness, int multiplicity, double phase) {
        Физика.неотрицательное(stiffness);Физика.конечное(phase);if(multiplicity<1)throw new IllegalArgumentException("Периодичность");return Физика.конечное(stiffness*(1+Math.cos(multiplicity*dihedral(a,b,c,d)-phase)));
    }
    public static double energy(Вектор a, Вектор b, Вектор c, Вектор d, double stiffness, int multiplicity, double phase) { return энергия(a, b, c, d, stiffness, multiplicity, phase); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица силы(Вектор a,Вектор b,Вектор c,Вектор d,double stiffness,int multiplicity,double phase){
        double phi=dihedral(a,b,c,d);Физика.неотрицательное(stiffness);Физика.конечное(phase);if(multiplicity<1)throw new IllegalArgumentException("Периодичность");double du=-stiffness*multiplicity*Math.sin(multiplicity*phi-phase);Вектор e=c.sub(b),x=a.sub(b),y=d.sub(c),t=e.normalize();double r=Физика.положительное(e.norm()),tx=t.dot(x),ty=t.dot(y);Вектор u=x.sub(t.mul(tx)),v=y.sub(t.mul(ty));double un=Физика.положительное(u.norm()),vn=Физика.положительное(v.norm());Вектор U=u.normalize(),V=v.normalize();double cos=U.dot(V),sin=cross(t,U).dot(V);double[] force=new double[12];
        for(int atom=0;atom<4;atom++)for(int k=0;k<3;k++){double[] z=new double[3];z[k]=1;Вектор unit=new Вектор(z),de=unit.mul(atom==2?1:atom==1?-1:0),dx=unit.mul(atom==0?1:atom==1?-1:0),dy=unit.mul(atom==3?1:atom==2?-1:0);Вектор dt=de.sub(t.mul(t.dot(de))).mul(1/r);Вектор dU=dx.sub(dt.mul(tx)).sub(t.mul(dt.dot(x)+t.dot(dx)));dU=dU.sub(U.mul(U.dot(dU))).mul(1/un);Вектор dV=dy.sub(dt.mul(ty)).sub(t.mul(dt.dot(y)+t.dot(dy)));dV=dV.sub(V.mul(V.dot(dV))).mul(1/vn);double dc=dU.dot(V)+U.dot(dV),ds=cross(dt,U).dot(V)+cross(t,dU).dot(V)+cross(t,U).dot(dV);force[atom*3+k]=Физика.конечное(-du*(cos*ds-sin*dc)/(cos*cos+sin*sin));}return new Матрица(4,3,force);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица forces(Вектор a,Вектор b,Вектор c,Вектор d,double stiffness,int multiplicity,double phase){return силы(a,b,c,d,stiffness,multiplicity,phase);}
}
