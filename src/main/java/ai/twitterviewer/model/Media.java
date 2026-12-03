package ai.twitterviewer.model;

import java.util.Collections;
import java.util.List;

/** A photo, video or GIF. */
public final class Media {
    private String id;
    private String kind;
    private String url;
    private Integer width;
    private Integer height;
    private String altText;
    private Double durationMs;
    private List<VideoVariant> variants;

    public String getId() {
        return id;
    }

    /** {@code photo}, {@code video} or {@code gif}. */
    public String getKind() {
        return kind;
    }

    /** Photo address; cover image for video and GIF. */
    public String getUrl() {
        return url;
    }

    /** Optional. */
    public Integer getWidth() {
        return width;
    }

    /** Optional. */
    public Integer getHeight() {
        return height;
    }

    /** Optional. */
    public String getAltText() {
        return altText;
    }

    /** Optional. */
    public Double getDurationMs() {
        return durationMs;
    }

    public List<VideoVariant> getVariants() {
        return variants == null ? Collections.emptyList() : Collections.unmodifiableList(variants);
    }
}
