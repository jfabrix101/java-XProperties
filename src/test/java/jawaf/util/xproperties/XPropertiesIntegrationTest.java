package jawaf.util.xproperties;

import jawaf.util.xproperties.crypto.KeyPairManager;
import jawaf.util.xproperties.exception.XPropResolutionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class XPropertiesIntegrationTest {

    private static XProperties parse(String source) {
        return XProperties.of(source);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Basic parsing
    // ─────────────────────────────────────────────────────────────────────────

    @Test void simpleEntry() {
        assertEquals("localhost", parse("host = localhost").get("host"));
    }

    @Test void multipleEntries() {
        var cfg = parse("host = localhost\nport = 5432\nname = mydb");
        assertEquals("localhost", cfg.get("host"));
        assertEquals("5432",      cfg.get("port"));
        assertEquals("mydb",      cfg.get("name"));
    }

    @Test void commentsIgnored() {
        var cfg = parse("# comment\nhost = localhost\n# another comment\nport = 5432");
        assertEquals(2, cfg.size());
    }

    @Test void inlineCommentIgnored() {
        assertEquals("5432", parse("port = 5432 # db port").get("port"));
    }

    @Test void quotedKeyParsed() {
        assertEquals("Mario Rossi", parse("\"Nome Completo\" = Mario Rossi").get("Nome Completo"));
    }

    @Test void quotedValueWithEquals() {
        assertEquals("SELECT * FROM t WHERE id=1",
                parse("q = \"SELECT * FROM t WHERE id=1\"").get("q"));
    }

    @Test void unquotedValueWithSpaces() {
        assertEquals("Via Roma 12, Milano",
                parse("addr = Via Roma 12, Milano").get("addr"));
    }

    @Test void multiLineContinuation() {
        assertEquals("hello world",
                parse("msg = hello \\\n      world").get("msg"));
    }

    @Test void lastDefinitionWins() {
        assertEquals("second", parse("host = first\nhost = second").get("host"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Placeholders
    // ─────────────────────────────────────────────────────────────────────────

    @Test void simplePlaceholder() {
        var cfg = parse("host = localhost\nurl = ${host}:5432");
        assertEquals("localhost:5432", cfg.get("url"));
    }

    @Test void chainedPlaceholders() {
        var cfg = parse("a = x\nb = ${a}y\nc = ${b}z");
        assertEquals("xyz", cfg.get("c"));
    }

    @Test void compositeUrl() {
        var cfg = parse("""
                host = db.host
                port = 5432
                name = mydb
                url  = jdbc:postgresql://${host}:${port}/${name}
                """);
        assertEquals("jdbc:postgresql://db.host:5432/mydb", cfg.get("url"));
    }

    @Test void defaultValueApplied() {
        var cfg = parse("timeout = ${custom.timeout : 30}");
        assertEquals("30", cfg.get("timeout"));
    }

    @Test void defaultNotAppliedWhenKeyPresent() {
        var cfg = parse("custom.timeout = 60\ntimeout = ${custom.timeout : 30}");
        assertEquals("60", cfg.get("timeout"));
    }

    @Test void placeholderWithSpacedKey() {
        var cfg = parse("\"Nome Completo\" = Mario\nsaluto = Ciao ${Nome Completo}!");
        assertEquals("Ciao Mario!", cfg.get("saluto"));
    }

    @Test void cycleDetected() {
        assertThrows(XPropResolutionException.class,
                () -> parse("a = ${b}\nb = ${a}"));
    }

    @Test void missingKeyThrows() {
        assertThrows(XPropResolutionException.class,
                () -> parse("url = ${missing}"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Typed getters
    // ─────────────────────────────────────────────────────────────────────────

    @Test void getInt()    { assertEquals(5432, parse("port = 5432").getInt("port")); }
    @Test void getLong()   { assertEquals(99L,  parse("x = 99").getLong("x")); }
    @Test void getDouble() { assertEquals(3.14, parse("pi = 3.14").getDouble("pi"), 1e-9); }

    @Test void getBooleanVariants() {
        var cfg = parse("a=true\nb=yes\nc=1\nd=false\ne=no\nf=0");
        assertTrue(cfg.getBoolean("a"));
        assertTrue(cfg.getBoolean("b"));
        assertTrue(cfg.getBoolean("c"));
        assertFalse(cfg.getBoolean("d"));
        assertFalse(cfg.getBoolean("e"));
        assertFalse(cfg.getBoolean("f"));
    }

    @Test void getWithDefault()    { assertEquals("8080", parse("x=1").get("port", "8080")); }
    @Test void getMissingThrows()  { assertThrows(NoSuchElementException.class, () -> parse("x=1").get("missing")); }
    @Test void getIntInvalidThrows() {
        assertThrows(IllegalArgumentException.class, () -> parse("port=abc").getInt("port"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Subset
    // ─────────────────────────────────────────────────────────────────────────

    @Test void subset() {
        var cfg = parse("db.host=localhost\ndb.port=5432\napp.name=myapp");
        var db  = cfg.subset("db.");
        assertEquals("localhost", db.get("host"));
        assertEquals("5432",      db.get("port"));
        assertFalse(db.contains("app.name"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // @env directive
    // ─────────────────────────────────────────────────────────────────────────

    @Test void envDirectiveImportsVariable() {
        var cfg = XPropertiesBuilder.builder()
                .parseString("@env(prefix=\"env.\", vars=\"PATH\")");
        assertTrue(cfg.contains("env.PATH"));
        assertFalse(cfg.get("env.PATH").isBlank());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // @import file
    // ─────────────────────────────────────────────────────────────────────────

    @Test void importFile(@TempDir Path tmp) throws Exception {
        Path child = tmp.resolve("db.xprop");
        Files.writeString(child, "host = dbhost\nport = 5432\n");

        var cfg = XProperties.of("@import(file=\"" + child + "\", prefix=\"db.\")");
        assertEquals("dbhost", cfg.get("db.host"));
        assertEquals("5432",   cfg.get("db.port"));
    }

    @Test void importFileFallbackIgnore(@TempDir Path tmp) {
        var cfg = XPropertiesBuilder.builder()
                .parseString("@import(file=\"" + tmp.resolve("missing.xprop") + "\", fallback=\"ignore\")");
        assertEquals(0, cfg.size());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // @generateKeys + @encrypt + @secretKey + @import encrypted
    // ─────────────────────────────────────────────────────────────────────────

    @Test void encryptDecryptFullFlow(@TempDir Path tmp) throws Exception {
        Path plainFile = tmp.resolve("secrets.properties");
        Files.writeString(plainFile, "db.password = supersecret\napi.token = mytoken123\n");

        String xprop = String.join("\n",
                "@generateKeys(size=\"2048\", folder=\"" + tmp + "\", filePrefix=\"app\")",
                "@encrypt(file=\"" + plainFile + "\", keyFile=\"" + tmp.resolve("app.pub") + "\")",
                "@secretKey(file=\"" + tmp.resolve("app.priv") + "\")",
                "@import(file=\"" + tmp.resolve("secrets.xprop.enc") + "\", encrypted=\"true\")"
        );

        var cfg = XProperties.of(xprop);
        assertEquals("supersecret", cfg.get("db.password"));
        assertEquals("mytoken123",  cfg.get("api.token"));
        assertFalse(Files.exists(plainFile), "plain file should be deleted after @encrypt");
    }

    @Test void encryptIdempotent(@TempDir Path tmp) throws Exception {
        Path plain  = tmp.resolve("s.properties");
        Path pubKey = tmp.resolve("k.pub");
        Files.writeString(plain, "x = hello\n");
        KeyPairManager.generate(tmp.resolve("k"), 2048, false);

        String xprop = "@encrypt(file=\"" + plain + "\", keyFile=\"" + pubKey + "\")";

        XProperties.of(xprop);
        assertTrue(Files.exists(tmp.resolve("s.xprop.enc")));
        assertDoesNotThrow(() -> XProperties.of(xprop));
    }

    @Test void removeDirectiveWarnsOnMissing(@TempDir Path tmp) {
        assertDoesNotThrow(() ->
                XProperties.of("@remove(file=\"" + tmp.resolve("ghost.txt") + "\")"));
    }

    @Test void removeDirectiveDeletesFile(@TempDir Path tmp) throws Exception {
        Path f = tmp.resolve("todelete.txt");
        Files.writeString(f, "bye");
        XProperties.of("@remove(file=\"" + f + "\")");
        assertFalse(Files.exists(f));
    }

    @Test void generateKeysCreatesFiles(@TempDir Path tmp) {
        String folder = tmp.resolve("mykeys").toString();
        XProperties.of("@generateKeys(size=\"2048\", folder=\"" + folder + "\", filePrefix=\"app\")");
        assertTrue(Files.exists(tmp.resolve("mykeys/app.pub")));
        assertTrue(Files.exists(tmp.resolve("mykeys/app.priv")));
    }

    @Test void generateKeysCreatesFolderIfMissing(@TempDir Path tmp) {
        String folder = tmp.resolve("newdir/keys").toString();
        XProperties.of("@generateKeys(size=\"2048\", folder=\"" + folder + "\", filePrefix=\"test\")");
        assertTrue(Files.exists(tmp.resolve("newdir/keys/test.pub")));
        assertTrue(Files.exists(tmp.resolve("newdir/keys/test.priv")));
    }

    @Test void generateKeysSkipsWhenFilesExist(@TempDir Path tmp) throws Exception {
        String folder = tmp.toString();
        String xprop  = "@generateKeys(size=\"2048\", folder=\"" + folder + "\", filePrefix=\"app\")";
        XProperties.of(xprop);
        long pubModified = Files.getLastModifiedTime(tmp.resolve("app.pub")).toMillis();
        Thread.sleep(50);
        XProperties.of(xprop);
        assertEquals(pubModified, Files.getLastModifiedTime(tmp.resolve("app.pub")).toMillis());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // @keyPrefix
    // ─────────────────────────────────────────────────────────────────────────

    @Test void keyPrefixAppliedToFollowingEntries() {
        var cfg = parse("""
                @keyPrefix(value="db")
                host = localhost
                port = 5432
                """);
        assertEquals("localhost", cfg.get("db.host"));
        assertEquals("5432",      cfg.get("db.port"));
        assertFalse(cfg.contains("host"));
    }

    @Test void keyPrefixWithTrailingDotNormalised() {
        var cfg = parse("""
                @keyPrefix(value="app.")
                name = MyApp
                """);
        assertEquals("MyApp", cfg.get("app.name"));
    }

    @Test void keyPrefixClearedWithEmptyValue() {
        var cfg = parse("""
                @keyPrefix(value="db")
                host = localhost
                @keyPrefix(value="")
                app.name = MyApp
                """);
        assertEquals("localhost", cfg.get("db.host"));
        assertEquals("MyApp",     cfg.get("app.name"));
        assertFalse(cfg.contains("host"));
    }

    @Test void keyPrefixChangedMidFile() {
        var cfg = parse("""
                @keyPrefix(value="db")
                host = localhost
                @keyPrefix(value="cache")
                host = redis
                """);
        assertEquals("localhost", cfg.get("db.host"));
        assertEquals("redis",     cfg.get("cache.host"));
    }

    @Test void keyPrefixDoesNotAffectEntriesBeforeIt() {
        var cfg = parse("""
                host = bare
                @keyPrefix(value="db")
                host = prefixed
                """);
        assertEquals("bare",     cfg.get("host"));
        assertEquals("prefixed", cfg.get("db.host"));
    }

    @Test void keyPrefixWorksWithPlaceholders() {
        var cfg = parse("""
                base = localhost
                @keyPrefix(value="db")
                host = ${base}
                """);
        assertEquals("localhost", cfg.get("db.host"));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Charset handling
    // ─────────────────────────────────────────────────────────────────────────

    @Test void loadFromJavaIoFile(@TempDir Path tmp) throws Exception {
        java.io.File file = tmp.resolve("app.xprop").toFile();
        Files.writeString(file.toPath(), "host = localhost\nport = 5432\n");

        XProperties cfg = XProperties.load(file);
        assertEquals("localhost", cfg.get("host"));
        assertEquals(5432, cfg.getInt("port"));
    }

    @Test void builderParseFromJavaIoFile(@TempDir Path tmp) throws Exception {
        java.io.File file = tmp.resolve("app.xprop").toFile();
        Files.writeString(file.toPath(), "key = value\n");

        XProperties cfg = XPropertiesBuilder.builder().parse(file);
        assertEquals("value", cfg.get("key"));
    }

    @Test void iso88591FileLoadedWithFallback(@TempDir Path tmp) throws Exception {
        Path file = tmp.resolve("latin.xprop");
        byte[] content = "nome = Citt\u00e0\nregione = Emilia Romagna\n"
                .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        Files.write(file, content);

        XProperties cfg = XProperties.load(file);
        assertEquals("Emilia Romagna", cfg.get("regione"));
    }

    @Test void explicitCharsetInBuilder(@TempDir Path tmp) throws Exception {
        Path file = tmp.resolve("latin.xprop");
        byte[] content = "city = Citt\u00e0\n"
                .getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
        Files.write(file, content);

        XProperties cfg = XPropertiesBuilder.builder()
                .charset(java.nio.charset.StandardCharsets.ISO_8859_1)
                .parse(file);
        assertEquals("Citt\u00e0", cfg.get("city"));
    }
}
