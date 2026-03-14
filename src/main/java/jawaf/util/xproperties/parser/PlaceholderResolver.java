package jawaf.util.xproperties.parser;

import jawaf.util.xproperties.exception.XPropResolutionException;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Resolves {@code ${key}} and {@code ${key : default}} placeholders in values.
 *
 * <h3>Syntax</h3>
 * <ul>
 *   <li>{@code ${db.host}} — replaced with the value of {@code db.host}</li>
 *   <li>{@code ${db.host : localhost}} — replaced with {@code localhost} if
 *       {@code db.host} is absent or blank after resolution</li>
 *   <li>{@code ${"Nome Completo"}} — keys with spaces must be quoted</li>
 * </ul>
 *
 * <h3>Resolution</h3>
 * Always operates in strict mode: an unresolvable placeholder (no default
 * provided, key absent) throws {@link XPropResolutionException}.
 *
 * <h3>Cycle detection</h3>
 * A {@link XPropResolutionException} is thrown if a key directly or
 * indirectly references itself.
 */
public final class PlaceholderResolver {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");

    private PlaceholderResolver() {}

    /**
     * Resolves all placeholder references in every value of the supplied map.
     * Returns a new {@link LinkedHashMap} with fully resolved values.
     *
     * @param raw ordered map of key → raw value (not mutated)
     * @return new map with all placeholders expanded
     * @throws XPropResolutionException on unresolvable placeholder or cycle
     */
    public static Map<String, String> resolveAll(Map<String, String> raw) {
        Map<String, String> cache = new LinkedHashMap<>();
        for (String key : raw.keySet()) {
            if (!cache.containsKey(key)) {
                resolveKey(key, raw, cache, new ArrayDeque<>());
            }
        }
        return cache;
    }

    // -------------------------------------------------------------------------

    private static String resolveKey(
            String key,
            Map<String, String> raw,
            Map<String, String> cache,
            Deque<String> stack) {

        if (cache.containsKey(key)) return cache.get(key);

        if (stack.contains(key)) {
            List<String> cycle = new ArrayList<>(stack);
            cycle.add(key);
            throw new XPropResolutionException(
                    "Circular placeholder reference: " + String.join(" → ", cycle));
        }

        String rawValue = raw.get(key);
        if (rawValue == null)
            throw new XPropResolutionException(
                    "Undefined key in placeholder: '${" + key + "}'");

        stack.push(key);
        String resolved = expandPlaceholders(rawValue, raw, cache, stack);
        stack.pop();

        cache.put(key, resolved);
        return resolved;
    }

    /**
     * Expands all {@code ${...}} occurrences in {@code value}.
     * Package-visible for unit testing.
     */
    static String expandPlaceholders(
            String value,
            Map<String, String> raw,
            Map<String, String> cache,
            Deque<String> stack) {

        Matcher m = PLACEHOLDER.matcher(value);
        if (!m.find()) return value;

        StringBuilder sb = new StringBuilder();
        m.reset();

        while (m.find()) {
            String inner = m.group(1);

            String refKey;
            String defaultVal = null;

            int sepIdx = inner.indexOf(" : ");
            if (sepIdx >= 0) {
                refKey     = inner.substring(0, sepIdx).strip();
                defaultVal = inner.substring(sepIdx + 3);
            } else {
                refKey = inner.strip();
            }

            // Strip optional surrounding quotes from key (e.g. ${"Nome Completo"})
            if (refKey.startsWith("\"") && refKey.endsWith("\"") && refKey.length() >= 2) {
                refKey = refKey.substring(1, refKey.length() - 1);
            }

            String replacement;

            if (raw.containsKey(refKey)) {
                replacement = resolveKey(refKey, raw, cache, stack);
                if ((replacement == null || replacement.isBlank()) && defaultVal != null) {
                    replacement = defaultVal;
                }
            } else if (defaultVal != null) {
                replacement = defaultVal;
            } else {
                throw new XPropResolutionException(
                        "Undefined key in placeholder: '${" + refKey + "}'");
            }

            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }

        m.appendTail(sb);
        return sb.toString();
    }
}
