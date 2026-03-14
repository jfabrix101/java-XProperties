package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.crypto.EncFileWriter;
import jawaf.util.xproperties.crypto.KeyPairManager;
import jawaf.util.xproperties.exception.XPropDirectiveException;
import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PublicKey;
import java.util.Map;

/**
 * Implements the {@code @encrypt} directive.
 *
 * <pre>{@code
 * @encrypt(file="secrets.properties", keyFile="./keys/app.pub", remove="true")
 * }</pre>
 *
 * <p>Reads {@code file}, encrypts all values with the RSA public key in
 * {@code keyFile}, writes {@code <filename>.xprop.enc}, and deletes the
 * original plain file.
 *
 * <p>The directive is <strong>idempotent</strong>: it is silently skipped if:
 * <ul>
 *   <li>the output {@code .xprop.enc} file already exists, or</li>
 *   <li>{@code keyFile} does not exist or is not readable.</li>
 * </ul>
 *
 * <p>If {@code remove="true"}, the {@code keyFile} is deleted after
 * successful encryption.
 */
public final class EncryptDirective implements Directive {

    private final Path    sourcePath;
    private final Path    keyFilePath;
    private final Path    destPath;
    private final boolean removeKeyFile;

    public EncryptDirective(DirectiveCall call) {
        String file    = call.require("file");
        String keyFile = call.require("keyFile");
        this.removeKeyFile = "true".equalsIgnoreCase(call.optional("remove", "false").strip());

        this.sourcePath  = Path.of(file);
        this.keyFilePath = Path.of(keyFile);

        // Output: same directory, same base name, extension replaced with .xprop.enc
        String fileName  = sourcePath.getFileName().toString();
        int    dotIdx    = fileName.lastIndexOf('.');
        String baseName  = dotIdx >= 0 ? fileName.substring(0, dotIdx) : fileName;
        this.destPath    = sourcePath.resolveSibling(baseName + ".xprop.enc");
    }

    @Override
    public void execute(LoadingContext context) {
        // Idempotency check 1: output already exists
        if (Files.exists(destPath)) {
            return;   // silent skip
        }

        // Idempotency check 2: keyFile missing or unreadable
        if (!Files.isReadable(keyFilePath)) {
            return;   // silent skip
        }

        // Load public key
        PublicKey publicKey;
        try {
            publicKey = KeyPairManager.loadPublicKey(keyFilePath);
        } catch (Exception e) {
            System.out.printf("[xprop] WARNING @encrypt: cannot load key from '%s': %s — skipping%n",
                    keyFilePath, e.getMessage());
            return;
        }

        // Read plain source file
        if (!Files.exists(sourcePath)) {
            throw new XPropDirectiveException(
                    "@encrypt: source file not found: '" + sourcePath + "'");
        }

        Map<String, String> plainEntries = EncFileWriter.readPlain(sourcePath);

        // Encrypt and write .xprop.enc
        EncFileWriter.write(plainEntries, destPath, publicKey);
        System.out.printf("[xprop] @encrypt: written '%s'%n", destPath);

        // Delete original plain file
        try {
            Files.delete(sourcePath);
            System.out.printf("[xprop] @encrypt: deleted plain file '%s'%n", sourcePath);
        } catch (IOException e) {
            System.out.printf("[xprop] WARNING @encrypt: could not delete '%s': %s%n",
                    sourcePath, e.getMessage());
        }

        // Optionally delete the key file
        if (removeKeyFile) {
            try {
                Files.delete(keyFilePath);
                System.out.printf("[xprop] @encrypt: deleted keyFile '%s'%n", keyFilePath);
            } catch (IOException e) {
                System.out.printf("[xprop] WARNING @encrypt: could not delete keyFile '%s': %s%n",
                        keyFilePath, e.getMessage());
            }
        }
    }
}
