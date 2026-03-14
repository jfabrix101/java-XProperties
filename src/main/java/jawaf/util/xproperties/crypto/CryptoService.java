package jawaf.util.xproperties.crypto;

import jawaf.util.xproperties.exception.XPropCryptoException;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.Base64;

/**
 * Handles encryption and decryption of individual string values.
 *
 * <h3>Scheme</h3>
 * Hybrid encryption: each value is encrypted with a fresh AES-256-GCM key,
 * and that key is itself encrypted with the RSA public key. This allows
 * arbitrarily long values and avoids the block-size limits of raw RSA.
 *
 * <h3>Blob format (Base64-encoded)</h3>
 * {@code ENC:RSA-AES256GCM:<base64(rsa_encrypted_aes_key)>:<base64(iv + aes_ciphertext)>}
 *
 * <h3>Usage</h3>
 * <pre>{@code
 * // Encrypt
 * PublicKey pub = CryptoService.loadPublicKey(Path.of("app.pub"));
 * String blob = CryptoService.encrypt("secret-value", pub);
 *
 * // Decrypt
 * PrivateKey priv = CryptoService.loadPrivateKey(Path.of("app.priv"));
 * String plain = CryptoService.decrypt(blob, priv);
 * }</pre>
 */
public final class CryptoService {

    public static final String BLOB_PREFIX  = "ENC:RSA-AES256GCM:";
    private static final String RSA_ALGO    = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding";
    private static final String AES_ALGO    = "AES/GCM/NoPadding";
    private static final int    GCM_IV_LEN  = 12;   // bytes
    private static final int    GCM_TAG_LEN = 128;  // bits

    private CryptoService() {}

    // -------------------------------------------------------------------------
    // Encrypt / decrypt
    // -------------------------------------------------------------------------

    /**
     * Encrypts {@code plaintext} with {@code publicKey} and returns the blob string.
     *
     * @throws XPropCryptoException on any JCA failure
     */
    public static String encrypt(String plaintext, PublicKey publicKey) {
        try {
            // 1. Generate a fresh AES-256 key
            KeyGenerator kg = KeyGenerator.getInstance("AES");
            kg.init(256, new SecureRandom());
            SecretKey aesKey = kg.generateKey();

            // 2. Encrypt the AES key with RSA-OAEP
            Cipher rsaCipher = Cipher.getInstance(RSA_ALGO);
            rsaCipher.init(Cipher.ENCRYPT_MODE, publicKey);
            byte[] encryptedAesKey = rsaCipher.doFinal(aesKey.getEncoded());

            // 3. Encrypt the value with AES-256-GCM
            byte[] iv = new byte[GCM_IV_LEN];
            new SecureRandom().nextBytes(iv);
            Cipher aesCipher = Cipher.getInstance(AES_ALGO);
            aesCipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LEN, iv));
            byte[] ciphertext = aesCipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            // 4. Prepend IV to ciphertext and encode everything
            byte[] ivAndCipher = ByteBuffer.allocate(iv.length + ciphertext.length)
                    .put(iv).put(ciphertext).array();

            Base64.Encoder b64 = Base64.getEncoder();
            return BLOB_PREFIX
                    + b64.encodeToString(encryptedAesKey)
                    + ":"
                    + b64.encodeToString(ivAndCipher);

        } catch (GeneralSecurityException e) {
            throw new XPropCryptoException("Encryption failed", e);
        }
    }

    /**
     * Decrypts a blob string produced by {@link #encrypt}.
     *
     * @throws XPropCryptoException if the blob is malformed or decryption fails
     */
    public static String decrypt(String blob, PrivateKey privateKey) {
        if (!blob.startsWith(BLOB_PREFIX)) {
            throw new XPropCryptoException(
                    "Value is not an encrypted blob (expected prefix '" + BLOB_PREFIX + "'): " + blob);
        }

        String[] parts = blob.substring(BLOB_PREFIX.length()).split(":", 2);
        if (parts.length != 2) {
            throw new XPropCryptoException("Malformed encrypted blob: " + blob);
        }

        try {
            Base64.Decoder b64 = Base64.getDecoder();
            byte[] encryptedAesKey = b64.decode(parts[0]);
            byte[] ivAndCipher     = b64.decode(parts[1]);

            // 1. Decrypt the AES key with RSA
            Cipher rsaCipher = Cipher.getInstance(RSA_ALGO);
            rsaCipher.init(Cipher.DECRYPT_MODE, privateKey);
            byte[] aesKeyBytes = rsaCipher.doFinal(encryptedAesKey);
            SecretKey aesKey   = new SecretKeySpec(aesKeyBytes, "AES");

            // 2. Split IV and ciphertext
            byte[] iv         = java.util.Arrays.copyOfRange(ivAndCipher, 0, GCM_IV_LEN);
            byte[] ciphertext = java.util.Arrays.copyOfRange(ivAndCipher, GCM_IV_LEN, ivAndCipher.length);

            // 3. Decrypt value with AES-256-GCM
            Cipher aesCipher = Cipher.getInstance(AES_ALGO);
            aesCipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(GCM_TAG_LEN, iv));
            byte[] plain = aesCipher.doFinal(ciphertext);

            return new String(plain, java.nio.charset.StandardCharsets.UTF_8);

        } catch (GeneralSecurityException e) {
            throw new XPropCryptoException("Decryption failed", e);
        }
    }

    /** Returns true if the given string looks like an encrypted blob. */
    public static boolean isEncrypted(String value) {
        return value != null && value.startsWith(BLOB_PREFIX);
    }
}
