package jawaf.util.xproperties.parser;

import jawaf.util.xproperties.exception.XPropParseException;
import jawaf.util.xproperties.model.Token;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts raw {@code .xprop} source lines into a flat list of {@link Token}s.
 *
 * <h3>Comment rules</h3>
 * <ul>
 *   <li>{@code #} is the only comment character.</li>
 *   <li>A line whose first non-whitespace character is {@code #} is a
 *       full-line comment and produces a {@link Token.Type#COMMENT} token.</li>
 *   <li>A {@code #} that appears after a value (preceded by at least one
 *       space) is an inline comment — everything from {@code #} to end-of-line
 *       is discarded.</li>
 *   <li>A {@code #} inside a double-quoted string is never treated as a
 *       comment delimiter.</li>
 *   <li>Multi-line block comments are not supported.</li>
 * </ul>
 *
 * <h3>Other constructs</h3>
 * <ul>
 *   <li>Directives: lines starting with {@code @}</li>
 *   <li>Key = value entries with optional quoted keys/values and {@code \}
 *       line-continuation</li>
 *   <li>Blank lines</li>
 * </ul>
 */
public final class Lexer {

    private Lexer() {}

    /**
     * Tokenises the provided source lines.
     *
     * @param lines raw lines from the .xprop file
     * @return ordered list of tokens
     * @throws XPropParseException on syntax errors
     */
    public static List<Token> tokenise(List<String> lines) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;

        while (i < lines.size()) {
            int lineNum = i + 1;
            String raw     = lines.get(i);
            String trimmed = raw.strip();

            // ── blank ────────────────────────────────────────────────────────
            if (trimmed.isEmpty()) {
                tokens.add(new Token(Token.Type.BLANK, null, null, lineNum));
                i++;
                continue;
            }

            // ── full-line comment  # ... ─────────────────────────────────────
            if (trimmed.startsWith("#")) {
                tokens.add(new Token(Token.Type.COMMENT, null, trimmed.substring(1).strip(), lineNum));
                i++;
                continue;
            }

            // ── directive  @name(...) ────────────────────────────────────────
            if (trimmed.startsWith("@")) {
                tokens.add(Token.directive(trimmed, lineNum));
                i++;
                continue;
            }

            // ── key = value ──────────────────────────────────────────────────
            if (trimmed.contains("=")) {
                // multi-line continuation via trailing backslash
                // Accumulate raw lines first, then strip inline comment from the value only
                String accumulated = trimmed;
                while (accumulated.endsWith("\\")) {
                    accumulated = accumulated.substring(0, accumulated.length() - 1).stripTrailing();
                    i++;
                    if (i >= lines.size()) break;
                    accumulated = accumulated + " " + lines.get(i).strip();
                }

                // Split key/value, strip inline comment while quotes are still intact,
                // then remove surrounding quotes from the value
                String[] kv = splitKeyValue(accumulated, lineNum);
                kv[1] = stripQuotes(stripInlineComment(kv[1]));
                tokens.add(Token.entry(kv[0], kv[1], lineNum));
                i++;
                continue;
            }

            throw new XPropParseException(
                    "Cannot parse line: '" + trimmed + "'", lineNum);
        }

        return tokens;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    /**
     * Splits a "key = value" line into [key, rawValue].
     *
     * <p>The returned value is <em>raw</em> — surrounding double-quotes are
     * intentionally NOT stripped here so that the caller can run
     * {@link #stripInlineComment} while the quotes are still present (they
     * protect the content from being misinterpreted as a comment).
     * The caller is responsible for stripping quotes afterwards.
     */
    static String[] splitKeyValue(String line, int lineNum) {
        String key;
        String rest;

        if (line.startsWith("\"")) {
            // Quoted key
            int closeQuote = line.indexOf('"', 1);
            if (closeQuote < 0)
                throw new XPropParseException("Unclosed quote in key", lineNum);
            key  = line.substring(1, closeQuote);
            rest = line.substring(closeQuote + 1).stripLeading();
            if (rest.isEmpty() || rest.charAt(0) != '=')
                throw new XPropParseException("Expected '=' after quoted key", lineNum);
            rest = rest.substring(1).stripLeading();  // skip '='
        } else {
            int eq = line.indexOf('=');
            if (eq < 0)
                throw new XPropParseException("Missing '=' separator", lineNum);
            key  = line.substring(0, eq).strip();
            rest = line.substring(eq + 1).stripLeading();
            if (key.isEmpty())
                throw new XPropParseException("Empty key before '='", lineNum);
        }

        // Return value raw (with quotes if present) — caller strips them after comment removal
        return new String[]{key, rest.strip()};
    }

    /**
     * Strips surrounding double-quotes from a value string if present.
     * Called after {@link #stripInlineComment} so that quoted content
     * is never misidentified as a comment.
     */
    static String stripQuotes(String value) {
        if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    /**
     * Strips a trailing inline {@code #} comment from a <em>value string</em>
     * (called after key/value splitting, so the input never contains the key).
     *
     * <p>Rules:
     * <ul>
     *   <li>A {@code #} NOT inside double-quotes AND preceded by at least one
     *       whitespace character starts a comment — everything from that {@code #}
     *       to end-of-string is discarded.</li>
     *   <li>A {@code #} at position 0, or immediately after a non-space character
     *       (e.g. {@code #FF0000}), is part of the value and is preserved.</li>
     *   <li>A {@code #} inside a double-quoted string is always preserved.</li>
     * </ul>
     */
    static String stripInlineComment(String value) {
        boolean inQuotes = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') { inQuotes = !inQuotes; continue; }
            if (!inQuotes && c == '#' && i > 0 && Character.isWhitespace(value.charAt(i - 1))) {
                return value.substring(0, i).stripTrailing();
            }
        }
        return value;
    }
}
