package irkut.ir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer.Type;
import java.math.BigInteger;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TypedExpressionIr {
    public enum Effect { PURE, MAY_HAVE_EFFECTS }
    public record Node(Type type, String operation, Effect effect, boolean constant, Object value,
                       List<Node> inputs) { }
    private final Map<Ast.Expr,Node> nodes = new IdentityHashMap<>();
    private final Map<Ast.Name,LocalFlowIr.Constant> flowValues;
    public TypedExpressionIr() {this(Map.of());}
    public TypedExpressionIr(Map<Ast.Name,LocalFlowIr.Constant> flowValues) {this.flowValues=flowValues;}
    // Only constants independently proven to be pure and total may be supplied
    // by the interprocedural analyzer. The original AST is never rewritten.
    public TypedExpressionIr(Map<Ast.Name,LocalFlowIr.Constant> flowValues,
                             Map<Ast.Expr,Node> provenConstants) {
        this.flowValues=flowValues;
        this.nodes.putAll(provenConstants);
    }


    public Node node(Ast.Expr syntax) {
        return nodes.computeIfAbsent(syntax, this::analyze);
    }
    private Node analyze(Ast.Expr e) {
        Type type=e.type;
        if(e instanceof Ast.Name name && flowValues.containsKey(name)) {
            LocalFlowIr.Constant value=flowValues.get(name);
            return new Node(type,"local-ssa-value",Effect.PURE,true,value.value(),List.of());
        }
        if(e instanceof Ast.Literal lit) {
            if(type==null) return new Node(null,"literal",Effect.PURE,false,null,List.of());
            Object v=lit.value;
            if(v instanceof BigInteger b) {
                try {
                    if(type==Type.BYTE) v=Byte.valueOf(b.byteValueExact());
                    else if(type==Type.SHORT) v=Short.valueOf(b.shortValueExact());
                    else if(type==Type.CHAR) v=Character.valueOf((char)b.intValueExact());
                    else if(type==Type.INT) v=Integer.valueOf(b.intValueExact());
                    else v=Long.valueOf(b.longValueExact());
                } catch(ArithmeticException ex) { return new Node(type,"literal",Effect.PURE,false,null,List.of()); }
            } else if(v instanceof Double d && type==Type.FLOAT) {
                v=Float.valueOf(d.floatValue());
            } else if(v instanceof Float f && type==Type.DOUBLE) {
                v=Double.valueOf(f.doubleValue());
            }
            return new Node(type,"literal",Effect.PURE,true,v,List.of());
        }
        if(e instanceof Ast.Unary unary) {
            Node x=node(unary.value);
            if(x.constant && type!=null) {
                Object result=unary(unary.operator,x.value,type);
                if(result!=NO_VALUE)return new Node(type,unary.operator,Effect.PURE,true,result,List.of(x));
            }
            return new Node(type,unary.operator,x.effect,false,null,List.of(x));
        }
        if(e instanceof Ast.Binary b) {
            Node left=node(b.left), right=node(b.right);
            if(left.constant && right.constant && type!=null) {
                Object result=binary(b.operator,left.value,right.value,type,b.left.type,b.right.type);
                if(result!=NO_VALUE)return new Node(type,b.operator,Effect.PURE,true,result,List.of(left,right));
            }
            if(left.constant && type==Type.BOOL) {
                if((b.operator.equals("и")||b.operator.equals("&&")) && Boolean.FALSE.equals(left.value))
                    return new Node(type,b.operator,Effect.PURE,true,false,List.of(left,right));
                if((b.operator.equals("или")||b.operator.equals("||")) && Boolean.TRUE.equals(left.value))
                    return new Node(type,b.operator,Effect.PURE,true,true,List.of(left,right));
            }
            Effect effect=(left.effect==Effect.PURE&&right.effect==Effect.PURE)?Effect.PURE:Effect.MAY_HAVE_EFFECTS;
            return new Node(type,b.operator,effect,false,null,List.of(left,right));
        }
        return new Node(type,e.getClass().getSimpleName(),Effect.MAY_HAVE_EFFECTS,false,null,List.of());
    }
    private static final Object NO_VALUE=new Object();
    private static boolean isNumericValue(Object x) {return x instanceof Number || x instanceof Character;}
    private static int asInt(Object x) {return x instanceof Character c ? (int)c : ((Number)x).intValue();}
    private static long asLong(Object x) {return x instanceof Character c ? (long)c : ((Number)x).longValue();}
    private static float asFloat(Object x) {return x instanceof Character c ? (float)c : ((Number)x).floatValue();}
    private static double asDouble(Object x) {return x instanceof Character c ? (double)c : ((Number)x).doubleValue();}
    private static Object unary(String op,Object x,Type type) {
        if(x==null)return NO_VALUE;
        if(op.equals("не")||op.equals("!"))return !(Boolean)x;
        if(op.equals("+")) {
            if(type==Type.BYTE)return (byte)asInt(x);
            if(type==Type.SHORT)return (short)asInt(x);
            return type==Type.INT ? Integer.valueOf(asInt(x)) : x;
        }
        if(op.equals("-")) {
            if(type==Type.BYTE)return (byte)(-asInt(x));
            if(type==Type.SHORT)return (short)(-asInt(x));
            if(type==Type.INT)return -asInt(x);
            if(type==Type.LONG)return -asLong(x);
            if(type==Type.FLOAT)return -asFloat(x);
            if(type==Type.DOUBLE)return -asDouble(x);
        }
        if(op.equals("~")) {
            if(type==Type.INT)return ~asInt(x);
            if(type==Type.LONG)return ~asLong(x);
        }
        return NO_VALUE;
    }
    private static String stringify(Object v) {return String.valueOf(v);}
    private static Object binary(String op,Object a,Object b,Type type,Type lt,Type rt) {
        try {
            if(op.equals("??"))return a!=null ? a:b;
            if(op.equals("и")||op.equals("&&"))return (Boolean)a&&(Boolean)b;
            if(op.equals("или")||op.equals("||"))return (Boolean)a||(Boolean)b;
            if(type==Type.BOOL && lt==Type.BOOL && rt==Type.BOOL) {
                if(op.equals("|"))return (Boolean)a|(Boolean)b;
                if(op.equals("&"))return (Boolean)a&(Boolean)b;
                if(op.equals("^"))return (Boolean)a^(Boolean)b;
            }
            if(op.equals("==")||op.equals("!=")) {
                boolean eq;
                if(isNumericValue(a) && isNumericValue(b) && (lt.numeric()||lt==Type.CHAR) && (rt.numeric()||rt==Type.CHAR)) {
                    Type t=lt==rt?lt:irkut.semantic.SemanticAnalyzer.commonNumber(lt,rt);
                    if(t==Type.BYTE||t==Type.SHORT||t==Type.CHAR||t==Type.INT)eq=asInt(a)==asInt(b);
                    else if(t==Type.LONG)eq=asLong(a)==asLong(b);
                    else if(t==Type.FLOAT)eq=asFloat(a)==asFloat(b);
                    else if(t==Type.DOUBLE)eq=asDouble(a)==asDouble(b);
                    else return NO_VALUE;
                } else eq=Objects.equals(a,b);
                return op.equals("==")?eq:!eq;
            }
            if(type==Type.STRING && op.equals("+"))return stringify(a)+stringify(b);
            if(lt==null||rt==null||!(lt.numeric()||lt==Type.CHAR)||!(rt.numeric()||rt==Type.CHAR))return NO_VALUE;
            if(op.equals("<<")||op.equals(">>")||op.equals(">>>")) {
                int shift=asInt(b);
                if(type==Type.INT) {
                    int x=asInt(a);
                    return switch(op) {
                        case "<<" -> x<<shift;
                        case ">>" -> x>>shift;
                        case ">>>" -> x>>>shift;
                        default -> NO_VALUE;
                    };
                }
                if(type==Type.LONG) {
                    long x=asLong(a);
                    return switch(op) {
                        case "<<" -> x<<shift;
                        case ">>" -> x>>shift;
                        case ">>>" -> x>>>shift;
                        default -> NO_VALUE;
                    };
                }
                return NO_VALUE;
            }
            Type common=irkut.semantic.SemanticAnalyzer.commonNumber(lt,rt);
            if(op.equals("/"))return type==Type.FLOAT
                    ? asFloat(a)/asFloat(b)
                    : asDouble(a)/asDouble(b);
            if(common==Type.INT) {
                int x=asInt(a),y=asInt(b);
                return switch(op) {
                    case "+" -> x+y;case "-" -> x-y;case "*" -> x*y;
                    case "|" -> x|y;case "&" -> x&y;case "^" -> x^y;
                    case "//" -> y==0?NO_VALUE:Math.floorDiv(x,y);
                    case "%" -> y==0?NO_VALUE:Math.floorMod(x,y);
                    case "<" -> x<y;case "<=" -> x<=y;case ">" -> x>y;case ">=" -> x>=y;
                    default -> NO_VALUE;
                };
            }
            if(common==Type.LONG) {
                long x=asLong(a),y=asLong(b);
                return switch(op) {
                    case "+" -> x+y;case "-" -> x-y;case "*" -> x*y;
                    case "|" -> x|y;case "&" -> x&y;case "^" -> x^y;
                    case "//" -> y==0?NO_VALUE:Math.floorDiv(x,y);
                    case "%" -> y==0?NO_VALUE:Math.floorMod(x,y);
                    case "<" -> x<y;case "<=" -> x<=y;case ">" -> x>y;case ">=" -> x>=y;
                    default -> NO_VALUE;
                };
            }
            if(common==Type.FLOAT) {
                float x=asFloat(a),y=asFloat(b);
                return switch(op) {
                    case "+" -> x+y;case "-" -> x-y;case "*" -> x*y;
                    case "<" -> x<y;case "<=" -> x<=y;case ">" -> x>y;case ">=" -> x>=y;
                    default -> NO_VALUE;
                };
            }
            if(common==Type.DOUBLE) {
                double x=asDouble(a),y=asDouble(b);
                return switch(op) {
                    case "+" -> x+y;case "-" -> x-y;case "*" -> x*y;
                    case "<" -> x<y;case "<=" -> x<=y;case ">" -> x>y;case ">=" -> x>=y;
                    default -> NO_VALUE;
                };
            }
            return NO_VALUE;
        }catch(RuntimeException ex){return NO_VALUE;}
    }
}
