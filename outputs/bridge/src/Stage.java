package top.izuna.foliamajor;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import org.json.JSONArray;
import org.json.JSONObject;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class Stage {
    static final int ATLAS_H = 3744;
    static final int BELOW = 1601;
    static final int H = 1600;
    static final int LYRIC_TOP = 2144;
    private static final int TEXT_GAP = 6;
    private static final int TEXT_H = 320;
    private static final int TEXT_W = 1440;
    static final int W = 2560;
    static final int WING_W = 1536;
    int base;
    private final Paint blit;
    private StaticLayout body;
    private Canvas canvas;
    final boolean direct;
    private final Paint extendRow;
    private final TextPaint mainPaint;
    private final Rect patch;
    private int previousLight;
    private final Paint replace;
    private int revision;
    private final Rect sky;
    private final Rect src;
    private final TextPaint subPaint;
    private StaticLayout subtitle;
    private int textHeight;
    private final int textTop;
    private final RectF visualizer;
    final Bitmap[] buffers = new Bitmap[3];
    private final Canvas[] targets = new Canvas[3];
    private final int[] priorW = new int[3];
    private final int[] priorH = new int[3];
    private final int[] drawnRevision = new int[3];
    private final boolean[] isolatedBefore = new boolean[3];
    private String original = "";
    private String translation = "";

    Stage(boolean z) {
        Paint paint = new Paint(2);
        this.replace = paint;
        Paint paint2 = new Paint();
        this.extendRow = paint2;
        this.patch = new Rect();
        this.blit = new Paint(2);
        this.src = new Rect();
        int i = BELOW;
        this.sky = new Rect(H, BELOW, W, 2141);
        this.visualizer = new RectF();
        TextPaint textPaint = new TextPaint(129);
        this.mainPaint = textPaint;
        TextPaint textPaint2 = new TextPaint(129);
        this.subPaint = textPaint2;
        this.direct = z;
        int i2 = 0;
        this.textTop = z ? 0 : i;
        textPaint.setTypeface(Typeface.create("sans-serif-medium", 0));
        textPaint2.setTypeface(Typeface.create("sans-serif", 0));
        textPaint.setShadowLayer(6.0f, 0.0f, 2.0f, -1341585127);
        textPaint2.setShadowLayer(5.0f, 0.0f, 2.0f, -1610020583);
        paint.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        paint2.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC));
        paint2.setFilterBitmap(false);
        while (true) {
            Bitmap[] bitmapArr = this.buffers;
            if (i2 >= bitmapArr.length) {
                return;
            }
            bitmapArr[i2] = Bitmap.createBitmap(z ? WING_W : W, z ? TEXT_H : ATLAS_H, Bitmap.Config.ARGB_8888);
            this.targets[i2] = new Canvas(this.buffers[i2]);
            i2++;
        }
    }

    private void clear(int i, int i2, int i3) {
        int iSave = this.canvas.save();
        this.canvas.clipRect(0, i, i2, i3);
        this.canvas.drawColor(0, PorterDuff.Mode.CLEAR);
        this.canvas.restoreToCount(iSave);
    }

    private void composeBitmap(int i, Bitmap bitmap, RectF rectF, int i2, int i3, boolean z, boolean z2) {
        if (this.priorW[i] != i2 || this.priorH[i] != i3) {
            clear(0, W, BELOW);
            clear(LYRIC_TOP, W, ATLAS_H);
            this.priorW[i] = i2;
            this.priorH[i] = i3;
        } else if (this.isolatedBefore[i] && !z2) {
            clear(LYRIC_TOP, W, ATLAS_H);
        }
        this.isolatedBefore[i] = z2;
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        this.src.set(0, 0, width, z ? CaptureLayout.uiRows(height) : height);
        this.canvas.drawBitmap(bitmap, this.src, rectF, this.replace);
        if (!z) {
            if (plainFrame(bitmap)) {
                int iPatchLeft = SourceMark.patchLeft(width);
                int iPatchTop = SourceMark.patchTop(height);
                this.src.set(iPatchLeft, iPatchTop - 1, width, iPatchTop);
                this.patch.set(((int) rectF.left) + SourceMark.scaled(iPatchLeft, width, i2), ((int) rectF.top) + SourceMark.scaled(iPatchTop, height, i3), (int) rectF.right, (int) rectF.bottom);
                this.canvas.drawBitmap(bitmap, this.src, this.patch, this.extendRow);
                return;
            }
            return;
        }
        int iSkyTop = CaptureLayout.skyTop(height);
        if (z2) {
            this.visualizer.set(rectF);
            this.visualizer.offset(0.0f, 2144.0f);
            this.src.set(0, CaptureLayout.lyricTop(height), width, iSkyTop);
            this.canvas.drawBitmap(bitmap, this.src, this.visualizer, this.replace);
        }
        this.blit.setColor(this.base);
        this.canvas.drawRect(this.sky, this.blit);
        int iSave = this.canvas.save();
        this.canvas.scale(1.0f, -1.0f, 0.0f, this.sky.exactCenterY());
        this.src.set(0, iSkyTop + 1, width, height - 1);
        this.canvas.drawBitmap(bitmap, this.src, this.sky, this.blit);
        this.canvas.restoreToCount(iSave);
    }

    private void layoutLyrics(int i) {
        this.mainPaint.setColor(i);
        this.subPaint.setColor(i);
        this.subPaint.setAlpha(210);
        float fMax = this.translation.isEmpty() ? 108.0f : 92.0f;
        for (int i2 = 0; i2 < 4; i2++) {
            this.mainPaint.setTextSize(fMax);
            this.subPaint.setTextSize(0.68f * fMax);
            this.body = wrap(this.original, this.mainPaint);
            this.subtitle = this.translation.isEmpty() ? null : wrap(this.translation, this.subPaint);
            int height = this.body.getHeight();
            StaticLayout staticLayout = this.subtitle;
            int height2 = height + (staticLayout == null ? 0 : staticLayout.getHeight() + TEXT_GAP);
            this.textHeight = height2;
            if (height2 <= 300 || fMax <= 20.0f) {
                return;
            }
            fMax = Math.max(20.0f, fMax * 0.96f * ((float) Math.sqrt(300.0f / height2)));
        }
    }

    private int lyrics(int i, JSONObject jSONObject, boolean z) {
        int color;
        String strOptString = z ? jSONObject.optString("xrText", "") : "";
        if (strOptString.isEmpty() || !"player".equals(jSONObject.optString("view"))) {
            this.subtitle = null;
            this.body = null;
            this.translation = "";
            this.original = "";
            return 0;
        }
        String strOptString2 = jSONObject.optString("xrTranslation", "");
        try {
            color = Color.parseColor(jSONObject.optString("accent", "#ffffff"));
        } catch (IllegalArgumentException unused) {
            color = -1;
        }
        int iRgb = ((Color.red(this.base) * 3) + (Color.green(this.base) * TEXT_GAP)) + Color.blue(this.base) < 1450 ? Color.rgb(((Color.red(color) * 70) / 255) + 185, ((Color.green(color) * 70) / 255) + 185, ((Color.blue(color) * 70) / 255) + 185) : Color.rgb(24, 24, 32);
        if (iRgb != this.previousLight || !strOptString.equals(this.original) || !strOptString2.equals(this.translation)) {
            int i2 = this.revision;
            this.revision = i2 != Integer.MAX_VALUE ? 1 + i2 : 1;
            this.previousLight = iRgb;
            this.original = strOptString;
            this.translation = strOptString2;
            layoutLyrics(iRgb);
        }
        int i3 = this.drawnRevision[i];
        int i4 = this.revision;
        if (i3 == i4) {
            return i4;
        }
        int i5 = this.textTop;
        clear(i5, WING_W, i5 + TEXT_H);
        int iSave = this.canvas.save();
        Canvas canvas = this.canvas;
        int i6 = this.textTop;
        canvas.clipRect(0, i6, WING_W, i6 + TEXT_H);
        this.canvas.translate(768.0f, this.textTop + 160.0f);
        float fMin = Math.min(1.0f, 300.0f / this.textHeight);
        this.canvas.scale(fMin, fMin);
        this.canvas.translate(-720.0f, (-this.textHeight) * 0.5f);
        this.body.draw(this.canvas);
        if (this.subtitle != null) {
            this.canvas.translate(0.0f, this.body.getHeight() + TEXT_GAP);
            this.subtitle.draw(this.canvas);
        }
        this.canvas.restoreToCount(iSave);
        int[] iArr = this.drawnRevision;
        int i7 = this.revision;
        iArr[i] = i7;
        return i7;
    }

    private static boolean marked(Bitmap bitmap, boolean z) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (!SourceMark.usable(width, height)) {
            return false;
        }
        int iRow = SourceMark.row(height, z);
        if (!z || SourceMark.clear(bitmap.getPixel(SourceMark.gap(width), iRow))) {
            return SourceMark.matches(bitmap.getPixel(SourceMark.left(width), iRow), bitmap.getPixel(SourceMark.right(width), iRow), z);
        }
        return false;
    }

    static boolean plainFrame(Bitmap bitmap) {
        return marked(bitmap, false);
    }

    static boolean splitFrame(Bitmap bitmap) {
        return marked(bitmap, true);
    }

    private static StaticLayout wrap(String str, TextPaint textPaint) {
        return StaticLayout.Builder.obtain(str, 0, str.length(), textPaint, TEXT_W).setAlignment(Layout.Alignment.ALIGN_CENTER).setBreakStrategy(0).build();
    }

    int compose(int i, Bitmap bitmap, RectF rectF, JSONObject jSONObject, int i2, int i3, boolean z) {
        this.canvas = this.targets[i];
        int i4 = (2560 - i2) / 2;
        int i5 = (1600 - i3) / 2;
        rectF.set(i4, i5, i4 + i2, i5 + i3);
        this.base = -16185077;
        try {
            this.base = Color.parseColor(jSONObject.optString("background", "#09090b"));
        } catch (IllegalArgumentException unused) {
        }
        boolean z2 = true;
        boolean z3 = z && jSONObject.optBoolean("xrIsolated");
        if (!this.direct) {
            composeBitmap(i, bitmap, rectF, i2, i3, z, z3);
        }
        JSONArray jSONArrayOptJSONArray = (!z || z3) ? null : jSONObject.optJSONArray("xrRows");
        if ((jSONArrayOptJSONArray != null && jSONArrayOptJSONArray.length() <= 45 && jSONArrayOptJSONArray.length() % 5 == 0) || (this.direct && z3)) {
            z2 = false;
        }
        return lyrics(i, jSONObject, z2);
    }
}
