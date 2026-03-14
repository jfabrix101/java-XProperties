package jawaf.util.xproperties;

import jawaf.util.xproperties.crypto.CryptoService;
import jawaf.util.xproperties.crypto.KeyPairManager;
import jawaf.util.xproperties.exception.XPropCryptoException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;

import static org.junit.jupiter.api.Assertions.*;

class CryptoServiceTest {

    private static PublicKey  pub;
    private static PrivateKey priv;

    @BeforeAll static void generateKeys() throws Exception {
        KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
        kpg.initialize(2048);
        KeyPair kp = kpg.generateKeyPair();
        pub  = kp.getPublic();
        priv = kp.getPrivate();
    }

    @Test void encryptDecryptRoundtrip() {
        String plain = "super-secret-password";
        String blob  = CryptoService.encrypt(plain, pub);
        assertEquals(plain, CryptoService.decrypt(blob, priv));
    }

    @Test void encryptedBlobHasPrefix() {
        String blob = CryptoService.encrypt("hello", pub);
        assertTrue(blob.startsWith(CryptoService.BLOB_PREFIX));
    }

    @Test void isEncryptedReturnsTrueForBlob() {
        String blob = CryptoService.encrypt("hello", pub);
        assertTrue(CryptoService.isEncrypted(blob));
    }

    @Test void isEncryptedReturnsFalseForPlain() {
        assertFalse(CryptoService.isEncrypted("plain-text"));
        assertFalse(CryptoService.isEncrypted(null));
    }

    @Test void differentEncryptionsProduceDifferentBlobs() {
        // Each call uses a fresh AES key + IV
        String b1 = CryptoService.encrypt("same", pub);
        String b2 = CryptoService.encrypt("same", pub);
        assertNotEquals(b1, b2);
    }

    @Test void malformedBlobThrows() {
        assertThrows(XPropCryptoException.class,
                () -> CryptoService.decrypt("not-a-blob", priv));
    }

    @Test void longValueRoundtrip() {
        String long_value = "x".repeat(10_000);
        String blob = CryptoService.encrypt(long_value, pub);
        assertEquals(long_value, CryptoService.decrypt(blob, priv));
    }

    @Test void unicodeValueRoundtrip() {
        String unicode = "Ciao \uD83D\uDE00 — tëst vàlüé";
        String blob = CryptoService.encrypt(unicode, pub);
        assertEquals(unicode, CryptoService.decrypt(blob, priv));
    }

    @Test void keyPairManagerRoundtrip(@TempDir Path tmp) {
        Path base = tmp.resolve("testkey");
        KeyPairManager.generate(base, 2048, false);

        PublicKey  loadedPub  = KeyPairManager.loadPublicKey(base.resolveSibling("testkey.pub"));
        PrivateKey loadedPriv = KeyPairManager.loadPrivateKey(base.resolveSibling("testkey.priv"));

        String plain = "roundtrip-via-file";
        String blob  = CryptoService.encrypt(plain, loadedPub);
        assertEquals(plain, CryptoService.decrypt(blob, loadedPriv));
    }

    @Test void generateSkipsWhenFilesExist(@TempDir Path tmp) {
        Path base = tmp.resolve("key");
        boolean first  = KeyPairManager.generate(base, 2048, false);
        boolean second = KeyPairManager.generate(base, 2048, false);
        assertTrue(first);
        assertFalse(second);   // skipped — files already exist
    }

    @Test void generateOverwritesWhenFlagSet(@TempDir Path tmp) {
        Path base = tmp.resolve("key");
        KeyPairManager.generate(base, 2048, false);
        boolean result = KeyPairManager.generate(base, 2048, true);
        assertTrue(result);
    }
}
