package jawaf.util.xproperties.directive;

import java.util.Map;

/**
 * A directive modifies or augments the raw key-value map being built
 * during the loading of a {@code .xprop} file.
 *
 * <p>Each directive is executed in a fixed order by the parser orchestrator.
 * Directives may add keys to the map, load external sources, perform
 * file-system operations, or configure crypto services.
 */
public interface Directive {

    /**
     * Executes this directive.
     *
     * @param context the mutable loading context shared across all directives
     */
    void execute(LoadingContext context);
}
