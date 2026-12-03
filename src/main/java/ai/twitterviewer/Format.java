package ai.twitterviewer;

/** Output format of a conversion. */
public enum Format implements WireValue {
    MARKDOWN("markdown"),
    /** Obsidian Markdown with YAML front matter. */
    OBSIDIAN("obsidian"),
    TEXT("text"),
    JSON("json"),
    /** Server-side PDF. */
    PDF("pdf");

    private final String value;

    Format(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }
}
