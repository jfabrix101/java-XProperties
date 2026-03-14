package jawaf.util.xproperties;

import java.util.*;

/**
 * Immutable snapshot of a fully-resolved XProperties configuration.
 *
 * <p>All values are stored as {@code String} internally. Typed getters
 * ({@link #getInt}, {@link #getBoolean}, etc.) parse on demand.
 *
 * <h3>Quick example</h3>
 * <pre>{@code
 * XProperties cfg = XProperties.load(Path.of("app.xprop"));
 *
 * String  host  = cfg.get("db.host");
 * int     port  = cfg.getInt("db.port");
 * boolean debug = cfg.getBoolean("app.debug");
 *
 * // Subset by prefix — strips the prefix from returned keys
 * XProperties db = cfg.subset("db.");
 * String h = db.get("host");   // same as cfg.get("db.host")
 * }</pre>
 */
public final class XProperties {

    private final Map<String, String> entries;

    /** Package-private — constructed by the builder / parser. */
    XProperties(Map<String, String> entries) {
        this.entries = Map.copyOf(entries);
    }

    // -------------------------------------------------------------------------
    // String access
    // -------------------------------------------------------------------------

    /**
     * Returns the resolved value for {@code key}.
     *
     * @throws NoSuchElementException if the key is not present
     */
    public String get(String key) {
        String v = entries.get(key);
        if (v == null) throw new NoSuchElementException("No value for key: '" + key + "'");
        return v;
    }

    /** Returns the value, or {@code defaultValue} if the key is absent. */
    public String get(String key, String defaultValue) {
        return entries.getOrDefault(key, defaultValue);
    }

    /** Returns an {@link Optional} wrapping the value, or empty if absent. */
    public Optional<String> getOptional(String key) {
        return Optional.ofNullable(entries.get(key));
    }

    // -------------------------------------------------------------------------
    // Typed getters
    // -------------------------------------------------------------------------

    /**
     * Parses the value as an {@code int}.
     *
     * @throws NoSuchElementException   if the key is absent
     * @throws IllegalArgumentException if the value is not a valid integer
     */
    public int getInt(String key) {
        String v = get(key);
        try { return Integer.parseInt(v.strip()); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Key '" + key + "' is not a valid integer: '" + v + "'", e);
        }
    }

    /** Like {@link #getInt(String)} but returns {@code defaultValue} if absent. */
    public int getInt(String key, int defaultValue) {
        return getOptional(key).map(v -> {
            try { return Integer.parseInt(v.strip()); }
            catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Key '" + key + "' is not a valid integer: '" + v + "'", e);
            }
        }).orElse(defaultValue);
    }

    /**
     * Parses the value as a {@code long}.
     *
     * @throws NoSuchElementException   if the key is absent
     * @throws IllegalArgumentException if the value is not a valid long
     */
    public long getLong(String key) {
        String v = get(key);
        try { return Long.parseLong(v.strip()); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Key '" + key + "' is not a valid long: '" + v + "'", e);
        }
    }

    /**
     * Parses the value as a {@code double}.
     *
     * @throws NoSuchElementException   if the key is absent
     * @throws IllegalArgumentException if the value is not a valid double
     */
    public double getDouble(String key) {
        String v = get(key);
        try { return Double.parseDouble(v.strip()); }
        catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Key '" + key + "' is not a valid double: '" + v + "'", e);
        }
    }

    /**
     * Parses the value as a {@code boolean}.
     * Truthy (case-insensitive): {@code true}, {@code yes}, {@code 1}.
     * Everything else is {@code false}.
     *
     * @throws NoSuchElementException if the key is absent
     */
    public boolean getBoolean(String key) {
        String v = get(key).strip().toLowerCase(Locale.ROOT);
        return v.equals("true") || v.equals("yes") || v.equals("1");
    }

    /** Like {@link #getBoolean(String)} but returns {@code defaultValue} if absent. */
    public boolean getBoolean(String key, boolean defaultValue) {
        return getOptional(key)
                .map(v -> { String l = v.strip().toLowerCase(Locale.ROOT);
                            return l.equals("true") || l.equals("yes") || l.equals("1"); })
                .orElse(defaultValue);
    }

    // -------------------------------------------------------------------------
    // Structural
    // -------------------------------------------------------------------------

    /** Returns {@code true} if the key has a resolved value. */
    public boolean contains(String key) {
        return entries.containsKey(key);
    }

    /**
     * Returns a new {@code XProperties} containing only keys that start with
     * {@code prefix}, with the prefix stripped from each returned key.
     *
     * <pre>{@code
     * XProperties db = cfg.subset("db.");
     * db.get("host");  // → value of cfg.get("db.host")
     * }</pre>
     */
    public XProperties subset(String prefix) {
        Map<String, String> sub = new LinkedHashMap<>();
        entries.forEach((k, v) -> {
            if (k.startsWith(prefix))
                sub.put(k.substring(prefix.length()), v);
        });
        return new XProperties(sub);
    }

    /** Returns an unmodifiable view of all resolved entries. */
    public Map<String, String> asMap() { return entries; }

    /** Returns all keys in this configuration. */
    public Set<String> keySet() { return entries.keySet(); }

    /** Returns the number of resolved entries. */
    public int size() { return entries.size(); }

    // -------------------------------------------------------------------------
    // Factory shortcuts
    // -------------------------------------------------------------------------

    /**
     * Loads and returns an {@code XProperties} from the given file path.
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse or I/O error
     */
    public static XProperties load(java.nio.file.Path path) throws java.io.IOException {
        return XPropertiesBuilder.builder().parse(path);
    }

    /**
     * Loads and returns an {@code XProperties} from a {@link java.io.File}.
     *
     * <pre>{@code
     * XProperties cfg = XProperties.load(new File("./example.properties"));
     * }</pre>
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse or I/O error
     */
    public static XProperties load(java.io.File file) throws java.io.IOException {
        return XPropertiesBuilder.builder().parse(file);
    }

    /**
     * Parses an {@code XProperties} from a raw string.
     * Useful for testing and inline configuration.
     */
    public static XProperties of(String source) {
        return XPropertiesBuilder.builder().parseString(source);
    }

    // -------------------------------------------------------------------------
    // Object
    // -------------------------------------------------------------------------

    @Override public boolean equals(Object o) {
        return o instanceof XProperties other && entries.equals(other.entries);
    }
    @Override public int    hashCode() { return entries.hashCode(); }
    @Override public String toString() { return "XProperties" + entries; }
}
