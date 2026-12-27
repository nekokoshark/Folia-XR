package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class FrameBudget {
    private long activeUntil;
    private long coolAfter;
    private long deadline;
    private boolean hot;
    private int previousRate;
    private boolean retry;
    private long transitionUntil;

    FrameBudget() {
    }

    void deferCapture() {
        this.retry = this.previousRate == 45;
    }

    /* JADX WARN: Code duplicated, block: B:13:0x0023  */
    boolean due(long j, int i) {
        long j2 = 1000000000 / ((long) i);
        if (i == this.previousRate) {
            long j3 = this.deadline;
            if (j - j3 >= j2) {
                this.previousRate = i;
                this.deadline = j + j2;
            } else {
                if (j + 100000 < j3) {
                    return false;
                }
                this.deadline = j3 + j2;
            }
        } else {
            this.previousRate = i;
            this.deadline = j + j2;
        }
        this.retry = false;
        return true;
    }

    boolean hot() {
        return this.hot;
    }

    void interact(long j) {
        this.activeUntil = j + 1100;
    }

    int rate(long j, boolean z, boolean z2) {
        if (j < this.activeUntil) {
            return 45;
        }
        if (z && z2) {
            return 45;
        }
        boolean z3 = this.hot;
        if (z) {
            return z3 ? 8 : 12;
        }
        return z3 ? 6 : 10;
    }

    void reset() {
        this.previousRate = 0;
        this.transitionUntil = 0L;
        this.activeUntil = 0L;
        this.retry = false;
    }

    boolean takeRetry() {
        boolean z = this.retry;
        this.retry = false;
        return z;
    }

    void thermal(long j, boolean z) {
        if (z) {
            this.hot = true;
            this.coolAfter = j + 20000;
        } else if (j >= this.coolAfter) {
            this.hot = false;
        }
    }

    void transition(long j) {
        this.activeUntil = Math.max(this.activeUntil, 500 + j);
        this.transitionUntil = j + 200;
    }

    boolean transitioning(long j) {
        return j < this.transitionUntil;
    }
}
