package jawaf.util.xproperties.exception;

/** Thrown when a directive has invalid parameters or fails to execute. */
public class XPropDirectiveException extends XPropException {
    public XPropDirectiveException(String message)                  { super(message); }
    public XPropDirectiveException(String message, Throwable cause) { super(message, cause); }
}
