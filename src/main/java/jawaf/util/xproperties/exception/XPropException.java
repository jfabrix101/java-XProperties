package jawaf.util.xproperties.exception;

/** Base class for all XProperties exceptions. */
public class XPropException extends RuntimeException {
    public XPropException(String message)                  { super(message); }
    public XPropException(String message, Throwable cause) { super(message, cause); }
}
