package jawaf.util.xproperties;

import jawaf.util.xproperties.exception.XPropParseException;
import jawaf.util.xproperties.model.Token;
import jawaf.util.xproperties.parser.Lexer;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LexerTest {

    @Test void simpleEntry() {
        var t = Lexer.tokenise(List.of("host = localhost")).get(0);
        assertEquals(Token.Type.ENTRY, t.type());
        assertEquals("host",      t.key());
        assertEquals("localhost", t.rawValue());
    }

    @Test void quotedKey() {
        var t = Lexer.tokenise(List.of("\"Nome Completo\" = Mario Rossi")).get(0);
        assertEquals("Nome Completo", t.key());
        assertEquals("Mario Rossi",   t.rawValue());
    }

    @Test void quotedValue() {
        var t = Lexer.tokenise(List.of("link = \"http://x.com?a=b\"")).get(0);
        assertEquals("http://x.com?a=b", t.rawValue());
    }

    @Test void unquotedValueWithSpaces() {
        var t = Lexer.tokenise(List.of("addr = Via Roma 12, Milano")).get(0);
        assertEquals("Via Roma 12, Milano", t.rawValue());
    }

    @Test void fullLineComment() {
        var t = Lexer.tokenise(List.of("# this is a comment")).get(0);
        assertEquals(Token.Type.COMMENT, t.type());
        assertEquals("this is a comment", t.rawValue());
    }

    @Test void fullLineCommentWithLeadingSpaces() {
        var t = Lexer.tokenise(List.of("   # indented comment")).get(0);
        assertEquals(Token.Type.COMMENT, t.type());
    }

    @Test void inlineComment() {
        var t = Lexer.tokenise(List.of("port = 5432 # db port")).get(0);
        assertEquals("5432", t.rawValue());
    }

    @Test void hashInsideValueNotAComment() {
        // no space before # → not a comment
        var t = Lexer.tokenise(List.of("color = #FF0000")).get(0);
        assertEquals("#FF0000", t.rawValue());
    }

    @Test void hashInsideQuotedValueNotAComment() {
        var t = Lexer.tokenise(List.of("msg = \"hello # world\"")).get(0);
        assertEquals("hello # world", t.rawValue());
    }

    @Test void urlNotTruncated() {
        var t = Lexer.tokenise(List.of("url = jdbc:postgresql://localhost:5432/mydb")).get(0);
        assertEquals("jdbc:postgresql://localhost:5432/mydb", t.rawValue());
    }

    @Test void inlineCommentAfterUrl() {
        var t = Lexer.tokenise(List.of("url = jdbc:postgresql://localhost:5432/mydb # comment")).get(0);
        assertEquals("jdbc:postgresql://localhost:5432/mydb", t.rawValue());
    }

    @Test void multiLineContinuation() {
        var t = Lexer.tokenise(List.of("msg = hello \\", "      world")).get(0);
        assertEquals("hello world", t.rawValue());
    }

    @Test void directive() {
        var t = Lexer.tokenise(List.of("@import(file=\"x.xprop\")")).get(0);
        assertEquals(Token.Type.DIRECTIVE, t.type());
    }

    @Test void blank() {
        var t = Lexer.tokenise(List.of("")).get(0);
        assertEquals(Token.Type.BLANK, t.type());
    }

    @Test void emptyKeyThrows() {
        assertThrows(XPropParseException.class, () -> Lexer.tokenise(List.of(" = value")));
    }

    @Test void lineNumberInException() {
        var ex = assertThrows(XPropParseException.class,
                () -> Lexer.tokenise(List.of("ok = 1", "bad line")));
        assertEquals(2, ex.getLine());
    }

    @Test void noBlockComments() {
        // /* ... */ is not a comment — treated as a parse error (no = sign)
        assertThrows(XPropParseException.class,
                () -> Lexer.tokenise(List.of("/* this is not supported */")));
    }
}
