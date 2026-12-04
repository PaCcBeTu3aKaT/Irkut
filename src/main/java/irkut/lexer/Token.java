package irkut.lexer;

public record Token(Kind kind, String text, int startByte, int endByte,
                    int line, int column, int endLine, int endColumn) {
    public enum Kind { WORD, NUMBER, CHAR, STRING, FSTRING, SYMBOL, NEWLINE, EOF }
}
