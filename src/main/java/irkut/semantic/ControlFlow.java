package irkut.semantic;

import irkut.ast.Ast;
import irkut.lexer.Token;
import java.util.EnumSet;

public final class ControlFlow {
    public enum Exit { NEXT, RETURN, THROW, BREAK, CONTINUE, DIVERGE }

    public record Result(EnumSet<Exit> exits, Token unreachable) {
        public boolean canFallThrough() { return exits.contains(Exit.NEXT); }
    }

    public Result analyze(Ast.Block body) { return block(body); }

    private Result block(Ast.Block body) {
        EnumSet<Exit> exits = EnumSet.of(Exit.NEXT);
        Token unreachable = null;
        for (Ast.Stmt statement : body.statements()) {
            if (!exits.contains(Exit.NEXT)) {
                if (unreachable == null) unreachable = token(statement);
                break;
            }
            Result next = statement(statement);
            exits.remove(Exit.NEXT);
            exits.addAll(next.exits());
            if (unreachable == null) unreachable = next.unreachable();
        }
        return new Result(exits, unreachable);
    }

    private Result statement(Ast.Stmt statement) {
        if (statement instanceof Ast.Return) return result(Exit.RETURN);
        if (statement instanceof Ast.Throw) return result(Exit.THROW);
        if (statement instanceof Ast.Break) return result(Exit.BREAK);
        if (statement instanceof Ast.Continue) return result(Exit.CONTINUE);
        if (statement instanceof Ast.Block body) return block(body);
        if (statement instanceof Ast.Using using) return using.lowered == null
                ? block(using.body) : block(using.lowered);
        if (statement instanceof Ast.If branch) {
            Boolean condition = constantBoolean(branch.condition());
            if (Boolean.TRUE.equals(condition)) return block(branch.thenBlock());
            if (Boolean.FALSE.equals(condition)) return branch.elseBlock() == null
                    ? result(Exit.NEXT) : block(branch.elseBlock());
            return combine(block(branch.thenBlock()), branch.elseBlock() == null
                    ? result(Exit.NEXT) : block(branch.elseBlock()));
        }
        if (statement instanceof Ast.WhenStmt when) {
            Result combined = null;
            boolean hasElse = false;
            for (Ast.WhenCase c : when.cases) {
                if (c.isElse) hasElse = true;
                Result branch = c.blockBody == null ? result(Exit.NEXT) : block(c.blockBody);
                combined = combined == null ? branch : combine(combined, branch);
            }
            if (!hasElse) combined = combined == null ? result(Exit.NEXT) : combine(combined, result(Exit.NEXT));
            return combined == null ? result(Exit.NEXT) : combined;
        }
        if (statement instanceof Ast.While loop) {
            Boolean condition = constantBoolean(loop.condition());
            if (Boolean.FALSE.equals(condition)) return result(Exit.NEXT);
            return loop(block(loop.body()), condition == null, false);
        }
        if (statement instanceof Ast.ForRange loop) {
            boolean empty = loop.first instanceof Ast.Literal a && loop.last instanceof Ast.Literal b
                    && a.value instanceof java.math.BigInteger start && b.value instanceof java.math.BigInteger finish && start.compareTo(finish) > 0;
            if (empty) return result(Exit.NEXT);
            Result body = block(loop.body);
            boolean guaranteed = loop.first instanceof Ast.Literal a && loop.last instanceof Ast.Literal b
                    && a.value instanceof java.math.BigInteger start && b.value instanceof java.math.BigInteger finish && start.compareTo(finish) <= 0;
            return loop(body, !guaranteed, true);
        }
        if (statement instanceof Ast.ForEach loop) return loop(block(loop.body), true, true);
        if (statement instanceof Ast.TryCatch attempt) {
            Result combined = block(attempt.body);
            for (Ast.Catch handler : attempt.catches) combined = combine(combined, block(handler.body));
            if (attempt.finallyBlock == null) return combined;
            Result fin = block(attempt.finallyBlock);
            EnumSet<Exit> outcome = EnumSet.copyOf(fin.exits());
            outcome.remove(Exit.NEXT);
            if (fin.exits().contains(Exit.NEXT)) outcome.addAll(combined.exits());
            return new Result(outcome, combined.unreachable() == null ? fin.unreachable() : combined.unreachable());
        }
        return result(Exit.NEXT);
    }

    private Result loop(Result body, boolean maySkip, boolean finite) {
        EnumSet<Exit> exits = EnumSet.noneOf(Exit.class);
        if (maySkip || body.exits().contains(Exit.BREAK) || finite &&
                (body.exits().contains(Exit.NEXT) || body.exits().contains(Exit.CONTINUE))) exits.add(Exit.NEXT);
        if (body.exits().contains(Exit.RETURN)) exits.add(Exit.RETURN);
        if (body.exits().contains(Exit.THROW)) exits.add(Exit.THROW);
        if (body.exits().contains(Exit.DIVERGE) || !finite &&
                (body.exits().contains(Exit.CONTINUE) || body.exits().contains(Exit.NEXT))) exits.add(Exit.DIVERGE);
        return new Result(exits, body.unreachable());
    }

    private Boolean constantBoolean(Ast.Expr expression) {
        if (expression instanceof Ast.Literal literal && literal.value instanceof Boolean value) return value;
        if (expression instanceof Ast.Unary unary && (unary.operator.equals("!") || unary.operator.equals("не"))) {
            Boolean value = constantBoolean(unary.value);
            return value == null ? null : !value;
        }
        return null;
    }

    private Result result(Exit exit) { return new Result(EnumSet.of(exit), null); }

    private Result combine(Result first, Result second) {
        EnumSet<Exit> exits = EnumSet.copyOf(first.exits());
        exits.addAll(second.exits());
        return new Result(exits, first.unreachable() == null ? second.unreachable() : first.unreachable());
    }

    private Token token(Ast.Stmt statement) {
        if (statement instanceof Ast.Var value) return value.token;
        if (statement instanceof Ast.Assign value) return value.token;
        if (statement instanceof Ast.MemberAssign value) return value.token;
        if (statement instanceof Ast.Print value) return value.token();
        if (statement instanceof Ast.If value) return value.token();
        if (statement instanceof Ast.While value) return value.token();
        if (statement instanceof Ast.Return value) return value.token();
        if (statement instanceof Ast.Throw value) return value.token();
        if (statement instanceof Ast.Break value) return value.token();
        if (statement instanceof Ast.Continue value) return value.token();
        if (statement instanceof Ast.ForRange value) return value.token;
        if (statement instanceof Ast.ForEach value) return value.token;
        if (statement instanceof Ast.TryCatch value) return value.token;
        if (statement instanceof Ast.Using value) return value.token;
        if (statement instanceof Ast.ExpressionStmt value) return value.token();
        if (statement instanceof Ast.IndexAssign value) return value.token;
        if (statement instanceof Ast.SuperCall value) return value.token();
        if (statement instanceof Ast.ThisCall value) return value.token();
        if (statement instanceof Ast.WhenStmt value) return value.token;
        if (statement instanceof Ast.Function value) return value.token;
        if (statement instanceof Ast.Klass value) return value.token;
        if (statement instanceof Ast.Block value && !value.statements().isEmpty()) return token(value.statements().getFirst());
        return null;
    }
}
