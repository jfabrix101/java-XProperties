package jawaf.util.xproperties.parser;

import jawaf.util.xproperties.directive.*;
import jawaf.util.xproperties.model.Token;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Orchestrates the full loading pipeline for a {@code .xprop} file.
 *
 * <h3>Phase order</h3>
 * <ol>
 *   <li>{@code @generateKeys} — generate RSA key pair if needed</li>
 *   <li>{@code @secretKey}    — load private key into context</li>
 *   <li>{@code @env}          — import environment variables</li>
 *   <li>{@code @encrypt}      — encrypt plain file → {@code .xprop.enc}</li>
 *   <li>{@code @remove}       — delete files explicitly</li>
 *   <li>Positional pass       — {@code @keyPrefix}, {@code @import}, key=value
 *                               processed in declaration order</li>
 *   <li>{@code ${...}}        — placeholders resolved (always strict)</li>
 * </ol>
 */
public final class XPropertiesParser {

    public XPropertiesParser() {}

    // -------------------------------------------------------------------------
    // Public parse methods
    // -------------------------------------------------------------------------

    public Map<String, String> parse(Path path) throws IOException {
        return parseLines(readLines(path));
    }

    public Map<String, String> parse(java.io.File file) throws IOException {
        return parse(file.toPath());
    }

    public Map<String, String> parse(Path path, java.nio.charset.Charset charset) throws IOException {
        return parseLines(Files.readAllLines(path, charset));
    }

    public Map<String, String> parse(InputStream stream) throws IOException {
        return parse(stream, StandardCharsets.UTF_8);
    }

    public Map<String, String> parse(InputStream stream, java.nio.charset.Charset charset) throws IOException {
        String source = new String(stream.readAllBytes(), charset);
        return parseString(source);
    }

    public Map<String, String> parseString(String source) {
        return parseLines(Arrays.asList(source.split("\r?\n", -1)));
    }

    // -------------------------------------------------------------------------
    // Charset handling
    // -------------------------------------------------------------------------

    /**
     * Reads all lines from {@code path}, automatically handling charset.
     *
     * <p>Strategy:
     * <ol>
     *   <li>Try UTF-8 first (the canonical charset for {@code .xprop} files).</li>
     *   <li>If a {@link java.nio.charset.MalformedInputException} is thrown —
     *       meaning the file contains bytes that are not valid UTF-8 (common in
     *       legacy {@code .properties} files saved as ISO-8859-1 or Windows-1252)
     *       — fall back to ISO-8859-1, which accepts every possible byte value.</li>
     * </ol>
     *
     * <p>A warning is printed when the fallback is used so the caller is aware
     * that the file is not UTF-8 encoded.
     */
    private static List<String> readLines(Path path) throws IOException {
        try {
            return Files.readAllLines(path, StandardCharsets.UTF_8);
        } catch (java.nio.charset.MalformedInputException e) {
            System.out.printf(
                    "[xprop] WARNING: '%s' is not valid UTF-8 — retrying with ISO-8859-1. " +
                    "Consider re-saving the file as UTF-8.%n", path.getFileName());
            return Files.readAllLines(path, java.nio.charset.StandardCharsets.ISO_8859_1);
        }
    }

    private Map<String, String> parseLines(List<String> lines) {
        List<Token> tokens = Lexer.tokenise(lines);

        // Bucket non-positional directives by phase
        List<DirectiveParser.DirectiveCall> generateKeysCalls = new ArrayList<>();
        List<DirectiveParser.DirectiveCall> secretKeyCalls    = new ArrayList<>();
        List<DirectiveParser.DirectiveCall> envCalls          = new ArrayList<>();
        List<DirectiveParser.DirectiveCall> encryptCalls      = new ArrayList<>();
        List<DirectiveParser.DirectiveCall> removeCalls       = new ArrayList<>();

        // Positional tokens: @keyPrefix, @import, and key=value entries
        // Each element is either a DirectiveCall (keyPrefix/import) or a Token (ENTRY)
        List<Object> positionalTokens = new ArrayList<>();

        for (Token token : tokens) {
            if (token.type() == Token.Type.ENTRY) {
                positionalTokens.add(token);
                continue;
            }
            if (token.type() != Token.Type.DIRECTIVE) continue;

            DirectiveParser.DirectiveCall call =
                    DirectiveParser.parse(token.rawValue(), token.line());

            switch (call.name()) {
                case "generateKeys" -> generateKeysCalls.add(call);
                case "secretKey"    -> secretKeyCalls.add(call);
                case "env"          -> envCalls.add(call);
                case "encrypt"      -> encryptCalls.add(call);
                case "remove"       -> removeCalls.add(call);
                // positional — processed in declaration order below
                case "keyPrefix", "import" -> positionalTokens.add(call);
                default -> DirectiveFactory.create(call);  // throws for unknown
            }
        }

        // ── Phase 1-5: non-positional directives ─────────────────────────────
        LoadingContext ctx = new LoadingContext();

        for (var call : generateKeysCalls)
            new GenerateKeysDirective(call).execute(ctx);

        for (var call : secretKeyCalls)
            new SecretKeyDirective(call).execute(ctx);

        for (var call : envCalls)
            new EnvDirective(call).execute(ctx);

        for (var call : encryptCalls)
            new EncryptDirective(call).execute(ctx);

        for (var call : removeCalls)
            new RemoveDirective(call).execute(ctx);

        // ── Phase 6: positional pass (keyPrefix + import + entries) ──────────
        for (Object item : positionalTokens) {
            if (item instanceof DirectiveParser.DirectiveCall call) {
                DirectiveFactory.create(call).execute(ctx);
            } else if (item instanceof Token token) {
                // key=value entry — apply active keyPrefix via ctx.put()
                ctx.put(token.key(), token.rawValue());
            }
        }

        // ── Phase 7: resolve placeholders ────────────────────────────────────
        return PlaceholderResolver.resolveAll(ctx.getRawEntries());
    }
}
