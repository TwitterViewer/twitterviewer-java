package ai.twitterviewer;

/** What to convert when the link points to a post. Profile links always return recent posts. */
public enum Scope implements WireValue {
    /** The author's connected posts (server default). */
    THREAD("thread"),
    /** Only the linked post. */
    POST("post"),
    /** The thread plus the first page of replies. */
    CONVERSATION("conversation");

    private final String value;

    Scope(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }
}
