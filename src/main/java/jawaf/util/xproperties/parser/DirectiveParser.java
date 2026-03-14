package jawaf.util.xproperties.parser;

import jawaf.util.xproperties.exception.XPropParseException;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses a raw directive string of the form:
 * <pre>
 *   @name(param1="value1", param2="value2")
 *   @name()
 *   @name       (no parentheses — no parameters)
 * </pre>
 * into a {@link DirectiveCall} record.
 */
public final class DirectiveParser {

    /** Matches a single  key="value"  parameter inside parentheses. */
    private static final Pattern PARAM_PATTERN =
            Pattern.compile("""
                    (\\w+)          # parameter name
                    \\s*=\\s*       # =
                    "([^"]*)"       # "value" (no nested quotes)
                    """, Pattern.COMMENTS);

    private DirectiveParser() {}

    /**
     * Parses the raw directive token text into a {@link DirectiveCall}.
     *
     * @param raw     the full directive line, e.g. {@code @import(file="x.xprop", prefix="db.")}
     * @param lineNum 1-based source line number, for error messages
     * @return parsed directive call
     * @throws XPropParseException on syntax errors
     */
    public static DirectiveCall parse(String raw, int lineNum) {
        if (!raw.startsWith("@"))
            throw new XPropParseException("Directive must start with '@': " + raw, lineNum);

        int parenOpen = raw.indexOf('(');

        if (parenOpen < 0) {
            // No parentheses — name only, no params
            String name = raw.substring(1).strip();
            if (name.isEmpty())
                throw new XPropParseException("Empty directive name", lineNum);
            return new DirectiveCall(name, Collections.emptyMap(), lineNum);
        }

        String name = raw.substring(1, parenOpen).strip();
        if (name.isEmpty())
            throw new XPropParseException("Empty directive name before '('", lineNum);

        if (!raw.endsWith(")"))
            throw new XPropParseException(
                    "Directive missing closing ')': " + raw, lineNum);

        String paramStr = raw.substring(parenOpen + 1, raw.length() - 1).strip();
        Map<String, String> params = new LinkedHashMap<>();

        if (!paramStr.isEmpty()) {
            Matcher m = PARAM_PATTERN.matcher(paramStr);
            int lastEnd = 0;
            while (m.find()) {
                params.put(m.group(1), m.group(2));
                lastEnd = m.end();
            }
            // Check for unparsed garbage between/after parameters
            String remainder = paramStr.substring(lastEnd).strip().replaceAll(",", "").strip();
            if (!remainder.isEmpty()) {
                throw new XPropParseException(
                        "Unexpected content in directive parameters: '" + remainder + "'", lineNum);
            }
        }

        return new DirectiveCall(name, Collections.unmodifiableMap(params), lineNum);
    }

    // -------------------------------------------------------------------------
    // DirectiveCall record
    // -------------------------------------------------------------------------

    /**
     * Represents a parsed directive: its name, parameters, and source line.
     *
     * @param name   directive name without the {@code @} prefix
     * @param params immutable map of parameter names to their string values
     * @param line   1-based source line number
     */
    public record DirectiveCall(String name, Map<String, String> params, int line) {

        /**
         * Returns the value of a required parameter.
         *
         * @throws XPropParseException if the parameter is absent
         */
        public String require(String param) {
            String v = params.get(param);
            if (v == null)
                throw new XPropParseException(
                        "@" + name + " requires parameter '" + param + "'", line);
            return v;
        }

        /** Returns the value of an optional parameter, or {@code defaultValue}. */
        public String optional(String param, String defaultValue) {
            return params.getOrDefault(param, defaultValue);
        }

        /** Returns true if this directive has exactly the given name (case-sensitive). */
        public boolean is(String directiveName) {
            return name.equals(directiveName);
        }
    }
}
