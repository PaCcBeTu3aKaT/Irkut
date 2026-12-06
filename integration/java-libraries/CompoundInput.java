package probe;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.lang.reflect.Proxy;
public final class CompoundInput {
    public static void set(int first, int second) {
        Gdx.input = (Input) Proxy.newProxyInstance(Input.class.getClassLoader(), new Class<?>[]{Input.class},
            (proxy, method, args) -> {
                if (method.getName().equals("isKeyPressed")) {
                    int key = (Integer)args[0];
                    return key == first || key == second;
                }
                throw new UnsupportedOperationException(method.getName());
            });
    }
}
