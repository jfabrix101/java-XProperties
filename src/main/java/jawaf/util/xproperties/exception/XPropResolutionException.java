package jawaf.util.xproperties.exception;

/** Thrown when placeholder resolution fails (cycle or unknown key in strict mode). */
public class XPropResolutionException extends XPropException {
    public XPropResolutionException(String message)                  { super(message); }
    public XPropResolutionException(String message, Throwable cause) { super(message, cause); }
}
