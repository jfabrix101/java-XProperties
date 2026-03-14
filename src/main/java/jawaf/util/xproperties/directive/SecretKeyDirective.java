package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.crypto.KeyPairManager;
import jawaf.util.xproperties.exception.XPropDirectiveException;
import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

import java.nio.file.Path;

/**
 * Implements the {@code @secretKey} directive.
 *
 * <pre>{@code
 * @secretKey(file="./keys/app.priv")
 * @secretKey(env="APP_MASTER_KEY")
 * }</pre>
 *
 * <p>Loads the RSA private key and stores it in the {@link LoadingContext}
 * so that subsequent {@code @import(encrypted="true")} directives can
 * decrypt values.
 */
public final class SecretKeyDirective implements Directive {

    private final String filePath;   // null if loading from env
    private final String envVar;     // null if loading from file

    public SecretKeyDirective(DirectiveCall call) {
        this.filePath = call.optional("file", null);
        this.envVar   = call.optional("env",  null);

        if (filePath == null && envVar == null)
            throw new XPropDirectiveException(
                    "@secretKey requires exactly one of: file=\"...\" or env=\"...\"");
        if (filePath != null && envVar != null)
            throw new XPropDirectiveException(
                    "@secretKey accepts only one of: file=\"...\" or env=\"...\", not both");
    }

    @Override
    public void execute(LoadingContext context) {
        if (filePath != null) {
            context.setPrivateKey(KeyPairManager.loadPrivateKey(Path.of(filePath)));
        } else {
            String keyBase64 = System.getenv(envVar);
            if (keyBase64 == null || keyBase64.isBlank())
                throw new XPropDirectiveException(
                        "@secretKey: environment variable '" + envVar + "' is not set or empty");
            context.setPrivateKey(KeyPairManager.loadPrivateKeyFromBase64(keyBase64));
        }
    }
}
