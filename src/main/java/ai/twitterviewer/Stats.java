package ai.twitterviewer;

/** Which posts show engagement numbers in the rendered document. JSON posts always carry their counts. */
public enum Stats implements WireValue {
    /** Every post (server default). */
    ALL("all"),
    /** The first post only. */
    ROOT("root"),
    OFF("off");

    private final String value;

    Stats(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }
}
