package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.crypto.KeyPairManager;
import jawaf.util.xproperties.exception.XPropDirectiveException;
import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Implements the {@code @generateKeys} directive.
 *
 * <pre>{@code
 * @generateKeys(size="4096", folder="./myKeys", filePrefix="app")
 * }</pre>
 *
 * <p>Generates an RSA key pair of {@code size} bits inside {@code folder}
 * (created automatically if it does not exist), producing:
 * <ul>
 *   <li>{@code <folder>/<filePrefix>.pub}  — public key (PEM, X.509)</li>
 *   <li>{@code <folder>/<filePrefix>.priv} — private key (PEM, PKCS#8)</li>
 * </ul>
 *
 * <p>If {@code overwrite="false"} (the default) and either file already exists,
 * the directive is skipped and a message is logged to the console.
 * If {@code overwrite="true"}, existing files are overwritten.
 */
public final class GenerateKeysDirective implements Directive {

    private final Path    folder;
    private final String  filePrefix;
    private final int     keySize;
    private final boolean overwrite;

    public GenerateKeysDirective(DirectiveCall call) {
        String folderStr     = call.require("folder");
        String filePrefixStr = call.require("filePrefix");
        String sizeStr       = call.require("size");
        String overwriteStr  = call.optional("overwrite", "false");

        try {
            this.keySize = Integer.parseInt(sizeStr.strip());
        } catch (NumberFormatException e) {
            throw new XPropDirectiveException(
                    "@generateKeys: 'size' must be a numeric value, got: '" + sizeStr + "'");
        }
        if (keySize < 512) {
            throw new XPropDirectiveException(
                    "@generateKeys: 'size' must be at least 512 bits, got: " + keySize);
        }

        this.folder     = Path.of(folderStr);
        this.filePrefix = filePrefixStr.strip();
        this.overwrite  = "true".equalsIgnoreCase(overwriteStr.strip());
    }

    @Override
    public void execute(LoadingContext context) {
        Path pubPath  = folder.resolve(filePrefix + ".pub");
        Path privPath = folder.resolve(filePrefix + ".priv");

        if (!overwrite && (Files.exists(pubPath) || Files.exists(privPath))) {
            System.out.printf(
                    "[xprop] @generateKeys: key files already exist ('%s', '%s') — skipping%n",
                    pubPath, privPath);
            return;
        }

        // Create folder if it does not exist
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new XPropDirectiveException(
                    "@generateKeys: cannot create folder '" + folder + "'", e);
        }

        // basePath = folder/filePrefix — KeyPairManager appends .pub / .priv
        Path basePath = folder.resolve(filePrefix);
        boolean generated = KeyPairManager.generate(basePath, keySize, overwrite);
        if (generated) {
            System.out.printf(
                    "[xprop] @generateKeys: RSA-%d key pair written to '%s' and '%s'%n",
                    keySize, pubPath, privPath);
        }
    }
}
