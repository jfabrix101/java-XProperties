package jawaf.util.xproperties.crypto;

import jawaf.util.xproperties.exception.XPropCryptoException;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.*;
import java.util.Base64;

/**
 * Generates RSA key pairs and loads public/private keys from PEM files.
 *
 * <h3>File format</h3>
 * Keys are written as standard PEM files:
 * <ul>
 *   <li>{@code -----BEGIN PUBLIC KEY-----} (X.509 / SubjectPublicKeyInfo)</li>
 *   <li>{@code -----BEGIN PRIVATE KEY-----} (PKCS#8)</li>
 * </ul>
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // Generate and save
 * KeyPairManager.generate(Path.of("./keys/app"), 4096, false);
 * // → ./keys/app.pub  (public key PEM)
 * // → ./keys/app.priv (private key PEM)
 *
 * // Load
 * PublicKey  pub  = KeyPairManager.loadPublicKey(Path.of("./keys/app.pub"));
 * PrivateKey priv = KeyPairManager.loadPrivateKey(Path.of("./keys/app.priv"));
 * }</pre>
 */
public final class KeyPairManager {

    private static final String PUB_HEADER  = "-----BEGIN PUBLIC KEY-----";
    private static final String PUB_FOOTER  = "-----END PUBLIC KEY-----";
    private static final String PRIV_HEADER = "-----BEGIN PRIVATE KEY-----";
    private static final String PRIV_FOOTER = "-----END PRIVATE KEY-----";

    private KeyPairManager() {}

    // -------------------------------------------------------------------------
    // Generation
    // -------------------------------------------------------------------------

    /**
     * Generates an RSA key pair and writes {@code basePath.pub} and
     * {@code basePath.priv}.
     *
     * @param basePath  path without extension (e.g. {@code Path.of("./keys/app")})
     * @param keySize   RSA key size in bits (e.g. 2048, 4096)
     * @param overwrite if {@code false} and either file exists, the method
     *                  returns without writing anything
     * @return {@code true} if keys were generated, {@code false} if skipped
     * @throws XPropCryptoException on JCA or I/O failure
     */
    public static boolean generate(Path basePath, int keySize, boolean overwrite) {
        Path pubPath  = appendExtension(basePath, ".pub");
        Path privPath = appendExtension(basePath, ".priv");

        if (!overwrite && (Files.exists(pubPath) || Files.exists(privPath))) {
            return false;   // idempotent — skip silently
        }

        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(keySize, new SecureRandom());
            KeyPair kp = kpg.generateKeyPair();

            // Ensure parent directory exists
            Path parent = basePath.getParent();
            if (parent != null) Files.createDirectories(parent);

            writePem(pubPath,  PUB_HEADER,  PUB_FOOTER,  kp.getPublic().getEncoded());
            writePem(privPath, PRIV_HEADER, PRIV_FOOTER, kp.getPrivate().getEncoded());

            return true;

        } catch (GeneralSecurityException | IOException e) {
            throw new XPropCryptoException(
                    "Failed to generate RSA key pair at '" + basePath + "'", e);
        }
    }

    // -------------------------------------------------------------------------
    // Loading
    // -------------------------------------------------------------------------

    /**
     * Loads an RSA public key from a PEM file.
     *
     * @throws XPropCryptoException if the file cannot be read or parsed
     */
    public static PublicKey loadPublicKey(Path pemFile) {
        try {
            byte[] der = readDer(pemFile, PUB_HEADER, PUB_FOOTER);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePublic(new X509EncodedKeySpec(der));
        } catch (GeneralSecurityException | IOException e) {
            throw new XPropCryptoException(
                    "Failed to load public key from '" + pemFile + "'", e);
        }
    }

    /**
     * Loads an RSA private key from a PEM file.
     *
     * @throws XPropCryptoException if the file cannot be read or parsed
     */
    public static PrivateKey loadPrivateKey(Path pemFile) {
        try {
            byte[] der = readDer(pemFile, PRIV_HEADER, PRIV_FOOTER);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException | IOException e) {
            throw new XPropCryptoException(
                    "Failed to load private key from '" + pemFile + "'", e);
        }
    }

    /**
     * Loads an RSA private key from a Base64-encoded string
     * (e.g. stored in an environment variable).
     *
     * @throws XPropCryptoException if the string cannot be parsed
     */
    public static PrivateKey loadPrivateKeyFromBase64(String base64) {
        try {
            byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            KeyFactory kf = KeyFactory.getInstance("RSA");
            return kf.generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (GeneralSecurityException e) {
            throw new XPropCryptoException("Failed to parse private key from Base64 string", e);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static void writePem(Path path, String header, String footer, byte[] der)
            throws IOException {
        String b64 = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(der);
        String pem = header + "\n" + b64 + "\n" + footer + "\n";
        Files.writeString(path, pem, StandardCharsets.US_ASCII);
    }

    private static byte[] readDer(Path path, String header, String footer)
            throws IOException {
        String pem = Files.readString(path, StandardCharsets.US_ASCII);
        String b64 = pem
                .replace(header, "")
                .replace(footer, "")
                .replaceAll("\\s", "");
        return Base64.getDecoder().decode(b64);
    }

    private static Path appendExtension(Path base, String ext) {
        return base.resolveSibling(base.getFileName().toString() + ext);
    }
}
