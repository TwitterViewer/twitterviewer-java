package ai.twitterviewer.model;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;

/** Reads an author as a {@link User} when the JSON holds the full profile. */
final class AuthorDeserializer extends JsonDeserializer<UserLite> {
    @Override
    public UserLite deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        JsonNode node = parser.readValueAsTree();
        Class<? extends UserLite> type = node.has("bio") ? User.class : UserLite.class;
        return context.readTreeAsValue(node, type);
    }
}
