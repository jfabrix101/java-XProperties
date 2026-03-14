package jawaf.util.xproperties;

import jawaf.util.xproperties.exception.XPropParseException;
import jawaf.util.xproperties.parser.DirectiveParser;
import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DirectiveParserTest {

    @Test void simpleDirectiveNoParams() {
        DirectiveCall c = DirectiveParser.parse("@env", 1);
        assertEquals("env", c.name());
        assertTrue(c.params().isEmpty());
    }

    @Test void directiveWithParams() {
        DirectiveCall c = DirectiveParser.parse("@import(file=\"db.xprop\", prefix=\"db.\")", 1);
        assertEquals("import",   c.name());
        assertEquals("db.xprop", c.params().get("file"));
        assertEquals("db.",      c.params().get("prefix"));
    }

    @Test void emptyParens() {
        DirectiveCall c = DirectiveParser.parse("@env()", 1);
        assertEquals("env", c.name());
        assertTrue(c.params().isEmpty());
    }

    @Test void requirePresent() {
        DirectiveCall c = DirectiveParser.parse("@import(file=\"x.xprop\")", 1);
        assertEquals("x.xprop", c.require("file"));
    }

    @Test void requireMissingThrows() {
        DirectiveCall c = DirectiveParser.parse("@import(file=\"x.xprop\")", 1);
        assertThrows(XPropParseException.class, () -> c.require("prefix"));
    }

    @Test void optionalWithDefault() {
        DirectiveCall c = DirectiveParser.parse("@import(file=\"x.xprop\")", 1);
        assertEquals("none", c.optional("prefix", "none"));
    }

    @Test void missingClosingParenThrows() {
        assertThrows(XPropParseException.class,
                () -> DirectiveParser.parse("@import(file=\"x.xprop\"", 1));
    }

    @Test void emptyNameThrows() {
        assertThrows(XPropParseException.class,
                () -> DirectiveParser.parse("@(file=\"x\")", 1));
    }

    @Test void isMethod() {
        DirectiveCall c = DirectiveParser.parse("@secretKey(env=\"KEY\")", 1);
        assertTrue(c.is("secretKey"));
        assertFalse(c.is("import"));
    }
}
