package ai.twitterviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.twitterviewer.model.ConvertResult;
import ai.twitterviewer.model.RepliesResult;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Runs against a real server and spends a few credits. Enabled only when both variables are set.
 * The link can be changed with TWITTERVIEWER_TEST_POST_URL.
 */
@EnabledIfEnvironmentVariable(named = "TWITTERVIEWER_BASE_URL", matches = ".+")
@EnabledIfEnvironmentVariable(named = "TWITTERVIEWER_API_KEY", matches = ".+")
class IntegrationTest {
    private static final String POST_URL = System.getenv()
            .getOrDefault("TWITTERVIEWER_TEST_POST_URL", "https://x.com/jack/status/20");

    private final TwitterViewerClient client = TwitterViewerClient.create();

    @Test
    void credits() {
        assertTrue(client.credits().getTotal() >= 0);
    }

    @Test
    void convertBothWaysAndAsDocument() {
        ConvertOptions options = ConvertOptions.builder().scope(Scope.POST).build();

        ConvertResult posted = client.convert(POST_URL, options);
        ConvertResult queried = client.convertByQuery(POST_URL, options);
        RenderedDocument document = client.convertDocument(POST_URL, options);

        assertFalse(posted.getPosts().isEmpty());
        assertEquals(posted.getSourceUrl(), queried.getSourceUrl());
        assertTrue(document.getContentType().startsWith("text/markdown"));
        assertFalse(document.asString().isBlank());
    }

    @Test
    void pdfIsRenderedOrRefusedClearly() {
        try {
            byte[] bytes = client.convertPdf(POST_URL).getBytes();
            assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.US_ASCII));
        } catch (ApiException e) {
            assertTrue(e.getCode() == ErrorCode.LIMIT_REACHED || e.getCode() == ErrorCode.SERVICE_UNAVAILABLE, e.toString());
        }
    }

    @Test
    void replies() {
        RepliesResult replies = client.replies(POST_URL, 2);
        assertTrue(replies.getReplies().size() <= 2);
    }

    @Test
    void swap() {
        assertFalse(client.swapPost("jack", "20").asString().isBlank());
        assertFalse(client.swapProfile("NASA", ConvertOptions.builder().max(1).build()).asString().isBlank());
    }

    @Test
    void anUnknownKeyIsUnauthorized() {
        TwitterViewerClient wrong = TwitterViewerClient.builder().apiKey("tv_live_" + "0".repeat(32)).build();

        assertEquals(ErrorCode.UNAUTHORIZED, assertThrows(ApiException.class, wrong::credits).getCode());
    }
}
