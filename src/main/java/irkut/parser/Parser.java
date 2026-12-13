package irkut.parser;

import irkut.ast.Ast;
import irkut.lexer.Token;
import irkut.lexer.Token.Kind;
import irkut.source.DiagnosticException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Parser {
    private static final Map<String, Integer> PRECEDENCE = Map.ofEntries(
            Map.entry("??", 0),
            Map.entry("или", 1), Map.entry("||", 1),
            Map.entry("и", 2), Map.entry("&&", 2),
            Map.entry("|", 3),
            Map.entry("^", 4),
            Map.entry("&", 5),
            Map.entry("==", 6), Map.entry("!=", 6), Map.entry("===", 6), Map.entry("!==", 6),
            Map.entry("<", 7), Map.entry("<=", 7), Map.entry(">", 7), Map.entry(">=", 7),
            Map.entry("<<", 8), Map.entry(">>", 8), Map.entry(">>>", 8),
            Map.entry("+", 9), Map.entry("-", 9),
            Map.entry("*", 10), Map.entry("/", 10), Map.entry("//", 10), Map.entry("%", 10), Map.entry("**", 12));
    private static final List<String> TYPES = List.of("байт", "целое16", "символ", "целое32", "целое64", "дробное64", "дробное32", "логическое", "строка", "число", "ничего");
    private final List<Token> tokens;
    private final String file;
    private int index;
    private String enclosingPrefix = "";
    private int anonymousCounter;

    public Parser(String file, List<Token> tokens) {
        this.file = file;
        this.tokens = new ArrayList<>(tokens);
    }

    public Ast.Program parse() {
        separators();
        String module = "";
        if (match("модуль")) {
            module = qualifiedName();
            endStatement();
        }
        List<String> imports = new ArrayList<>();
        while (match("подключить")) {
            String name = qualifiedName();
            if (match(".")) { expect("*"); name += ".*"; }
            imports.add(name);
            endStatement();
        }
        List<Ast.Stmt> statements = new ArrayList<>();
        separators();
        while (!atEnd()) {
            List<Ast.AnnotationUse> annotations=parseAnnotations();
            Ast.Stmt next;
            if (match("внутренний")) {
                Token modifier=previous();
                if (!match("класс") && !match("интерфейс") && !match("перечисление"))
                    throw error(modifier,"внутренний применим только к классу, интерфейсу или перечислению верхнего уровня");
                Token kind=previous();
                next = kind.text().equals("перечисление")
                        ? enumKlass(kind)
                        : klass(kind,kind.text().equals("интерфейс"),kind.text().equals("интерфейс"),false);
                ((Ast.Klass)next).publicAccess=false;
                ((Ast.Klass)next).moduleInternal=true;
                if(module.isBlank())throw error(modifier,"внутренний тип требует объявление модуль");
            } else if (match("абстрактный") || match("абстрактная") || match("абстрактное")) {
                Token modifier = previous();
                expect("класс");
                next=klass(previous(), false, true, false);
            } else if (match("окончательный") || match("окончательная") || match("окончательное")) {
                expect("класс");
                next=klass(previous(), false, false, true);
            } else if (peek("значение") && checkNext("класс")) {
                Token modifier=consume(); expect("класс"); next=valueKlass(modifier);
            } else if (peek("структура") && next().kind()==Kind.WORD) {
                next=denseKlass(consume());
            } else if (match("интерфейс")) next=klass(previous(), true, true, false);
            else if (match("перечисление")) next=enumKlass(previous());
            else if (match("класс")) next=klass(previous(), false, false, false);
            else if (peek("внешняя") && checkNext("функция")) {
                Token modifier=consume(); expect("функция");
                next=nativeFunction(modifier,annotations);
                annotations=annotations.stream().filter(a->!a.typeName().equals("внешний")).toList();
            } else if (peek("встроенный") && checkNext("функция")) {
                consume(); expect("функция");
                var fn=function(previous());fn.inlineRequired=true;next=fn;
            } else if (peek("хвостовая") && checkNext("функция")) {
                consume(); expect("функция");
                var fn=function(previous());fn.tailRequired=true;next=fn;
            } else if (match("функция")) next=function(previous());
            else {
                if(!annotations.isEmpty())throw error(current(),"Аннотация допустима только перед объявлением класса или функции");
                next=statement();
            }
            if(next instanceof Ast.Klass target)target.annotations=annotations;
            if(next instanceof Ast.Function target)target.annotations=annotations;
            statements.add(next);
            separators();
        }
        List<Ast.Stmt> flattened = new ArrayList<>();
        for(Ast.Stmt stmt:statements)flatten(stmt, flattened);
        statements = flattened;
        for (Ast.Stmt statement : statements) {
            if (statement instanceof Ast.Klass klass) {
                klass.module = module; klass.sourceFile = file; klass.imports = List.copyOf(imports);
                for(Ast.Function method:klass.methods){method.module=module;method.sourceFile=file;method.imports=List.copyOf(imports);}
                for(Ast.Function ctor:klass.constructors){ctor.module=module;ctor.sourceFile=file;ctor.imports=List.copyOf(imports);}
                for(Ast.Field field:klass.fields) {
                    if(field.getter!=null){field.getter.module=module;field.getter.sourceFile=file;field.getter.imports=List.copyOf(imports);}
                    if(field.setter!=null){field.setter.module=module;field.setter.sourceFile=file;field.setter.imports=List.copyOf(imports);}
                }
            }
            if (statement instanceof Ast.Function function) { function.module = module; function.sourceFile = file; function.imports = List.copyOf(imports); }
        }
        return new Ast.Program(module, List.copyOf(imports), statements);
    }

    private void flatten(Ast.Stmt statement,List<Ast.Stmt> output) {
        output.add(statement);
        if(statement instanceof Ast.Klass klass)
            for(Ast.Klass inner:klass.nestedTypes)flatten(inner,output);
    }

    private List<Ast.AnnotationUse> parseAnnotations() {
        List<Ast.AnnotationUse> found=new ArrayList<>();
        while(match("@")) {
            Token token=previous();
            String name=qualifiedName();
            java.util.Map<String,Object> values=new java.util.LinkedHashMap<>();
            if(match("(")) {
                skipNewlines();
                if(!peek(")"))do {
                    skipNewlines();
                    String key="value";
                    if(peekKind(Kind.WORD) && checkNext("=")) {
                        key=consume().text();expect("=");
                    }
                    if(values.containsKey(key))throw error(current(),"Повторный элемент аннотации: "+key);
                    values.put(key,annotationValue());
                    skipNewlines();
                }while(match(","));
                expect(")");
            }
            found.add(new Ast.AnnotationUse(token,name,java.util.Map.copyOf(values)));
            separators();
        }
        return List.copyOf(found);
    }
    private Object annotationValue() {
        if(match("[")) {
            List<Object> values=new ArrayList<>();
            skipNewlines();
            if(!peek("]"))do { values.add(annotationValue());skipNewlines(); }while(match(","));
            expect("]");
            return List.copyOf(values);
        }
        return expression(0);
    }

    private String qualifiedName() {
        StringBuilder name = new StringBuilder(expectKind(Kind.WORD).text());
        while (peek(".") && !checkNext("*")) {
            consume();
            name.append('.').append(expectKind(Kind.WORD).text());
        }
        return name.toString();
    }

    private boolean isEnumMemberStarter() {
        return peek("@") || peek("свойство") || peek("перем") || peek("пусть") || peek("создать") || peek("функция")
                || peek("публичный") || peek("публичная") || peek("публичное")
                || peek("приватный") || peek("приватная") || peek("приватное")
                || peek("защищённый") || peek("защищённая") || peek("защищённое")
                || peek("общий") || peek("статический") || peek("переопределить") || (peek("хвостовая") && checkNext("функция")) || (peek("встроенный") && checkNext("функция"))
                || peek("окончательный") || peek("окончательная") || peek("окончательное")
                || peek("абстрактный") || peek("абстрактная") || peek("абстрактное")
                || peek("класс") || peek("интерфейс") || peek("перечисление");
    }

    private Ast.Klass enumKlass(Token keyword) {
        Token className = expectKind(Kind.WORD);
        String binaryName = enclosingPrefix + className.text();
        if (peek("<")) throw error(current(), "Перечисление не может иметь параметры типа");
        if (match("наследует")) throw error(previous(), "Перечисление не может наследовать класс");
        List<String> implemented = new ArrayList<>();
        if (match("реализует")) {
            implemented.add(parseType());
            while (match(",")) implemented.add(parseType());
        }
        skipNewlines();
        expect("{");
        separators();
        List<Ast.EnumEntry> entries = new ArrayList<>();
        if (!peek(";") && !peek("}") && !isEnumMemberStarter()) {
            while (!peek(";") && !peek("}") && !atEnd()) {
                if (isEnumMemberStarter()) break;
                Token entryName = expectKind(Kind.WORD);
                List<Ast.Argument> entryArgs = peek("(") ? arguments() : List.of();
                entries.add(new Ast.EnumEntry(entryName, entryName.text(), entryArgs));
                skipNewlines();
                if (match(",")) {
                    skipNewlines();
                    if (peek(";") || peek("}") || isEnumMemberStarter()) break;
                } else {
                    break;
                }
            }
        }
        if (match(";")) separators();
        List<Ast.Field> fields = new ArrayList<>();
        List<Ast.Function> methods = new ArrayList<>();
        List<Ast.Klass> nested = new ArrayList<>();
        List<Ast.Function> constructors = new ArrayList<>();
        parseClassMembers(binaryName, false, true, false, fields, methods, nested, constructors);
        expect("}");
        Ast.Klass result = new Ast.Klass(keyword, binaryName, fields, methods, constructors,
                null, implemented, false, false, true);
        result.enumType = true;
        result.enumEntries = List.copyOf(entries);
        result.nestedTypes.addAll(nested);
        return result;
    }

    private Ast.Klass valueKlass(Token keyword) {
        Token className=expectKind(Kind.WORD);
        expect("("); skipNewlines(); expect("пусть");
        Token fieldName=expectKind(Kind.WORD); expect(":");
        String type=parseType(); skipNewlines(); expect(")");
        if(!java.util.Set.of("байт","целое16","символ","целое32","целое64","дробное32","дробное64","логическое").contains(type))
            throw error(fieldName,"Класс-значение требует один ненулевой примитивный компонент");
        Ast.Field field=new Ast.Field(fieldName,fieldName.text(),true,false,type,null);
        field.publicAccess=true; field.valueComponent=true;
        Ast.Parameter param=new Ast.Parameter(fieldName,fieldName.text(),type,null);
        Ast.Member member=new Ast.Member(fieldName,new Ast.Name(keyword,"это"),fieldName.text());
        Ast.Function ctor=new Ast.Function(keyword,"<init>",List.of(param),null,
            new Ast.Block(List.of(new Ast.MemberAssign(fieldName,member,"=",new Ast.Name(fieldName,fieldName.text())))),null);
        ctor.constructor=true; ctor.ownerClass=className.text(); ctor.valueConstructor=true;
        List<Ast.Field> fields=new ArrayList<>(List.of(field));
        List<Ast.Function> methods=new ArrayList<>(), constructors=new ArrayList<>(List.of(ctor));
        List<Ast.Klass> nested=new ArrayList<>();
        if(peek("{")) {
            expect("{"); separators();
            parseClassMembers(className.text(),false,false,false,fields,methods,nested,constructors);
            expect("}");
        }
        if(fields.stream().anyMatch(f->!f.valueComponent && (!f.computed() || f.mutable || f.staticMember)) || constructors.size()!=1 || !nested.isEmpty())
            throw error(keyword,"Класс-значение допускает только один компонент, методы и вычисляемые неизменяемые свойства");
        if(methods.stream().anyMatch(m->m.name.equals("equals") || m.name.equals("hashCode")))
            throw error(keyword,"Равенство и хеш класса-значения определяются компонентом");
        Ast.Klass result=new Ast.Klass(keyword,className.text(),fields,methods,constructors,null,List.of(),false,false,true);
        result.valueType=true;
        return result;
    }

    private Ast.Klass denseKlass(Token keyword) {
        Token className=expectKind(Kind.WORD);
        skipNewlines(); expect("{"); separators();
        List<Ast.Field> fields=new ArrayList<>();
        List<Ast.Parameter> params=new ArrayList<>();
        List<Ast.Stmt> init=new ArrayList<>();
        while (peekKind(Kind.WORD) && checkNext(":")) {
            Token name=consume(); expect(":"); String type=parseType();
            Ast.Field field=new Ast.Field(name,name.text(),true,false,type,null);
            field.publicAccess=true; field.denseComponent=true; fields.add(field);
            params.add(new Ast.Parameter(name,name.text(),type,null));
            init.add(new Ast.MemberAssign(name,new Ast.Member(name,new Ast.Name(keyword,"это"),name.text()),"=",new Ast.Name(name,name.text())));
            endStatement(); separators();
        }
        if(fields.isEmpty()) throw error(keyword,"Структура требует хотя бы одно плотное поле");
        List<Ast.Function> methods=new ArrayList<>(), constructors=new ArrayList<>();
        List<Ast.Klass> nested=new ArrayList<>();
        parseClassMembers(className.text(),false,false,false,fields,methods,nested,constructors);
        expect("}");
        if(!constructors.isEmpty() || !nested.isEmpty() || fields.stream().anyMatch(f->!f.denseComponent && (!f.computed() || f.mutable || f.staticMember)))
            throw error(keyword,"Структура допускает только плотные поля, методы и вычисляемые неизменяемые свойства");
        if(methods.stream().anyMatch(m->m.name.equals("equals") || m.name.equals("hashCode")))
            throw error(keyword,"Равенство и хеш структуры определяются её полями");
        Ast.Function ctor=new Ast.Function(keyword,"<init>",params,null,new Ast.Block(init),null);
        ctor.constructor=true; ctor.ownerClass=className.text();
        Ast.Klass result=new Ast.Klass(keyword,className.text(),fields,methods,List.of(ctor),null,List.of(),false,false,true);
        result.denseType=true;
        return result;
    }

    private Ast.Klass klass(Token keyword, boolean iface, boolean abstractType, boolean finalType) {
        Token className = expectKind(Kind.WORD);
        String binaryName=enclosingPrefix+className.text();
        List<String> typeParameters = typeParameters();
        String parent = null;
        List<String> implemented = new ArrayList<>();
        if (match("наследует")) {
            parent = parseType();
            if (iface) {
                implemented.add(parent);
                parent = null;
                while (match(",")) implemented.add(parseType());
            }
        }
        if (match("реализует")) {
            implemented.add(parseType());
            while (match(",")) implemented.add(parseType());
        }
        java.util.Map<String,String> bounds=typeBounds(typeParameters);
        skipNewlines();
        expect("{");
        separators();
        List<Ast.Field> fields = new ArrayList<>();
        List<Ast.Function> methods = new ArrayList<>();
        List<Ast.Klass> nested = new ArrayList<>();
        List<Ast.Function> constructors = new ArrayList<>();
        parseClassMembers(binaryName, iface, false, false, fields, methods, nested, constructors);
        expect("}");
        Ast.Klass result = new Ast.Klass(keyword, binaryName, fields, methods, constructors,
                parent, implemented, iface, abstractType, finalType);
        result.typeParameters=typeParameters;
        result.typeBounds=bounds;
        result.nestedTypes.addAll(nested);
        return result;
    }

    private void parseClassMembers(String binaryName, boolean iface, boolean enumType, boolean anonymous,
                                   List<Ast.Field> fields, List<Ast.Function> methods,
                                   List<Ast.Klass> nested, List<Ast.Function> constructors) {
        while (!peek("}") && !atEnd()) {
            List<Ast.AnnotationUse> annotations=parseAnnotations();
            Boolean publicAccess = null;
            boolean protectedAccess = false;
            boolean moduleInternal = false;
            boolean staticMember = false;
            while (true) {
                if (match("публичный") || match("публичная") || match("публичное")) {
                    if(publicAccess!=null)throw error(previous(),"Модификатор доступа объявлен повторно");
                    publicAccess=true;
                } else if (match("приватный") || match("приватная") || match("приватное")) {
                    if(publicAccess!=null)throw error(previous(),"Модификатор доступа объявлен повторно");
                    publicAccess=false;
                } else if(match("защищённый") || match("защищённая") || match("защищённое")) {
                    if(publicAccess!=null)throw error(previous(),"Модификатор доступа объявлен повторно");
                    publicAccess=false; protectedAccess=true;
                } else if(match("внутренний") || match("внутренняя") || match("внутреннее")) {
                    if(publicAccess!=null)throw error(previous(),"Модификатор доступа объявлен повторно");
                    publicAccess=true; moduleInternal=true;
                } else if(match("общий") || match("статический")) {
                    if(staticMember)throw error(previous(),"Повторный модификатор общего члена");
                    staticMember=true;
                } else break;
            }
            if (peek("класс") || peek("интерфейс") || peek("перечисление")) {
                if(iface || anonymous)throw error(current(),"Вложенный тип здесь не поддерживается");
                Token innerToken=consume();
                String previousPrefix=enclosingPrefix;
                enclosingPrefix=binaryName+"$";
                Ast.Klass inner;
                try {
                    inner = innerToken.text().equals("перечисление")
                            ? enumKlass(innerToken)
                            : klass(innerToken,innerToken.text().equals("интерфейс"),innerToken.text().equals("интерфейс"),false);
                } finally {enclosingPrefix=previousPrefix;}
                inner.enclosingName=binaryName;inner.annotations=annotations;
                inner.publicAccess=publicAccess==null || publicAccess;
                inner.protectedAccess=protectedAccess; inner.moduleInternal=moduleInternal;
                nested.add(inner);
                separators();
                continue;
            }
            boolean overriding = match("переопределить");
            boolean finalMethod = match("окончательный") || match("окончательная") || match("окончательное");
            boolean abstractMethod = match("абстрактный") || match("абстрактная") || match("абстрактное");
            if (peek("встроенный") && checkNext("функция"))
                throw error(current(),"Директива встроенный функция поддерживается только для функций верхнего уровня");
            boolean tailRequired = peek("хвостовая") && checkNext("функция");
            if(tailRequired) {
                var modifier=consume();
                if(anonymous)throw error(modifier,"хвостовая не поддерживается в анонимном классе");
            }
            if (match("свойство")) {
                if (overriding || finalMethod || abstractMethod) throw error(previous(), "Модификатор метода нельзя применить к свойству");
                Token token = previous();
                Token name = expectKind(Kind.WORD);
                String declared = null;
                if (match(":")) declared = parseType();
                else if (peekKind(Kind.WORD) && !peek("пусть") && !peek("перем")) declared = parseType();
                Token mut = consume();
                if (!mut.text().equals("пусть") && !mut.text().equals("перем")) throw error(mut, "После имени свойства ожидается пусть или перем");
                Ast.Expr init = null;
                if (match("=")) init = expression(0);
                Ast.Field field = new Ast.Field(token, name.text(), true, mut.text().equals("перем"), declared, init);
                field.publicAccess = publicAccess == null || publicAccess;
                field.protectedAccess=protectedAccess;field.moduleInternal=moduleInternal;field.staticMember=staticMember;
                if (peek("{")) {
                    if (declared == null) throw error(token, "Вычисляемое свойство требует явный тип");
                    if (init != null) throw error(token, "Вычисляемое свойство не может иметь автоматический инициализатор");
                    expect("{"); separators();
                    while (!peek("}") && !atEnd()) {
                        if (match("получить")) {
                            if (field.getter != null) throw error(previous(), "Повторный получить");
                            Token accessor = previous();
                            field.getter = new Ast.Function(accessor, "get"+Character.toUpperCase(name.text().charAt(0))+name.text().substring(1),
                                    List.of(), declared, block(), null);
                            field.getter.publicAccess = field.publicAccess;
                            field.getter.moduleInternal=moduleInternal;field.getter.protectedAccess=protectedAccess;field.getter.staticMember=staticMember;
                        } else if (match("установить")) {
                            if (!field.mutable) throw error(previous(), "Нельзя установить неизменяемое свойство");
                            if (field.setter != null) throw error(previous(), "Повторный установить");
                            Token accessor = previous();
                            expect("(");
                            Token param = expectKind(Kind.WORD);
                            match(":");
                            String ptype = parseType();
                            expect(")");
                            field.setter = new Ast.Function(accessor, "set"+Character.toUpperCase(name.text().charAt(0))+name.text().substring(1),
                                    List.of(new Ast.Parameter(param,param.text(),ptype,null)), "ничего", block(), null);
                            field.setter.publicAccess = field.publicAccess;
                            field.setter.moduleInternal=moduleInternal;field.setter.protectedAccess=protectedAccess;field.setter.staticMember=staticMember;
                        } else throw error(current(), "Вычисляемое свойство ожидает получить или установить");
                        separators();
                    }
                    expect("}");
                    if (field.getter == null || (field.mutable && field.setter == null))
                        throw error(name, "Вычисляемому свойству необходимы получить и (для перем) установить");
                } else {
                    if (init == null && (declared == null || field.mutable && staticMember))
                        throw error(current(), "Свойству без инициализатора необходимы тип и пусть");
                    endStatement();
                }
                field.annotations=annotations;fields.add(field);
            } else if (match("перем") || match("пусть")) {
                if (overriding || finalMethod || abstractMethod) throw error(previous(), "Модификатор метода нельзя применить к полю");
                Token mut = previous();
                Token name = expectKind(Kind.WORD);
                String declared = null;
                if (match(":")) declared = parseType();
                else if (peekKind(Kind.WORD) && !peek("=")) declared = parseType();
                if (!match("=")) throw error(current(), "Поле без типа должно иметь инициализатор");
                Ast.Expr init = expression(0);
                endStatement();
                Ast.Field field = new Ast.Field(mut, name.text(), false, mut.text().equals("перем"), declared, init);
                field.publicAccess = publicAccess != null && publicAccess;
                field.protectedAccess=protectedAccess;field.moduleInternal=moduleInternal;field.staticMember=staticMember;
                field.annotations=annotations;fields.add(field);
            } else if (match("создать")) {
                if (iface || anonymous || overriding || finalMethod || abstractMethod || staticMember)
                    throw error(previous(), "Недопустимый конструктор создать в этом объявлении");
                if (enumType && Boolean.TRUE.equals(publicAccess))
                    throw error(previous(), "Конструктор перечисления не может быть публичным");
                Token ctor = previous();
                Ast.Function parsedCtor = functionTail(ctor, "<init>", true);
                parsedCtor.annotations=annotations;
                parsedCtor.ownerClass = binaryName; parsedCtor.constructor = true;
                parsedCtor.publicAccess = enumType ? false : (publicAccess == null || publicAccess);
                parsedCtor.protectedAccess = enumType ? false : protectedAccess;
                parsedCtor.moduleInternal=moduleInternal;
                constructors.add(parsedCtor);
            } else if (match("функция")) {
                Token methodToken = previous();
                Ast.Function method = functionTail(methodToken, expectKind(Kind.WORD).text(), false, iface || abstractMethod);
                method.annotations=annotations;method.ownerClass = binaryName;
                method.overrideMethod = overriding;
                method.publicAccess = publicAccess == null || publicAccess;
                method.moduleInternal=moduleInternal;method.protectedAccess=protectedAccess;method.staticMember=staticMember;
                if(iface && !method.publicAccess)throw error(methodToken,"Приватные методы интерфейсов в этом профиле не поддерживаются");
                if(overriding && !method.publicAccess && !protectedAccess)throw error(methodToken,"Переопределяющий метод не может быть приватным");
                if(overriding && staticMember)throw error(methodToken,"Общий метод не может переопределять виртуальный метод");
                if(abstractMethod && staticMember)throw error(methodToken,"Общий метод не может быть абстрактным");
                method.finalMethod = finalMethod;
                method.tailRequired = tailRequired;
                if (abstractMethod && (method.body != null || method.expressionBody != null))
                    throw error(methodToken, "Абстрактный метод не должен иметь тела");
                method.abstractMethod = method.body == null && method.expressionBody == null;
                if (method.abstractMethod && !iface && !abstractMethod)
                    throw error(methodToken, "Метод без тела должен быть абстрактным");
                if (method.abstractMethod && finalMethod)
                    throw error(methodToken, "Абстрактный метод не может быть окончательным");
                methods.add(method);
            } else throw error(current(), "Внутри класса ожидается свойство, поле, создать или функция");
            separators();
        }
    }

    private Ast.Function nativeFunction(Token keyword,List<Ast.AnnotationUse> annotations) {
        var nativeAnnotations=annotations.stream().filter(a->a.typeName().equals("внешний")).toList();
        if(nativeAnnotations.size()!=1)throw error(keyword,"Внешняя функция требует ровно одну аннотацию @внешний");
        var values=nativeAnnotations.getFirst().values();
        for(String key:values.keySet()) if(!java.util.Set.of("библиотека","символ","критический","заимствует","глобальный_результат","результат_из").contains(key))
            throw error(keyword,"Неизвестный параметр @внешний: "+key);
        String library=nativeString(keyword,values.get("библиотека"),"библиотека");
        Token name=expectKind(Kind.WORD);
        String symbol=values.containsKey("символ")?nativeString(keyword,values.get("символ"),"символ"):name.text();
        boolean critical=nativeBoolean(keyword,values.get("критический"));
        boolean borrowed=nativeBoolean(keyword,values.get("заимствует"));
        Ast.Function parsed=functionTail(keyword,name.text(),false,true);
        if(parsed.body!=null || parsed.expressionBody!=null || parsed.declaredReturnType==null || !parsed.typeParameters.isEmpty() || parsed.parameters.stream().anyMatch(p->p.defaultValue!=null))
            throw error(keyword,"Внешняя функция требует явную сигнатуру без тела, дженериков функции и параметров по умолчанию");
        Ast.Function result=new Ast.Function(keyword,name.text(),parsed.parameters,parsed.declaredReturnType,new Ast.Block(List.of()),null);
        int source=-1;
        if(values.containsKey("результат_из")){
            String parameter=nativeString(keyword,values.get("результат_из"),"результат_из");
            for(int i=0;i<parsed.parameters.size();i++)if(parsed.parameters.get(i).name.equals(parameter))source=i;
            if(source<0)throw error(keyword,"Неизвестный параметр результата_из: "+parameter);
        }
        result.nativeSpec=new Ast.NativeSpec(library,symbol,critical,borrowed,nativeBoolean(keyword,values.get("глобальный_результат")),source,values.containsKey("критический"));
        return result;
    }
    private String nativeString(Token token,Object value,String key) {
        if(value instanceof Ast.Literal l && l.value instanceof String s && !s.isBlank() && s.indexOf(0)<0)return s;
        throw error(token,"Параметр @внешний "+key+" требует непустую строковую константу");
    }
    private boolean nativeBoolean(Token token,Object value) {
        if(value==null)return false;
        if(value instanceof Ast.Literal l && l.value instanceof Boolean b)return b;
        throw error(token,"Параметр @внешний требует логическую константу");
    }

    private Ast.Function function(Token keyword) {
        Token name = expectKind(Kind.WORD);
        Ast.Function fn = functionTail(keyword, name.text(), false);
        return fn;
    }

    private Ast.Function functionTail(Token keyword, String functionName, boolean constructor) {
        return functionTail(keyword,functionName,constructor,false);
    }
    private Ast.Function functionTail(Token keyword, String functionName, boolean constructor, boolean abstractAllowed) {
        List<String> typeParameters = constructor?List.of():typeParameters();
        expect("(");
        List<Ast.Parameter> parameters = new ArrayList<>();
        skipNewlines();
        boolean encounteredDefault = false;
        if (!peek(")")) {
            do {
                skipNewlines();
                List<Ast.AnnotationUse> parameterAnnotations=parseAnnotations();
                Token parameter = expectKind(Kind.WORD);
                match(":");
                String type = parseType();
                Ast.Expr defaultValue = match("=") ? expression(0) : null;
                if (defaultValue != null) encounteredDefault = true;
                else if (encounteredDefault) throw error(parameter, "Обязательный параметр после параметра со значением по умолчанию");
                Ast.Parameter parsed=new Ast.Parameter(parameter, parameter.text(), type, defaultValue);
                parsed.annotations=parameterAnnotations;
                parameters.add(parsed);
                skipNewlines();
            } while (match(","));
        }
        expect(")");
        String returnType = null;
        if (match(":")) returnType = parseType();
        else if (peek("(")) returnType = parseType();
        else if (peekKind(Kind.WORD) && !peek("где")) returnType = parseType();
        java.util.Map<String,String> bounds=typeBounds(typeParameters);
        if (abstractAllowed && (atEnd() || peekKind(Kind.NEWLINE) || peek(";") || peek("}"))) {
            endStatement();
            Ast.Function result = new Ast.Function(keyword,functionName,parameters,returnType,null,null);
            result.typeParameters=typeParameters; result.typeBounds=bounds; return result;
        }
        skipNewlines();
        if (peek("=") || peek("=>")) {
            if (constructor) throw error(current(), "Конструктор создать требует блочное тело '{ ... }'");
            consume();
            Ast.Expr expression = expression(0);
            endStatement();
            Ast.Function result = new Ast.Function(keyword, functionName, parameters, returnType, null, expression);
            result.typeParameters=typeParameters; result.typeBounds=bounds; return result;
        }
        Ast.Function result = new Ast.Function(keyword, functionName, parameters, constructor ? "ничего" : returnType, block(), null);
        result.typeParameters=typeParameters; result.typeBounds=bounds; return result;
    }

    private List<String> typeParameters() {
        if (!match("<")) return List.of();
        List<String> names = new ArrayList<>();
        do {
            Token name = expectKind(Kind.WORD);
            if (!name.text().matches("[\\p{L}_][\\p{L}\\p{N}_]*") || !Character.isUpperCase(name.text().codePointAt(0)))
                throw error(name, "Параметры типа должны начинаться с прописной буквы");
            if (names.contains(name.text())) throw error(name, "Повторный параметр типа: " + name.text());
            names.add(name.text());
        } while (match(","));
        expectGenericClose();
        return List.copyOf(names);
    }

    private java.util.Map<String,String> typeBounds(List<String> parameters) {
        if (!match("где")) return java.util.Map.of();
        java.util.Map<String,String> bounds=new java.util.LinkedHashMap<>();
        do {
            Token name=expectKind(Kind.WORD);
            if (!parameters.contains(name.text())) throw error(name,"Ограничение неизвестного параметра типа: "+name.text());
            if (bounds.containsKey(name.text())) throw error(name,"Повторное ограничение параметра: "+name.text());
            match(":");
            bounds.put(name.text(),parseType());
        } while(match(","));
        return java.util.Map.copyOf(bounds);
    }

    private void expectGenericClose() {
        if(match(">"))return;
        if(peek(">=") || peek(">>") || peek(">>>") || peek(">>=") || peek(">>>=")) {
            Token combined=consume();
            String remainder=combined.text().substring(1);
            tokens.add(index,new Token(Kind.SYMBOL,remainder,combined.startByte()+1,combined.endByte(),
                    combined.line(),combined.column()+1,combined.endLine(),combined.endColumn()));
            return;
        }
        throw error(current(),"Ожидалось '>'");
    }

    private String parseType() {
        if (match("(")) {
            skipNewlines();
            java.util.ArrayList<String> arguments=new java.util.ArrayList<>();
            if(!peek(")")) {
                do {
                    arguments.add(parseType());
                    skipNewlines();
                }while(match(","));
            }
            expect(")");
            expect("->");
            String result = parseType();
            return "(" + String.join(",",arguments) + ")->" + result;
        }
        StringBuilder type = new StringBuilder(qualifiedName());
        if (match("<")) {
            type.append('<');
            while (true) {
                skipNewlines();
                type.append(parseType());
                skipNewlines();
                if (!match(",")) break;
                type.append(',');
            }
            expectGenericClose();
            type.append('>');
        }
        while(peek("[") && index+1<tokens.size() && tokens.get(index+1).text().equals("]")) {
            consume();expect("]");type.append("[]");
        }
        if (match("?")) type.append('?');
        return type.toString();
    }

    private Ast.Stmt statement() {
        if (peek("родитель") && checkNext("(")) {
            consume();
            Token call = previous();
            List<Ast.Argument> args = arguments();
            endStatement();
            return new Ast.SuperCall(call,args);
        }
        if (peek("это") && checkNext("(")) {
            consume();
            Token call = previous();
            List<Ast.Argument> args = arguments();
            endStatement();
            return new Ast.ThisCall(call, args);
        }
        if (match("вернуть")) {
            Token token = previous();
            Ast.Expr value = peek(";") || peek("}") || peekKind(Kind.NEWLINE) || atEnd() ? null : expression(0);
            endStatement();
            return new Ast.Return(token, value);
        }
        if (peek("функция") || peek("класс") || peek("перечисление")) throw error(current(), "Объявления функций, классов и перечислений здесь недопустимы");
        if (peek("пусть") || peek("перем")) {
            Token decl = consume();
            Token name = expectKind(Kind.WORD);
            String type = null;
            if (match(":")) type = parseType();
            else if (peek("(")) type = parseType();
            else if (peekKind(Kind.WORD) && (TYPES.contains(current().text()) || checkNext("?") || checkNext("<"))) type = parseType();
            Ast.Expr init = match("=") ? expression(0) : null;
            if(init == null && type == null)
                throw error(current(), "Для переменной без инициализатора необходим явный тип");
            endStatement();
            return new Ast.Var(decl, decl.text().equals("перем"), name.text(), type, init);
        }
        if (match("если")) {
            Token token = previous();
            Ast.Expr condition = condition();
            Ast.Block thenBlock = block();
            Ast.Block elseBlock = null;
            separators();
            if (match("инес")) {
                Ast.Expr elseif = condition();
                Ast.Block elseifBlock = block();
                Ast.Block tail = parseElseTail();
                elseBlock = new Ast.Block(List.of(new Ast.If(token, elseif, elseifBlock, tail)));
            } else if (match("иначе")) {
                if (match("если")) {
                    Ast.Expr elseif = condition();
                    Ast.Block elseifBlock = block();
                    Ast.Block tail = parseElseTail();
                    elseBlock = new Ast.Block(List.of(new Ast.If(token, elseif, elseifBlock, tail)));
                } else elseBlock = block();
            }
            return new Ast.If(token, condition, thenBlock, elseBlock);
        }
        if (match("выбор")) {
            return whenStmt(previous());
        }
        if (match("пока")) {
            Token token = previous();
            Ast.Expr condition = condition();
            return new Ast.While(token, condition, block());
        }
        if (match("для")) {
            Token token = previous();
            String name = expectKind(Kind.WORD).text();
            expect("в");
            Ast.Expr first = expression(0);
            if (match("..")) {
                Ast.Expr last = expression(0);
                return new Ast.ForRange(token,name,first,last,block());
            }
            return new Ast.ForEach(token,name,first,block());
        }
        if (match("выбросить")) {
            Token token=previous();Ast.Expr value=expression(0);endStatement();
            return new Ast.Throw(token,value);
        }
        if (match("попробовать")) {
            Token token=previous();Ast.Block body=block();
            List<Ast.Catch> catches=new ArrayList<>();
            separators();
            while(match("поймать")) {
                Token catchToken=previous();expect("(");
                Token name=expectKind(Kind.WORD);
                match(":");String type=parseType();expect(")");
                catches.add(new Ast.Catch(catchToken,name.text(),type,block()));
                separators();
            }
            Ast.Block finallyBlock = match("наконец") ? block() : null;
            if(catches.isEmpty() && finallyBlock==null) throw error(token,"Требуется хотя бы один поймать или наконец");
            return new Ast.TryCatch(token,body,catches,finallyBlock);
        }
        if (match("использовать")) {
            Token token=previous();
            expect("(");skipNewlines();
            List<Ast.Resource> resources=new ArrayList<>();
            java.util.HashSet<String> names=new java.util.HashSet<>();
            do {
                Token name=expectKind(Kind.WORD);
                if(!names.add(name.text()))throw error(name,"Повторное имя ресурса: "+name.text());
                expect("=");
                Ast.Expr init=expression(0);
                resources.add(new Ast.Resource(name,name.text(),init));
                skipNewlines();
            } while(match(","));
            expect(")");
            return new Ast.Using(token,resources,block());
        }
        if (match("прервать")) {
            Token token=previous();endStatement();return new Ast.Break(token);
        }
        if (match("продолжить")) {
            Token token=previous();endStatement();return new Ast.Continue(token);
        }
        if (peek("{")) return block();
        if (peek("вывести") && checkNext("(")) {
            Token token = consume();
            expect("(");
            skipNewlines();
            Ast.Expr value = null;
            Ast.Expr ending = null;
            if (!peek(")")) {
                value = expression(0);
                skipNewlines();
                if (match(",")) {
                    skipNewlines();
                    expect("конец");
                    expect("=");
                    ending = expression(0);
                    skipNewlines();
                }
            }
            expect(")");
            endStatement();
            return new Ast.Print(token, value, ending);
        }
        if (peekKind(Kind.WORD) || peek("новый")) {
            Token token = current();
            Ast.Expr target = expression(0);
            if (List.of("=", "+=", "-=", "*=", "/=", "|=", "&=", "^=", "<<=", ">>=", ">>>=").contains(current().text())) {
                String operator = consume().text();
                Ast.Expr value = expression(0);
                endStatement();
                if (target instanceof Ast.Name name) return new Ast.Assign(token, name.name, operator, value);
                if (target instanceof Ast.Member member) return new Ast.MemberAssign(token, member, operator, value);
                if(target instanceof Ast.MethodCall call && call.indexSyntax)
                    return new Ast.IndexAssign(token,call.object,call.arguments.getFirst().value(),operator,value);
                throw error(token, "Левая сторона присваивания должна быть переменной, полем или индексом");
            }
            if (target instanceof Ast.Call || target instanceof Ast.MethodCall || target instanceof Ast.NewObject || target instanceof Ast.AnonymousClass) {
                endStatement();
                return new Ast.ExpressionStmt(token, target);
            }
        }
        throw new DiagnosticException("ИРК-РЕАЛ-0001", file, current().startByte(), current().endByte(), current().line(), current().column(), current().endLine(), current().endColumn(), "Конструкция пока не реализована: " + current().text());
    }

    private Ast.WhenStmt whenStmt(Token keyword) {
        skipNewlines();
        Ast.Expr subject = peek("{") ? null : expression(0);
        skipNewlines();
        expect("{");
        separators();
        List<Ast.WhenCase> cases = new ArrayList<>();
        while (!peek("}") && !atEnd()) {
            cases.add(whenCase(false));
            separators();
        }
        expect("}");
        return new Ast.WhenStmt(keyword, subject, cases);
    }

    private Ast.WhenExpr whenExpr(Token keyword) {
        skipNewlines();
        Ast.Expr subject = peek("{") ? null : expression(0);
        skipNewlines();
        expect("{");
        separators();
        List<Ast.WhenCase> cases = new ArrayList<>();
        while (!peek("}") && !atEnd()) {
            cases.add(whenCase(true));
            separators();
        }
        expect("}");
        return new Ast.WhenExpr(keyword, subject, cases);
    }

    private Ast.WhenCase whenCase(boolean asExpression) {
        Token caseToken = current();
        boolean isElse = false;
        List<Ast.WhenPattern> patterns = new ArrayList<>();
        if (match("иначе")) {
            isElse = true;
        } else {
            do {
                skipNewlines();
                if (match("является")) {
                    Token pt = previous();
                    patterns.add(new Ast.WhenPattern(pt, parseType()));
                } else {
                    Ast.Expr patExpr = expression(0);
                    patterns.add(new Ast.WhenPattern(patExpr.token, patExpr));
                }
                skipNewlines();
            } while (match(","));
        }
        skipNewlines();
        if (!match("->") && !match("=>"))
            throw error(current(), "Ожидалась стрелка '->' или '=>' в ветке выбор");
        skipNewlines();
        if (!asExpression) {
            Ast.Block body = peek("{") ? block() : new Ast.Block(List.of(statement()));
            return new Ast.WhenCase(caseToken, patterns, isElse, body, null);
        }
        if (peek("{")) {
            expect("{");
            separators();
            List<Ast.Stmt> prefixStmts = new ArrayList<>();
            Ast.Expr trailing = null;
            while (!peek("}") && !atEnd()) {
                if (peek("пусть") || peek("перем") || peek("если") || peek("пока") || peek("для")
                        || peek("вернуть") || peek("выбросить") || peek("попробовать")
                        || peek("использовать") || peek("прервать") || peek("продолжить")
                        || peek("{") || (peek("вывести") && checkNext("("))
                        || (peek("родитель") && checkNext("(")) || (peek("это") && checkNext("("))) {
                    prefixStmts.add(statement());
                    separators();
                    continue;
                }
                Token exprTok = current();
                Ast.Expr expr = expression(0);
                if (List.of("=", "+=", "-=", "*=", "/=", "|=", "&=", "^=", "<<=", ">>=", ">>>=").contains(current().text())) {
                    String operator = consume().text();
                    Ast.Expr rhs = expression(0);
                    endStatement();
                    if (expr instanceof Ast.Name name) prefixStmts.add(new Ast.Assign(exprTok, name.name, operator, rhs));
                    else if (expr instanceof Ast.Member member) prefixStmts.add(new Ast.MemberAssign(exprTok, member, operator, rhs));
                    else if (expr instanceof Ast.MethodCall call && call.indexSyntax)
                        prefixStmts.add(new Ast.IndexAssign(exprTok, call.object, call.arguments.getFirst().value(), operator, rhs));
                    else throw error(exprTok, "Левая сторона присваивания должна быть переменной, полем или индексом");
                    separators();
                    continue;
                }
                separators();
                if (peek("}")) {
                    trailing = expr;
                    break;
                }
                if (expr instanceof Ast.Call || expr instanceof Ast.MethodCall || expr instanceof Ast.NewObject || expr instanceof Ast.AnonymousClass) {
                    prefixStmts.add(new Ast.ExpressionStmt(exprTok, expr));
                } else {
                    throw error(exprTok, "Ожидался оператор или финальное выражение блока выбор");
                }
            }
            expect("}");
            Ast.Block prefixBlock = prefixStmts.isEmpty() ? null : new Ast.Block(prefixStmts);
            return new Ast.WhenCase(caseToken, patterns, isElse, prefixBlock, trailing);
        }
        if (peek("выбросить") || peek("вернуть")) {
            return new Ast.WhenCase(caseToken, patterns, isElse, new Ast.Block(List.of(statement())), null);
        }
        Ast.Expr value = expression(0);
        endStatement();
        return new Ast.WhenCase(caseToken, patterns, isElse, null, value);
    }

    private Ast.AnonymousClass anonymousClass(Token newToken, String superTypeName, List<Ast.Argument> args) {
        String binaryName = (enclosingPrefix.isEmpty() ? "" : enclosingPrefix) + "$Anon$" + (++anonymousCounter);
        expect("{");
        separators();
        List<Ast.Field> fields = new ArrayList<>();
        List<Ast.Function> methods = new ArrayList<>();
        List<Ast.Klass> nested = new ArrayList<>();
        List<Ast.Function> constructors = new ArrayList<>();
        String previousPrefix = enclosingPrefix;
        enclosingPrefix = binaryName + "$";
        try {
            parseClassMembers(binaryName, false, false, true, fields, methods, nested, constructors);
        } finally {
            enclosingPrefix = previousPrefix;
        }
        expect("}");
        Ast.Klass synth = new Ast.Klass(newToken, binaryName, fields, methods, List.of(),
                null, List.of(), false, false, true);
        synth.anonymousType = true;
        synth.publicAccess = true;
        return new Ast.AnonymousClass(newToken, superTypeName, args, synth);
    }

    private Ast.Block parseElseTail() {
        separators();
        if (match("инес")) {
            Token token = previous();
            Ast.Expr condition = condition();
            Ast.Block body = block();
            return new Ast.Block(List.of(new Ast.If(token, condition, body, parseElseTail())));
        }
        if (match("иначе")) {
            if (match("если")) {
                Token token = previous();
                Ast.Expr condition = condition();
                Ast.Block body = block();
                return new Ast.Block(List.of(new Ast.If(token, condition, body, parseElseTail())));
            }
            return block();
        }
        return null;
    }

    private Ast.Expr condition() {
        skipNewlines();
        Ast.Expr value = expression(0);
        skipNewlines();
        return value;
    }

    private Ast.Block block() {
        skipNewlines();
        expect("{");
        separators();
        List<Ast.Stmt> statements = new ArrayList<>();
        while (!peek("}") && !atEnd()) {
            statements.add(statement());
            separators();
        }
        expect("}");
        return new Ast.Block(statements);
    }

    private Ast.Expr expression(int minPrec) {
        skipNewlines();
        Ast.Expr left = postfix(prefix());
        while (true) {
            if (minPrec <= 11 && peek("как")) {
                Token token = consume();
                boolean safe = match("?");
                String targetType = parseType();
                left = new Ast.TypeCast(token, left, targetType, safe);
                continue;
            }
            if (minPrec <= 7 && peek("является")) {
                Token token = consume();
                String targetType = parseType();
                left = new Ast.TypeTest(token, left, targetType);
                continue;
            }
            String op = current().text();
            Integer prec = current().kind() == Kind.STRING || current().kind() == Kind.FSTRING || current().kind() == Kind.NUMBER || current().kind() == Kind.CHAR ? null : PRECEDENCE.get(op);
            if (prec == null || prec < minPrec) break;
            Token token = consume();
            Ast.Expr right = expression(prec + (op.equals("??") || op.equals("**") ? 0 : 1));
            left = new Ast.Binary(token, left, op, right);
        }
        return left;
    }

    public Ast.Expr parseSingleExpression() {
        Ast.Expr expression=expression(0);
        skipNewlines();
        if(!atEnd())throw error(current(),"Лишние символы в выражении интерполяции");
        return expression;
    }

    private Ast.Expr interpolated(Token token) {
        String source=token.text();
        List<Ast.Expr> parts=new ArrayList<>();
        StringBuilder literal=new StringBuilder();
        int index=0;
        while(index<source.length()) {
            char c=source.charAt(index);
            if(c=='{' && index+1<source.length() && source.charAt(index+1)=='{') {
                literal.append('{');index+=2;continue;
            }
            if(c=='}' && index+1<source.length() && source.charAt(index+1)=='}') {
                literal.append('}');index+=2;continue;
            }
            if(c=='}')throw error(token,"Лишняя закрывающая скобка в интерполяции");
            if(c!='{') {literal.append(c);index++;continue;}
            if(!literal.isEmpty()){parts.add(new Ast.Literal(token,literal.toString()));literal.setLength(0);}
            int start=++index,depth=1;
            boolean quoted=false,escaped=false;
            while(index<source.length() && depth>0) {
                char ch=source.charAt(index++);
                if(quoted) {
                    if(escaped){escaped=false;continue;}
                    if(ch=='\\'){escaped=true;continue;}
                    if(ch=='"')quoted=false;
                } else {
                    if(ch=='"')quoted=true;
                    else if(ch=='{')depth++;
                    else if(ch=='}')depth--;
                }
            }
            if(depth!=0)throw error(token,"Незакрытая интерполяция");
            String expressionText=source.substring(start,index-1).trim();
            if(expressionText.isEmpty())throw error(token,"Пустая интерполяция");
            try {
                parts.add(new Parser(file,new irkut.lexer.Lexer(file,expressionText).scan()).parseSingleExpression());
            }catch(irkut.source.DiagnosticException exception) {
                throw error(token,"Некорректная интерполяция: "+exception.getMessage());
            }
        }
        if(!literal.isEmpty() || parts.isEmpty())parts.add(new Ast.Literal(token,literal.toString()));
        return new Ast.Interpolated(token,parts);
    }

    private Ast.Expr prefix() {
        Token token = current();
        if (match("-") || match("+") || match("!") || match("не") || match("~")) {
            return new Ast.Unary(token, token.text(), expression(12));
        }
        if (match("::")) {
            Token member = expectKind(Kind.WORD);
            return new Ast.MethodRef(token, null, member.text(), false);
        }
        if (peek("(") && isLambdaStart()) {
            consume();
            skipNewlines();
            List<Ast.Parameter> params=new ArrayList<>();
            if(!peek(")")) {
                do {
                    Token parameter=expectKind(Kind.WORD);
                    match(":");
                    String parameterType=null;
                    if(peekKind(Kind.WORD) && !peek(")") && !peek(","))parameterType=parseType();
                    params.add(new Ast.Parameter(parameter,parameter.text(),parameterType,null));
                    skipNewlines();
                }while(match(","));
            }
            expect(")");
            if (!match("=>") && !match("->"))
                throw error(current(), "Ожидалась стрелка лямбды '=>' или '->'");
            skipNewlines();
            if(peek("{"))return new Ast.Lambda(token,params,null,block());
            return new Ast.Lambda(token,params,expression(0),null);
        }
        if (match("(")) {
            Ast.Expr value = expression(0);
            skipNewlines();
            expect(")");
            return value;
        }
        if (peekKind(Kind.NUMBER)) {
            consume();
            String text = token.text().replace("_", "");
            try {
                Object number;
                if (text.startsWith("0x") || text.startsWith("0X")) number = new BigInteger(text.substring(2), 16);
                else if (text.startsWith("0b") || text.startsWith("0B")) number = new BigInteger(text.substring(2), 2);
                else if (text.endsWith("f") || text.endsWith("F")) number = Float.parseFloat(text.substring(0, text.length() - 1));
                else if (text.contains(".") || text.contains("e") || text.contains("E")) number = Double.parseDouble(text);
                else number = new BigInteger(text);
                return new Ast.Literal(token, number);
            } catch (NumberFormatException exception) {
                throw error(token, "Некорректный числовой литерал");
            }
        }
        if (peekKind(Kind.CHAR)) { consume(); return new Ast.Literal(token, token.text().charAt(0)); }
        if (peekKind(Kind.STRING)) { consume(); return new Ast.Literal(token, token.text()); }
        if (peekKind(Kind.FSTRING)) { consume(); return interpolated(token); }
        if (match("истина")) return new Ast.Literal(token, true);
        if (match("ложь")) return new Ast.Literal(token, false);
        if (match("пусто")) return new Ast.Literal(token, null);
        if(match("[")) {
            List<Ast.Expr> items=new ArrayList<>();
            skipNewlines();
            if(!peek("]")) {
                while(true) {
                    items.add(expression(0));
                    skipNewlines();
                    if(!match(","))break;
                    skipNewlines();
                }
            }
            expect("]");
            return new Ast.ListLiteral(token,items);
        }
        if (match("выбор")) {
            return whenExpr(token);
        }
        if (match("новый")) {
            String name = parseType();
            if (peek("[")) {
                Token lbr = consume();
                skipNewlines();
                Ast.Expr size = expression(0);
                skipNewlines();
                expect("]");
                return new Ast.NewObject(token, name + "[]", List.of(new Ast.Argument(lbr, null, size)));
            }
            if (peek("(")) {
                List<Ast.Argument> args = arguments();
                if (peek("{")) return anonymousClass(token, name, args);
                return new Ast.NewObject(token, name, args);
            }
            if (peek("{")) return anonymousClass(token, name, List.of());
            return new Ast.NewObject(token, name, arguments());
        }
        if (peekKind(Kind.WORD) && (checkNext("=>") || checkNext("->"))
                && !List.of("истина", "ложь", "пусто", "новый", "выбор").contains(token.text())) {
            Token param = consume();
            consume();
            skipNewlines();
            List<Ast.Parameter> params = List.of(new Ast.Parameter(param, param.text(), null, null));
            if (peek("{")) return new Ast.Lambda(param, params, null, block());
            return new Ast.Lambda(param, params, expression(0), null);
        }
        if (peekKind(Kind.WORD)) {
            consume();
            if (peek("(")) return new Ast.Call(token, token.text(), arguments());
            return new Ast.Name(token, token.text());
        }
        throw error(token, "Ожидалось выражение, найдено: " + token.text());
    }

    private List<Ast.Argument> arguments() {
        expect("(");
        List<Ast.Argument> arguments = new ArrayList<>();
        boolean sawNamed = false;
        skipNewlines();
        if (!peek(")")) {
            do {
                skipNewlines();
                Token start = current();
                String named = null;
                if (peekKind(Kind.WORD) && checkNext("=")) {
                    named = consume().text();
                    expect("="); sawNamed = true;
                } else if (sawNamed) throw error(current(), "Позиционный аргумент после именованного");
                arguments.add(new Ast.Argument(start, named, expression(0)));
                skipNewlines();
            } while (match(","));
        }
        expect(")");
        return arguments;
    }

    private String dottedName(Ast.Expr expr) {
        if (expr instanceof Ast.Name n) return n.name;
        if (expr instanceof Ast.Member m && !m.safe) {
            String prefix = dottedName(m.object);
            return prefix == null ? null : prefix + "." + m.name;
        }
        return null;
    }

    private Ast.Expr postfix(Ast.Expr receiver) {
        while (peek(".") || peek("?.") || peek("[") || peek("::")) {
            if (match("::")) {
                Token colonToken = previous();
                Token member = expectKind(Kind.WORD);
                boolean isCtor = member.text().equals("новый") || member.text().equals("new");
                receiver = new Ast.MethodRef(colonToken, receiver, member.text(), isCtor);
                continue;
            }
            if (peek("[")) {
                if (checkNext("]")) {
                    String baseType = dottedName(receiver);
                    if (baseType != null) {
                        StringBuilder arrayType = new StringBuilder(baseType);
                        while (peek("[") && checkNext("]")) {
                            consume();
                            expect("]");
                            arrayType.append("[]");
                        }
                        if (match("::")) {
                            Token colonToken = previous();
                            Token member = expectKind(Kind.WORD);
                            boolean isCtor = member.text().equals("новый") || member.text().equals("new");
                            receiver = new Ast.MethodRef(colonToken, new Ast.Name(receiver.token, arrayType.toString()), member.text(), isCtor);
                            continue;
                        }
                        expect(".");
                        Token clsToken = expectKind(Kind.WORD);
                        if (!clsToken.text().equals("class") && !clsToken.text().equals("класс"))
                            throw error(clsToken, "После '[]' ожидается '.class'");
                        receiver = new Ast.ClassLiteral(clsToken, arrayType.toString());
                        continue;
                    }
                }
                Token bracket=consume();
                Ast.Expr index=expression(0);
                skipNewlines();
                expect("]");
                Ast.MethodCall indexed=new Ast.MethodCall(bracket,receiver,"получить",List.of(new Ast.Argument(bracket,null,index)),false);
                indexed.indexSyntax=true;
                receiver=indexed;
                continue;
            }
            boolean safe=match("?.");
            if(!safe)expect(".");
            Token name = expectKind(Kind.WORD);
            if (name.text().equals("выделить") && !safe && memoryTypeArgumentAhead(name)) {
                expect("<"); String type=qualifiedName(); expect(">");
                var args=new ArrayList<Ast.Argument>();
                args.add(new Ast.Argument(name,null,new Ast.ClassLiteral(name,type)));
                for(var arg:arguments()) {
                    if("раскладка".equals(arg.name())) {
                        Ast.Expr v=arg.value();
                        if(v instanceof Ast.Name n && java.util.Set.of("AoS","SoA","авто").contains(n.name)) {
                            Ast.Expr owner=new Ast.Member(n.token,new Ast.Member(n.token,new Ast.Name(n.token,"иркут"),"память"),"Раскладка");
                            v=new Ast.Member(n.token,owner,n.name);
                        }
                        args.add(new Ast.Argument(arg.token(),null,v));
                    } else args.add(arg);
                }
                var call=new Ast.MethodCall(name,receiver,name.text(),args,false);call.memoryTypeArgument=true;receiver=call;
            } else if (peek("(")) receiver = new Ast.MethodCall(name, receiver, name.text(), arguments(), safe);
            else receiver = new Ast.Member(name, receiver, name.text(), safe);
        }
        return receiver;
    }

    private boolean memoryTypeArgumentAhead(Token name) {
        if(!peek("<") || name.endByte()!=current().startByte())return false;
        int at=index+1;
        if(at>=tokens.size() || tokens.get(at).kind()!=Kind.WORD)return false;
        at++;
        while(at+1<tokens.size() && tokens.get(at).text().equals(".") && tokens.get(at+1).kind()==Kind.WORD)at+=2;
        return at+1<tokens.size() && tokens.get(at).text().equals(">") && tokens.get(at+1).text().equals("(");
    }

    private boolean isLambdaStart() {
        int at=index+1,depth=1;
        while(at<tokens.size() && depth>0) {
            String text=tokens.get(at).text();
            if(text.equals("("))depth++;
            else if(text.equals(")"))depth--;
            at++;
        }
        return depth==0 && at<tokens.size()
                && (tokens.get(at).text().equals("=>") || tokens.get(at).text().equals("->"));
    }

    private void endStatement() {
        if (peek(";") || peekKind(Kind.NEWLINE)) { separators(); return; }
        if (peek("}") || atEnd()) return;
        throw error(current(), "Ожидался перевод строки или ';'");
    }

    private void separators() {
        while (peek(";") || peekKind(Kind.NEWLINE)) consume();
    }
    private void skipNewlines() {
        while (peekKind(Kind.NEWLINE)) consume();
    }
    private Token current() { return tokens.get(index); }
    private Token next() { return tokens.get(Math.min(index + 1, tokens.size() - 1)); }
    private Token previous() { return tokens.get(index - 1); }
    private Token consume() { return tokens.get(index++); }
    private boolean atEnd() { return current().kind() == Kind.EOF; }
    private boolean peek(String text) { return current().kind() != Kind.STRING && current().kind() != Kind.FSTRING && current().kind() != Kind.NUMBER && current().kind() != Kind.CHAR && current().text().equals(text); }
    private boolean peekKind(Kind kind) { return current().kind() == kind; }
    private boolean checkNext(String text) { return next().text().equals(text); }
    private boolean match(String text) { if (peek(text)) { consume(); return true; } return false; }
    private void expect(String text) { if (!match(text)) throw error(current(), "Ожидалось '" + text + "'"); }
    private Token expectKind(Kind kind) {
        if (!peekKind(kind)) throw error(current(), "Ожидался токен " + kind);
        return consume();
    }
    private DiagnosticException error(Token token, String message) {
        return new DiagnosticException("ИРК-СИН-0001", file, token.startByte(), token.endByte(), token.line(), token.column(), token.endLine(), token.endColumn(), message);
    }
}
