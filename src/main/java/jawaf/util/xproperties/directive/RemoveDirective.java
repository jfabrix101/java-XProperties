package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Implements the {@code @remove} directive.
 *
 * <pre>{@code
 * @remove(file="./keys/public.pem")
 * }</pre>
 *
 * <p>Deletes the specified file if it exists.
 * If the file does not exist, a warning is printed to the console
 * and execution continues normally.
 */
public final class RemoveDirective implements Directive {

    private final Path target;

    public RemoveDirective(DirectiveCall call) {
        this.target = Path.of(call.require("file"));
    }

    @Override
    public void execute(LoadingContext context) {
        if (!Files.exists(target)) {
            System.out.printf("[xprop] WARNING @remove: file not found, skipping: '%s'%n", target);
            return;
        }
        try {
            Files.delete(target);
        } catch (IOException e) {
            System.out.printf("[xprop] WARNING @remove: could not delete '%s': %s%n",
                    target, e.getMessage());
        }
    }
}
