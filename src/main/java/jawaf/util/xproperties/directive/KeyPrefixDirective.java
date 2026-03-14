package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

/**
 * Implements the {@code @keyPrefix} directive.
 *
 * <pre>{@code
 * @keyPrefix(value="db")      # all subsequent keys will have "db." prepended
 * host = localhost             # stored as "db.host"
 * port = 5432                  # stored as "db.port"
 *
 * @keyPrefix(value="")        # clears the prefix
 * app.name = MyApp             # stored as "app.name"
 * }</pre>
 *
 * <p>This directive has <strong>positional</strong> effect: it changes the active
 * prefix from the point it appears in the file onwards. All key=value entries
 * and {@code @import} directives that follow will have the prefix applied.
 *
 * <p>A trailing {@code "."} in the value is accepted and normalised —
 * {@code value="db"} and {@code value="db."} are equivalent.
 *
 * <p>Passing an empty string ({@code value=""}) clears any active prefix.
 */
public final class KeyPrefixDirective implements Directive {

    private final String prefix;

    public KeyPrefixDirective(DirectiveCall call) {
        this.prefix = call.optional("value", "");
    }

    @Override
    public void execute(LoadingContext context) {
        context.setKeyPrefix(prefix);
        if (prefix.isBlank()) {
            System.out.println("[xprop] @keyPrefix: prefix cleared");
        } else {
            String normalised = prefix.endsWith(".") ? prefix : prefix + ".";
            System.out.printf("[xprop] @keyPrefix: active prefix set to '%s'%n", normalised);
        }
    }
}
