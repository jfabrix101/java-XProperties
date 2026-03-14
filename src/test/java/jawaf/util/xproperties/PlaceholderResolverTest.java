package jawaf.util.xproperties;

import jawaf.util.xproperties.exception.XPropResolutionException;
import jawaf.util.xproperties.parser.PlaceholderResolver;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PlaceholderResolverTest {

    private Map<String, String> resolve(Map<String, String> raw) {
        return PlaceholderResolver.resolveAll(new LinkedHashMap<>(raw));
    }

    @Test void noPlaceholders() {
        assertEquals("localhost", resolve(Map.of("host", "localhost")).get("host"));
    }

    @Test void simplePlaceholder() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("host", "localhost");
        raw.put("url",  "${host}:5432");
        assertEquals("localhost:5432", resolve(raw).get("url"));
    }

    @Test void chainedPlaceholders() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("a", "x");
        raw.put("b", "${a}y");
        raw.put("c", "${b}z");
        assertEquals("xyz", resolve(raw).get("c"));
    }

    @Test void multiplePlaceholdersInValue() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("host", "db.host");
        raw.put("port", "5432");
        raw.put("name", "mydb");
        raw.put("url",  "jdbc:postgresql://${host}:${port}/${name}");
        assertEquals("jdbc:postgresql://db.host:5432/mydb", resolve(raw).get("url"));
    }

    @Test void defaultValueUsedWhenAbsent() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("timeout", "${custom.timeout : 30}");
        assertEquals("30", resolve(raw).get("timeout"));
    }

    @Test void defaultValueNotUsedWhenPresent() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("custom.timeout", "60");
        raw.put("timeout", "${custom.timeout : 30}");
        assertEquals("60", resolve(raw).get("timeout"));
    }

    @Test void defaultUsedWhenValueBlank() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("val",    "");
        raw.put("result", "${val : fallback}");
        assertEquals("fallback", resolve(raw).get("result"));
    }

    @Test void keyWithSpacesInPlaceholder() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("Nome Completo", "Mario Rossi");
        raw.put("saluto", "Ciao ${Nome Completo}!");
        assertEquals("Ciao Mario Rossi!", resolve(raw).get("saluto"));
    }

    @Test void directCycleThrows() {
        assertThrows(XPropResolutionException.class,
                () -> resolve(Map.of("a", "${a}")));
    }

    @Test void indirectCycleThrows() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("a", "${b}");
        raw.put("b", "${a}");
        assertThrows(XPropResolutionException.class, () -> resolve(raw));
    }

    @Test void unknownKeyThrows() {
        assertThrows(XPropResolutionException.class,
                () -> resolve(Map.of("url", "${missing}")));
    }

    @Test void lastDefinitionWins() {
        var raw = new LinkedHashMap<String, String>();
        raw.put("a", "first");
        raw.put("b", "${a}-ok");
        raw.put("a", "second");
        var result = resolve(raw);
        assertEquals("second",    result.get("a"));
        assertEquals("second-ok", result.get("b"));
    }
}
