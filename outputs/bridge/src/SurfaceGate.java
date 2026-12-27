package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class SurfaceGate {
    private static final long DRAW_NOTICE_MS = 500;
    private static final int LATE_MS = 67;
    private static final long TIMEOUT = 2400;
    private long badSizeDeadline;
    private boolean broken;
    private boolean confirmed;
    private long deadline;
    private long drawDeadline;
    private volatile boolean drawPending;
    private long lastFrame;
    private int layout;
    private boolean pending;
    private long probeAt;
    private boolean resuming;
    private long retryAt;
    private int retryDelay;
    private boolean seen;
    private boolean split;
    private boolean wasMoving;

    SurfaceGate() {
    }

    SurfaceGate(int i) {
        this.layout = i;
    }

    private void producerSeen(long j) {
        this.lastFrame = j;
        this.retryAt = j + 67;
        this.retryDelay = 134;
    }

    boolean beginDraw(long j) {
        if (this.drawPending || this.broken) {
            return false;
        }
        this.drawDeadline = j + TIMEOUT;
        this.drawPending = true;
        return true;
    }

    void change(long j, boolean z) {
        this.layout++;
        this.split = z;
        this.pending = false;
        this.resuming = false;
        this.confirmed = false;
        this.seen = false;
        this.deadline = TIMEOUT + j;
        this.badSizeDeadline = 0L;
        producerSeen(j);
        this.probeAt = j + 400;
    }

    boolean confirm(int i) {
        if (this.broken || i != this.layout) {
            return false;
        }
        this.confirmed = true;
        return true;
    }

    boolean expired(long j, boolean z) {
        if (z && !this.wasMoving) {
            producerSeen(j);
        }
        this.wasMoving = z;
        if (!this.broken && ((j < this.drawDeadline || !this.drawPending) && (((this.confirmed && !this.resuming) || j < this.deadline) && (!z || j - this.lastFrame < 2600)))) {
            long j2 = this.badSizeDeadline;
            if (j2 == 0 || j < j2) {
                return false;
            }
        }
        return true;
    }

    int failure() {
        if (this.broken) {
            return 7;
        }
        if (this.badSizeDeadline != 0) {
            return 2;
        }
        return (this.confirmed || !this.seen) ? 3 : 4;
    }

    void frame(long j) {
        this.pending = true;
        this.seen = true;
        producerSeen(j);
    }

    void latched() {
        this.drawPending = false;
    }

    int layout() {
        return this.layout;
    }

    boolean ready() {
        return this.confirmed && !this.resuming && !this.broken && this.badSizeDeadline == 0;
    }

    boolean recoverNotification(long j) {
        if (this.drawPending && ready()) {
            long j2 = this.drawDeadline;
            if (j < j2 && j >= j2 - 1900) {
                this.layout++;
                this.pending = false;
                this.confirmed = false;
                this.seen = false;
                this.deadline = j2;
                return true;
            }
        }
        return false;
    }

    boolean redraw(long j, boolean z) {
        if (this.broken) {
            return false;
        }
        if (!this.confirmed || this.resuming) {
            if (j < this.probeAt) {
                return false;
            }
            this.probeAt = j + DRAW_NOTICE_MS;
            return true;
        }
        if (!z || this.pending || j < this.retryAt || this.badSizeDeadline != 0) {
            return false;
        }
        int i = this.retryDelay;
        this.retryAt = j + ((long) i);
        this.retryDelay = Math.min(500, i * 2);
        return true;
    }

    void resume(long j) {
        if (this.broken) {
            return;
        }
        if (this.drawPending) {
            this.layout++;
            this.confirmed = false;
            this.drawDeadline = j + TIMEOUT;
        }
        this.resuming = true;
        this.pending = false;
        this.seen = false;
        long j2 = TIMEOUT + j;
        this.deadline = j2;
        if (this.badSizeDeadline != 0) {
            this.badSizeDeadline = j2;
        }
        producerSeen(j);
        this.probeAt = j;
    }

    void size(long j, boolean z) {
        if (z) {
            this.badSizeDeadline = 0L;
        } else if (this.badSizeDeadline == 0) {
            this.badSizeDeadline = j + TIMEOUT;
        }
    }

    boolean split() {
        return this.split;
    }

    void stopped() {
        this.broken = true;
    }

    boolean take(boolean z) {
        if (!this.pending || !z || this.broken) {
            return false;
        }
        this.pending = false;
        this.resuming = false;
        return true;
    }
}
