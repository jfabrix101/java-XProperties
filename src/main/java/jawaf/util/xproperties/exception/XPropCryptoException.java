package jawaf.util.xproperties.exception;

/** Thrown when an encryption or decryption operation fails. */
public class XPropCryptoException extends XPropException {
    public XPropCryptoException(String message)                  { super(message); }
    public XPropCryptoException(String message, Throwable cause) { super(message, cause); }
}
