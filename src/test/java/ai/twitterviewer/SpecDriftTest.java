package ai.twitterviewer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import ai.twitterviewer.model.Article;
import ai.twitterviewer.model.Billing;
import ai.twitterviewer.model.Card;
import ai.twitterviewer.model.ConvertResult;
import ai.twitterviewer.model.CreditBalance;
import ai.twitterviewer.model.Media;
import ai.twitterviewer.model.Poll;
import ai.twitterviewer.model.RepliesResult;
import ai.twitterviewer.model.Tweet;
import ai.twitterviewer.model.User;
import ai.twitterviewer.model.UserLite;
import ai.twitterviewer.model.VideoVariant;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** Fails when the SDK and openapi.json drift apart. */
class SpecDriftTest {
    private static final Path LOCAL = Path.of("openapi.json");
    private static final Path SHARED = Path.of("..", "openapi.json");
    /** The device-code login belongs to the CLI, not to SDKs. */
    private static final String CLI_PREFIX = "/api/v1/cli/";

    /** operationId to a call of the SDK method that implements it. */
    private static final Map<String, Consumer<TwitterViewerClient>> OPERATIONS = new LinkedHashMap<>();

    static {
        OPERATIONS.put("convertByQuery", c -> c.convertByQuery("@NASA"));
        OPERATIONS.put("convert", c -> c.convert("@NASA"));
        OPERATIONS.put("listReplies", c -> c.replies("https://x.com/NASA/status/1"));
        OPERATIONS.put("getCredits", TwitterViewerClient::credits);
        OPERATIONS.put("swapProfile", c -> c.swapProfile("NASA"));
        OPERATIONS.put("swapPost", c -> c.swapPost("NASA", "1"));
    }

    private static JsonNode spec() throws IOException {
        return Json.MAPPER.readTree(LOCAL.toFile());
    }

    @Test
    void localCopyMatchesTheSharedSpec() throws IOException {
        assumeTrue(Files.exists(SHARED), "../openapi.json is not available");

        assertEquals(Json.MAPPER.readTree(SHARED.toFile()), spec(), "Copy ../openapi.json over openapi.json");
    }

    @Test
    void everyOperationHasAMethodThatCallsIt() throws IOException {
        Set<String> inSpec = new TreeSet<>();
        spec().get("paths").properties().forEach(path -> path.getValue().properties().forEach(operation -> {
            if (path.getKey().startsWith(CLI_PREFIX)) {
                return;
            }
            String id = operation.getValue().get("operationId").asText();
            inSpec.add(id);
            Consumer<TwitterViewerClient> call = OPERATIONS.get(id);
            assertTrue(call != null, "No SDK method for operation " + id);
            try (MockServer server = new MockServer()) {
                server.reply(MockServer.response(
                        200, "application/json", "{}".getBytes(StandardCharsets.UTF_8), Map.of()));
                call.accept(server.client().build());
                assertEquals(operation.getKey().toUpperCase(), server.only().method, id);
                String pattern = path.getKey().replaceAll("\\{[^}]+}", "[^/]+");
                assertTrue(server.only().path.matches(pattern), id + " called " + server.only().path);
            }
        }));

        assertEquals(new TreeSet<>(OPERATIONS.keySet()), inSpec);
    }

    @Test
    void everyOperationHasAnAsyncVariant() {
        Set<String> methods = Arrays.stream(TwitterViewerClient.class.getMethods())
                .map(java.lang.reflect.Method::getName)
                .collect(Collectors.toSet());
        for (String name : new String[] {
            "convert", "convertByQuery", "convertDocument", "convertPdf", "replies", "credits", "swapProfile", "swapPost"
        }) {
            assertTrue(methods.contains(name), name);
            assertTrue(methods.contains(name + "Async"), name + "Async");
        }
    }

    @Test
    void errorCodesMatch() throws IOException {
        Set<String> inSpec = new TreeSet<>();
        spec().at("/components/schemas/ErrorCode/enum").forEach(code -> inSpec.add(code.asText()));
        Set<String> inSdk = Arrays.stream(ErrorCode.values())
                .filter(code -> code != ErrorCode.UNKNOWN)
                .map(Enum::name)
                .collect(Collectors.toCollection(TreeSet::new));

        assertEquals(inSpec, inSdk);
    }

    @Test
    void modelsHaveEveryDeclaredProperty() throws IOException {
        JsonNode schemas = spec().at("/components/schemas");
        for (Class<?> model : new Class<?>[] {
            UserLite.class, User.class, VideoVariant.class, Media.class, Article.class, Poll.class, Card.class,
            Tweet.class, Billing.class, ConvertResult.class, RepliesResult.class, CreditBalance.class
        }) {
            assertEquals(properties(schemas.get(model.getSimpleName())), fields(model), model.getSimpleName());
        }
        assertEquals(properties(schemas.at("/Poll/properties/options/items")), fields(Poll.Option.class));
        assertEquals(properties(schemas.at("/Tweet/properties/inReplyTo/anyOf/0")), fields(Tweet.ReplyTarget.class));
        assertEquals(properties(schemas.at("/CreditBalance/properties/plan")), fields(CreditBalance.PlanCredits.class));
        assertEquals(
                properties(schemas.at("/CreditBalance/properties/purchased")), fields(CreditBalance.PurchasedCredits.class));
    }

    @Test
    void optionsCoverEveryConvertParameter() throws IOException {
        Set<String> options = new TreeSet<>(ConvertOptions.builder()
                .scope(Scope.THREAD).format(Format.JSON).stats(Stats.ALL).max(1).replies(true).reposts(true).paper(Paper.A4)
                .build().parameters().keySet());
        options.add("url");

        assertEquals(properties(spec().at("/components/schemas/ConvertRequest")), options);
    }

    @Test
    void optionValuesMatch() throws IOException {
        JsonNode properties = spec().at("/components/schemas/ConvertRequest/properties");
        Map<String, WireValue[]> enums = Map.of(
                "scope", Scope.values(), "format", Format.values(), "stats", Stats.values(), "paper", Paper.values());
        enums.forEach((name, values) -> {
            Set<String> inSpec = new TreeSet<>();
            properties.get(name).get("enum").forEach(value -> inSpec.add(value.asText()));
            assertEquals(
                    inSpec, Arrays.stream(values).map(WireValue::value).collect(Collectors.toCollection(TreeSet::new)), name);
        });
    }

    @Test
    void versionMatchesThePom() {
        assertEquals(System.getProperty("project.version", TwitterViewerClient.VERSION), TwitterViewerClient.VERSION);
    }

    private static Set<String> properties(JsonNode schema) {
        Set<String> names = new TreeSet<>();
        schema.get("properties").fieldNames().forEachRemaining(names::add);
        return names;
    }

    private static Set<String> fields(Class<?> model) {
        Set<String> names = new TreeSet<>();
        for (Class<?> type = model; type != Object.class; type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                    JsonProperty renamed = field.getAnnotation(JsonProperty.class);
                    names.add(renamed != null ? renamed.value() : field.getName());
                }
            }
        }
        return names;
    }
}
