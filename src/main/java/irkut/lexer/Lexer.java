package irkut.lexer;

import irkut.source.DiagnosticException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

public final class Lexer {
    private final String source;
    private final String file;
    private final LanguagePack language;
    private final List<Token> tokens = new ArrayList<>();
    private int position;
    private int bytePosition;
    private int line = 1;
    private int column = 1;
    private final java.util.ArrayDeque<Character> delimiters = new java.util.ArrayDeque<>();
    private boolean afterOperator;
    private boolean importDirective;
    private boolean moduleDirective;

    public Lexer(String file, String source) {
        this.file = file;
        this.source = source;
        this.language = LanguagePack.russian();
    }

    public Lexer(String file,String source,LanguagePack language) {
        this.file=file;
        this.source=source;
        this.language=language;
    }

    public List<Token> scan() {
        while (!end()) {
            int startByte = bytePosition;
            int startLine = line;
            int startColumn = column;
            int code = peek();
            if (code == ' ' || code == '\t' || code == '\f') {
                advance();
                continue;
            }
            if (code == '\n' || code == '\r') {
                advance();
                if ((delimiters.isEmpty() || delimiters.peek() == '{') && !afterOperator) {
                    emit(Token.Kind.NEWLINE, "\n", startByte, startLine, startColumn);
                }
                continue;
            }
            if (source.startsWith("###", position)) {
                advance(); advance(); advance();
                while (!end() && !source.startsWith("###", position)) advance();
                if (end()) error(startByte, startLine, startColumn, "Незакрытый многострочный комментарий");
                advance(); advance(); advance();
                continue;
            }
            if (code == '#') {
                while (!end() && peek() != '\n' && peek() != '\r') advance();
                continue;
            }
            if(code == '"' || code == 'ф' && nextCodePoint() == '"') {
                boolean interpolated=code=='ф';
                if(interpolated)advance();
                scanString(startByte,startLine,startColumn,interpolated);
                afterOperator=false;
                continue;
            }
            if (code == '\'') {
                scanChar(startByte, startLine, startColumn);
                afterOperator = false;
                continue;
            }
            if (Character.isUnicodeIdentifierStart(code) || code == '_') {
                StringBuilder text = new StringBuilder();
                do {
                    text.appendCodePoint(advance());
                } while (!end() && (Character.isUnicodeIdentifierPart(peek()) || peek() == '_'));
                emit(Token.Kind.WORD, Normalizer.normalize(text, Normalizer.Form.NFC), startByte, startLine, startColumn);
                afterOperator = false;
                continue;
            }
            if (code >= '0' && code <= '9') {
                if (source.startsWith("0x", position) || source.startsWith("0X", position)
                        || source.startsWith("0b", position) || source.startsWith("0B", position)) {
                    String prefix = source.substring(position, position + 2);
                    boolean hex = prefix.equalsIgnoreCase("0x");
                    StringBuilder digits = new StringBuilder();
                    digits.appendCodePoint(advance()).appendCodePoint(advance());
                    while (!end() && (peek() == '_' || hex && Character.digit(peek(), 16) >= 0
                            || !hex && (peek() == '0' || peek() == '1'))) digits.appendCodePoint(advance());
                    String number = digits.toString();
                    if (!number.matches(hex ? "0[xX][0-9a-fA-F]+(?:_[0-9a-fA-F]+)*" : "0[bB][01]+(?:_[01]+)*")) {
                        error(startByte, startLine, startColumn, "Некорректные цифры или разделители числового литерала");
                    }
                    emit(Token.Kind.NUMBER, number, startByte, startLine, startColumn);
                    afterOperator = false;
                    continue;
                }
                StringBuilder text = new StringBuilder();
                while (!end() && (Character.isDigit(peek()) || peek() == '_')) text.appendCodePoint(advance());
                if (!end() && peek() == '.' && nextCodePoint() != '.') {
                    text.appendCodePoint(advance());
                    while (!end() && (Character.isDigit(peek()) || peek() == '_')) text.appendCodePoint(advance());
                }
                if (!end() && (peek() == 'e' || peek() == 'E')) {
                    text.appendCodePoint(advance());
                    if (!end() && (peek() == '+' || peek() == '-')) text.appendCodePoint(advance());
                    while (!end() && (Character.isDigit(peek()) || peek() == '_')) text.appendCodePoint(advance());
                }
                if (!end() && (peek() == 'f' || peek() == 'F')) {
                    int afterSuffix = nextCodePoint();
                    if (afterSuffix == -1 || (!Character.isUnicodeIdentifierPart(afterSuffix) && afterSuffix != '_')) {
                        text.appendCodePoint(advance());
                    }
                }
                if (!text.toString().matches("[0-9]+(?:_[0-9]+)*(?:\\.[0-9]+(?:_[0-9]+)*)?(?:[eE][+-]?[0-9]+(?:_[0-9]+)*)?[fF]?")) {
                    error(startByte, startLine, startColumn, "Некорректные цифры или разделители числового литерала");
                }
                emit(Token.Kind.NUMBER, text.toString(), startByte, startLine, startColumn);
                afterOperator = false;
                continue;
            }
            String matched = null;
            for (String operator : new String[]{
                    ">>>=", "!==", "===", ">>>", ">>=", "<<=", "?.", "??", "//", "=>", "->", "::",
                    "**", "<<", ">>", "<=", ">=", "==", "!=", "..", "+=", "-=", "*=", "/=",
                    "|=", "&=", "^=", "&&", "||"
            }) {
                if (source.startsWith(operator, position)) { matched = operator; break; }
            }
            if (matched == null && "(){}[];:,+-*/%=<>.!?@|&^~".indexOf(code) >= 0) matched = new String(Character.toChars(code));
            if (matched == null) error(startByte, startLine, startColumn, "Недопустимый символ: " + new String(Character.toChars(code)));
            for (int i = 0; i < matched.length(); i++) advance();
            if (matched.equals("(") || matched.equals("[") || matched.equals("{")) delimiters.push(matched.charAt(0));
            else if (matched.equals(")") && !delimiters.isEmpty() && delimiters.peek() == '(') delimiters.pop();
            else if (matched.equals("]") && !delimiters.isEmpty() && delimiters.peek() == '[') delimiters.pop();
            else if (matched.equals("}") && !delimiters.isEmpty() && delimiters.peek() == '{') delimiters.pop();
            emit(Token.Kind.SYMBOL, matched, startByte, startLine, startColumn);
            afterOperator = " + - * ** / // % | & ^ ~ << >> >>> |= &= ^= <<= >>= >>>= = == != < <= > >= && || ?? , . ?. => -> ::".contains(" " + matched + " ");
            if(importDirective && matched.equals("*")) afterOperator=false;
        }
        tokens.add(new Token(Token.Kind.EOF, "", bytePosition, bytePosition, line, column, line, column));
        return tokens;
    }

    private void scanChar(int startByte, int startLine, int startColumn) {
        advance(); // opening '\''
        if (end() || peek() == '\n' || peek() == '\r') error(startByte, startLine, startColumn, "Незакрытый символьный литерал");
        int character = advance();
        char value;
        if (character == '\'') error(startByte, startLine, startColumn, "Пустой символьный литерал");
        if (character == '\\') {
            if (end()) error(startByte, startLine, startColumn, "Незакрытая управляющая последовательность");
            int escaped = advance();
            value = switch (escaped) {
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case '0' -> '\0';
                case '\'' -> '\'';
                case '"' -> '"';
                case '\\' -> '\\';
                case 'u' -> {
                    if (end() || peek() != '{') error(startByte, startLine, startColumn, "Ожидалась Unicode-последовательность \\u{HEX}");
                    advance();
                    StringBuilder hex = new StringBuilder();
                    while (!end() && peek() != '}' && hex.length() < 6) hex.appendCodePoint(advance());
                    if (end() || advance() != '}') error(startByte, startLine, startColumn, "Незакрытый Unicode escape");
                    try {
                        int point = Integer.parseInt(hex.toString(), 16);
                        if (point < 0 || point > 0xFFFF) throw new NumberFormatException();
                        yield (char) point;
                    } catch (NumberFormatException ex) {
                        error(startByte, startLine, startColumn, "Символьный литерал поддерживает коды 0..FFFF");
                        yield '\0';
                    }
                }
                default -> { error(startByte, startLine, startColumn, "Неизвестная управляющая последовательность"); yield '\0'; }
            };
        } else {
            if (character > 0xFFFF) error(startByte, startLine, startColumn, "Символьный литерал должен помещаться в UTF-16 char");
            value = (char) character;
        }
        if (end() || advance() != '\'') error(startByte, startLine, startColumn, "Символьный литерал должен содержать ровно один символ");
        emit(Token.Kind.CHAR, String.valueOf(value), startByte, startLine, startColumn);
    }

    private void scanString(int startByte,int startLine,int startColumn,boolean interpolated) {
        boolean triple=source.startsWith("\"\"\"",position);
        advance();
        if(triple){advance();advance();}
        StringBuilder value=new StringBuilder();
        boolean closed=false;
        int expressionDepth=0;
        boolean expressionString=false;
        boolean expressionEscaped=false;
        while(!end()) {
            if(triple && expressionDepth==0 && source.startsWith("\"\"\"",position)) {
                advance();advance();advance();closed=true;break;
            }
            if(interpolated && expressionDepth==0 && (source.startsWith("{{",position) || source.startsWith("}}",position))) {
                value.appendCodePoint(advance());value.appendCodePoint(advance());continue;
            }
            int character=advance();
            if(interpolated && expressionDepth>0) {
                value.appendCodePoint(character);
                if(expressionString) {
                    if(expressionEscaped)expressionEscaped=false;
                    else if(character=='\\')expressionEscaped=true;
                    else if(character=='"')expressionString=false;
                } else if(character=='"')expressionString=true;
                else if(character=='{')expressionDepth++;
                else if(character=='}')expressionDepth--;
                continue;
            }
            if(interpolated && character=='{') {expressionDepth=1;value.append('{');continue;}
            if(!triple && character=='"'){closed=true;break;}
            if(!triple && character=='\n')error(startByte,startLine,startColumn,"Перенос строки внутри обычной строки");
            if(character=='\\') {
                if(end())error(startByte,startLine,startColumn,"Незакрытая управляющая последовательность");
                int escaped=advance();
                switch(escaped) {
                    case 'n' -> value.append('\n');
                    case 'r' -> value.append('\r');
                    case 't' -> value.append('\t');
                    case '"' -> value.append('"');
                    case '\\' -> value.append('\\');
                    case 'u' -> {
                        if(end() || peek()!='{')error(startByte,startLine,startColumn,"Ожидалась Unicode-последовательность \\u{HEX}");
                        advance();
                        StringBuilder hex=new StringBuilder();
                        while(!end() && peek()!='}' && hex.length()<7)hex.appendCodePoint(advance());
                        if(end() || advance()!='}')error(startByte,startLine,startColumn,"Незакрытый Unicode escape");
                        try {
                            int point=Integer.parseInt(hex.toString(),16);
                            if(!Character.isValidCodePoint(point) || point>=0xD800 && point<=0xDFFF)
                                throw new NumberFormatException();
                            value.appendCodePoint(point);
                        }catch(NumberFormatException ex){
                            error(startByte,startLine,startColumn,"Некорректная кодовая точка Unicode");
                        }
                    }
                    default -> error(startByte,startLine,startColumn,"Неизвестная управляющая последовательность");
                }
            } else value.appendCodePoint(character);
        }
        if(!closed)error(startByte,startLine,startColumn,"Незакрытая строка");
        String text=triple?stripTripleIndent(value.toString()):value.toString();
        emit(interpolated?Token.Kind.FSTRING:Token.Kind.STRING,text,startByte,startLine,startColumn);
    }

    private static String stripTripleIndent(String value) {
        if(value.startsWith("\n"))value=value.substring(1);
        String[] lines=value.split("\n",-1);
        int indentation=Integer.MAX_VALUE;
        for(int i=0;i<lines.length;i++) {
            if(lines[i].isBlank())continue;
            int leading=0;
            while(leading<lines[i].length() && (lines[i].charAt(leading)==' ' || lines[i].charAt(leading)=='\t'))leading++;
            indentation=Math.min(indentation,leading);
        }
        if(indentation==Integer.MAX_VALUE)indentation=0;
        for(int i=0;i<lines.length;i++) {
            int leading=0;
            while(leading<lines[i].length() && leading<indentation &&
                    (lines[i].charAt(leading)==' ' || lines[i].charAt(leading)=='\t'))leading++;
            lines[i]=lines[i].substring(leading);
            if(i==lines.length-1 && lines[i].isBlank())lines[i]="";
        }
        return String.join("\n",lines);
    }

    private int nextCodePoint() {
        int index = position + Character.charCount(peek());
        return index >= source.length() ? -1 : source.codePointAt(index);
    }

    private int peek() { return source.codePointAt(position); }
    private boolean end() { return position >= source.length(); }
    private int advance() {
        int code = peek();
        position += Character.charCount(code);
        bytePosition += new String(Character.toChars(code)).getBytes(StandardCharsets.UTF_8).length;
        if (code == '\r') {
            if (!end() && peek() == '\n') { position++; bytePosition++; }
            line++;
            column = 1;
            return '\n';
        }
        if (code == '\n') { line++; column = 1; }
        else column++;
        return code;
    }

    private void emit(Token.Kind kind, String text, int startByte, int startLine, int startColumn) {
        if(kind==Token.Kind.WORD && !importDirective && !moduleDirective &&
                (tokens.isEmpty() || (!tokens.getLast().text().equals(".") && !tokens.getLast().text().equals("::"))))
            text=language.canonical(text);
        tokens.add(new Token(kind, text, startByte, bytePosition, startLine, startColumn, line, column));
        if(kind==Token.Kind.NEWLINE || kind==Token.Kind.SYMBOL && text.equals(";")) {
            importDirective=false;moduleDirective=false;
        }
        if(kind==Token.Kind.WORD && text.equals("подключить"))importDirective=true;
        if(kind==Token.Kind.WORD && text.equals("модуль"))moduleDirective=true;
    }
    private void error(int startByte, int startLine, int startColumn, String message) {
        throw new DiagnosticException("ИРК-СИН-0001", file, startByte, bytePosition, startLine, startColumn, message);
    }
}
