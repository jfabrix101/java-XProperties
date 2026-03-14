package jawaf.util.xproperties.directive;

import jawaf.util.xproperties.parser.DirectiveParser.DirectiveCall;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Implements the {@code @env} directive.
 *
 * <pre>{@code
 * @env(prefix="env.")
 * @env(prefix="sys.", vars="PATH,HOME,USER")
 * @env(vars="PORT,NODE_ENV")
 * }</pre>
 *
 * <p>Imports system environment variables into the loading context.
 * If {@code vars} is specified, only those variables are imported.
 * If {@code prefix} is specified, it is prepended to each key name.
 */
public final class EnvDirective implements Directive {

    private final String      prefix;   // may be empty, never null
    private final Set<String> vars;     // empty means "all"

    public EnvDirective(DirectiveCall call) {
        this.prefix = call.optional("prefix", "");

        String varsParam = call.optional("vars", "");
        if (varsParam.isBlank()) {
            this.vars = Set.of();   // empty = import all
        } else {
            this.vars = Arrays.stream(varsParam.split(","))
                    .map(String::strip)
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    @Override
    public void execute(LoadingContext context) {
        System.getenv().forEach((name, value) -> {
            if (vars.isEmpty() || vars.contains(name)) {
                context.put(prefix + name, value);
            }
        });
    }
}
