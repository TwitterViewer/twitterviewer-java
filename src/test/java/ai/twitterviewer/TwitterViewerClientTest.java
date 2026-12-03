package ai.twitterviewer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.twitterviewer.model.ConvertResult;
import ai.twitterviewer.model.CreditBalance;
import ai.twitterviewer.model.RepliesResult;
import ai.twitterviewer.model.Tweet;
import ai.twitterviewer.model.User;
import ai.twitterviewer.model.UserLite;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Timeout(30)
class TwitterViewerClientTest {
    private final MockServer server = new MockServer();

    @AfterEach
    void stop() {
        server.close();
    }

    private static JsonNode json(String text) throws IOException {
        return Json.MAPPER.readTree(text);
    }

    // ---- operations ----

    @Test
    void convertPostsJsonAndReadsTheResult() throws IOException {
        server.json(200, Fixtures.convertResult(Fixtures.USER));
        ConvertOptions options = ConvertOptions.builder()
                .scope(Scope.CONVERSATION)
                .format(Format.OBSIDIAN)
                .stats(Stats.ROOT)
                .max(50)
                .replies(true)
                .reposts(false)
                .paper(Paper.LETTER)
                .build();

        ConvertResult result = server.client().build().convert("https://x.com/NASA/status/1", options);

        MockServer.Request request = server.only();
        assertEquals("POST", request.method);
        assertEquals("/api/v1/convert", request.path);
        assertEquals("Bearer tv_live_test", request.headers.getFirst("Authorization"));
        assertEquals("application/json", request.headers.getFirst("Accept"));
        assertEquals("application/json", request.headers.getFirst("Content-Type"));
        assertEquals("twitterviewer-java/" + TwitterViewerClient.VERSION, request.headers.getFirst("User-Agent"));
        assertEquals(
                json("{\"url\":\"https://x.com/NASA/status/1\",\"scope\":\"conversation\",\"format\":\"obsidian\","
                        + "\"stats\":\"root\",\"max\":50,\"replies\":true,\"reposts\":false,\"paper\":\"letter\"}"),
                json(request.body));

        assertEquals("thread", result.getKind());
        assertEquals(2, result.getPostsReturned());
        assertEquals(48, result.getCredits().getRemaining());
        User author = assertInstanceOf(User.class, result.getAuthor());
        assertEquals(3_000_000_000L, author.getFollowers());
        assertEquals(Instant.parse("2007-12-19T20:20:32Z"), author.getCreatedAt());
        assertNull(author.getPostsCount());
        Tweet post = result.getPosts().get(0);
        assertEquals("Liftoff 🚀", post.getText());
        assertEquals(Instant.parse("2026-01-02T03:04:05Z"), post.getCreatedAt());
        assertEquals(5_000_000_000L, post.getViewCount());
        assertEquals("2", post.getQuoted().getId());
        assertEquals("esa", post.getInReplyTo().getHandle());
        assertEquals(1500.5, post.getMedia().get(0).getDurationMs());
        assertEquals("video/mp4", post.getMedia().get(0).getVariants().get(0).getContentType());
        assertEquals(10, post.getPoll().getOptions().get(0).getVotes());
        assertEquals("nasa.gov", post.getCard().getDomain());
        assertEquals("# T", post.getArticle().getMarkdown());
        assertTrue(post.isPinned());
        assertFalse(post.isSensitive());
        assertFalse(post.getAuthor().isProtected());
        assertThrows(UnsupportedOperationException.class, () -> result.getPosts().clear());
    }

    @Test
    void convertSendsOnlyTheUrlByDefaultAndReadsAShortAuthor() throws IOException {
        server.json(200, Fixtures.convertResult(Fixtures.USER_LITE));

        ConvertResult result = server.client().build().convert("@NASA");

        assertEquals(json("{\"url\":\"@NASA\"}"), json(server.only().body));
        assertEquals(UserLite.class, result.getAuthor().getClass());
    }

    @Test
    void convertByQueryEncodesParameters() {
        server.json(200, Fixtures.convertResult(Fixtures.USER));

        server.client().build().convertByQuery(
                "https://x.com/NASA?s=20&t=a b", ConvertOptions.builder().max(5).replies(false).build());

        MockServer.Request request = server.only();
        assertEquals("GET", request.method);
        assertEquals("/api/v1/convert", request.path);
        assertEquals(
                List.of("url=https%3A%2F%2Fx.com%2FNASA%3Fs%3D20%26t%3Da+b", "max=5", "replies=false"),
                MockServer.queryParts(request));
    }

    @ParameterizedTest
    @CsvSource({"MARKDOWN,markdown,text/markdown", "OBSIDIAN,obsidian,text/markdown", "TEXT,text,text/plain"})
    void convertDocumentAsksForThePlainBody(Format format, String wire, String accept) throws IOException {
        server.reply(MockServer.response(200, accept + "; charset=utf-8", "# Hi 你好".getBytes(StandardCharsets.UTF_8),
                Map.of("x-credits-charged", "3", "x-credits-remaining", "47", "x-ratelimit-remaining", "9",
                        "x-posts-returned", "3")));

        RenderedDocument document = server.client().build()
                .convertDocument("@NASA", ConvertOptions.builder().format(format).build());

        assertEquals(accept, server.only().headers.getFirst("Accept"));
        assertEquals(wire, json(server.only().body).get("format").asText());
        assertEquals("# Hi 你好", document.asString());
        assertEquals(3, document.getCreditsCharged().orElseThrow());
        assertEquals(47, document.getCreditsRemaining().orElseThrow());
        assertEquals(9, document.getRateLimitRemaining().orElseThrow());
        assertEquals(3, document.getPostsReturned().orElseThrow());
        assertTrue(document.getFileName().isEmpty());
        assertThrows(IllegalStateException.class, document::toConvertResult);
    }

    @Test
    void convertDocumentDefaultsToMarkdown() throws IOException {
        server.reply(MockServer.response(200, "text/markdown", "x".getBytes(StandardCharsets.UTF_8), Map.of()));

        server.client().build().convertDocument("@NASA", ConvertOptions.defaults());

        assertEquals("markdown", json(server.only().body).get("format").asText());
    }

    @Test
    void convertPdfReturnsTheBytes(@TempDir Path directory) throws IOException {
        byte[] pdf = {'%', 'P', 'D', 'F', 0, (byte) 0xff, (byte) 0x80, 10};
        server.reply(MockServer.response(200, "application/pdf", pdf,
                Map.of("content-disposition", "inline; filename=\"Liftoff.pdf\"", "x-credits-charged", "2")));

        RenderedDocument document = server.client().build()
                .convertPdf("@NASA", ConvertOptions.builder().paper(Paper.LETTER).format(Format.TEXT).build());

        JsonNode body = json(server.only().body);
        assertEquals("pdf", body.get("format").asText());
        assertEquals("letter", body.get("paper").asText());
        assertEquals("application/pdf", server.only().headers.getFirst("Accept"));
        assertArrayEquals(pdf, document.getBytes());
        assertEquals("Liftoff.pdf", document.getFileName().orElseThrow());
        assertArrayEquals(pdf, Files.readAllBytes(document.writeTo(directory.resolve("out.pdf"))));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "inline; filename=\"thread.pdf\"; filename*=UTF-8''%E7%81%AB%E6%98%9F.pdf|\u706b\u661f.pdf",
        "inline; filename=\"a.pdf\"; filename*=UTF-8''C%2B%2B+x.pdf|C+++x.pdf",
        "inline; filename=\"fallback.pdf\"; filename*=UTF-8''%zz|fallback.pdf"
    })
    void fileNamePrefersTheUtf8Form(String disposition, String expected) {
        server.reply(MockServer.response(200, "application/pdf", new byte[] {1}, Map.of("content-disposition", disposition)));

        assertEquals(expected, server.client().build().convertPdf("@NASA").getFileName().orElseThrow());
    }

    @Test
    void callWithoutPlusFailsWithoutRetry() {
        server.error(402, "LIMIT_REACHED", ",\"details\":{\"reason\":\"PLUS_REQUIRED\"}");

        ApiException error = assertThrows(ApiException.class, () -> server.client().build().convertPdf("@NASA"));

        assertEquals(ErrorCode.LIMIT_REACHED, error.getCode());
        assertEquals("PLUS_REQUIRED", error.getReason());
        assertEquals(1, server.requests.size());
    }

    @Test
    void formatsThatDoNotFitTheReturnTypeAreRejectedBeforeSending() {
        TwitterViewerClient client = server.client().build();
        ConvertOptions pdf = ConvertOptions.builder().format(Format.PDF).build();
        ConvertOptions jsonFormat = ConvertOptions.builder().format(Format.JSON).build();

        assertThrows(IllegalArgumentException.class, () -> client.convert("@NASA", pdf));
        assertThrows(IllegalArgumentException.class, () -> client.convertByQuery("@NASA", pdf));
        assertThrows(IllegalArgumentException.class, () -> client.convertDocument("@NASA", jsonFormat));
        assertTrue(server.requests.isEmpty());
    }

    @Test
    void replies() {
        server.json(200, Fixtures.REPLIES);
        TwitterViewerClient client = server.client().build();

        RepliesResult result = client.replies("https://x.com/NASA/status/1", 100);
        client.replies("https://x.com/NASA/status/1");

        assertEquals("/api/v1/replies", server.requests.get(0).path);
        assertEquals("url=https%3A%2F%2Fx.com%2FNASA%2Fstatus%2F1&max=100", server.requests.get(0).rawQuery);
        assertEquals("url=https%3A%2F%2Fx.com%2FNASA%2Fstatus%2F1", server.requests.get(1).rawQuery);
        assertEquals("3", result.getReplies().get(0).getId());
        assertEquals(1, result.getPostsReturned());
    }

    @Test
    void credits() {
        server.json(200, Fixtures.CREDITS);

        CreditBalance balance = server.client().build().credits();

        assertEquals("/api/v1/credits", server.only().path);
        assertNull(server.only().rawQuery);
        assertEquals(3050, balance.getTotal());
        assertFalse(balance.isUnlimited());
        assertEquals(3000, balance.getPlan().getGranted());
        assertEquals(Instant.parse("2027-01-01T00:00:00Z"), balance.getPlan().getExpiresAt());
        assertEquals(50, balance.getPurchased().getRemaining());
    }

    @Test
    void swapProfileStripsTheAtSign() {
        server.reply(MockServer.response(200, "text/markdown", "# Posts".getBytes(StandardCharsets.UTF_8), Map.of()));
        TwitterViewerClient client = server.client().build();

        assertEquals("# Posts", client.swapProfile("@NASA").asString());
        client.swapProfile("NASA", ConvertOptions.builder().max(3).reposts(true).format(Format.TEXT).build());

        assertEquals("GET", server.requests.get(0).method);
        assertEquals("/api/v1/swap/NASA", server.requests.get(0).path);
        assertNull(server.requests.get(0).rawQuery);
        assertFalse(server.requests.get(0).headers.getFirst("Accept").contains("text/html"));
        assertEquals("max=3&reposts=true&format=text", server.requests.get(1).rawQuery);
    }

    @Test
    void swapPostCanReturnJson() {
        server.json(200, Fixtures.convertResult(Fixtures.USER));
        TwitterViewerClient client = server.client().build();

        RenderedDocument document =
                client.swapPost("NASA", "1", ConvertOptions.builder().format(Format.JSON).scope(Scope.POST).build());
        client.swapPost("NASA", "1");

        assertEquals("/api/v1/swap/NASA/status/1", server.requests.get(0).path);
        assertEquals("format=json&scope=post", server.requests.get(0).rawQuery);
        assertEquals("Liftoff", document.toConvertResult().getTitle());
    }

    @Test
    void swapRejectsValuesThatWouldChangeThePath() {
        TwitterViewerClient client = server.client().build();

        assertThrows(IllegalArgumentException.class, () -> client.swapProfile("../credits"));
        assertThrows(IllegalArgumentException.class, () -> client.swapProfile("a/b"));
        assertThrows(IllegalArgumentException.class, () -> client.swapPost("NASA", "1?x=1"));
        assertTrue(server.requests.isEmpty());
    }

    // ---- errors ----

    @Test
    void errorBodyIsParsed() {
        server.error(402, "LIMIT_REACHED",
                ",\"details\":{\"reason\":\"INSUFFICIENT_CREDITS\",\"required\":5,\"balance\":1}");

        ApiException error = assertThrows(ApiException.class, () -> server.client().build().replies("https://x.com/a/status/1"));

        assertEquals(402, error.getStatus());
        assertEquals(ErrorCode.LIMIT_REACHED, error.getCode());
        assertEquals("LIMIT_REACHED", error.getRawCode());
        assertEquals("nope", error.getMessage());
        assertEquals("INSUFFICIENT_CREDITS", error.getReason());
        assertEquals(5, error.getDetails().get("required"));
        assertTrue(error.getRetryAfterSec().isEmpty());
        assertTrue(error.toString().contains("402 LIMIT_REACHED: nope"));
    }

    @ParameterizedTest
    @CsvSource({
        "400,INVALID_INPUT", "401,UNAUTHORIZED", "402,LIMIT_REACHED", "403,PROTECTED", "404,NOT_FOUND", "410,SUSPENDED"
    })
    void clientErrorsAreNotRetried(int status, String code) {
        server.error(status, code, "");

        ApiException error = assertThrows(ApiException.class, () -> server.client().build().credits());

        assertEquals(status, error.getStatus());
        assertEquals(ErrorCode.valueOf(code), error.getCode());
        assertEquals(1, server.requests.size());
        assertTrue(server.delays.isEmpty());
    }

    @Test
    void unknownCodesAndNonJsonBodiesStillProduceAnApiException() {
        server.error(418, "SOMETHING_NEW", "");
        server.reply(MockServer.response(403, "text/html", "<html>blocked</html>".getBytes(StandardCharsets.UTF_8), Map.of()));
        TwitterViewerClient client = server.client().build();

        ApiException unknown = assertThrows(ApiException.class, client::credits);
        ApiException html = assertThrows(ApiException.class, client::credits);

        assertEquals(ErrorCode.UNKNOWN, unknown.getCode());
        assertEquals("SOMETHING_NEW", unknown.getRawCode());
        assertEquals(403, html.getStatus());
        assertEquals(ErrorCode.UNKNOWN, html.getCode());
        assertNull(html.getRawCode());
        assertEquals("HTTP 403", html.getMessage());
    }

    @Test
    void aSuccessfulResponseThatIsNotJsonIsReported() {
        server.reply(MockServer.response(200, "text/html", "<html>".getBytes(StandardCharsets.UTF_8), Map.of()));

        TwitterViewerException error =
                assertThrows(TwitterViewerException.class, () -> server.client().build().credits());

        assertTrue(error.getMessage().contains("CreditBalance"));
        assertEquals(1, server.requests.size());
    }

    // ---- retries ----

    @Test
    void rateLimitWaitsForRetryAfterSec() {
        server.error(429, "RATE_LIMITED", ",\"retryAfterSec\":17").json(200, Fixtures.CREDITS);

        assertEquals(3050, server.client().build().credits().getTotal());

        assertEquals(2, server.requests.size());
        assertEquals(List.of(Duration.ofSeconds(17)), server.delays);
    }

    @Test
    void retryAfterHeaderIsUsedWhenTheBodyHasNone() {
        server.reply(MockServer.response(429, "text/plain", new byte[0], Map.of("retry-after", "4")));

        ApiException error = assertThrows(
                ApiException.class, () -> server.client().maxRetries(1).build().credits());

        assertEquals(4, error.getRetryAfterSec().orElseThrow());
        assertEquals(List.of(Duration.ofSeconds(4)), server.delays);
    }

    @Test
    void serverErrorsBackOffExponentiallyThenGiveUp() {
        server.error(500, "INTERNAL", "");

        ApiException error = assertThrows(
                ApiException.class, () -> server.client().maxRetries(3).build().convert("@NASA"));

        assertEquals(ErrorCode.INTERNAL, error.getCode());
        assertEquals(4, server.requests.size());
        assertEquals(3, server.delays.size());
        long ceiling = 500;
        for (Duration delay : server.delays) {
            assertTrue(delay.toMillis() >= ceiling / 2 && delay.toMillis() <= ceiling, delay.toString());
            ceiling *= 2;
        }
        assertEquals(server.requests.get(0).body, server.requests.get(3).body);
    }

    @ParameterizedTest
    @CsvSource({"500,INTERNAL", "502,UPSTREAM", "503,SERVICE_UNAVAILABLE"})
    void retriesEveryServerStatus(int status, String code) {
        server.error(status, code, "").json(200, Fixtures.REPLIES);

        assertEquals(1, server.client().build().replies("https://x.com/a/status/1").getPostsReturned());
        assertEquals(2, server.requests.size());
    }

    @Test
    void maxRetriesZeroSendsOnce() {
        server.error(502, "UPSTREAM", "");

        assertThrows(ApiException.class, () -> server.client().maxRetries(0).build().credits());

        assertEquals(1, server.requests.size());
    }

    @Test
    void connectionFailuresAreRetried() throws IOException {
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        TwitterViewerClient client = server.client().baseUrl("http://127.0.0.1:" + port).build();

        TransportException error = assertThrows(TransportException.class, client::credits);

        assertFalse(error.isTimeout());
        assertEquals(2, server.delays.size());
    }

    @Test
    void aDroppedConnectionRecovers() {
        server.reply(exchange -> exchange.close()).reply(exchange -> exchange.close()).json(200, Fixtures.CREDITS);

        assertEquals(3050, server.client().maxRetries(3).build().credits().getTotal());
    }

    @Test
    void timeoutBeforeHeadersIsRetriedAndReported() {
        server.reply(exchange -> Thread.sleep(5_000));

        TransportException error = assertThrows(TransportException.class,
                () -> server.client().timeout(Duration.ofMillis(200)).maxRetries(1).build().credits());

        assertTrue(error.isTimeout());
        assertEquals(1, server.delays.size());
    }

    @Test
    void timeoutAlsoCoversASlowBody() {
        server.reply(exchange -> {
            exchange.sendResponseHeaders(200, 1_000);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            Thread.sleep(5_000);
        });
        long started = System.nanoTime();

        TransportException error = assertThrows(TransportException.class,
                () -> server.client().timeout(Duration.ofMillis(300)).maxRetries(0).build().credits());

        assertTrue(error.isTimeout());
        assertTrue(System.nanoTime() - started < TimeUnit.SECONDS.toNanos(4));
    }

    @Test
    void theDefaultDelayerReallyWaits() {
        server.error(500, "INTERNAL", "").json(200, Fixtures.CREDITS);
        TwitterViewerClient.Builder builder = TwitterViewerClient.builder().apiKey("k").baseUrl(server.url());
        long started = System.nanoTime();

        builder.build().credits();

        assertTrue(System.nanoTime() - started >= TimeUnit.MILLISECONDS.toNanos(240));
    }

    // ---- async ----

    @Test
    void asyncMethodsCompleteWithTheSameResultsAndExceptions() {
        server.json(200, Fixtures.CREDITS).error(404, "NOT_FOUND", "");
        TwitterViewerClient client = server.client().build();

        assertEquals(3050, client.creditsAsync().join().getTotal());
        CompletionException failure =
                assertThrows(CompletionException.class, () -> client.repliesAsync("https://x.com/a/status/1").join());

        assertEquals(ErrorCode.NOT_FOUND, assertInstanceOf(ApiException.class, failure.getCause()).getCode());
    }

    @Test
    void cancellingAFutureStopsFurtherRetries() {
        server.error(500, "INTERNAL", "");
        List<CompletableFuture<Void>> waits = new ArrayList<>();
        CountDownLatch waiting = new CountDownLatch(1);
        TwitterViewerClient.Builder builder = server.client();
        builder.delayer = delay -> {
            CompletableFuture<Void> wait = new CompletableFuture<>();
            waits.add(wait);
            waiting.countDown();
            return wait;
        };

        CompletableFuture<CreditBalance> future = builder.build().creditsAsync();
        assertTrue(assertDoesNotTimeOut(waiting));
        future.cancel(true);
        waits.get(0).complete(null);

        assertTrue(future.isCancelled());
        assertEquals(1, server.requests.size());
    }

    private static boolean assertDoesNotTimeOut(CountDownLatch latch) {
        try {
            return latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void interruptingASynchronousCallStopsItAndKeepsTheFlag() {
        server.reply(exchange -> Thread.sleep(5_000));
        TwitterViewerClient client = server.client().build();
        Thread.currentThread().interrupt();

        TransportException error = assertThrows(TransportException.class, client::credits);

        assertTrue(Thread.interrupted());
        assertFalse(error.isTimeout());
    }

    // ---- configuration ----

    @Test
    void environmentProvidesDefaults() {
        server.json(200, Fixtures.CREDITS);
        TwitterViewerClient.Builder builder = TwitterViewerClient.builder();
        builder.environment = Map.of(
                "TWITTERVIEWER_API_KEY", "tv_live_env", "TWITTERVIEWER_BASE_URL", server.url() + "/")::get;

        TwitterViewerClient client = builder.build();
        client.credits();

        assertEquals(server.url(), client.getBaseUrl());
        assertEquals("/api/v1/credits", server.only().path);
        assertEquals("Bearer tv_live_env", server.only().headers.getFirst("Authorization"));
    }

    @Test
    void explicitSettingsWinAndTheDefaultBaseUrlApplies() {
        TwitterViewerClient.Builder builder = TwitterViewerClient.builder().apiKey("k");
        builder.environment = name -> null;

        assertEquals("https://twitterviewer.ai", builder.build().getBaseUrl());
    }

    @Test
    void aCustomHttpClientIsUsed() {
        server.json(200, Fixtures.CREDITS);

        server.client().httpClient(HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build()).build().credits();

        assertEquals(1, server.requests.size());
    }

    @Test
    void theDefaultTimeoutIs90Seconds() {
        assertEquals(Duration.ofSeconds(90), TwitterViewerClient.DEFAULT_TIMEOUT);
    }

    @Test
    void invalidConfigurationFailsEarly() {
        TwitterViewerClient.Builder noKey = TwitterViewerClient.builder();
        noKey.environment = name -> " ";

        assertTrue(assertThrows(IllegalStateException.class, noKey::build).getMessage().contains("TWITTERVIEWER_API_KEY"));
        assertThrows(IllegalArgumentException.class,
                () -> TwitterViewerClient.builder().apiKey("k").baseUrl("twitterviewer.ai").build());
        assertThrows(IllegalArgumentException.class, () -> TwitterViewerClient.builder().maxRetries(-1));
        assertThrows(IllegalArgumentException.class, () -> TwitterViewerClient.builder().timeout(Duration.ZERO));
    }
}
