package irkut.ir.irkir;

import irkut.ast.Ast;
import irkut.semantic.SemanticAnalyzer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Построитель High-IR (HIR) из типизированного AST и результатов семантического анализа.
 * Сохраняет все узлы без потерь и без подстановки значений по умолчанию.
 */
public final class HirBuilder {
    private int nextRegionId = 1;

    public Hir.Module build(Ast.Program program, SemanticAnalyzer.Result semantic,
                            String sourceFile, String entryInternalName, boolean library,
                            Map<String, String> classNames) {
        List<Hir.Function> topFunctions = new ArrayList<>();
        for (SemanticAnalyzer.FunctionSymbol fn : semantic.functions()) {
            if (fn.ownerClass == null) {
                topFunctions.add(lowerFunction(fn));
                if (fn.hasDefaults()) topFunctions.add(lowerDefaults(fn, false));
            }
        }
        for (Ast.Lambda lambda : semantic.lambdas()) {
            String owner = semantic.classes().stream().filter(c -> c.lambdas.contains(lambda))
                .map(c -> c.syntax.name).findFirst().orElse(null);
            topFunctions.add(lowerLambda(lambda, owner));
        }
        List<Hir.ClassDecl> classes = new ArrayList<>();
        for (SemanticAnalyzer.ClassSymbol cls : semantic.classes()) {
            classes.add(lowerClass(cls, classNames));
        }
        List<Hir.Stmt> topStmts = new ArrayList<>();
        if (!library) {
            for (Ast.Stmt stmt : program.statements()) {
                if (!(stmt instanceof Ast.Function) && !(stmt instanceof Ast.Klass)) {
                    topStmts.add(lowerStmt(stmt));
                }
            }
        }
        return new Hir.Module(
            program.module(),
            sourceFile,
            entryInternalName,
            library,
            List.copyOf(topFunctions),
            List.copyOf(classes),
            List.copyOf(topStmts),
            program,
            semantic
        );
    }

    private Hir.ClassDecl lowerClass(SemanticAnalyzer.ClassSymbol cls, Map<String, String> classNames) {
        Ast.Klass syntax = cls.syntax;
        String internal = classNames.getOrDefault(syntax.name, syntax.name.replace('.', '/'));
        String superInternal = cls.externalParent != null
            ? cls.externalParent.internalName()
            : (cls.parent != null ? classNames.getOrDefault(cls.parent.syntax.name, cls.parent.syntax.name) : "java/lang/Object");
        List<String> ifaces = new ArrayList<>();
        for (SemanticAnalyzer.ClassSymbol it : cls.interfaces) {
            ifaces.add(classNames.getOrDefault(it.syntax.name, it.syntax.name));
        }
        for (var ext : cls.externalInterfaces) {
            ifaces.add(ext.internalName());
        }
        List<Hir.FieldDecl> fields = new ArrayList<>();
        for (SemanticAnalyzer.FieldSymbol f : cls.fields.values()) {
            fields.add(new Hir.FieldDecl(
                f.name,
                IrType.fromSemantic(f.type, f.className),
                f.mutable,
                f.property,
                f.staticMember,
                f.syntax.computed(),
                f.syntax.init != null ? lowerExpr(f.syntax.init) : null,
                f
            ));
        }
        List<Hir.Function> ctors = new ArrayList<>();
        for (SemanticAnalyzer.FunctionSymbol c : cls.constructors) {
            ctors.add(lowerConstructor(cls, c));
            if (c.hasDefaults()) ctors.add(lowerDefaults(c, cls.syntax.enumType));
        }
        if (ctors.isEmpty() && !syntax.interfaceType) {
            ctors.add(syntax.anonymousType ? lowerAnonymousConstructor(cls) : lowerConstructor(cls, null));
        }
        List<Hir.Function> methods = new ArrayList<>();
        for (List<SemanticAnalyzer.FunctionSymbol> overloads : cls.methods.values()) {
            for (SemanticAnalyzer.FunctionSymbol m : overloads) {
                if (!m.syntax.constructor) {
                    methods.add(syntax.enumType && m.syntax.body==null && m.syntax.expressionBody==null && !m.syntax.abstractMethod
                        ? lowerEnumHelper(m) : lowerFunction(m));
                    if (m.hasDefaults()) methods.add(lowerDefaults(m, false));
                }
            }
        }
        for (SemanticAnalyzer.FieldSymbol f : cls.fields.values()) {
            if (f.getter != null) methods.add(lowerFunction(f.getter));
            if (f.setter != null) methods.add(lowerFunction(f.setter));
            if(f.property && !f.syntax.computed()) {
                int line=syntax.token.line(); IrType type=IrType.fromSemantic(f.type,f.className);
                String backing="$irk$prop$"+f.name;
                methods.add(new Hir.Function("$property$get$"+f.name,syntax.name,f.staticMember,false,false,List.of(),List.of(),type,
                    "jvm","auto",List.of(new Hir.ReturnStmt(line,new Hir.RawLoadExpr(line,type,syntax.name,backing,f.staticMember))),null,line,null));
                if(f.mutable) {
                    var params=new ArrayList<Hir.Param>(); var value=syntheticParam(params,"значение",type,line);
                    methods.add(new Hir.Function("$property$set$"+f.name,syntax.name,f.staticMember,false,false,List.of(),List.copyOf(params),IrType.VOID,
                        "jvm","auto",List.of(new Hir.RawStoreStmt(line,syntax.name,backing,type,value,f.staticMember)),null,line,null));
                }
            }
        }
        if (syntax.enumType || cls.fields.values().stream().anyMatch(f -> f.staticMember && f.syntax.init != null)) {
            var body = new ArrayList<Hir.Stmt>();
            if (syntax.enumType) {
                int ordinal = 0;
                for (var entry : cls.enumEntryInits) {
                    var args = entry.entry().arguments().stream().map(a -> lowerExpr(a.value())).toList();
                    body.add(new Hir.EnumEntryStmt(entry.entry().token().line(), syntax.name, entry.entry().name(), ordinal++,
                        args, entry.constructor(), entry.invocation()));
                }
                body.add(new Hir.EnumValuesStmt(syntax.token.line(), syntax.name, cls.enumEntryInits.stream().map(e -> e.entry().name()).toList()));
            }
            for (var f : cls.fields.values()) if (f.staticMember && f.syntax.init != null)
                body.add(new Hir.AssignStmt(f.syntax.init.token.line(), f.name, "=", lowerExpr(f.syntax.init), null, f));
            methods.add(new Hir.Function("<clinit>", syntax.name, true, false, false, List.of(), List.of(),
                IrType.VOID, "jvm", "auto", List.copyOf(body), null, syntax.token.line(), null));
        }
        String layoutHint = syntax.denseType ? syntax.denseLayout : syntax.valueType ? "value:v1" : extractAnnotationHint(syntax.annotations, "раскладка", "auto");
        return new Hir.ClassDecl(
            syntax.name,
            internal,
            superInternal,
            List.copyOf(ifaces),
            syntax.typeParameters,
            syntax.interfaceType,
            syntax.abstractType,
            syntax.finalType,
            syntax.enumType,
            syntax.moduleInternal,
            layoutHint,
            List.copyOf(fields),
            List.copyOf(ctors),
            List.copyOf(methods),
            cls
        );
    }

    private Hir.Function lowerEnumHelper(SemanticAnalyzer.FunctionSymbol fn) {
        int line=fn.syntax.token.line(); var params=new ArrayList<Hir.Param>();
        Hir.Expr name=fn.syntax.name.equals("values")?null:syntheticParam(params,"имя",IrType.STRING,line);
        IrType type=IrType.fromSemantic(fn.returnType,fn.returnClass);
        return new Hir.Function(fn.syntax.name,fn.ownerClass,true,false,false,List.of(),List.copyOf(params),type,"jvm","auto",
            List.of(new Hir.ReturnStmt(line,new Hir.EnumHelperExpr(line,type,fn.ownerClass,name))),null,line,fn);
    }

    private Hir.LocalRefExpr syntheticParam(List<Hir.Param> params, String name, IrType type, int line) {
        var symbol = new SemanticAnalyzer.Symbol(name, type.semanticType(), false, -1, type.className());
        params.add(new Hir.Param(name, type, symbol));
        return new Hir.LocalRefExpr(line, type, null, name, symbol);
    }

    private static IrType captureStorage(SemanticAnalyzer.Symbol cap) {
        IrType type = IrType.fromSemantic(cap.type, cap.className);
        if (cap.mutableCapture) return IrType.ofObject(MirBuilder.mutableCellArrayDescriptor(type), false);
        if (type.isReference() && type.kind() != IrType.Kind.STRING && type.kind() != IrType.Kind.FUNCTION)
            return IrType.OBJECT.asNullable();
        return type;
    }

    private Hir.Function lowerAnonymousConstructor(SemanticAnalyzer.ClassSymbol cls) {
        int line = cls.syntax.token.line();
        var params = new ArrayList<Hir.Param>();
        var args = new ArrayList<Hir.Expr>();
        if (cls.anonymousSuperCtor != null) {
            var target = cls.anonymousSuperCtor;
            for (int i = 0; i < target.parameters.size(); i++) args.add(syntheticParam(params, "$sup$" + i,
                IrType.fromSemantic(target.parameters.get(i), target.syntax.parameters.get(i).resolvedTypeName), line));
            if (cls.anonymousSuperHasOmissions) for (int i = 0; i < target.maskCount(); i++)
                args.add(syntheticParam(params, "$smask$" + i, IrType.INT, line));
        } else if (cls.anonymousJavaSuperCtor != null) {
            int i = 0;
            for (var type : cls.anonymousJavaSuperCtor.parameters()) args.add(syntheticParam(params, "$jsup$" + i++, IrType.fromJavaType(type), line));
        }
        String parent = cls.externalParent != null ? cls.externalParent.internalName() : cls.parent != null ? cls.parent.syntax.name : "java/lang/Object";
        var body = new ArrayList<Hir.Stmt>();
        body.add(new Hir.ForwardCtorStmt(line, parent, List.copyOf(args), cls.anonymousSuperCtor,
            cls.anonymousJavaSuperCtor, cls.anonymousSuperHasOmissions, false));
        for (int i = 0; i < cls.anonymousCaptures.size(); i++) {
            var cap = cls.anonymousCaptures.get(i);
            IrType storage = captureStorage(cap);
            var param = syntheticParam(params, "$capp$" + i, storage, line);
            body.add(new Hir.RawStoreStmt(line, cls.syntax.name, "$cap$" + i, storage, param, false));
        }
        for (var field : cls.fields.values()) if (!field.staticMember && !field.syntax.computed() && field.syntax.init != null)
            body.add(new Hir.AssignStmt(field.syntax.init.token.line(), field.name, "=", lowerExpr(field.syntax.init), null, field));
        return new Hir.Function("<init>", cls.syntax.name, false, true, false, List.of(), List.copyOf(params),
            IrType.VOID, "jvm", "auto", List.copyOf(body), null, line, null);
    }

    private Hir.Function lowerDefaults(SemanticAnalyzer.FunctionSymbol fn, boolean enumType) {
        int line = fn.syntax.token.line();
        var params = new ArrayList<Hir.Param>();
        var args = new ArrayList<Hir.Expr>();
        if (enumType) {
            args.add(syntheticParam(params, "$enum$name", IrType.STRING, line));
            args.add(syntheticParam(params, "$enum$ordinal", IrType.INT, line));
        }
        for (int i = 0; i < fn.parameters.size(); i++) {
            var p = fn.syntax.parameters.get(i);
            IrType type = IrType.fromSemantic(fn.parameters.get(i), p.resolvedTypeName);
            params.add(new Hir.Param(p.name, type, p.symbol));
            args.add(new Hir.LocalRefExpr(line, type, null, p.name, p.symbol));
        }
        var masks = new ArrayList<Hir.Expr>();
        for (int i = 0; i < fn.maskCount(); i++) masks.add(syntheticParam(params, "$mask$" + i, IrType.INT, line));
        var body = new ArrayList<Hir.Stmt>();
        for (int i = 0; i < fn.parameters.size(); i++) {
            var p = fn.syntax.parameters.get(i);
            if (p.defaultValue == null) continue;
            int l = p.token.line();
            var masked = new Hir.BinaryExpr(l, IrType.INT, null, "&", masks.get(i / 32), new Hir.ConstExpr(l, IrType.INT, null, 1 << (i % 32)));
            var cond = new Hir.BinaryExpr(l, IrType.BOOL, null, "!=", masked, new Hir.ConstExpr(l, IrType.INT, null, 0));
            body.add(new Hir.IfStmt(l, cond, List.of(new Hir.AssignStmt(l, p.name, "=", lowerExpr(p.defaultValue), p.symbol, null)), List.of()));
        }
        if (fn.syntax.constructor) body.add(new Hir.ForwardCtorStmt(line, fn.ownerClass, List.copyOf(args), fn, null, false, enumType));
        else body.add(new Hir.ForwardCallStmt(line, fn, List.copyOf(args)));
        return new Hir.Function(fn.defaultName(), fn.ownerClass, fn.ownerClass == null || fn.staticMember, fn.syntax.constructor,
            false, fn.syntax.typeParameters, List.copyOf(params), IrType.fromSemantic(fn.returnType, fn.returnClass),
            "jvm", "auto", List.copyOf(body), null, line, fn);
    }

    private Hir.Function lowerLambda(Ast.Lambda lambda, String owner) {
        var params = new ArrayList<Hir.Param>();
        for (var cap : lambda.captures) {
            IrType type = IrType.fromSemantic(cap.type, cap.className);
            params.add(new Hir.Param(cap.name, cap.mutableCapture ? IrType.ofObject(MirBuilder.mutableCellArrayDescriptor(type), false) : type,
                cap, cap.mutableCapture));
        }
        for (var param : lambda.parameters) params.add(new Hir.Param(param.name,
            IrType.fromSemantic(param.symbol.type, param.symbol.className), param.symbol));
        return new Hir.Function(lambda.generatedName, owner, true, false, false, List.of(), List.copyOf(params),
            IrType.fromSemantic(lambda.resultType, lambda.resultClass), "jvm", "auto", lowerBlock(lambda.blockBody),
            lambda.body == null ? null : lowerExpr(lambda.body), lambda.token.line(), null);
    }

    private Hir.Function lowerConstructor(SemanticAnalyzer.ClassSymbol cls, SemanticAnalyzer.FunctionSymbol symbol) {
        var original = symbol == null ? null : lowerFunction(symbol);
        var params = new ArrayList<Hir.Param>();
        if (cls.syntax.enumType) {
            params.add(new Hir.Param("$enum$name", IrType.STRING, null));
            params.add(new Hir.Param("$enum$ordinal", IrType.INT, null));
        }
        if (original != null) params.addAll(original.parameters());
        int line = original == null ? cls.syntax.token.line() : original.sourceLine();
        List<Hir.Stmt> originalBody = original == null ? List.of() : original.body();
        Hir.Stmt first = originalBody.isEmpty() ? null : originalBody.getFirst();
        var body = new ArrayList<Hir.Stmt>();
        boolean delegates = first instanceof Hir.ThisCallStmt;
        if (first instanceof Hir.ThisCallStmt tc) {
            body.add(new Hir.ConstructorInitStmt(tc.line(), cls.syntax.name, tc.arguments(), tc.syntax().target,
                tc.syntax().invocation, null, cls.syntax.enumType, false));
        } else if (cls.syntax.enumType) {
            body.add(new Hir.ConstructorInitStmt(line, "java/lang/Enum", List.of(), null, null, null, true, true));
        } else {
            Hir.SuperCallStmt sc = first instanceof Hir.SuperCallStmt call ? call : null;
            String parent = cls.externalParent != null ? cls.externalParent.internalName()
                : cls.parent != null ? cls.parent.syntax.name : "java/lang/Object";
            var target = sc == null ? null : sc.syntax().target;
            var javaCtor = cls.externalParent == null ? null : sc != null && sc.syntax().javaConstructor != null
                ? sc.syntax().javaConstructor : cls.externalSuperConstructor;
            body.add(new Hir.ConstructorInitStmt(sc == null ? line : sc.line(), parent,
                sc == null ? List.of() : sc.arguments(), target, sc == null ? null : sc.syntax().invocation, javaCtor, false, false));
        }
        if (!delegates) for (var field : cls.fields.values()) {
            if (!field.staticMember && !field.syntax.computed() && field.syntax.init != null) {
                body.add(new Hir.AssignStmt(field.syntax.init.token.line(), field.name, "=", lowerExpr(field.syntax.init), null, field));
            }
        }
        for (Hir.Stmt stmt : originalBody) {
            if (!(stmt instanceof Hir.SuperCallStmt) && !(stmt instanceof Hir.ThisCallStmt)) body.add(stmt);
        }
        return new Hir.Function("<init>", cls.syntax.name, false, true, false, List.of(), List.copyOf(params),
            IrType.VOID, "jvm", "auto", List.copyOf(body), null, line, symbol);
    }

    private Hir.Function lowerFunction(SemanticAnalyzer.FunctionSymbol fn) {
        Ast.Function syntax = fn.syntax;
        List<Hir.Param> params = new ArrayList<>();
        for (int i = 0; i < syntax.parameters.size(); i++) {
            Ast.Parameter p = syntax.parameters.get(i);
            SemanticAnalyzer.Type pt = i < fn.parameters.size() ? fn.parameters.get(i) : SemanticAnalyzer.Type.OBJECT;
            String pc = p.resolvedTypeName != null ? p.resolvedTypeName : p.typeName;
            params.add(new Hir.Param(p.name, IrType.fromSemantic(pt, pc), p.symbol));
        }
        List<Hir.Stmt> body = new ArrayList<>();
        if (syntax.body != null) {
            for (Ast.Stmt stmt : syntax.body.statements()) {
                body.add(lowerStmt(stmt));
            }
        }
        Hir.Expr exprBody = syntax.expressionBody != null ? lowerExpr(syntax.expressionBody) : null;
        String execHint = extractAnnotationHint(syntax.annotations, "исполнение", "auto");
        String layoutHint = extractAnnotationHint(syntax.annotations, "раскладка", "auto");
        int line = syntax.token != null ? syntax.token.line() : 1;
        return new Hir.Function(
            syntax.name,
            fn.ownerClass,
            fn.ownerClass == null || fn.staticMember,
            syntax.constructor,
            syntax.abstractMethod,
            syntax.typeParameters,
            List.copyOf(params),
            IrType.fromSemantic(fn.returnType, fn.returnClass),
            execHint,
            layoutHint,
            List.copyOf(body),
            exprBody,
            line,
            fn
        );
    }

    private String extractAnnotationHint(List<Ast.AnnotationUse> annotations, String targetName, String fallback) {
        if (annotations == null) return fallback;
        for (Ast.AnnotationUse ann : annotations) {
            if (ann.typeName().endsWith(targetName)) {
                Object val = ann.values().get("value");
                if (val instanceof Ast.Name n) return n.name;
                if (val instanceof Ast.Literal lit && lit.value != null) return String.valueOf(lit.value);
            }
        }
        return fallback;
    }

    private List<Hir.Stmt> lowerBlock(Ast.Block block) {
        if (block == null) return List.of();
        List<Hir.Stmt> out = new ArrayList<>(block.statements().size());
        for (Ast.Stmt s : block.statements()) out.add(lowerStmt(s));
        return List.copyOf(out);
    }

    public Hir.Stmt lowerStmt(Ast.Stmt stmt) {
        if (stmt instanceof Ast.Var v) {
            IrType t = v.symbol != null
                ? IrType.fromSemantic(v.symbol.type, v.symbol.className)
                : (v.init != null ? IrType.fromSemantic(v.init.type, v.init.className) : IrType.OBJECT);
            return new Hir.VarDecl(v.token.line(), v.name, t, v.mutable, v.init != null ? lowerExpr(v.init) : null, v.symbol);
        }
        if (stmt instanceof Ast.Assign a) {
            return new Hir.AssignStmt(a.token.line(), a.name, a.operator, lowerExpr(a.value), a.symbol, a.field);
        }
        if (stmt instanceof Ast.MemberAssign ma) {
            if(ma.denseAssignment!=null)return lowerStmt(ma.denseAssignment);
            return new Hir.MemberAssignStmt(ma.token.line(), ma, lowerExpr(ma.member.object), ma.member.name, ma.operator, lowerExpr(ma.value));
        }
        if (stmt instanceof Ast.IndexAssign ia) {
            return new Hir.IndexAssignStmt(ia.token.line(), ia, lowerExpr(ia.receiver), lowerExpr(ia.index), ia.operator, lowerExpr(ia.value));
        }
        if (stmt instanceof Ast.If cond) {
            return new Hir.IfStmt(cond.token().line(), lowerExpr(cond.condition()), lowerBlock(cond.thenBlock()), lowerBlock(cond.elseBlock()));
        }
        if (stmt instanceof Ast.WhenStmt w) {
            List<Hir.WhenArm> arms = new ArrayList<>();
            for (Ast.WhenCase c : w.cases) {
                List<Hir.Expr> pats = new ArrayList<>();
                List<String> checks = new ArrayList<>();
                for (Ast.WhenPattern p : c.patterns) {
                    if (p.typeCheck) checks.add(p.targetType);
                    else if (p.value != null) pats.add(lowerExpr(p.value));
                }
                arms.add(new Hir.WhenArm(c.token.line(), c, List.copyOf(pats), List.copyOf(checks), c.isElse,
                    lowerBlock(c.blockBody), c.exprBody != null ? lowerExpr(c.exprBody) : null));
            }
            return new Hir.WhenStmt(w.token.line(), w, w.subject != null ? lowerExpr(w.subject) : null, List.copyOf(arms));
        }
        if (stmt instanceof Ast.While loop) {
            return new Hir.WhileStmt(loop.token().line(), lowerExpr(loop.condition()), lowerBlock(loop.body()));
        }
        if (stmt instanceof Ast.ForRange fr) {
            return new Hir.ForRangeStmt(fr.token.line(), fr, fr.name, lowerExpr(fr.first), lowerExpr(fr.last), lowerBlock(fr.body), fr.variable);
        }
        if (stmt instanceof Ast.ForEach fe) {
            return new Hir.ForEachStmt(fe.token.line(), fe, fe.name, lowerExpr(fe.collection), lowerBlock(fe.body), fe.variable);
        }
        if (stmt instanceof Ast.TryCatch tc) {
            List<Hir.CatchArm> catches = new ArrayList<>();
            for (Ast.Catch c : tc.catches) {
                catches.add(new Hir.CatchArm(c.token.line(), c, c.name, c.jvmClass != null ? c.jvmClass : c.typeName, lowerBlock(c.body)));
            }
            return new Hir.TryCatchStmt(tc.token.line(), tc, lowerBlock(tc.body), List.copyOf(catches), lowerBlock(tc.finallyBlock));
        }
        if (stmt instanceof Ast.Using u) {
            int region = nextRegionId++;
            List<Hir.VarDecl> res = new ArrayList<>();
            for (Ast.Resource r : u.resources) {
                Hir.Expr init = lowerExpr(r.initialValue());
                res.add(new Hir.VarDecl(r.token().line(), r.name(), init.type(), false, init, null));
            }
            return new Hir.RegionScopeStmt(u.token.line(), region, u, List.copyOf(res), lowerBlock(u.lowered), lowerBlock(u.body));
        }
        if (stmt instanceof Ast.Return r) {
            return new Hir.ReturnStmt(r.token().line(), r.value() != null ? lowerExpr(r.value()) : null);
        }
        if (stmt instanceof Ast.Throw t) {
            return new Hir.ThrowStmt(t.token().line(), lowerExpr(t.value()));
        }
        if (stmt instanceof Ast.Break b) {
            return new Hir.BreakStmt(b.token().line());
        }
        if (stmt instanceof Ast.Continue c) {
            return new Hir.ContinueStmt(c.token().line());
        }
        if (stmt instanceof Ast.Print p) {
            return new Hir.PrintStmt(p.token().line(), p.value() != null ? lowerExpr(p.value()) : null, p.end() != null ? lowerExpr(p.end()) : null);
        }
        if (stmt instanceof Ast.ExpressionStmt es) {
            return new Hir.ExprStmt(es.token().line(), lowerExpr(es.value()));
        }
        if (stmt instanceof Ast.Block b) {
            int line = b.statements().isEmpty() ? 1 : lowerStmt(b.statements().getFirst()).line();
            return new Hir.BlockStmt(line, lowerBlock(b));
        }
        if (stmt instanceof Ast.SuperCall sc) {
            List<Hir.Expr> args = sc.arguments().stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.SuperCallStmt(sc.token().line(), sc, args);
        }
        if (stmt instanceof Ast.ThisCall tc) {
            List<Hir.Expr> args = tc.arguments().stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.ThisCallStmt(tc.token().line(), tc, args);
        }
        throw new IllegalStateException("Неподдерживаемая инструкция AST при построении HIR: " + stmt.getClass().getName());
    }

    public Hir.Expr lowerExpr(Ast.Expr expr) {
        if (expr == null) {
            throw new IllegalArgumentException("Ожидалось непустое выражение AST при построении HIR");
        }
        int line = expr.token != null ? expr.token.line() : 1;
        IrType t = IrType.fromSemantic(expr.type, expr.className);
        if (expr instanceof Ast.Literal lit) {
            return new Hir.ConstExpr(line, t, lit, lit.value);
        }
        if (expr instanceof Ast.Name n) {
            return new Hir.LocalRefExpr(line, t, n, n.name, n.symbol);
        }
        if (expr instanceof Ast.Member m) {
            if(m.denseRead!=null)return lowerExpr(m.denseRead);
            boolean isStatic = (m.field != null && m.field.staticMember) || (m.javaField != null && m.javaField.isStatic()) || (m.binaryProperty!=null && m.binaryProperty.getter().isStatic());
            Hir.Expr recv = isStatic ? null : lowerExpr(m.object);
            return new Hir.FieldRefExpr(line, t, m, recv, m.name, m.safe, isStatic);
        }
        if (expr instanceof Ast.Unary u) {
            if (u.operator.equals("-") && u.value instanceof Ast.Literal literal && literal.value instanceof java.math.BigInteger number) {
                if (u.type==SemanticAnalyzer.Type.INT && number.equals(java.math.BigInteger.valueOf(Integer.MAX_VALUE).add(java.math.BigInteger.ONE)))
                    return new Hir.ConstExpr(line,t,u,Integer.MIN_VALUE);
                if (u.type==SemanticAnalyzer.Type.LONG && number.equals(java.math.BigInteger.valueOf(Long.MAX_VALUE).add(java.math.BigInteger.ONE)))
                    return new Hir.ConstExpr(line,t,u,Long.MIN_VALUE);
            }
            return new Hir.UnaryExpr(line, t, u, u.operator, lowerExpr(u.value));
        }
        if (expr instanceof Ast.Binary b) {
            if(b.libraryOperator!=null)return lowerExpr(b.libraryOperator);
            return new Hir.BinaryExpr(line, t, b, b.operator, lowerExpr(b.left), lowerExpr(b.right));
        }
        if (expr instanceof Ast.Call c) {
            List<Hir.Expr> args = c.arguments.stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.CallExpr(line, t, c, c.name, args, c.target, c.invocation);
        }
        if (expr instanceof Ast.MethodCall mc) {
            if(mc.primitiveIndex!=null)return lowerExpr(mc.primitiveIndex);
            boolean isStatic = (mc.target != null && mc.target.staticMember) || (mc.javaMethod != null && mc.javaMethod.isStatic());
            Hir.Expr recv = isStatic ? null : lowerExpr(mc.object);
            List<Hir.Expr> args = mc.arguments.stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.MethodCallExpr(line, t, mc, recv, mc.name, args, mc.safe, mc.indexSyntax, mc.target, mc.javaMethod);
        }
        if (expr instanceof Ast.NewObject no) {
            List<Hir.Expr> args = no.arguments.stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.NewObjExpr(line, t, no, no.name, args);
        }
        if (expr instanceof Ast.ListLiteral ll) {
            List<Hir.Expr> elems = ll.items.stream().map(this::lowerExpr).toList();
            return new Hir.ListExpr(line, t, ll, elems);
        }
        if (expr instanceof Ast.Interpolated interp) {
            List<Hir.Expr> parts = interp.parts.stream().map(this::lowerExpr).toList();
            return new Hir.InterpolatedExpr(line, t, interp, parts);
        }
        if (expr instanceof Ast.TypeCast tc) {
            return new Hir.CastExpr(line, t, tc, lowerExpr(tc.value), tc.targetType, tc.safe);
        }
        if (expr instanceof Ast.TypeTest tt) {
            return new Hir.TypeCheckExpr(line, t, tt, lowerExpr(tt.value), tt.targetType);
        }
        if (expr instanceof Ast.WhenExpr we) {
            List<Hir.WhenArm> arms = new ArrayList<>();
            for (Ast.WhenCase c : we.cases) {
                List<Hir.Expr> pats = new ArrayList<>();
                List<String> checks = new ArrayList<>();
                for (Ast.WhenPattern p : c.patterns) {
                    if (p.typeCheck) checks.add(p.targetType);
                    else if (p.value != null) pats.add(lowerExpr(p.value));
                }
                arms.add(new Hir.WhenArm(c.token.line(), c, List.copyOf(pats), List.copyOf(checks), c.isElse,
                    lowerBlock(c.blockBody), c.exprBody != null ? lowerExpr(c.exprBody) : null));
            }
            return new Hir.WhenExpr(line, t, we, we.subject != null ? lowerExpr(we.subject) : null, List.copyOf(arms));
        }
        if (expr instanceof Ast.Lambda lam) {
            List<Hir.Param> params = lam.parameters.stream()
                .map(p -> new Hir.Param(p.name, p.symbol != null ? IrType.fromSemantic(p.symbol.type, p.symbol.className) : IrType.INT, p.symbol))
                .toList();
            List<String> caps = lam.captures.stream().map(s -> s.name).toList();
            return new Hir.LambdaExpr(line, t, lam, lam.generatedName != null ? lam.generatedName : "<lambda>", params, caps);
        }
        if (expr instanceof Ast.MethodRef mr) {
            Hir.Expr recv = mr.boundReceiverExpr != null ? lowerExpr(mr.boundReceiverExpr) : null;
            return new Hir.MethodRefExpr(line, t, mr, recv, mr.memberName, mr.constructorRef);
        }
        if (expr instanceof Ast.ClassLiteral cl) {
            return new Hir.ClassConstExpr(line, t, cl, cl.typeName);
        }
        if (expr instanceof Ast.AnonymousClass ac) {
            List<Hir.Expr> args = ac.superArguments.stream().map(a -> lowerExpr(a.value())).toList();
            return new Hir.AnonymousClassExpr(line, t, ac, ac.superTypeName, args);
        }
        throw new IllegalStateException("Неподдерживаемое выражение AST при построении HIR: " + expr.getClass().getName());
    }
}
