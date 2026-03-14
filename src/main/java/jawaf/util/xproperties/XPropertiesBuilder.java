package jawaf.util.xproperties;

import jawaf.util.xproperties.parser.XPropertiesParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Fluent builder and primary entry point for loading XProperties files.
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // Simplest form
 * XProperties cfg = XProperties.load(Path.of("app.xprop"));
 * XProperties cfg = XProperties.load(new File("app.xprop"));
 *
 * // With explicit builder
 * XProperties cfg = XPropertiesBuilder.builder()
 *         .parse(Path.of("app.xprop"));
 *
 * // Force a specific charset
 * XProperties cfg = XPropertiesBuilder.builder()
 *         .charset(StandardCharsets.ISO_8859_1)
 *         .parse(Path.of("legacy.properties"));
 *
 * // From classpath resource
 * XProperties cfg = XPropertiesBuilder.builder()
 *         .parse(MyClass.class.getResourceAsStream("/app.xprop"));
 *
 * // From string (useful for tests)
 * XProperties cfg = XPropertiesBuilder.builder()
 *         .parseString("host = localhost\nport = 5432\n");
 * }</pre>
 */
public final class XPropertiesBuilder {

    private java.nio.charset.Charset charset = null;  // null = auto-detect

    private XPropertiesBuilder() {}

    /** Returns a new builder with default settings. */
    public static XPropertiesBuilder builder() {
        return new XPropertiesBuilder();
    }

    /**
     * Forces a specific charset when reading files or streams.
     * By default the parser tries UTF-8 first and falls back to ISO-8859-1
     * automatically if the file is not valid UTF-8.
     *
     * <pre>{@code
     * XProperties cfg = XPropertiesBuilder.builder()
     *         .charset(StandardCharsets.ISO_8859_1)
     *         .parse(Path.of("legacy.properties"));
     * }</pre>
     */
    public XPropertiesBuilder charset(java.nio.charset.Charset charset) {
        this.charset = Objects.requireNonNull(charset, "charset must not be null");
        return this;
    }

    // -------------------------------------------------------------------------
    // Parse methods
    // -------------------------------------------------------------------------

    /**
     * Parses the given {@code .xprop} file.
     * Charset is auto-detected (UTF-8 with ISO-8859-1 fallback) unless
     * overridden via {@link #charset(java.nio.charset.Charset)}.
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse errors
     * @throws IOException if the file cannot be read
     */
    public XProperties parse(Path path) throws IOException {
        XPropertiesParser parser = new XPropertiesParser();
        return new XProperties(charset != null
                ? parser.parse(path, charset)
                : parser.parse(path));
    }

    /**
     * Parses the given {@link java.io.File}.
     * Equivalent to {@link #parse(Path) parse(file.toPath())}.
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse errors
     * @throws IOException if the file cannot be read
     */
    public XProperties parse(java.io.File file) throws IOException {
        return parse(file.toPath());
    }

    /**
     * Parses from an {@link InputStream} (e.g. classpath resource).
     * Charset defaults to UTF-8 unless overridden via {@link #charset}.
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse errors
     * @throws IOException if the stream cannot be read
     */
    public XProperties parse(InputStream stream) throws IOException {
        XPropertiesParser parser = new XPropertiesParser();
        java.nio.charset.Charset cs = charset != null ? charset : StandardCharsets.UTF_8;
        return new XProperties(parser.parse(stream, cs));
    }

    /**
     * Parses a raw multi-line string.
     * Useful for tests and embedded configuration.
     *
     * @throws jawaf.util.xproperties.exception.XPropException on parse errors
     */
    public XProperties parseString(String source) {
        return new XProperties(new XPropertiesParser().parseString(source));
    }
}
