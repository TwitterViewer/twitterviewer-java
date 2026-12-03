package ai.twitterviewer;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A scripted API server. Queued replies are used in order; the last one repeats. */
final class MockServer implements AutoCloseable {
    static final class Request {
        String method;
        String path;
        String rawQuery;
        Headers headers;
        String body;
    }

    interface Reply {
        void send(HttpExchange exchange) throws Exception;
    }

    final List<Request> requests = new CopyOnWriteArrayList<>();
    /** Delays the client asked for between attempts; nothing actually waits. */
    final List<Duration> delays = new CopyOnWriteArrayList<>();

    private final Deque<Reply> replies = new ArrayDeque<>();
    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();

    MockServer() {
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.setExecutor(executor);
        server.createContext("/", this::handle);
        server.start();
    }

    String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    TwitterViewerClient.Builder client() {
        TwitterViewerClient.Builder builder = TwitterViewerClient.builder().apiKey("tv_live_test").baseUrl(url());
        builder.environment = name -> null;
        builder.delayer = delay -> {
            delays.add(delay);
            return CompletableFuture.completedFuture(null);
        };
        return builder;
    }

    MockServer reply(Reply reply) {
        synchronized (replies) {
            replies.add(reply);
        }
        return this;
    }

    MockServer json(int status, String body) {
        return reply(response(status, "application/json", body.getBytes(StandardCharsets.UTF_8), Map.of()));
    }

    MockServer error(int status, String code, String extra) {
        return json(status, "{\"error\":{\"code\":\"" + code + "\",\"message\":\"nope\"" + extra + "}}");
    }

    static Reply response(int status, String contentType, byte[] body, Map<String, String> headers) {
        return exchange -> {
            Map<String, String> all = new LinkedHashMap<>(headers);
            all.put("content-type", contentType);
            all.forEach((name, value) -> exchange.getResponseHeaders().set(name, value));
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            if (body.length > 0) {
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            }
        };
    }

    Request only() {
        if (requests.size() != 1) {
            throw new AssertionError("Expected one request, got " + requests.size());
        }
        return requests.get(0);
    }

    private void handle(HttpExchange exchange) {
        try {
            Request request = new Request();
            request.method = exchange.getRequestMethod();
            request.path = exchange.getRequestURI().getRawPath();
            request.rawQuery = exchange.getRequestURI().getRawQuery();
            request.headers = exchange.getRequestHeaders();
            request.body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(request);
            Reply reply;
            synchronized (replies) {
                reply = replies.size() > 1 ? replies.poll() : replies.peek();
            }
            if (reply == null) {
                throw new IllegalStateException("No reply queued");
            }
            reply.send(exchange);
        } catch (Exception ignored) {
            // A client that gave up closes the connection under our feet.
        } finally {
            exchange.close();
        }
    }

    static List<String> queryParts(Request request) {
        return request.rawQuery == null ? new ArrayList<>() : List.of(request.rawQuery.split("&"));
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }
}
