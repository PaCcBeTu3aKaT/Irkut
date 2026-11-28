package irkut.source;

public final class DiagnosticException extends RuntimeException {
    public final String code;
    public final String file;
    public final int startByte;
    public final int endByte;
    public final int line;
    public final int column;
    public final int endLine;
    public final int endColumn;

    public DiagnosticException(String code, String file, int startByte, int endByte,
                               int line, int column, String message) {
        this(code, file, startByte, endByte, line, column, line, column + Math.max(1, endByte - startByte), message);
    }

    public DiagnosticException(String code, String file, int startByte, int endByte,
                               int line, int column, int endLine, int endColumn, String message) {
        super(message);
        this.code = code;
        this.file = file;
        this.startByte = startByte;
        this.endByte = endByte;
        this.line = line;
        this.column = column;
        this.endLine = endLine;
        this.endColumn = endColumn;
    }
}
