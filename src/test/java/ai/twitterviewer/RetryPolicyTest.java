package ai.twitterviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Every operation follows the same retry rules: the server never charges a repeated request twice. */
@Timeout(30)
class RetryPolicyTest {
    enum Operation {
        CONVERT(c -> c.convert("@NASA")),
        CONVERT_BY_QUERY(c -> c.convertByQuery("@NASA")),
        CONVERT_PDF(c -> c.convertPdf("@NASA")),
        REPLIES(c -> c.replies("https://x.com/NASA/status/1")),
        CREDITS(TwitterViewerClient::credits),
        SWAP_PROFILE(c -> c.swapProfile("NASA")),
        SWAP_POST(c -> c.swapPost("NASA", "1"));

        final Consumer<TwitterViewerClient> call;

        Operation(Consumer<TwitterViewerClient> call) {
            this.call = call;
        }
    }

    private final MockServer server = new MockServer();

    @AfterEach
    void stop() {
        server.close();
    }

    private <E extends TwitterViewerException> E fail(Operation operation, Class<E> type) {
        return assertThrows(type, () -> operation.call.accept(server.client().build()));
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void gatewayErrorPagesAreRetried(Operation operation) {
        server.reply(MockServer.response(502, "text/html", "<html>".getBytes(StandardCharsets.UTF_8), Map.of()));

        fail(operation, ApiException.class);

        assertEquals(3, server.requests.size());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void timeoutsAreRetried(Operation operation) {
        server.reply(exchange -> Thread.sleep(2_000));

        assertThrows(TransportException.class,
                () -> operation.call.accept(server.client().timeout(Duration.ofMillis(100)).build()));

        assertEquals(2, server.delays.size());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void droppedConnectionsAreRetried(Operation operation) {
        server.reply(exchange -> exchange.close());

        fail(operation, TransportException.class);

        assertEquals(2, server.delays.size());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void aRequestStillInProgressIsRetriedAfterTheGivenWait(Operation operation) {
        server.error(503, "SERVICE_UNAVAILABLE", ",\"retryAfterSec\":5,\"details\":{\"reason\":\"IN_PROGRESS\"}");

        ApiException error = fail(operation, ApiException.class);

        assertEquals("IN_PROGRESS", error.getReason());
        assertEquals(3, server.requests.size());
        assertEquals(List.of(Duration.ofSeconds(5), Duration.ofSeconds(5)), server.delays);
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void unsupportedAndPaymentRequiredAreNotRetried(Operation operation) {
        server.error(501, "UNSUPPORTED", "").error(402, "LIMIT_REACHED", "");

        assertEquals(501, fail(operation, ApiException.class).getStatus());
        assertEquals(402, fail(operation, ApiException.class).getStatus());

        assertEquals(2, server.requests.size());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void aWaitOfMoreThanTwoMinutesIsReportedInstead(Operation operation) {
        server.error(429, "RATE_LIMITED", ",\"retryAfterSec\":121");

        assertEquals(121, fail(operation, ApiException.class).getRetryAfterSec().orElseThrow());

        assertEquals(1, server.requests.size());
        assertTrue(server.delays.isEmpty());
    }

    @ParameterizedTest
    @EnumSource(Operation.class)
    void aWaitOfExactlyTwoMinutesIsHonoured(Operation operation) {
        server.error(503, "SERVICE_UNAVAILABLE", ",\"retryAfterSec\":120").error(404, "NOT_FOUND", "");

        fail(operation, ApiException.class);

        assertEquals(List.of(Duration.ofSeconds(120)), server.delays);
    }
}
