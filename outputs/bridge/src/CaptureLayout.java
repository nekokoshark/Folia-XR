package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class CaptureLayout {
    static final int H = 1600;
    static final int SPLIT_H = 4000;
    static final float UI_RATIO = 0.4f;
    static final int W = 2560;
    int copyHeight;
    int copyWidth;
    int height;
    int sourceHeight;
    int width;

    CaptureLayout() {
    }

    static int lyricTop(int i) {
        return ((i * 11) + 24) / 25;
    }

    static int skyTop(int i) {
        return (i * 21) / 25;
    }

    static int uiRows(int i) {
        return (i * 10) / 25;
    }

    void measure(int i, int i2, boolean z) {
        boolean z2 = z && ((long) i) * 5 <= ((long) i2) * 4;
        int iMax = z ? Math.max(1, uiRows(i2)) : i2;
        this.sourceHeight = iMax;
        if (!z2) {
            iMax = i2;
        }
        double d = i;
        double d2 = iMax;
        double dMin = Math.min(2560.0d / d, 1600.0d / d2);
        this.width = Math.max(1, (int) Math.round(d * dMin));
        this.height = Math.max(1, (int) Math.round(d2 * dMin));
        this.copyWidth = Math.min(i, this.width);
        int iRound = this.height;
        if (z) {
            iRound = Math.round(iRound / UI_RATIO);
        }
        this.copyHeight = Math.min(i2, iRound);
    }
}
