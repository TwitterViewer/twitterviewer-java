package ai.twitterviewer.model;

import java.time.Instant;

/** Credit balance by source. */
public final class CreditBalance {
    private long total;
    private boolean unlimited;
    private PlanCredits plan;
    private PurchasedCredits purchased;

    public long getTotal() {
        return total;
    }

    public boolean isUnlimited() {
        return unlimited;
    }

    /** Subscription credits. */
    public PlanCredits getPlan() {
        return plan;
    }

    /** Credits that never expire, including the sign-up credits. */
    public PurchasedCredits getPurchased() {
        return purchased;
    }

    /** Credits of the current subscription period. */
    public static final class PlanCredits {
        private long remaining;
        private long granted;
        private Instant expiresAt;

        public long getRemaining() {
            return remaining;
        }

        public long getGranted() {
            return granted;
        }

        /** Optional. */
        public Instant getExpiresAt() {
            return expiresAt;
        }
    }

    /** Credits that never expire. */
    public static final class PurchasedCredits {
        private long remaining;

        public long getRemaining() {
            return remaining;
        }
    }
}
