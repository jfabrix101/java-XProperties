package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.exception.XPropDirectiveException;
import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

/**
 * Maps a directive name to its concrete {@link Directive} implementation.
 *
 * <p>Known directives:
 * <ul>
 *   <li>{@code generateKeys}</li>
 *   <li>{@code secretKey}</li>
 *   <li>{@code env}</li>
 *   <li>{@code encrypt}</li>
 *   <li>{@code remove}</li>
 *   <li>{@code import}</li>
 * </ul>
 */
public final class DirectiveFactory {

    private DirectiveFactory() {}

    /**
     * Creates the {@link Directive} for the given parsed call.
     *
     * @throws XPropDirectiveException if the directive name is unknown
     */
    public static Directive create(DirectiveCall call) {
        return switch (call.name()) {
            case "generateKeys" -> new GenerateKeysDirective(call);
            case "secretKey"    -> new SecretKeyDirective(call);
            case "env"          -> new EnvDirective(call);
            case "encrypt"      -> new EncryptDirective(call);
            case "remove"       -> new RemoveDirective(call);
            case "import"       -> new ImportDirective(call);
            case "keyPrefix"    -> new KeyPrefixDirective(call);
            default -> throw new XPropDirectiveException(
                    "Unknown directive '@" + call.name() + "' at line " + call.line());
        };
    }
}
