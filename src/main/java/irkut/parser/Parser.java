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
            Map.entry("==", 3), Map.entry("!=", 3), Map.entry("===", 3), Map.entry("!==", 3),
            Map.entry("<", 4), Map.entry("<=", 4), Map.entry(">", 4), Map.entry(">=", 4),
            Map.entry("+", 5), Map.entry("-", 5),
            Map.entry("*", 6), Map.entry("/", 6), Map.entry("//", 6), Map.entry("%", 6));
    private static final List<String> TYPES = List.of("целое32", "целое64", "дробное64", "дробное32", "логическое", "строка", "число", "ничего");
    private final List<Token> tokens;
    private final String file;
    private int index;
    private String enclosingPrefix = "";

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
                if (!match("класс") && !match("интерфейс"))
                    throw error(modifier,"внутренний применим только к классу или интерфейсу верхнего уровня");
                Token kind=previous();
                next=klass(kind,kind.text().equals("интерфейс"),kind.text().equals("интерфейс"),false);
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
            } else if (match("интерфейс")) next=klass(previous(), true, true, false);
            else if (match("класс")) next=klass(previous(), false, false, false);
            else if (match("функция")) next=function(previous());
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
                if(klass.constructor!=null){klass.constructor.module=module;klass.constructor.sourceFile=file;klass.constructor.imports=List.copyOf(imports);}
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
        Ast.Function constructor = null;
        while (!peek("}") && !atEnd()) {
            List<Ast.AnnotationUse> annotations=parseAnnotations();
            Boolean publicAccess = null;
            boolean protectedAccess = false;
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
                } else if(match("общий") || match("статический")) {
                    if(staticMember)throw error(previous(),"Повторный модификатор общего члена");
                    staticMember=true;
                } else break;
            }
            if (peek("класс") || peek("интерфейс")) {
                if(iface)throw error(current(),"Вложенный тип внутри интерфейса пока не поддерживается");
                Token innerToken=consume();
                String previousPrefix=enclosingPrefix;
                enclosingPrefix=binaryName+"$";
                Ast.Klass inner;
                try {inner=klass(innerToken,innerToken.text().equals("интерфейс"),innerToken.text().equals("интерфейс"),false);}
                finally {enclosingPrefix=previousPrefix;}
                inner.enclosingName=binaryName;inner.annotations=annotations;
                inner.publicAccess=publicAccess==null || publicAccess;
                inner.protectedAccess=protectedAccess;
                nested.add(inner);
                separators();
                continue;
            }
            boolean overriding = match("переопределить");
            boolean finalMethod = match("окончательный") || match("окончательная") || match("окончательное");
            boolean abstractMethod = match("абстрактный") || match("абстрактная") || match("абстрактное");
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
                field.protectedAccess=protectedAccess;field.staticMember=staticMember;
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
                            field.getter.protectedAccess=protectedAccess;field.getter.staticMember=staticMember;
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
                            field.setter.protectedAccess=protectedAccess;field.setter.staticMember=staticMember;
                        } else throw error(current(), "Вычисляемое свойство ожидает получить или установить");
                        separators();
                    }
                    expect("}");
                    if (field.getter == null || (field.mutable && field.setter == null))
                        throw error(name, "Вычисляемому свойству необходимы получить и (для перем) установить");
                } else {
                    if (init == null && (field.mutable || declared == null))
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
                field.protectedAccess=protectedAccess;field.staticMember=staticMember;
                field.annotations=annotations;fields.add(field);
            } else if (match("создать")) {
                if (iface || overriding || finalMethod || abstractMethod || staticMember || Boolean.FALSE.equals(publicAccess))
                    throw error(previous(), "Недопустимый конструктор или неподдерживаемая приватность конструктора");
                Token ctor = previous();
                if (constructor != null) throw error(ctor, "Для класса допускается один конструктор");
                constructor = functionTail(ctor, "<init>", true);
                constructor.annotations=annotations;
                constructor.ownerClass = binaryName; constructor.constructor = true;
            } else if (match("функция")) {
                Token methodToken = previous();
                Ast.Function method = functionTail(methodToken, expectKind(Kind.WORD).text(), false, iface || abstractMethod);
                method.annotations=annotations;method.ownerClass = binaryName;
                method.overrideMethod = overriding;
                method.publicAccess = publicAccess == null || publicAccess;
                method.protectedAccess=protectedAccess;method.staticMember=staticMember;
                if(iface && !method.publicAccess)throw error(methodToken,"Приватные методы интерфейсов в этом профиле не поддерживаются");
                if(overriding && !method.publicAccess && !protectedAccess)throw error(methodToken,"Переопределяющий метод не может быть приватным");
                if(overriding && staticMember)throw error(methodToken,"Общий метод не может переопределять виртуальный метод");
                if(abstractMethod && staticMember)throw error(methodToken,"Общий метод не может быть абстрактным");
                method.finalMethod = finalMethod;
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
        expect("}");
        Ast.Klass result = new Ast.Klass(keyword, binaryName, fields, methods, constructor,
                parent, implemented, iface, abstractType, finalType);
        result.typeParameters=typeParameters;
        result.typeBounds=bounds;
        result.nestedTypes.addAll(nested);
        return result;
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
        if (abstractAllowed && (peekKind(Kind.NEWLINE) || peek(";") || peek("}"))) {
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
        if(peek(">=")) {
            Token combined=consume();
            tokens.add(index,new Token(Kind.SYMBOL,"=",combined.startByte()+1,combined.endByte(),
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
        if (match("вернуть")) {
            Token token = previous();
            Ast.Expr value = peek(";") || peek("}") || peekKind(Kind.NEWLINE) || atEnd() ? null : expression(0);
            endStatement();
            return new Ast.Return(token, value);
        }
        if (peek("функция") || peek("класс")) throw error(current(), "Объявления функций и классов здесь недопустимы");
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
            if (List.of("=", "+=", "-=", "*=", "/=").contains(current().text())) {
                String operator = consume().text();
                Ast.Expr value = expression(0);
                endStatement();
                if (target instanceof Ast.Name name) return new Ast.Assign(token, name.name, operator, value);
                if (target instanceof Ast.Member member) return new Ast.MemberAssign(token, member, operator, value);
                if(target instanceof Ast.MethodCall call && call.indexSyntax && operator.equals("="))
                    return new Ast.IndexAssign(token,call.object,call.arguments.getFirst().value(),value);
                throw error(token, "Левая сторона присваивания должна быть переменной, полем или индексом (только =)");
            }
            if (target instanceof Ast.Call || target instanceof Ast.MethodCall) {
                endStatement();
                return new Ast.ExpressionStmt(token, target);
            }
        }
        throw new DiagnosticException("ИРК-РЕАЛ-0001", file, current().startByte(), current().endByte(), current().line(), current().column(), current().endLine(), current().endColumn(), "Конструкция пока не реализована: " + current().text());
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
            String op = current().text();
            Integer prec = current().kind() == Kind.STRING || current().kind() == Kind.FSTRING || current().kind() == Kind.NUMBER ? null : PRECEDENCE.get(op);
            if (prec == null || prec < minPrec) break;
            Token token = consume();
            Ast.Expr right = expression(prec + (op.equals("??") ? 0 : 1));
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
        if (match("-") || match("+") || match("!") || match("не")) {
            return new Ast.Unary(token, token.text(), expression(7));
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
                else if (text.contains(".") || text.contains("e") || text.contains("E")) number = Double.parseDouble(text);
                else number = new BigInteger(text);
                return new Ast.Literal(token, number);
            } catch (NumberFormatException exception) {
                throw error(token, "Некорректный числовой литерал");
            }
        }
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
        if (match("новый")) {
            String name = parseType();
            return new Ast.NewObject(token, name, arguments());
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

    private Ast.Expr postfix(Ast.Expr receiver) {
        while (peek(".") || peek("?.") || peek("[")) {
            if (peek("[")) {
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
            if (peek("(")) receiver = new Ast.MethodCall(name, receiver, name.text(), arguments(), safe);
            else receiver = new Ast.Member(name, receiver, name.text(), safe);
        }
        return receiver;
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
    private boolean peek(String text) { return current().kind() != Kind.STRING && current().kind() != Kind.FSTRING && current().kind() != Kind.NUMBER && current().text().equals(text); }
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
