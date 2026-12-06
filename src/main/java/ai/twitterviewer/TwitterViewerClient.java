package ai.twitterviewer;

import ai.twitterviewer.model.ConvertResult;
import ai.twitterviewer.model.CreditBalance;
import ai.twitterviewer.model.RepliesResult;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Client of the TwitterViewer API. Thread-safe; create one and reuse it.
 *
 * <pre>{@code
 * TwitterViewerClient client = TwitterViewerClient.create(); // reads TWITTERVIEWER_API_KEY
 * ConvertResult thread = client.convert("https://x.com/NASA/status/123");
 * }</pre>
 *
 * <p>Every method has an {@code ...Async} variant. Synchronous methods throw {@link ApiException} when the server
 * answers with an error and {@link TransportException} when no response arrives. Async futures complete
 * exceptionally with the same exceptions; cancelling a future stops the request and its retries.
 *
 * <p>The API needs a Plus plan: without it every call throws an {@link ApiException} with status 402, code
 * {@code LIMIT_REACHED} and reason {@code PLUS_REQUIRED}.
 *
 * <p>Connection failures, timeouts, dropped connections, 429 and 5xx responses are retried up to {@code maxRetries}
 * times. Retrying is safe: a request repeated within 10 minutes returns the first result and is not charged again.
 * 501 and every other 4xx, including 402, are never retried. Neither is a response asking to wait longer than
 * {@link #MAX_RETRY_AFTER}.
 */
public final class TwitterViewerClient {
    /** Version of this SDK. */
    public static final String VERSION = "0.1.2";

    /** Environment variable holding the API key. */
    public static final String API_KEY_ENV = "TWITTERVIEWER_API_KEY";

    /** Environment variable overriding the base URL. */
    public static final String BASE_URL_ENV = "TWITTERVIEWER_BASE_URL";

    public static final String DEFAULT_BASE_URL = "https://twitterviewer.ai";

    /**
     * Longer than the 60 seconds the server waits for an identical request in progress, and shorter than the 100
     * seconds after which the network edge gives up.
     */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(90);

    public static final int DEFAULT_MAX_RETRIES = 2;

    /** A longer {@code retryAfterSec} than this is reported to the caller instead of waited out. */
    public static final Duration MAX_RETRY_AFTER = Duration.ofSeconds(120);

    private static final Pattern HANDLE = Pattern.compile("@?[A-Za-z0-9_]{1,15}");
    private static final Pattern POST_ID = Pattern.compile("[0-9]{1,25}");
    private static final String JSON_TYPE = "application/json";
    private static final long BACKOFF_BASE_MILLIS = 500;
    private static final long BACKOFF_MAX_MILLIS = 8_000;

    private final String apiKey;
    private final String baseUrl;
    private final Duration timeout;
    private final int maxRetries;
    private final HttpClient http;
    private final Function<Duration, CompletableFuture<Void>> delayer;

    private TwitterViewerClient(Builder builder) {
        String key = firstNonBlank(builder.apiKey, builder.environment.apply(API_KEY_ENV));
        if (key == null) {
            throw new IllegalStateException(
                    "No API key. Call apiKey(...) or set " + API_KEY_ENV + ". Create one at " + DEFAULT_BASE_URL + "/account/api");
        }
        String url = firstNonBlank(builder.baseUrl, builder.environment.apply(BASE_URL_ENV));
        this.apiKey = key;
        this.baseUrl = normalizeBaseUrl(url == null ? DEFAULT_BASE_URL : url);
        this.timeout = builder.timeout;
        this.maxRetries = builder.maxRetries;
        this.http = builder.httpClient != null ? builder.httpClient : defaultHttpClient(this.baseUrl, builder.timeout);
        this.delayer = builder.delayer;
    }

    /** A client configured from the environment. */
    public static TwitterViewerClient create() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    /** The base URL requests are sent to, without a trailing slash. */
    public String getBaseUrl() {
        return baseUrl;
    }

    // ---- convert ----

    /** Converts a post, thread or profile ({@code POST /api/v1/convert}). */
    public ConvertResult convert(String url) {
        return await(convertAsync(url));
    }

    /**
     * Converts a post, thread or profile ({@code POST /api/v1/convert}).
     *
     * @param url a link to an X post or profile, or an {@code @handle}
     * @param options any format except {@link Format#PDF}; use {@link #convertPdf} for that
     */
    public ConvertResult convert(String url, ConvertOptions options) {
        return await(convertAsync(url, options));
    }

    public CompletableFuture<ConvertResult> convertAsync(String url) {
        return convertAsync(url, ConvertOptions.defaults());
    }

    public CompletableFuture<ConvertResult> convertAsync(String url, ConvertOptions options) {
        requireJsonCapable(options);
        return execute(post("/api/v1/convert", convertBody(url, options.parameters()), JSON_TYPE), as(ConvertResult.class));
    }

    /** Same as {@link #convert(String)}, sent as {@code GET /api/v1/convert}. */
    public ConvertResult convertByQuery(String url) {
        return await(convertByQueryAsync(url));
    }

    /** Same as {@link #convert(String, ConvertOptions)}, sent as {@code GET /api/v1/convert}. */
    public ConvertResult convertByQuery(String url, ConvertOptions options) {
        return await(convertByQueryAsync(url, options));
    }

    public CompletableFuture<ConvertResult> convertByQueryAsync(String url) {
        return convertByQueryAsync(url, ConvertOptions.defaults());
    }

    public CompletableFuture<ConvertResult> convertByQueryAsync(String url, ConvertOptions options) {
        requireJsonCapable(options);
        Map<String, Object> query = convertBody(url, options.parameters());
        return execute(get("/api/v1/convert", query, JSON_TYPE), as(ConvertResult.class));
    }

    /**
     * Converts a link and returns the document body itself: Markdown (default), Obsidian Markdown, plain text or PDF,
     * depending on {@link ConvertOptions#getFormat()}.
     */
    public RenderedDocument convertDocument(String url, ConvertOptions options) {
        return await(convertDocumentAsync(url, options));
    }

    public CompletableFuture<RenderedDocument> convertDocumentAsync(String url, ConvertOptions options) {
        Format format = options.getFormat() == null ? Format.MARKDOWN : options.getFormat();
        if (format == Format.JSON) {
            throw new IllegalArgumentException("Use convert(...) for Format.JSON");
        }
        Map<String, Object> body = convertBody(url, options.parameters());
        body.put("format", format.value());
        String accept = format == Format.PDF ? "application/pdf" : format == Format.TEXT ? "text/plain" : "text/markdown";
        return execute(post("/api/v1/convert", body, accept), TwitterViewerClient::document);
    }

    /** Converts a link to a PDF rendered by the server. */
    public RenderedDocument convertPdf(String url) {
        return await(convertPdfAsync(url));
    }

    /** Converts a link to a PDF rendered by the server. The format in {@code options} is ignored. */
    public RenderedDocument convertPdf(String url, ConvertOptions options) {
        return await(convertPdfAsync(url, options));
    }

    public CompletableFuture<RenderedDocument> convertPdfAsync(String url) {
        return convertPdfAsync(url, ConvertOptions.defaults());
    }

    public CompletableFuture<RenderedDocument> convertPdfAsync(String url, ConvertOptions options) {
        return convertDocumentAsync(url, options.toBuilder().format(Format.PDF).build());
    }

    // ---- replies, credits ----

    /** Reads the replies under a post, 20 at most. */
    public RepliesResult replies(String postUrl) {
        return await(repliesAsync(postUrl));
    }

    /**
     * Reads the replies under a post.
     *
     * @param max 1 to 100; fewer can come back
     */
    public RepliesResult replies(String postUrl, int max) {
        return await(repliesAsync(postUrl, max));
    }

    public CompletableFuture<RepliesResult> repliesAsync(String postUrl) {
        return repliesRequest(postUrl, null);
    }

    public CompletableFuture<RepliesResult> repliesAsync(String postUrl, int max) {
        return repliesRequest(postUrl, max);
    }

    /** The credit balance. Costs no credits, but counts toward the rate limit. */
    public CreditBalance credits() {
        return await(creditsAsync());
    }

    public CompletableFuture<CreditBalance> creditsAsync() {
        return execute(get("/api/v1/credits", Map.of(), JSON_TYPE), as(CreditBalance.class));
    }

    // ---- domain swap ----

    /** Recent posts of a profile as Markdown ({@code GET /api/v1/swap/{handle}}). */
    public RenderedDocument swapProfile(String handle) {
        return await(swapProfileAsync(handle));
    }

    /**
     * Recent posts of a profile ({@code GET /api/v1/swap/{handle}}).
     *
     * @param handle X username, with or without {@code @}
     * @param options Markdown unless a format is set; for {@link Format#JSON} call
     *     {@link RenderedDocument#toConvertResult()}
     */
    public RenderedDocument swapProfile(String handle, ConvertOptions options) {
        return await(swapProfileAsync(handle, options));
    }

    public CompletableFuture<RenderedDocument> swapProfileAsync(String handle) {
        return swapProfileAsync(handle, ConvertOptions.defaults());
    }

    public CompletableFuture<RenderedDocument> swapProfileAsync(String handle, ConvertOptions options) {
        return swap("/api/v1/swap/" + handleSegment(handle), options);
    }

    /** A post or thread as Markdown ({@code GET /api/v1/swap/{handle}/status/{id}}). */
    public RenderedDocument swapPost(String handle, String id) {
        return await(swapPostAsync(handle, id));
    }

    /** A post or thread ({@code GET /api/v1/swap/{handle}/status/{id}}). */
    public RenderedDocument swapPost(String handle, String id, ConvertOptions options) {
        return await(swapPostAsync(handle, id, options));
    }

    public CompletableFuture<RenderedDocument> swapPostAsync(String handle, String id) {
        return swapPostAsync(handle, id, ConvertOptions.defaults());
    }

    public CompletableFuture<RenderedDocument> swapPostAsync(String handle, String id, ConvertOptions options) {
        if (id == null || !POST_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Not a post id: " + id);
        }
        return swap("/api/v1/swap/" + handleSegment(handle) + "/status/" + id, options);
    }

    // ---- requests ----

    private CompletableFuture<RepliesResult> repliesRequest(String postUrl, Integer max) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("url", Objects.requireNonNull(postUrl, "postUrl"));
        if (max != null) {
            parameters.put("max", max);
        }
        return execute(get("/api/v1/replies", parameters, JSON_TYPE), as(RepliesResult.class));
    }

    private CompletableFuture<RenderedDocument> swap(String path, ConvertOptions options) {
        // The Accept header must not contain text/html; the format comes from the query string.
        String accept = "text/markdown, text/plain, application/pdf, application/json";
        return execute(get(path, options.parameters(), accept), TwitterViewerClient::document);
    }

    private static String handleSegment(String handle) {
        if (handle == null || !HANDLE.matcher(handle).matches()) {
            throw new IllegalArgumentException("Not an X username: " + handle);
        }
        return handle.startsWith("@") ? handle.substring(1) : handle;
    }

    private static Map<String, Object> convertBody(String url, Map<String, Object> options) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("url", Objects.requireNonNull(url, "url"));
        parameters.putAll(options);
        return parameters;
    }

    private static void requireJsonCapable(ConvertOptions options) {
        if (options.getFormat() == Format.PDF) {
            throw new IllegalArgumentException("A PDF is not a ConvertResult; use convertPdf(...)");
        }
    }

    private HttpRequest get(String path, Map<String, Object> query, String accept) {
        String queryString = query.entrySet().stream()
                .map(e -> encode(e.getKey()) + "=" + encode(String.valueOf(e.getValue())))
                .collect(Collectors.joining("&"));
        return request(path + (queryString.isEmpty() ? "" : "?" + queryString), accept).GET().build();
    }

    private HttpRequest post(String path, Map<String, Object> body, String accept) {
        byte[] json;
        try {
            json = Json.MAPPER.writeValueAsBytes(body);
        } catch (JsonProcessingException e) {
            throw new TwitterViewerException("Could not encode the request", e);
        }
        return request(path, accept)
                .header("Content-Type", JSON_TYPE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(json))
                .build();
    }

    private HttpRequest.Builder request(String pathAndQuery, String accept) {
        return HttpRequest.newBuilder(URI.create(baseUrl + pathAndQuery))
                .timeout(timeout)
                .header("Authorization", "Bearer " + apiKey)
                .header("Accept", accept)
                .header("User-Agent", "twitterviewer-java/" + VERSION);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    // ---- sending and retries ----

    private <T> CompletableFuture<T> execute(HttpRequest request, Function<HttpResponse<byte[]>, T> decoder) {
        CompletableFuture<T> result = new CompletableFuture<>();
        attempt(request, decoder, 0, result);
        return result;
    }

    private <T> void attempt(
            HttpRequest request, Function<HttpResponse<byte[]>, T> decoder, int retries, CompletableFuture<T> result) {
        if (result.isDone()) {
            return;
        }
        try {
            CompletableFuture<HttpResponse<byte[]>> exchange =
                    http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
            result.whenComplete((value, failure) -> {
                if (result.isCancelled()) {
                    exchange.cancel(true);
                }
            });
            // HttpRequest.timeout stops counting once the headers arrive; this also covers the body.
            exchange.copy()
                    .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
                    .whenComplete((response, failure) -> {
                        try {
                            TwitterViewerException error;
                            if (failure != null) {
                                exchange.cancel(true);
                                error = transportError(failure);
                            } else if (response.statusCode() / 100 == 2) {
                                result.complete(decoder.apply(response));
                                return;
                            } else {
                                error = apiError(response);
                            }
                            if (retries < maxRetries && isRetryable(error)) {
                                delayer.apply(retryDelay(error, retries))
                                        .thenRun(() -> attempt(request, decoder, retries + 1, result));
                            } else {
                                result.completeExceptionally(error);
                            }
                        } catch (Throwable t) {
                            result.completeExceptionally(t);
                        }
                    });
        } catch (RuntimeException e) {
            result.completeExceptionally(e);
        }
    }

    private TwitterViewerException transportError(Throwable failure) {
        Throwable cause = failure instanceof CompletionException && failure.getCause() != null ? failure.getCause() : failure;
        if (cause instanceof TimeoutException || cause instanceof HttpTimeoutException) {
            return new TransportException("Request to " + baseUrl + " timed out after " + timeout.toMillis() + " ms", true, cause);
        }
        if (cause instanceof IOException) {
            String detail = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
            return new TransportException("Request to " + baseUrl + " failed: " + detail, false, cause);
        }
        return new TwitterViewerException("Request to " + baseUrl + " failed: " + cause, cause);
    }

    private static boolean isRetryable(TwitterViewerException error) {
        if (error instanceof TransportException) {
            return true;
        }
        if (!(error instanceof ApiException)) {
            return false;
        }
        ApiException api = (ApiException) error;
        int status = api.getStatus();
        // 501: no data source can serve the request, and the server caches that answer.
        boolean transientStatus = status == 429 || (status >= 500 && status != 501);
        return transientStatus && api.getRetryAfterSec().orElse(0) <= MAX_RETRY_AFTER.getSeconds();
    }

    /** The server's retryAfterSec when given, otherwise exponential backoff with jitter. */
    private static Duration retryDelay(TwitterViewerException error, int retries) {
        if (error instanceof ApiException && ((ApiException) error).getRetryAfterSec().isPresent()) {
            return Duration.ofSeconds(((ApiException) error).getRetryAfterSec().getAsInt());
        }
        long ceiling = Math.min(BACKOFF_MAX_MILLIS, BACKOFF_BASE_MILLIS << Math.min(retries, 10));
        return Duration.ofMillis(ThreadLocalRandom.current().nextLong(ceiling / 2, ceiling + 1));
    }

    private static ApiException apiError(HttpResponse<byte[]> response) {
        int status = response.statusCode();
        String code = null;
        String message = "HTTP " + status;
        Integer retryAfterSec = null;
        Map<String, Object> details = null;
        try {
            JsonNode body = Json.MAPPER.readTree(response.body());
            JsonNode error = body == null ? null : body.get("error");
            if (error != null && error.isObject()) {
                code = error.path("code").asText(null);
                message = error.path("message").asText(message);
                if (error.path("retryAfterSec").canConvertToInt()) {
                    retryAfterSec = error.get("retryAfterSec").intValue();
                }
                if (error.path("details").isObject()) {
                    details = Json.MAPPER.convertValue(error.get("details"), new TypeReference<Map<String, Object>>() {});
                }
            }
        } catch (IOException ignored) {
            // Not JSON, for example an HTML error page from a gateway: report the status alone.
        }
        if (retryAfterSec == null) {
            retryAfterSec = response.headers().firstValue("retry-after").map(TwitterViewerClient::parseSeconds).orElse(null);
        }
        return new ApiException(status, code, message, retryAfterSec, details);
    }

    private static Integer parseSeconds(String value) {
        try {
            return Math.max(0, Integer.parseInt(value.trim()));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static <T> Function<HttpResponse<byte[]>, T> as(Class<T> type) {
        return response -> Json.read(response.body(), type);
    }

    private static RenderedDocument document(HttpResponse<byte[]> response) {
        return new RenderedDocument(response.body(), response.headers());
    }

    private static <T> T await(CompletableFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new TransportException("Interrupted while waiting for the response", false, e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new TwitterViewerException("Request failed", cause);
        }
    }

    private static HttpClient defaultHttpClient(String baseUrl, Duration timeout) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(timeout);
        if (baseUrl.regionMatches(true, 0, "http:", 0, 5)) {
            // Over plain HTTP the default client asks for an h2c upgrade, which some development servers never answer.
            builder.version(HttpClient.Version.HTTP_1_1);
        }
        return builder.build();
    }

    private static String normalizeBaseUrl(String url) {
        String trimmed = url.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        URI uri = URI.create(trimmed);
        String scheme = uri.getScheme();
        if (uri.getHost() == null || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))) {
            throw new IllegalArgumentException("The base URL must be an http(s) address: " + url);
        }
        return trimmed;
    }

    private static String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first.trim();
        }
        return second != null && !second.isBlank() ? second.trim() : null;
    }

    /** Builder of {@link TwitterViewerClient}. */
    public static final class Builder {
        private String apiKey;
        private String baseUrl;
        private Duration timeout = DEFAULT_TIMEOUT;
        private int maxRetries = DEFAULT_MAX_RETRIES;
        private HttpClient httpClient;
        Function<String, String> environment = System::getenv;
        Function<Duration, CompletableFuture<Void>> delayer = delay -> CompletableFuture.runAsync(
                () -> {}, CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS));

        private Builder() {}

        /** Defaults to the {@code TWITTERVIEWER_API_KEY} environment variable. */
        public Builder apiKey(String apiKey) {
            this.apiKey = apiKey;
            return this;
        }

        /** Defaults to {@code TWITTERVIEWER_BASE_URL}, then {@value TwitterViewerClient#DEFAULT_BASE_URL}. */
        public Builder baseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
            return this;
        }

        /** Time limit of each attempt, response body included. Default 90 seconds. */
        public Builder timeout(Duration timeout) {
            if (timeout == null || timeout.toMillis() <= 0) {
                throw new IllegalArgumentException("timeout must be positive");
            }
            this.timeout = timeout;
            return this;
        }

        /** Retries after the first attempt; 0 turns retries off. Default 2. */
        public Builder maxRetries(int maxRetries) {
            if (maxRetries < 0) {
                throw new IllegalArgumentException("maxRetries must not be negative");
            }
            this.maxRetries = maxRetries;
            return this;
        }

        /** Supply your own HTTP client, for example to set a proxy or an executor. */
        public Builder httpClient(HttpClient httpClient) {
            this.httpClient = httpClient;
            return this;
        }

        public TwitterViewerClient build() {
            return new TwitterViewerClient(this);
        }
    }
}
