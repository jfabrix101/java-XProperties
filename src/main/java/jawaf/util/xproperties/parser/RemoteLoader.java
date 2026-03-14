package jawaf.util.xproperties.parser;

import jawaf.util.xproperties.exception.XPropDirectiveException;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

/**
 * Fetches the content of a remote {@code .xprop} file over HTTP or HTTPS.
 *
 * <p>Uses the Java 11+ {@link HttpClient}. Timeouts are fixed at
 * 10 s connect / 30 s response by default.
 */
public final class RemoteLoader {

    private static final Duration CONNECT_TIMEOUT  = Duration.ofSeconds(10);
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(30);

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private RemoteLoader() {}

    /**
     * Fetches the remote URL and returns its content split into lines.
     *
     * @param url      HTTP or HTTPS URL
     * @param fallback if {@code true}, returns an empty list instead of
     *                 throwing on network errors or non-2xx responses
     * @return list of lines (never null)
     * @throws XPropDirectiveException if the request fails and
     *                                  {@code fallback} is {@code false}
     */
    public static List<String> fetch(String url, boolean fallback) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(RESPONSE_TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<String> response = CLIENT.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String msg = String.format(
                        "@import: remote URL '%s' returned HTTP %d", url, response.statusCode());
                if (fallback) {
                    System.out.println("[xprop] WARNING " + msg + " — skipping (fallback=ignore)");
                    return List.of();
                }
                throw new XPropDirectiveException(msg);
            }

            return response.body().lines().toList();

        } catch (IOException | InterruptedException e) {
            String msg = String.format("@import: failed to fetch '%s': %s", url, e.getMessage());
            if (fallback) {
                System.out.println("[xprop] WARNING " + msg + " — skipping (fallback=ignore)");
                return List.of();
            }
            throw new XPropDirectiveException(msg, e);
        }
    }
}
