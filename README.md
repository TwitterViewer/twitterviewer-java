# TwitterViewer Java SDK

Java client for the [TwitterViewer](https://twitterviewer.ai) API: read public X (Twitter) posts, threads, profiles and replies as JSON, Markdown, text or PDF. All access is read-only. TwitterViewer is an independent service, not the official X API.

**Just want to read X in a browser?** [twitterviewer.app](https://twitterviewer.app) is the TwitterViewer web app: paste a post link or @username to read public X posts, threads, replies and profiles, no X account needed. [twitterviewer.ai](https://twitterviewer.ai) is the developer API that this SDK calls.

Requires Java 11 or newer. The only dependency is Jackson (`jackson-databind`); HTTP goes through `java.net.http.HttpClient`.

## Install

Maven:

```xml
<dependency>
  <groupId>ai.twitterviewer</groupId>
  <artifactId>twitterviewer</artifactId>
  <version>0.1.1</version>
</dependency>
```

Gradle:

```kotlin
implementation("ai.twitterviewer:twitterviewer:0.1.1")
```

## Quickstart

The API needs a Plus plan: every call from an account without it fails with `402 LIMIT_REACHED` and `details.reason` = `PLUS_REQUIRED` (API, MCP and CLI access are all part of Plus). Create an API key at [twitterviewer.ai/account/api](https://twitterviewer.ai/account/api) and export it as `TWITTERVIEWER_API_KEY`.

```java
import ai.twitterviewer.TwitterViewerClient;
import ai.twitterviewer.model.ConvertResult;

public class Quickstart {
    public static void main(String[] args) {
        TwitterViewerClient client = TwitterViewerClient.create();

        ConvertResult result = client.convert("https://x.com/jack/status/20");

        System.out.println(result.getMarkdown());
        System.out.println(result.getCredits().getRemaining() + " credits left");
    }
}
```

## Configuration

```java
TwitterViewerClient client = TwitterViewerClient.builder()
        .apiKey("tv_live_...")                 // default: TWITTERVIEWER_API_KEY
        .baseUrl("https://twitterviewer.ai")   // default: TWITTERVIEWER_BASE_URL, then this address
        .timeout(Duration.ofSeconds(90))       // default; per attempt, response body included
        .maxRetries(2)                         // 0 turns retries off
        .httpClient(HttpClient.newBuilder().proxy(ProxySelector.getDefault()).build())
        .build();
```

The client is immutable and thread-safe. Create one and reuse it.

## Methods

Every method has an `...Async` variant that returns a `CompletableFuture`. Cancelling the future stops the request and its retries.

| Method | API operation | Returns |
| --- | --- | --- |
| `convert(url[, options])` | `POST /api/v1/convert` | `ConvertResult` |
| `convertByQuery(url[, options])` | `GET /api/v1/convert` | `ConvertResult` |
| `convertDocument(url, options)` | `POST /api/v1/convert` | `RenderedDocument` |
| `convertPdf(url[, options])` | `POST /api/v1/convert` | `RenderedDocument` |
| `replies(postUrl[, max])` | `GET /api/v1/replies` | `RepliesResult` |
| `credits()` | `GET /api/v1/credits` | `CreditBalance` |
| `swapProfile(handle[, options])` | `GET /api/v1/swap/{handle}` | `RenderedDocument` |
| `swapPost(handle, id[, options])` | `GET /api/v1/swap/{handle}/status/{id}` | `RenderedDocument` |

### Convert a post, thread or profile

`url` is a link to an X post or profile (`x.com` or `twitter.com`), or an `@handle`.

```java
ConvertResult thread = client.convert("https://x.com/jack/status/20");

ConvertResult profile = client.convert("@NASA", ConvertOptions.builder()
        .max(50)            // profile links only: 1 to 200, default 20
        .replies(false)
        .reposts(false)
        .build());

for (Tweet post : profile.getPosts()) {
    System.out.println(post.getCreatedAt() + " " + post.getText());
}
if (profile.getAuthor() instanceof User) {
    System.out.println(((User) profile.getAuthor()).getFollowers());
}
```

Options for post links: `scope(Scope.THREAD)` (default, the author's connected posts), `Scope.POST` or `Scope.CONVERSATION` (thread plus the first page of replies). `stats(...)` controls the engagement numbers in the rendered document, and `format(Format.OBSIDIAN)` makes `getMarkdown()` return Obsidian Markdown.

`convertByQuery` takes the same arguments and sends them as a query string:

```java
ConvertResult result = client.convertByQuery("https://x.com/jack/status/20");
```

### Get the document body

```java
RenderedDocument markdown = client.convertDocument("https://x.com/jack/status/20",
        ConvertOptions.builder().format(Format.TEXT).build());   // default: Markdown

System.out.println(markdown.asString());
System.out.println(markdown.getPostsReturned().orElse(0));
```

### PDF

```java
RenderedDocument pdf = client.convertPdf("https://x.com/jack/status/20",
        ConvertOptions.builder().paper(Paper.LETTER).build());

pdf.writeTo(Path.of(pdf.getFileName().orElse("thread.pdf")));
```

### Replies

`max` is 20 by default, up to 100.

```java
RepliesResult replies = client.replies("https://x.com/jack/status/20", 50);
```

### Credit balance

Costs no credits.

```java
CreditBalance balance = client.credits();
System.out.println(balance.isUnlimited() ? "unlimited" : String.valueOf(balance.getTotal()));
```

### Domain swap

The same conversion, addressed like an X link. The body is Markdown unless you set another format.

```java
String posts = client.swapProfile("NASA").asString();

ConvertResult post = client.swapPost("jack", "20",
        ConvertOptions.builder().format(Format.JSON).build())
        .toConvertResult();
```

### Async

```java
client.repliesAsync("https://x.com/jack/status/20")
        .thenAccept(result -> System.out.println(result.getPostsReturned()))
        .join();
```

## Errors and retries

All exceptions are unchecked and extend `TwitterViewerException`.

| Exception | When | Useful methods |
| --- | --- | --- |
| `ApiException` | The server answered with an error status | `getStatus()`, `getCode()`, `getRawCode()`, `getMessage()`, `getRetryAfterSec()`, `getDetails()`, `getReason()` |
| `TransportException` | Connection failure, timeout or interrupt | `isTimeout()` |

Branch on `getCode()` and `getReason()`, not on the message.

```java
try {
    client.convertPdf("@NASA");
} catch (ApiException e) {
    if (e.getCode() == ErrorCode.LIMIT_REACHED) {
        // PLUS_REQUIRED or INSUFFICIENT_CREDITS
        System.err.println(e.getReason());
    } else {
        throw e;
    }
}
```

With async methods the future completes exceptionally with the same exception (`join()` wraps it in `CompletionException`).

Retries (`maxRetries`, default 2):

- Retried: connection failures, timeouts, dropped connections, `429`, and `5xx` (including gateway error pages).
- Not retried: `402`, every other `4xx`, and `501`.
- The client waits for the server's `retryAfterSec` when given, and otherwise backs off exponentially with jitter (up to 0.5 s, then 1 s, 2 s, at most 8 s). If `retryAfterSec` is longer than 120 seconds the error is thrown right away, so you can decide when to try again.

Retrying is safe: the same request from the same account within 10 minutes returns the first result and is not charged again. If an identical request is still running, the server waits for it; after a minute it answers `503` with the reason `IN_PROGRESS` and a `retryAfterSec`, which the client retries like any other `503`.

Rate limits are counted per account: 30 requests a minute.

## Credits

1 credit = 1 post returned. A quoted post counts as one more post; author profile data is free.

- A request repeated by the same account within 10 minutes returns the first result and is not charged again. Same request means:
  - conversions: the same link (case-insensitive) with the same scope, max, replies and reposts. Changing the format or stats does not matter, except that PDF is tracked separately.
  - `replies`: the same post id and `max`.
- If that result was partial (limited by the balance, or a free website preview of a conversion) and the account now has credits, the request is treated as new and charged.
- `replies` returns only as many posts as the balance covers.
- Errors and empty results are free. With a zero balance, billable calls fail with `402`; a repeat within the 10 minutes still returns the earlier result.

## Development

```bash
mvn verify
```

Tests use a local mock server. The integration tests run only when both variables are set, and they spend credits:

```bash
TWITTERVIEWER_BASE_URL=http://localhost:3400 TWITTERVIEWER_API_KEY=tv_live_... mvn verify
```

`openapi.json` is the contract. A test fails when it differs from `../openapi.json` (skipped if that file is absent) or when an operation, model property, option or error code has no counterpart in the SDK.

## License

[MIT](LICENSE)
