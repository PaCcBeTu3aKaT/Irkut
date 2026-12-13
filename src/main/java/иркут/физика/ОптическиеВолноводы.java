package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ОптическиеВолноводы {
    private ОптическиеВолноводы() {}

    public static double эффективный_показатель_TE(double coreIndex, double cladIndex, double halfWidth, double wavelength, int mode, double tol) { Ядро.finite(coreIndex,cladIndex,halfWidth,wavelength,tol);Ядро.require(coreIndex>cladIndex&&cladIndex>0&&halfWidth>0&&wavelength>0&&mode>=0&&tol>0);double k=2*Math.PI/wavelength,contrast=(coreIndex-cladIndex)*(coreIndex+cladIndex),V=k*halfWidth*Math.sqrt(contrast),offset=mode*Math.PI/2;Ядро.require(Double.isFinite(V)&&V>offset);double lo=offset,hi=Math.min(V,offset+Math.PI/2);for(int i=0;i<256&&hi-lo>tol;i++){double u=lo+(hi-lo)/2,w=Math.sqrt(Math.max(0,(V-u)*(V+u)));if(u-offset>Math.atan2(w,u))hi=u;else lo=u;}double u=lo+(hi-lo)/2,ratio=u/V;return Math.sqrt(cladIndex*cladIndex+contrast*(1-ratio)*(1+ratio)); }
    public static double effectiveTE(double coreIndex, double cladIndex, double halfWidth, double wavelength, int mode, double tol) { return эффективный_показатель_TE(coreIndex, cladIndex, halfWidth, wavelength, mode, tol); }
}
