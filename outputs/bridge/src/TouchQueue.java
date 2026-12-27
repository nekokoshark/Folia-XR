package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class TouchQueue {
    private final int move;
    private Event pending;
    private final Sink sink;
    private final Poster ui;

    private final class Event implements Runnable {
        final int action;
        float scroll;
        final long session;
        long time;
        float x;
        float y;

        Event(long j, int i) {
            this.session = j;
            this.action = i;
        }

        @Override // java.lang.Runnable
        public void run() {
            synchronized (TouchQueue.this) {
                if (this == TouchQueue.this.pending) {
                    TouchQueue.this.pending = null;
                }
            }
            TouchQueue.this.sink.dispatch(this.session, this.action, this.x, this.y, this.scroll, this.time);
        }

        void set(float f, float f2, float f3, long j) {
            this.x = f;
            this.y = f2;
            this.scroll = f3;
            this.time = j;
        }
    }

    interface Poster {
        boolean post(Runnable runnable);
    }

    interface Sink {
        void dispatch(long j, int i, float f, float f2, float f3, long j2);
    }

    TouchQueue(int i, Poster poster, Sink sink) {
        this.move = i;
        this.ui = poster;
        this.sink = sink;
    }

    synchronized void post(long j, int i, float f, float f2, float f3, long j2) {
        Event event;
        if (i == this.move && (event = this.pending) != null && event.session == j) {
            this.pending.set(f, f2, f3, j2);
            return;
        }
        Event event2 = new Event(j, i);
        event2.set(f, f2, f3, j2);
        this.pending = i == this.move ? event2 : null;
        if (!this.ui.post(event2)) {
            this.pending = null;
        }
    }
}
