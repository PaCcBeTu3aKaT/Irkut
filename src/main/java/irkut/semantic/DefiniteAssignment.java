package irkut.semantic;

import irkut.ast.Ast;
import irkut.lexer.Token;
import irkut.semantic.SemanticAnalyzer.Symbol;
import irkut.source.DiagnosticException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DefiniteAssignment {
    private enum Action { NONE, READ, ASSIGN, DECLARE }
    private static final class Node {
        final Action action;
        final Symbol symbol;
        final Token token;
        final List<Node> next = new ArrayList<>();
        BitSet definitely;
        BitSet possibly;
        boolean reached;
        Node(Action action, Symbol symbol, Token token) {
            this.action=action;
            this.symbol=symbol;
            this.token=token;
        }
        void link(Node node) { if(node!=null && !next.contains(node))next.add(node); }
    }
    private record Targets(Node returning,Node throwing,Node breaking,Node continuing) {}
    private final List<Node> nodes = new ArrayList<>();
    private final Map<Symbol,Integer> indexes = new java.util.IdentityHashMap<>();
    private final String file;
    public DefiniteAssignment(String file) { this.file=file; }
    public void verify(Ast.Block body,List<Symbol> symbols) {
        for(Symbol symbol:symbols)if(symbol.declaredUninitialized && !indexes.containsKey(symbol))
            indexes.put(symbol,indexes.size());
        if(indexes.isEmpty())return;
        Node finish=node(Action.NONE,null,null);
        Targets exits=new Targets(finish,finish,null,null);
        Node start=block(body,finish,exits);
        solve(start);
    }
    public void verifyExpression(Ast.Expr expression,List<Symbol> symbols) {
        for(Symbol symbol:symbols)if(symbol.declaredUninitialized && !indexes.containsKey(symbol))
            indexes.put(symbol,indexes.size());
        if(indexes.isEmpty())return;
        Node finish=node(Action.NONE,null,null);
        Node start=expression(expression,finish,finish);
        solve(start);
    }
    private Node node(Action action,Symbol symbol,Token token,Node... successors) {
        while(symbol!=null && symbol.flowSource!=null)symbol=symbol.flowSource;
        Node created=new Node(action,symbol,token);
        nodes.add(created);
        for(Node successor:successors)created.link(successor);
        return created;
    }
    private Node select(Node yes,Node no) {
        return node(Action.NONE,null,null,yes,no);
    }
    private static Boolean constant(Ast.Expr expression) {
        if(expression instanceof Ast.Literal lit && lit.value instanceof Boolean value)return value;
        if(expression instanceof Ast.Unary un && (un.operator.equals("!") || un.operator.equals("не"))) {
            Boolean value=constant(un.value);
            return value==null?null:!value;
        }
        return null;
    }
    private Node condition(Ast.Expr condition,Node yes,Node no,Node throwing) {
        Boolean value=constant(condition);
        Node decision=value==null?select(yes,no):value?yes:no;
        return expression(condition,decision,throwing);
    }
    private Node block(Ast.Block block,Node next,Targets targets) {
        if(block==null)return next;
        List<Ast.Stmt> statements=block.statements();
        for(int i=statements.size()-1;i>=0;i--)
            next=statement(statements.get(i),next,targets);
        return next;
    }
    private Node statement(Ast.Stmt stmt,Node next,Targets targets) {
        if(stmt instanceof Ast.Block nested)return block(nested,next,targets);
        if(stmt instanceof Ast.Var var) {
            Node destination=var.symbol.declaredUninitialized?
                node(Action.DECLARE,var.symbol,var.token,next):next;
            return var.init==null?destination:expression(var.init,destination,targets.throwing);
        }
        if(stmt instanceof Ast.Assign assign) {
            if(assign.symbol==null)return expression(assign.value,next,targets.throwing);
            Node destination=node(Action.ASSIGN,assign.symbol,assign.token,next);
            Node value=expression(assign.value,destination,targets.throwing);
            return assign.operator.equals("=")?value:node(Action.READ,assign.symbol,assign.token,value);
        }
        if(stmt instanceof Ast.If branch) {
            Node yes=block(branch.thenBlock(),next,targets);
            Node no=block(branch.elseBlock(),next,targets);
            return condition(branch.condition(),yes,no,targets.throwing);
        }
        if(stmt instanceof Ast.WhenStmt when) {
            Node fallthrough=next;
            for(int i=when.cases.size()-1;i>=0;i--) {
                Ast.WhenCase c=when.cases.get(i);
                Node body=block(c.blockBody,next,targets);
                if(c.isElse) {
                    fallthrough=body;
                } else {
                    Node check=select(body,fallthrough);
                    for(int p=c.patterns.size()-1;p>=0;p--) {
                        Ast.WhenPattern pat=c.patterns.get(p);
                        if(!pat.typeCheck && pat.value!=null)
                            check=expression(pat.value,check,targets.throwing);
                    }
                    fallthrough=check;
                }
            }
            return when.subject==null?fallthrough:expression(when.subject,fallthrough,targets.throwing);
        }
        if(stmt instanceof Ast.While loop) {
            Node head=node(Action.NONE,null,null);
            Targets inside=new Targets(targets.returning,targets.throwing,next,head);
            Node body=block(loop.body(),head,inside);
            head.link(condition(loop.condition(),body,next,targets.throwing));
            return head;
        }
        if(stmt instanceof Ast.ForRange loop) {
            Node head=node(Action.NONE,null,null);
            Node step=node(Action.NONE,null,null,head);
            Targets inside=new Targets(targets.returning,targets.throwing,next,step);
            Node body=block(loop.body,step,inside);
            head.link(select(body,next));
            return expression(loop.first,expression(loop.last,head,targets.throwing),targets.throwing);
        }
        if(stmt instanceof Ast.ForEach loop) {
            Node head=node(Action.NONE,null,null);
            Targets inside=new Targets(targets.returning,targets.throwing,next,head);
            Node body=block(loop.body,head,inside);
            head.link(select(body,next));
            return expression(loop.collection,head,targets.throwing);
        }
        if(stmt instanceof Ast.TryCatch attempt) {
            Node normal=block(attempt.finallyBlock,next,targets);
            Node returning=block(attempt.finallyBlock,targets.returning,targets);
            Node throwing=block(attempt.finallyBlock,targets.throwing,targets);
            Node breaking=targets.breaking==null?null:block(attempt.finallyBlock,targets.breaking,targets);
            Node continuing=targets.continuing==null?null:block(attempt.finallyBlock,targets.continuing,targets);
            Targets inside=new Targets(returning,throwing,breaking,continuing);
            Node catchDispatch=node(Action.NONE,null,null,throwing);
            for(Ast.Catch handler:attempt.catches)
                catchDispatch.link(block(handler.body,normal,inside));
            Targets protectedArea=new Targets(returning,catchDispatch,breaking,continuing);
            return block(attempt.body,normal,protectedArea);
        }
        if(stmt instanceof Ast.Using using)return block(using.lowered==null?using.body:using.lowered,next,targets);
        if(stmt instanceof Ast.Return ret)
            return expression(ret.value(),targets.returning,targets.throwing);
        if(stmt instanceof Ast.Throw thrown)
            return expression(thrown.value(),targets.throwing,targets.throwing);
        if(stmt instanceof Ast.Break)return targets.breaking==null?next:targets.breaking;
        if(stmt instanceof Ast.Continue)return targets.continuing==null?next:targets.continuing;
        if(stmt instanceof Ast.Print print) {
            Node end=expression(print.end(),next,targets.throwing);
            return expression(print.value(),end,targets.throwing);
        }
        if(stmt instanceof Ast.ExpressionStmt expressionStmt)
            return expression(expressionStmt.value(),next,targets.throwing);
        if(stmt instanceof Ast.SuperCall call)return arguments(call.arguments(),next,targets.throwing);
        if(stmt instanceof Ast.ThisCall call)return arguments(call.arguments(),next,targets.throwing);
        if(stmt instanceof Ast.IndexAssign assign) {
            Node value=expression(assign.value,next,targets.throwing);
            return expression(assign.receiver,expression(assign.index,value,targets.throwing),targets.throwing);
        }
        if(stmt instanceof Ast.MemberAssign assign) {
            Node value=expression(assign.value,next,targets.throwing);
            return expression(assign.member.object,value,targets.throwing);
        }
        return next;
    }
    private Node arguments(List<Ast.Argument> arguments,Node next,Node throwing) {
        for(int i=arguments.size()-1;i>=0;i--)
            next=expression(arguments.get(i).value(),next,throwing);
        return next;
    }
    private Node expression(Ast.Expr expr,Node next,Node throwing) {
        if(expr==null)return next;
        if(expr instanceof Ast.Name name) {
            Symbol symbol=name.symbol;
            while(symbol!=null && symbol.flowSource!=null)symbol=symbol.flowSource;
            return node(Action.READ,symbol,name.token,next);
        }
        if(expr instanceof Ast.Interpolated formatted) {
            for(int i=formatted.parts.size()-1;i>=0;i--)
                next=expression(formatted.parts.get(i),next,throwing);
            return next;
        }
        if(expr instanceof Ast.Lambda lambda) {
            for(int i=lambda.captures.size()-1;i>=0;i--)
                next=node(Action.READ,lambda.captures.get(i),lambda.token,next);
            return next;
        }
        if(expr instanceof Ast.Unary un)return expression(un.value,next,throwing);
        if(expr instanceof Ast.TypeTest test)return expression(test.value,next,throwing);
        if(expr instanceof Ast.TypeCast cast)return expression(cast.value,next,throwing);
        if(expr instanceof Ast.Binary binary) {
            if(java.util.Set.of("&&","||","и","или","??").contains(binary.operator)) {
                Node right=expression(binary.right,next,throwing);
                return expression(binary.left,select(next,right),throwing);
            }
            return expression(binary.left,expression(binary.right,next,throwing),throwing);
        }
        if(expr instanceof Ast.Call call) {
            Node invoking=node(Action.NONE,null,call.token,next,throwing);
            Node args=arguments(call.arguments,invoking,throwing);
            return call.callee==null?args:node(Action.READ,call.callee,call.token,args);
        }
        if(expr instanceof Ast.NewObject obj) {
            Node invoking=node(Action.NONE,null,obj.token,next,throwing);
            return arguments(obj.arguments,invoking,throwing);
        }
        if(expr instanceof Ast.Member member)return expression(member.object,next,throwing);
        if(expr instanceof Ast.MethodCall call) {
            Node invoking=node(Action.NONE,null,call.token,next,throwing);
            return expression(call.object,arguments(call.arguments,invoking,throwing),throwing);
        }
        if(expr instanceof Ast.ListLiteral list) {
            for(int i=list.items.size()-1;i>=0;i--)
                next=expression(list.items.get(i),next,throwing);
        }
        if(expr instanceof Ast.WhenExpr when) {
            Targets branchTargets=new Targets(throwing,throwing,null,null);
            Node fallthrough=next;
            for(int i=when.cases.size()-1;i>=0;i--) {
                Ast.WhenCase c=when.cases.get(i);
                Node body=c.exprBody!=null?expression(c.exprBody,next,throwing):next;
                if(c.blockBody!=null)body=block(c.blockBody,body,branchTargets);
                if(c.isElse) {
                    fallthrough=body;
                } else {
                    Node check=select(body,fallthrough);
                    for(int p=c.patterns.size()-1;p>=0;p--) {
                        Ast.WhenPattern pat=c.patterns.get(p);
                        if(!pat.typeCheck && pat.value!=null)
                            check=expression(pat.value,check,throwing);
                    }
                    fallthrough=check;
                }
            }
            return when.subject==null?fallthrough:expression(when.subject,fallthrough,throwing);
        }
        if(expr instanceof Ast.AnonymousClass anon) {
            Node after=node(Action.NONE,null,anon.token,next,throwing);
            for(int i=anon.captures.size()-1;i>=0;i--)
                after=node(Action.READ,anon.captures.get(i),anon.token,after);
            return arguments(anon.superArguments,after,throwing);
        }
        if(expr instanceof Ast.MethodRef ref) {
            Node after=next;
            if(ref.desugared!=null) {
                for(int i=ref.desugared.captures.size()-1;i>=0;i--) {
                    Symbol cap=ref.desugared.captures.get(i);
                    if(cap!=ref.boundReceiverTemp)after=node(Action.READ,cap,ref.token,after);
                }
            }
            return ref.boundReceiverExpr!=null?expression(ref.boundReceiverExpr,after,throwing):after;
        }
        return next;
    }
    private void solve(Node start) {
        ArrayDeque<Node> queue=new ArrayDeque<>();
        start.reached=true;
        start.definitely=new BitSet(indexes.size());
        start.possibly=new BitSet(indexes.size());
        queue.add(start);
        while(!queue.isEmpty()) {
            Node current=queue.removeFirst();
            BitSet definite=(BitSet)current.definitely.clone();
            BitSet possible=(BitSet)current.possibly.clone();
            Integer index=indexes.get(current.symbol);
            if(index!=null) {
                if(current.action==Action.DECLARE) {
                    definite.clear(index);possible.clear(index);
                } else if(current.action==Action.ASSIGN) {
                    definite.set(index);possible.set(index);
                }
            }
            for(Node successor:current.next) {
                if(!successor.reached) {
                    successor.reached=true;
                    successor.definitely=(BitSet)definite.clone();
                    successor.possibly=(BitSet)possible.clone();
                    queue.addLast(successor);
                } else {
                    BitSet required=(BitSet)successor.definitely.clone();
                    required.and(definite);
                    BitSet optional=(BitSet)successor.possibly.clone();
                    optional.or(possible);
                    if(!required.equals(successor.definitely)||!optional.equals(successor.possibly)) {
                        successor.definitely=required;
                        successor.possibly=optional;
                        queue.addLast(successor);
                    }
                }
            }
        }
        for(Node node:nodes) {
            if(!node.reached || node.symbol==null)continue;
            Integer index=indexes.get(node.symbol);
            if(index==null)continue;
            if(node.action==Action.READ && !node.definitely.get(index))
                fail(node.token,"ИРК-ИНИЦ-0002","Переменная читается до присваивания на одном из путей: "+node.symbol.name);
            if(node.action==Action.ASSIGN && !node.symbol.mutable && node.possibly.get(index))
                fail(node.token,"ИРК-ИНИЦ-0003","Повторное присваивание неизменяемой переменной: "+node.symbol.name);
        }
    }
    private void fail(Token token,String code,String message) {
        if(token==null)throw new IllegalStateException(message);
        throw new DiagnosticException(code,file,token.startByte(),token.endByte(),token.line(),token.column(),
            token.endLine(),token.endColumn(),message);
    }
}
