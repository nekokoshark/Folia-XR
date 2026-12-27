package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class SourceMark {
    private SourceMark() {
    }

    static boolean clear(int i) {
        return (i >>> 24) < 32;
    }

    static int gap(int i) {
        return (int) (i * 0.975f);
    }

    static int left(int i) {
        return (int) (i * 0.985f);
    }

    static boolean matches(int i, int i2, boolean z) {
        int i3;
        int i4 = z ? i : i2;
        if (z) {
            i = i2;
        }
        return ((i4 >>> 16) & 255) < 65 && ((i4 >>> 8) & 255) > 185 && (i4 & 255) > 145 && ((i >>> 16) & 255) > 185 && ((i >>> 8) & 255) < 65 && (i3 = i & 255) > 40 && i3 < 165;
    }

    static int patchLeft(int i) {
        return ((i * 98) / 100) - 2;
    }

    static int patchTop(int i) {
        return ((i * 992) / 1000) - 2;
    }

    static int right(int i) {
        return (int) (i * 0.995f);
    }

    static int row(int i, boolean z) {
        return z ? (i * 21) / 50 : (int) (i * 0.996f);
    }

    static int scaled(int i, int i2, int i3) {
        return (int) ((((long) i) * ((long) i3)) / ((long) i2));
    }

    static boolean usable(int i, int i2) {
        return i >= 200 && i2 >= 160;
    }
}
