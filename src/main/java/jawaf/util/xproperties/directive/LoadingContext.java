package jawaf.util.xproperties.directive;

import java.security.PrivateKey;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Mutable context passed to every {@link Directive} during the loading
 * of a single {@code .xprop} file.
 *
 * <p>Directives read from and write to this context to share state —
 * for example, {@code SecretKeyDirective} stores the resolved private key
 * here so that {@code ImportDirective} can use it to decrypt encrypted files.
 *
 * <p>The context also tracks the current {@code keyPrefix} set by
 * {@code @keyPrefix} directives. Any key added via {@link #put} or
 * {@link #putAll} will have the active prefix prepended automatically.
 */
public final class LoadingContext {

    /** Accumulated raw (un-resolved) key-value pairs. Last write wins. */
    private final Map<String, String> rawEntries = new LinkedHashMap<>();

    /** Private key loaded by {@code @secretKey}, used by {@code @import(encrypted="true")}. */
    private PrivateKey privateKey;

    /**
     * Active key prefix set by {@code @keyPrefix}.
     * Empty string means no prefix. Never null.
     */
    private String keyPrefix = "";

    // -------------------------------------------------------------------------
    // Raw entries
    // -------------------------------------------------------------------------

    /**
     * Adds or overwrites a single key, prepending the active
     * {@link #keyPrefix} if one is set.
     */
    public void put(String key, String value) {
        rawEntries.put(applyPrefix(key), value);
    }

    /**
     * Merges all entries from {@code other}, applying both the given
     * {@code importPrefix} and the active {@link #keyPrefix} to each key.
     * The active keyPrefix is applied first, then the importPrefix.
     */
    public void putAll(Map<String, String> other, String importPrefix) {
        String imp = (importPrefix == null) ? "" : importPrefix;
        other.forEach((k, v) -> rawEntries.put(imp + applyPrefix(k), v));
    }

    /** Returns a copy of the current raw entries map. */
    public Map<String, String> getRawEntries() {
        return new LinkedHashMap<>(rawEntries);
    }

    // -------------------------------------------------------------------------
    // Key prefix
    // -------------------------------------------------------------------------

    /**
     * Sets the active key prefix. Pass an empty string to clear it.
     * A non-empty prefix will have {@code "."} appended automatically
     * if not already present, so {@code "db"} and {@code "db."} are equivalent.
     */
    public void setKeyPrefix(String prefix) {
        if (prefix == null || prefix.isBlank()) {
            this.keyPrefix = "";
        } else {
            this.keyPrefix = prefix.endsWith(".") ? prefix : prefix + ".";
        }
    }

    /** Returns the active key prefix (may be empty, never null). */
    public String getKeyPrefix() {
        return keyPrefix;
    }

    // -------------------------------------------------------------------------
    // Secret key
    // -------------------------------------------------------------------------

    public void setPrivateKey(PrivateKey key) {
        this.privateKey = key;
    }

    /** May return {@code null} if no {@code @secretKey} directive has run yet. */
    public PrivateKey getPrivateKey() {
        return privateKey;
    }

    public boolean hasPrivateKey() {
        return privateKey != null;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private String applyPrefix(String key) {
        return keyPrefix.isEmpty() ? key : keyPrefix + key;
    }
}
