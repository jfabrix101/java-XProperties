package jawaf.util.xproperties.exception;

/**
 * Thrown when a {@code .xprop} file cannot be parsed due to a syntax error.
 */
public class XPropParseException extends XPropException {

    private final int line;

    public XPropParseException(String message, int line) {
        super(String.format("Line %d: %s", line, message));
        this.line = line;
    }

    public XPropParseException(String message, int line, Throwable cause) {
        super(String.format("Line %d: %s", line, message), cause);
        this.line = line;
    }

    /** 1-based line number where the error occurred. */
    public int getLine() {
        return line;
    }
}
