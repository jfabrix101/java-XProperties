package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.crypto.CryptoService;
import jawaf.util.xproperties.exception.XPropDirectiveException;
import jawaf.util.xproperties.model.Token;
import jawaf.util.xproperties.parser.DirectiveParser;
import jawaf.util.xproperties.parser.Lexer;
import jawaf.util.xproperties.parser.RemoteLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Implements the {@code @import} directive.
 *
 * <pre>{@code
 * @import(file="./config/db.xprop", prefix="db.")
 * @import(file="secrets.xprop.enc", encrypted="true", prefix="secret.")
 * @import(url="https://cfg.internal/flags.xprop", fallback="ignore")
 * }</pre>
 *
 * <p>Loads a {@code .xprop} file from a local path or a remote URL,
 * parses its key=value entries, optionally decrypts values, and merges
 * everything into the current {@link LoadingContext} with the given prefix.
 *
 * <p>Nested directives inside imported files are also executed, allowing
 * recursive imports (cycle detection is the caller's responsibility).
 */
public final class ImportDirective implements Directive {

    private final String  filePath;    // null if url import
    private final String  url;         // null if file import
    private final String  prefix;
    private final boolean encrypted;
    private final boolean fallbackIgnore;

    public ImportDirective(DirectiveParser.DirectiveCall call) {
        this.filePath      = call.optional("file", null);
        this.url           = call.optional("url",  null);
        this.prefix        = call.optional("prefix", "");
        this.encrypted     = "true".equalsIgnoreCase(call.optional("encrypted", "false").strip());
        this.fallbackIgnore = "ignore".equalsIgnoreCase(call.optional("fallback", "error").strip());

        if (filePath == null && url == null)
            throw new XPropDirectiveException(
                    "@import requires exactly one of: file=\"...\" or url=\"...\"");
        if (filePath != null && url != null)
            throw new XPropDirectiveException(
                    "@import accepts only one of: file=\"...\" or url=\"...\", not both");
    }

    @Override
    public void execute(LoadingContext context) {
        List<String> lines = loadLines(context);
        if (lines == null) return;   // fallback=ignore and load failed

        List<Token> tokens = Lexer.tokenise(lines);

        for (Token token : tokens) {
            switch (token.type()) {
                case ENTRY -> {
                    String value = token.rawValue();
                    if (encrypted) {
                        if (!context.hasPrivateKey())
                            throw new XPropDirectiveException(
                                    "@import: encrypted=true but no @secretKey has been declared");
                        if (CryptoService.isEncrypted(value)) {
                            value = CryptoService.decrypt(value, context.getPrivateKey());
                        }
                    }
                    context.put(prefix + token.key(), value);
                }
                case DIRECTIVE -> {
                    // Recursively execute nested directives in the imported file
                    DirectiveParser.DirectiveCall nested =
                            DirectiveParser.parse(token.rawValue(), token.line());
                    Directive directive = DirectiveFactory.create(nested);
                    directive.execute(context);
                }
                default -> { /* comments and blanks ignored */ }
            }
        }
    }

    // -------------------------------------------------------------------------

    private List<String> loadLines(LoadingContext context) {
        if (url != null) {
            return RemoteLoader.fetch(url, fallbackIgnore);
        }

        Path path = Path.of(filePath);
        if (!Files.exists(path)) {
            if (fallbackIgnore) {
                System.out.printf("[xprop] WARNING @import: file not found '%s' — skipping%n", path);
                return null;
            }
            throw new XPropDirectiveException("@import: file not found: '" + path + "'");
        }

        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            if (fallbackIgnore) {
                System.out.printf("[xprop] WARNING @import: cannot read '%s': %s — skipping%n",
                        path, e.getMessage());
                return null;
            }
            throw new XPropDirectiveException("@import: cannot read '" + path + "'", e);
        }
    }
}
