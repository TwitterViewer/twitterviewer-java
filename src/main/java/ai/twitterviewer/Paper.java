package ai.twitterviewer;

/** Page size of a PDF. */
public enum Paper implements WireValue {
    /** Server default. */
    A4("a4"),
    LETTER("letter");

    private final String value;

    Paper(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }
}
