package jawaf.util.xproperties.model;

/**
 * A single logical unit produced by the {@link jawaf.util.xproperties.parser.Lexer}.
 *
 * @param type     the token type
 * @param key      configuration key — non-null only for {@link Type#ENTRY}
 * @param rawValue raw (un-resolved) value or comment text
 * @param line     1-based source line number, for error messages
 */
public record Token(Type type, String key, String rawValue, int line) {

    public enum Type {
        /** A key = value entry, may contain ${...} placeholders. */
        ENTRY,
        /** A @directiveName(...) line. */
        DIRECTIVE,
        /** A comment line starting with {@code #}, or the stripped text of an inline comment. */
        COMMENT,
        /** A blank line. */
        BLANK
    }

    public static Token entry(String key, String rawValue, int line) {
        return new Token(Type.ENTRY, key, rawValue, line);
    }

    public static Token directive(String rawValue, int line) {
        return new Token(Type.DIRECTIVE, null, rawValue, line);
    }
}
