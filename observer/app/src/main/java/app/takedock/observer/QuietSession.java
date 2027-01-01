package app.takedock.observer;

/** A camera window alone cannot keep the phone silent after losing the desktop. */
final class QuietSession {
    interface Policy {
        boolean permitted();
        void activate();
        boolean active();
        void release();
    }

    static final long CHECK_MS = 5_000;
    static final long LEASE_MS = 3 * CHECK_MS;
    private final Policy policy;
    private boolean owned;
    private boolean foreground;
    private boolean closed;
    private long expires;
    private boolean needsCleanup = true; // Recover a previous interrupted session.

    QuietSession(Policy policy) {
        this.policy = policy;
    }

    boolean needsDesktop() {
        return !closed && foreground;
    }

    String update(boolean camera, boolean desktopReply, long now) {
        if (closed) return "unavailable";
        foreground = camera;
        if (!camera) expires = 0;
        try {
            if (!policy.permitted()) {
                expires = 0;
                owned = false;
                needsCleanup = true;
                return "permission";
            }
            if (needsCleanup || (owned && now >= expires)) release();
            if (!camera) return "ready";
            if (desktopReply) expires = now + LEASE_MS;
            if (now >= expires) return "waiting";
            if (!owned) {
                needsCleanup = true;
                policy.activate();
                owned = true;
                needsCleanup = false;
            }
            // A user can snooze or disable the mode. Never fight that choice.
            return policy.active() ? "active" : "limited";
        } catch (RuntimeException unavailable) {
            return "unavailable";
        }
    }

    private void release() {
        policy.release();
        needsCleanup = false;
        owned = false;
    }

    void close() {
        closed = true;
        try {
            if (owned || needsCleanup) release();
        } catch (RuntimeException ignored) { /* The independent cleanup alarm can retry. */ }
    }
}
