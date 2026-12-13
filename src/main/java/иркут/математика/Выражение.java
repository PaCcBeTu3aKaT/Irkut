package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class Выражение {
    private final Node root;
    private Выражение(Node n){check(n);root=n;}
    public Выражение(String text){this(new Parser(text).parse());}
    public double вычислить(double x){return root.eval(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение производная(){return new Выражение(root.diff());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение производная(String var){if(!var.equals("x"))throw new IllegalArgumentException("Поддерживается переменная x");return производная();}
    public double вычислить(String var,double x){if(!var.equals("x"))throw new IllegalArgumentException("Поддерживается переменная x");return вычислить(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение упростить(){return new Выражение(simplify(root));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение первообразная(){return new Выражение(simplify(integrate(root)));}
    private static Node integrate(Node n){
        if(n instanceof C)return new B('*',n,new X());
        if(n instanceof X)return new B('/',new B('^',n,new C(2)),new C(2));
        if(n instanceof B b){
            if(b.op=='+'||b.op=='-')return new B(b.op,integrate(b.a),integrate(b.b));
            if(b.op=='*'&&b.a instanceof C)return new B('*',b.a,integrate(b.b));
            if(b.op=='*'&&b.b instanceof C)return new B('*',b.b,integrate(b.a));
            if(b.op=='/'&&b.b instanceof C c&&c.a!=0)return new B('/',integrate(b.a),b.b);
            if(b.op=='^'&&b.a instanceof X&&b.b instanceof C c&&c.a>=0&&c.a==Math.rint(c.a))return new B('/',new B('^',b.a,new C(c.a+1)),new C(c.a+1));
        }
        if(n instanceof F f&&f.a instanceof X)return switch(f.name){case "sin"->new B('*',new C(-1),new F("cos",f.a));case "cos"->new F("sin",f.a);case "exp"->f;default->throw new UnsupportedOperationException("Первообразная этой функции не поддерживается");};
        throw new UnsupportedOperationException("Первообразная этого выражения не поддерживается");
    }
    private static Node simplify(Node n){if(n instanceof B b){Node a=simplify(b.a),z=simplify(b.b);B x=new B(b.op,a,z);if(a instanceof C&&z instanceof C)return new C(x.eval(0));if(z instanceof C c&&c.a==1&&(b.op=='*'||b.op=='/'||b.op=='^'))return a;if(a instanceof C c&&c.a==1&&b.op=='*')return z;if(z instanceof C c&&c.a==0&&b.op=='^')return new C(1);return x;}if(n instanceof F f){Node a=simplify(f.a);F x=new F(f.name,a);return a instanceof C?new C(x.eval(0)):x;}return n;}
    private record Frame(Node node,int depth){}
    private static void check(Node root){Deque<Frame> q=new ArrayDeque<>();q.push(new Frame(root,1));int n=0;while(!q.isEmpty()){Frame f=q.pop();if(++n>4096||f.depth>128)throw new IllegalArgumentException("Выражение слишком сложное");if(f.node instanceof B b){q.push(new Frame(b.a,f.depth+1));q.push(new Frame(b.b,f.depth+1));}else if(f.node instanceof F a)q.push(new Frame(a.a,f.depth+1));}}
    @Override public String toString(){return root.text();}
    private interface Node {double eval(double x);Node diff();String text();}
    private record C(double a) implements Node {public double eval(double x){return a;}public Node diff(){return new C(0);}public String text(){return Double.toString(a);}}
    private record X() implements Node {public double eval(double x){return x;}public Node diff(){return new C(1);}public String text(){return "x";}}
    private record B(char op,Node a,Node b) implements Node {
        public double eval(double x){double u=a.eval(x),v=b.eval(x);return switch(op){case '+'->u+v;case '-'->u-v;case '*'->u*v;case '/'->u/v;case '^'->Math.pow(u,v);default->throw new IllegalStateException();};}
        public Node diff(){Node da=a.diff(),db=b.diff();return switch(op){case '+'->new B('+',da,db);case '-'->new B('-',da,db);case '*'->new B('+',new B('*',da,b),new B('*',a,db));case '/'->new B('/',new B('-',new B('*',da,b),new B('*',a,db)),new B('^',b,new C(2)));case '^'->{if(!(b instanceof C c))throw new UnsupportedOperationException("Производная степени только с постоянным показателем");yield c.a==0?new C(0):new B('*',new B('*',new C(c.a),new B('^',a,new C(c.a-1))),da);}default->throw new IllegalStateException();};}
        public String text(){return "("+a.text()+op+b.text()+")";}
    }
    private record F(String name,Node a) implements Node {
        public double eval(double x){double v=a.eval(x);return switch(name){case "sin"->Math.sin(v);case "cos"->Math.cos(v);case "exp"->Math.exp(v);case "ln"->Math.log(v);case "sqrt"->Math.sqrt(v);default->throw new IllegalStateException();};}
        public Node diff(){Node outer=switch(name){case "sin"->new F("cos",a);case "cos"->new B('*',new C(-1),new F("sin",a));case "exp"->this;case "ln"->new B('/',new C(1),a);case "sqrt"->new B('/',new C(1),new B('*',new C(2),this));default->throw new IllegalStateException();};return new B('*',outer,a.diff());}
        public String text(){return name+"("+a.text()+")";}
    }
    private static final class Parser {
        final String s; int i,depth;
        Parser(String s){this.s=Objects.requireNonNull(s);if(s.length()>4096)throw new IllegalArgumentException("Слишком длинное выражение");}
        void ws(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        boolean eat(char c){ws();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        Node parse(){Node n=expr();ws();if(i!=s.length())throw bad();return n;}
        IllegalArgumentException bad(){return new IllegalArgumentException("Некорректное выражение, позиция "+i);}
        Node expr(){Node n=term();while(true){if(eat('+'))n=new B('+',n,term());else if(eat('-'))n=new B('-',n,term());else return n;}}
        Node term(){Node n=unary();while(true){if(eat('*'))n=new B('*',n,unary());else if(eat('/'))n=new B('/',n,unary());else return n;}}
        Node unary(){if(++depth>128)throw bad();try{if(eat('-'))return new B('*',new C(-1),unary());if(eat('+'))return unary();Node n=atom();if(eat('^'))return new B('^',n,unary());return n;}finally{depth--;}}
        Node atom(){ws();if(eat('(')){Node n=expr();if(!eat(')'))throw bad();return n;}int start=i;while(i<s.length()&&Character.isLetter(s.charAt(i)))i++;if(i>start){String n=s.substring(start,i);if(n.equals("x"))return new X();if(n.equals("π")||n.equals("pi"))return new C(Math.PI);if(n.equals("e"))return new C(Math.E);if(!Set.of("sin","cos","exp","ln","sqrt").contains(n)||!eat('('))throw bad();Node a=expr();if(!eat(')'))throw bad();return new F(n,a);}while(i<s.length()&&(Character.isDigit(s.charAt(i))||s.charAt(i)=='.'))i++;if(i==start)throw bad();if(i<s.length()&&(s.charAt(i)=='e'||s.charAt(i)=='E')){i++;if(i<s.length()&&(s.charAt(i)=='+'||s.charAt(i)=='-'))i++;while(i<s.length()&&Character.isDigit(s.charAt(i)))i++;}return new C(Double.parseDouble(s.substring(start,i)));}
    }

    public double eval(double x){return вычислить(x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Выражение derivative(){return производная();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Выражение derivative(java.lang.String var){return производная(var);}
    public double eval(java.lang.String var, double x){return вычислить(var,x);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Выражение simplify(){return упростить();}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public иркут.математика.Выражение antiderivative(){return первообразная();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение производная(int порядок){if(порядок<0||порядок>16)throw new IllegalArgumentException("Порядок 0–16");Выражение result=this;for(int i=0;i<порядок;i++)result=new Выражение(simplify(result.root.diff()));return result;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public Выражение derivative(int order){return производная(order);}
}
