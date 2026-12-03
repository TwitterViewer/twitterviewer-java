package ai.twitterviewer.model;

/** Credits of one request. */
public final class Billing {
    private long charged;
    private long remaining;

    public long getCharged() {
        return charged;
    }

    /** A very large fixed number for accounts without a credit limit. */
    public long getRemaining() {
        return remaining;
    }
}
