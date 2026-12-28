package top.izuna.foliamajor;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import android.widget.Toast;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
public final class XRActivity extends MainActivity {
    private static final int ASK_EYE = 104;
    private static final int ASK_HAND = 105;
    private static final int BAR_MOVED = 112;
    private static final int CAPTURE_PAUSE = 109;
    private static final int CAPTURE_RESUME = 110;
    private static final String EYE_PERMISSION = "com.picovr.permission.EYE_TRACKING";
    private static final int EYE_REQUEST = 17989;
    private static final int GPU_FAILED = 106;
    private static final int GPU_READY = 108;
    private static final int GPU_RELEASE = 107;
    private static final String HAND_PERMISSION = "com.picovr.permission.HAND_TRACKING";
    private static final int HAND_REQUEST = 17992;
    private static final int QUERY_TARGETS = 111;
    private static final String TAG = "FoliaXR";
    private static final int TOGGLE_VIEW = 101;
    private static final int XR_READY = 103;
    private static final Semaphore sessionLock = new Semaphore(1);
    private boolean active;
    // Published to the render thread: outside, paused, playing, hidden.
    private volatile int quietMode;

    private void quietToggleXR() {
        final long token = session;
        ui.post(() -> {
            if (!active || stopping || !immersive || token == 0 || token != session || quietMode < 2) return;
            cancelTouch();
            resetTargets();
            setQuietMode(quietMode == 3 ? (state.optBoolean("playing") ? 2 : 1) : 3);
            dirty = true;
            nextRead = 0L;
            Log.i(TAG, quietMode == 3 ? "Controls hidden" : "Controls visible");
        });
    }

    private void setQuietMode(int mode) {
        boolean changed = (mode == 3) != (quietMode == 3);
        quietMode = mode;
        if (!changed || web == null) return;
        // Fallback for unsplit WebView frames: leave the visual subtree intact.
        web.evaluateJavascript(mode == 3 ?
            "(()=>{const s=document.createElement('style');s.id='xr-quiet';" +
            "const v='[data-testid=player-visual-surface]';" +
            "s.textContent='html[data-folia-xr-360=player] body:has('+v+') *:not('+v+','+v+' *):not(:has('+v+')){opacity:0!important;pointer-events:none!important;transition:none!important}';" +
            "document.head.append(s)})()" :
            "document.getElementById('xr-quiet')?.remove()", null);
    }

    private boolean allowCopy;
    private final float[] barData;
    private boolean barMoved;
    private final FrameBudget budget;
    private boolean canAskEyes;
    private boolean canAskHands;
    private final CaptureLayout capture;
    private boolean capturePaused;
    private final ViewTreeObserver.OnDrawListener changed;
    private long copyStart;
    private boolean copying;
    private boolean dirty;
    private int displayFail;
    private long downAt;
    private volatile GpuPanel gpu;
    private int gpuBacking;
    private boolean immersive;
    private boolean inputDown;
    private final TouchQueue inputQueue;
    private long lastCopy;
    private int lastLines;
    private long lastPulse;
    private String lastSource;
    private boolean legacyHands;
    private Bitmap mirror;
    private long missingMarker;
    private long nextLayoutReport;
    private long nextRead;
    private long nextStatus;
    private long nextTargets;
    private int originalHeight;
    private int originalLimits;
    private int originalWidth;
    private final RectF panel;
    private boolean pendingEyes;
    private boolean pendingHands;
    private int permissionInFlight;
    private PowerManager power;
    private final Choreographer.FrameCallback pulse;
    private long readStart;
    private boolean reading;
    private boolean refreshingBridge;
    private int renderFail;
    private int requestedHeight;
    private boolean resizeDisabled;
    private volatile SurfaceTexture secondTexture;
    private volatile long session;
    private long softwareUntil;
    private boolean split;
    private Stage stage;
    private JSONObject state;
    private boolean stopping;
    private long targetDeadline;
    private boolean targetQueryActive;
    private long targetRequest;
    private volatile SurfaceTexture texture;
    private boolean triedGpu;
    private final Handler ui;
    private long unmarkedSince;
    private long waitingSince;
    private ViewTreeObserver watcher;
    private WebView web;
    private final int[] webLocation;
    private int writeSlot;

    public XRActivity() {
        final Handler handler = new Handler(Looper.getMainLooper());
        this.ui = handler;
        Objects.requireNonNull(handler);
        this.inputQueue = new TouchQueue(2, new TouchQueue.Poster() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda8
            @Override // top.izuna.foliamajor.TouchQueue.Poster
            public final boolean post(Runnable runnable) {
                return handler.post(runnable);
            }
        }, new TouchQueue.Sink() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda9
            @Override // top.izuna.foliamajor.TouchQueue.Sink
            public final void dispatch(long j, int i, float f, float f2, float f3, long j2) {
                XRActivity.this.dispatchXRInput(j, i, f, f2, f3, j2);
            }
        });
        this.budget = new FrameBudget();
        this.capture = new CaptureLayout();
        this.lastSource = "";
        this.lastLines = -1;
        this.barData = new float[8];
        this.changed = new ViewTreeObserver.OnDrawListener() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda10
            @Override // android.view.ViewTreeObserver.OnDrawListener
            public final void onDraw() {
                XRActivity.this.m5lambda$new$0$topizunafoliamajorXRActivity();
            }
        };
        this.state = new JSONObject();
        this.panel = new RectF();
        this.pulse = new Choreographer.FrameCallback() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda11
            @Override // android.view.Choreographer.FrameCallback
            public final void doFrame(long j) {
                XRActivity.this.tick(j);
            }
        };
        this.webLocation = new int[2];
    }

    private native long allocateXR();

    private void cancelTouch() {
        if (this.inputDown && this.web != null) {
            MotionEvent motionEventObtain = MotionEvent.obtain(this.downAt, SystemClock.uptimeMillis(), 3, 0.0f, 0.0f, 0);
            this.web.dispatchTouchEvent(motionEventObtain);
            motionEventObtain.recycle();
        }
        this.inputDown = false;
    }

    private void checkStatus(long j) {
        if (j < this.nextStatus) {
            return;
        }
        this.nextStatus = 2000 + j;
        syncTrackingPermissions();
        if (Build.VERSION.SDK_INT < 29 || this.power == null) {
            return;
        }
        try {
            boolean zHot = this.budget.hot();
            this.budget.thermal(j, this.power.getCurrentThermalStatus() >= 2);
            if (zHot != this.budget.hot()) {
                Log.i(TAG, this.budget.hot() ? "Background budget: COOL" : "Background budget: NORMAL");
            }
        } catch (RuntimeException unused) {
            this.power = null;
        }
    }

    private void closeGpu() {
        if (this.gpuBacking != 0) {
            WebView webView = this.web;
            if (webView != null) {
                webView.setBackgroundColor(0);
            }
            this.gpuBacking = 0;
        }
        if (this.gpu != null) {
            this.gpu.close();
            this.gpu = null;
        }
    }

    private void copyWeb(final long j) {
        Bitmap bitmap;
        final int width = this.web.getWidth();
        final int height = this.web.getHeight();
        final boolean zOptBoolean = this.state.optBoolean("split");
        this.capture.measure(width, height, zOptBoolean);
        int i = this.capture.copyWidth;
        final int i2 = this.capture.height;
        int i3 = this.capture.copyHeight;
        boolean z = this.copying;
        if (z || (bitmap = this.mirror) == null || bitmap.getWidth() != i || this.mirror.getHeight() != i3) {
            this.mirror = null;
            try {
                this.mirror = Bitmap.createBitmap(i, i3, Bitmap.Config.ARGB_8888);
            } catch (OutOfMemoryError unused) {
                if (!this.allowCopy || !zOptBoolean) {
                    Log.e(TAG, "High resolution capture unavailable");
                    stopXR(this.session);
                    return;
                } else {
                    this.allowCopy = false;
                    this.nextRead = 0L;
                    Log.w(TAG, "Insufficient memory for split capture, keeping full UI");
                    return;
                }
            }
        }
        final Bitmap bitmap2 = this.mirror;
        int[] iArr = this.webLocation;
        this.web.getLocationInWindow(iArr);
        this.copyStart = j;
        if (z) {
            this.softwareUntil = 10000 + j;
            this.copying = false;
        }
        if (j < this.softwareUntil) {
            softwareCopy(bitmap2, i2);
            return;
        }
        this.copying = true;
        try {
            Window window = getWindow();
            int i4 = iArr[0];
            int i5 = iArr[1];
            PixelCopy.request(window, new Rect(i4, i5, i4 + width, i5 + height), bitmap2, new PixelCopy.OnPixelCopyFinishedListener() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda1
                @Override // android.view.PixelCopy.OnPixelCopyFinishedListener
                public final void onPixelCopyFinished(int i6) {
                    XRActivity.this.m4lambda$copyWeb$7$topizunafoliamajorXRActivity(j, bitmap2, width, height, zOptBoolean, i2, i6);
                }
            }, this.ui);
        } catch (IllegalArgumentException | IllegalStateException unused2) {
            this.copying = false;
            softwareCopy(bitmap2, i2);
        }
    }

    private native void discardXR(long j);

    /* JADX INFO: Access modifiers changed from: private */
    public void dispatchXRInput(long j, int i, float f, float f2, float f3, long j2) {
        if (!this.active || this.session == 0 || this.session != j || this.stopping) {
            return;
        }
        if (i == QUERY_TARGETS) {
            this.targetQueryActive = f3 > 0.0f;
            resetTargets();
            return;
        }
        if (i == BAR_MOVED) {
            this.barMoved = f3 > 0.0f;
            this.nextRead = 0L;
            this.dirty = true;
            resetTargets();
            return;
        }
        if (i == CAPTURE_PAUSE) {
            this.capturePaused = true;
            cancelTouch();
            return;
        }
        if (i == CAPTURE_RESUME) {
            resumeCapture(SystemClock.uptimeMillis());
            return;
        }
        if (i == GPU_FAILED) {
            int i2 = (int) f3;
            if (this.gpu == null || this.gpu.gate.layout() != Math.abs(i2)) {
                return;
            }
            nextCapture(i2 < 0 ? 5 : 6);
            return;
        }
        if (i == GPU_READY) {
            if (this.gpu == null || !this.gpu.gate.confirm((int) f3)) {
                return;
            }
            reportSource(this.gpu.hardware() ? "HARDWARE" : "SURFACE");
            if (!this.gpu.hardware() || this.texture == null) {
                return;
            }
            this.texture.release();
            this.texture = null;
            return;
        }
        if (i == GPU_RELEASE) {
            if (this.gpu == null) {
                releaseTexture();
                return;
            }
            return;
        }
        if (i == XR_READY) {
            this.barMoved = false;
            this.immersive = true;
            this.waitingSince = SystemClock.uptimeMillis();
            this.nextRead = 0L;
            requestNextPermission();
            return;
        }
        if (i == ASK_EYE || i == ASK_HAND) {
            if (i == ASK_EYE) {
                this.pendingEyes = true;
            } else {
                this.pendingHands = true;
            }
            syncTrackingPermissions();
            requestNextPermission();
            return;
        }
        if (quietMode == 3 && ((i >= 0 && i <= 3) || i == 8)) return;
        if (this.gpu != null && !this.gpu.gate.ready()) {
            cancelTouch();
            return;
        }
        if (this.targetQueryActive && i != 2) {
            resetTargets();
        }
        this.dirty = true;
        this.budget.interact(SystemClock.uptimeMillis());
        if (i == 0 || i == 8 || i == TOGGLE_VIEW) {
            this.nextRead = 0L;
        }
        if (i == TOGGLE_VIEW) {
            cancelTouch();
            WebView webView = this.web;
            if (webView != null) {
                webView.evaluateJavascript("window.__foliaXRToggleView?.()", null);
                return;
            }
            return;
        }
        if (this.web == null || this.panel.isEmpty()) {
            return;
        }
        if (this.inputDown || this.panel.contains(f, f2)) {
            float fWidth = ((f - this.panel.left) / this.panel.width()) * this.web.getWidth();
            float fHeight = ((f2 - this.panel.top) / this.panel.height()) * this.web.getHeight() * (this.split ? 0.4f : 1.0f);
            if (i == 8) {
                MotionEvent.PointerProperties pointerProperties = new MotionEvent.PointerProperties();
                pointerProperties.id = 0;
                pointerProperties.toolType = 3;
                MotionEvent.PointerCoords pointerCoords = new MotionEvent.PointerCoords();
                pointerCoords.x = fWidth;
                pointerCoords.y = fHeight;
                pointerCoords.setAxisValue(9, f3);
                MotionEvent motionEventObtain = MotionEvent.obtain(j2, j2, i, 1, new MotionEvent.PointerProperties[]{pointerProperties}, new MotionEvent.PointerCoords[]{pointerCoords}, 0, 0, 1.0f, 1.0f, 0, 0, 8194, 0);
                this.web.dispatchGenericMotionEvent(motionEventObtain);
                motionEventObtain.recycle();
                return;
            }
            if (i == 0) {
                this.downAt = j2;
                this.inputDown = true;
            }
            if (this.inputDown) {
                MotionEvent motionEventObtain2 = MotionEvent.obtain(this.downAt, j2, i, fWidth, fHeight, 0);
                motionEventObtain2.setSource(4098);
                this.web.dispatchTouchEvent(motionEventObtain2);
                motionEventObtain2.recycle();
                if (i == 1 || i == 3) {
                    this.inputDown = false;
                }
            }
        }
    }

    private native void disposeXR(long j);

    private static WebView findWeb(View view) {
        if (view instanceof WebView) {
            return (WebView) view;
        }
        if (!(view instanceof ViewGroup)) {
            return null;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            WebView webViewFindWeb = findWeb(viewGroup.getChildAt(i));
            if (webViewFindWeb != null) {
                return webViewFindWeb;
            }
        }
        return null;
    }

    private boolean granted(String str) {
        return checkSelfPermission(str) == 0;
    }

    private native void handPermissionXR(long j, boolean z);

    private boolean linkedWall;
    private volatile HardwarePanel lastHardwarePanel;
    private boolean ringInput;
    private final WallLink wallLink = new WallLink();

    private int wallFrameXR(float yaw,float halfFov,float offset) {
        int n=-1;
        try {
            if(halfFov>0)n=wallLink.prepare(yaw,halfFov,offset);
        }catch(IllegalArgumentException|IllegalStateException err){
            Log.w(TAG,"Wall frame rejected",err);
        }
        ringInput=n>=0;
        if(n<0&&wallLink.held()>=0){
            sendInput(3,0,0,0);
            wallLink.unlock();
        }
        return n;
    }
    private void wallDrawXR(float[] matrix) {wallLink.draw(matrix);}
    private boolean wallInputXR(int action,float ox,float oy,float oz,float dx,float dy,float dz,float scroll) {
        int before=wallLink.held();
        float[] p=wallLink.point(action,ox,oy,oz,dx,dy,dz);
        if(p==null){
            if(before>=0&&(action==1||action==3))sendInput(3,0,0,0);
            return false;
        }
        if(action>=0)sendInput(action,p[1],p[2],scroll);
        return true;
    }
    private void wallCloseXR(){
        if(wallLink.held()>=0)sendInput(3,0,0,0);
        ringInput=false;
        wallLink.close();
    }

    private boolean initTextureXR(int i, int i2) {
        wallLink.init(i,i2);
        lastHardwarePanel=null;
        try {
            this.texture = new SurfaceTexture(i);
            if (Build.VERSION.SDK_INT < 29 || i2 == 0) {
                return true;
            }
            try {
                this.secondTexture = new SurfaceTexture(i2);
                return true;
            } catch (OutOfMemoryError | RuntimeException unused) {
                Log.w(TAG, "Secondary texture unavailable");
                return true;
            }
        } catch (OutOfMemoryError | RuntimeException unused2) {
            return false;
        }
    }

    private native void keyXR(long j, boolean z);

    private boolean latchXR(float[] fArr, boolean z) {
        GpuPanel gpuPanel = this.gpu;
        try {
            SurfaceTexture surfaceTexture = z ? this.secondTexture : this.texture;
            if (surfaceTexture == null) return false;
            surfaceTexture.updateTexImage();
            surfaceTexture.getTransformMatrix(fArr);
            HardwarePanel producer=lastHardwarePanel;
            if(z && producer!=null)producer.logicalTransform(fArr,surfaceTexture.getTimestamp());
            wallLink.latch(z,fArr);
            return true;
        } catch (RuntimeException unused) {
            return false;
        } finally {
            if (z && gpuPanel != null && gpuPanel.hardware()) {
                gpuPanel.latched();
            }
        }
    }

    private native void lineXR(long j, int i, int i2, float[] fArr);

    private boolean makeStage(boolean z) {
        Stage stage = this.stage;
        if (stage != null && stage.direct == z) {
            return true;
        }
        try {
            this.stage = new Stage(z);
            return true;
        } catch (OutOfMemoryError unused) {
            Log.e(TAG, "Not enough memory for the player panel");
            stopXR(this.session);
            return false;
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private void nextCapture(int i) {
        String str;
        boolean z = this.gpu != null && this.gpu.hardware();
        cancelTouch();
        this.panel.setEmpty();
        closeGpu();
        this.triedGpu = true;
        this.dirty = true;
        this.nextLayoutReport = 0L;
        this.nextRead = 0L;
        this.waitingSince = SystemClock.uptimeMillis();
        if (z) {
            this.renderFail = i;
        } else {
            this.displayFail = i;
            if (Build.VERSION.SDK_INT < 29) {
                i = 8;
                this.renderFail = i;
            } else {
                if (this.secondTexture != null) {
                    try {
                        boolean zOptBoolean = this.state.optBoolean("split");
                        this.gpu = new HardwarePanel(this.secondTexture, this.web, new HardwarePanel.Sink() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda2
                            @Override // top.izuna.foliamajor.HardwarePanel.Sink
                            public final boolean submit(GpuPanel gpuPanel) {
                                return XRActivity.this.onHardwareFrame(gpuPanel);
                            }
                        }, new Runnable() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda3
                            @Override // java.lang.Runnable
                            public final void run() {
                                XRActivity.this.m6lambda$nextCapture$1$topizunafoliamajorXRActivity();
                            }
                        });
                        this.lastHardwarePanel=(HardwarePanel)this.gpu;
                        this.gpu.start(this, this.ui, zOptBoolean);
                        if (i == 0) {
                            str = "Direct hardware drawing for Space Pro";
                        } else {
                            str = "Trying hardware drawing after display failure " + i;
                        }
                        Log.i(TAG, str);
                        return;
                    } catch (OutOfMemoryError | RuntimeException e) {
                        Log.w(TAG, "Hardware drawing unavailable", e);
                        closeGpu();
                    }
                }
                this.renderFail = 1;
            }
        }
        Stage stage = this.stage;
        if (stage != null && stage.direct) {
            this.stage = null;
        }
        Log.i(TAG, "Using compatible window capture, display=" + this.displayFail + " hardware=" + this.renderFail);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean onHardwareFrame(GpuPanel gpuPanel) {
        if (gpuPanel != this.gpu || !this.active || this.stopping || !this.immersive || this.capturePaused || this.session == 0 || this.web == null || this.state.optInt("xrSource") != 2 || this.state.optBoolean("split") != gpuPanel.gate.split() || !makeStage(true)) {
            return false;
        }
        boolean zSplit = gpuPanel.gate.split();
        this.capture.measure(this.web.getWidth(), this.web.getHeight(), zSplit);
        publish(null, this.capture.height, zSplit, gpuPanel.gate.layout());
        return true;
    }

    private void onXRInput(int i, float f, float f2, float f3) {
        if(ringInput&&(i==0||i==1||i==2||i==3||i==8))return;
        sendInput(i,f,f2,f3);
    }

    private void sendInput(int i, float f, float f2, float f3) {
        this.inputQueue.post(this.session, i, f, f2, f3, SystemClock.uptimeMillis());
    }

    private void onXRPlayback(final float f, final float f2, final float f3, final float f4, final int i, final boolean z) {
        final long j = this.session;
        if (j == 0) {
            return;
        }
        this.ui.post(new Runnable() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda12
            @Override // java.lang.Runnable
            public final void run() {
                XRActivity.this.m7lambda$onXRPlayback$5$topizunafoliamajorXRActivity(j, z, f, f2, f3, f4, i);
            }
        });
    }

    private void paint(Bitmap bitmap, int i, boolean z) {
        if (this.stage == null || this.session == 0 || this.state.optInt("xrSource") != 2) {
            return;
        }
        boolean zOptBoolean = this.state.optBoolean("split");
        if (!zOptBoolean ? !Stage.plainFrame(bitmap) : !Stage.splitFrame(bitmap)) {
            this.unmarkedSince = 0L;
            this.missingMarker = 0L;
            reportSource(z ? "WINDOW" : "WEBVIEW");
            publish(bitmap, i, zOptBoolean, 0);
            return;
        }
        long jUptimeMillis = SystemClock.uptimeMillis();
        if (this.waitingSince == 0) {
            this.waitingSince = jUptimeMillis;
        }
        this.dirty = true;
        if (z) {
            if (this.unmarkedSince == 0) {
                this.unmarkedSince = jUptimeMillis;
            }
            if (jUptimeMillis - this.unmarkedSince < 130) {
                return;
            }
            this.unmarkedSince = 0L;
            this.softwareUntil = jUptimeMillis + 1000;
            softwareCopy(bitmap, i);
            return;
        }
        if (this.missingMarker == 0) {
            this.missingMarker = jUptimeMillis;
        }
        if (jUptimeMillis - this.missingMarker > 800) {
            if (!this.resizeDisabled && this.requestedHeight != 0) {
                this.resizeDisabled = true;
                restoreWindow();
                Log.i(TAG, "Retrying capture at the system window size");
            } else if (zOptBoolean) {
                this.allowCopy = false;
            }
            this.missingMarker = 0L;
            this.nextRead = 0L;
            this.nextLayoutReport = 0L;
        }
    }

    private boolean permissionDefined(String str) {
        try {
            getPackageManager().getPermissionInfo(str, 0);
            return true;
        } catch (PackageManager.NameNotFoundException unused) {
            if (HAND_PERMISSION.equals(str)) {
                this.legacyHands = true;
            }
            return false;
        } catch (RuntimeException unused2) {
            Log.w(TAG, "Unable to query " + str);
            return false;
        }
    }

    private native void permissionXR(long j, boolean z);

    private float[] playbackBar() {
        JSONArray jSONArrayOptJSONArray = this.state.optJSONArray("xrBar");
        JSONArray jSONArrayOptJSONArray2 = this.state.optJSONArray("xrGrip");
        if (jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() != 4) {
            return null;
        }
        for (int i = 0; i < 4; i++) {
            this.barData[i] = (float) jSONArrayOptJSONArray.optDouble(i, -1.0d);
            this.barData[i + 4] = (jSONArrayOptJSONArray2 == null || jSONArrayOptJSONArray2.length() != 4) ? -1.0f : (float) jSONArrayOptJSONArray2.optDouble(i, -1.0d);
        }
        return this.barData;
    }

    private void prepareTransition(long j, boolean z) {
        this.budget.transition(j);
        this.nextRead = 0L;
        if (this.gpu == null || !this.gpu.hardware() || z == this.gpu.gate.split()) {
            return;
        }
        try {
            cancelTouch();
            this.panel.setEmpty();
            this.gpu.layout(z);
            this.nextLayoutReport = 0L;
            this.budget.deferCapture();
        } catch (OutOfMemoryError | RuntimeException unused) {
            nextCapture(7);
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private void present(long j, boolean z, boolean z2) {
        int color = 0;
        if (!this.triedGpu) {
            this.triedGpu = true;
            if (this.secondTexture != null && Build.VERSION.SDK_INT >= 29 && "Pico".equalsIgnoreCase(Build.MANUFACTURER) && "swan".equals(Build.DEVICE) && "B3110".equals(Build.MODEL)) {
                nextCapture(0);
                return;
            }
            if (this.texture == null) {
                nextCapture(1);
                return;
            }
            try {
                this.gpu = new GpuPanel(this.texture, this.web);
                this.gpu.start(this, this.ui, z);
                return;
            } catch (OutOfMemoryError | RuntimeException e) {
                Log.w(TAG, "Private display unavailable", e);
                nextCapture(1);
                return;
            }
        }
        if (this.gpu == null) {
            if (this.state.optInt("xrSource") != 2) {
                this.nextRead = 0L;
                return;
            }
            boolean z3 = this.copying;
            if (z3 && j - this.copyStart <= 1200) {
                this.budget.deferCapture();
                return;
            }
            if ((z3 || !sizeWindow(z)) && makeStage(false)) {
                ViewTreeObserver viewTreeObserver = this.watcher;
                if (viewTreeObserver == null || !viewTreeObserver.isAlive()) {
                    ViewTreeObserver viewTreeObserver2 = this.web.getViewTreeObserver();
                    this.watcher = viewTreeObserver2;
                    viewTreeObserver2.addOnDrawListener(this.changed);
                    this.dirty = true;
                }
                if (z2 || this.copying || this.dirty || j - this.lastCopy >= 1000) {
                    this.dirty = false;
                    this.lastCopy = j;
                    copyWeb(j);
                    return;
                }
                return;
            }
            return;
        }
        try {
            if (this.gpu.gate.expired(j, z2)) {
                nextCapture(this.gpu.gate.failure());
                return;
            }
            if (!z && this.state.optBoolean("xrClear")) {
                try {
                    color = Color.parseColor(this.state.optString("background", "#09090b"));
                } catch (IllegalArgumentException unused) {
                    color = -16185077;
                }
            }
            if (color != this.gpuBacking) {
                this.web.setBackgroundColor(color);
                this.gpuBacking = color;
            }
            if (this.gpu.gate.ready()) {
                this.waitingSince = 0L;
            }
            if (z != this.gpu.gate.split()) {
                if (this.gpu.hardware()) {
                    prepareTransition(j, z);
                    return;
                }
                cancelTouch();
                this.panel.setEmpty();
                this.gpu.layout(z);
                this.nextLayoutReport = 0L;
                return;
            }
            if (this.gpu.hardware()) {
                if (this.gpu.next(j, z2)) {
                    return;
                }
                this.budget.deferCapture();
            } else if (!this.gpu.next(j, z2)) {
                this.budget.deferCapture();
            } else if (makeStage(true)) {
                this.capture.measure(this.web.getWidth(), this.web.getHeight(), z);
                publish(null, this.capture.height, z, this.gpu.gate.layout());
            }
        } catch (OutOfMemoryError | RuntimeException unused2) {
            nextCapture(7);
        }
    }

    private void publish(Bitmap bitmap, int i, boolean z, int i2) {
        float[] fArr;
        if (this.split != z) {
            cancelTouch();
        }
        this.split = z;
        int iCompose = this.stage.compose(this.writeSlot, bitmap, this.panel, this.state, this.capture.width, i, this.split);
        JSONArray jSONArrayOptJSONArray = this.state.optJSONArray("xrRows");
        if (jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() > 45 || jSONArrayOptJSONArray.length() % 5 != 0) {
            fArr = null;
        } else {
            int length = jSONArrayOptJSONArray.length();
            float[] fArr2 = new float[length];
            for (int i3 = 0; i3 < length; i3++) {
                fArr2[i3] = (float) jSONArrayOptJSONArray.optDouble(i3, 0.0d);
            }
            fArr = fArr2;
        }
        wallLink.publish(this.state,this.stage.direct&&!this.split,this.capture.width,i);
        int iSubmitXR = submitXR(this.session, this.capture.width, i, iCompose, this.split, this.stage.base, this.stage.buffers[this.writeSlot], i2, "player".equals(this.state.optString("view")), this.split && this.state.optBoolean("xrIsolated"), this.state.optInt("xrSong"), this.state.optInt("xrLine"), this.state.optBoolean("xrArchive") ? (float) this.state.optDouble("xrProgress", 0.0d) : -1.0f, fArr, this.state.optBoolean("playing"), playbackBar());
        if (iSubmitXR < 0) {
            stopXR(this.session);
            return;
        }
        this.writeSlot = iSubmitXR;
        long jUptimeMillis = SystemClock.uptimeMillis();
        if (jUptimeMillis >= this.nextLayoutReport) {
            this.nextLayoutReport = jUptimeMillis + 15000;
            Log.i(TAG, "Panel size: " + this.capture.width + "x" + i + " / source: " + this.web.getWidth() + "x" + this.capture.sourceHeight);
        }
    }

    private void readPlayer(final long j) {
        boolean z = this.reading;
        if (!z || j - this.readStart >= 1500) {
            if (z) {
                this.state = new JSONObject();
            }
            this.readStart = j;
            this.reading = true;
            final JSONArray jSONArrayOptJSONArray = this.state.optJSONArray("xrTrail");
            String string = (jSONArrayOptJSONArray == null || jSONArrayOptJSONArray.length() <= 0) ? "[]" : Arrays.toString(separatedXR(this.session));
            this.web.evaluateJavascript("(()=>{window.__foliaXRBarMoved?.(" + this.barMoved + ");const s=window.__foliaXRState?.(" + this.immersive + "," + this.budget.hot() + "," + this.allowCopy + ",true," + sourceMode() + "," + string + ");if(s&&document.getElementById('folia-xr-alpha'))s.xrClear=true;if(s&&typeof window.__foliaXRTargets!=='function')s.xrLegacy=true;return s})()", new ValueCallback() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda0
                @Override // android.webkit.ValueCallback
                public final void onReceiveValue(Object obj) {
                    XRActivity.this.m8lambda$readPlayer$6$topizunafoliamajorXRActivity(j, jSONArrayOptJSONArray, (String) obj);
                }
            });
        }
    }

    private void readTargets(long j) {
        if (!this.targetQueryActive || this.inputDown || !this.immersive || j < this.nextTargets || j < this.targetDeadline || this.state.optInt("xrSource") != sourceMode()) {
            return;
        }
        if (this.gpu == null || this.gpu.gate.ready()) {
            final long j2 = this.session;
            final long j3 = this.targetRequest + 1;
            this.targetRequest = j3;
            this.targetDeadline = 900 + j;
            this.nextTargets = j + 180;
            this.web.evaluateJavascript("window.__foliaXRTargets?.()", new ValueCallback() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda5
                @Override // android.webkit.ValueCallback
                public final void onReceiveValue(Object obj) {
                    XRActivity.this.m9lambda$readTargets$4$topizunafoliamajorXRActivity(j3, j2, (String) obj);
                }
            });
        }
    }

    private void releaseTexture() {
        SurfaceTexture surfaceTexture = this.texture;
        this.texture = null;
        if (surfaceTexture != null) {
            surfaceTexture.release();
        }
        SurfaceTexture surfaceTexture2 = this.secondTexture;
        this.secondTexture = null;
        if (surfaceTexture2 != null) {
            surfaceTexture2.release();
        }
    }

    private void reportSource(String str) {
        if (!str.equals(this.lastSource)) {
            this.lastSource = str;
            Log.i(TAG, "Capture source: " + str);
        }
        this.waitingSince = 0L;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code duplicated, block: B:44:0x0063  */
    /* JADX WARN: Code duplicated, block: B:45:0x0066  */
    /* JADX WARN: Code duplicated, block: B:56:0x0054 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:57:0x0061 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:63:0x0022 A[SYNTHETIC] */
    /* JADX WARN: Code duplicated, block: B:64:0x0022 A[SYNTHETIC] */
    public void requestNextPermission() {
        SharedPreferences sharedPreferences;
        int i;
        if (this.permissionInFlight != 0 || !this.active || this.stopping || this.session == 0 || isFinishing() || isDestroyed()) {
            return;
        }
        while (true) {
            boolean z = this.pendingEyes;
            if (!z && !this.pendingHands) {
                return;
            }
            if (z) {
                this.pendingEyes = false;
            } else {
                this.pendingHands = false;
            }
            String str = z ? EYE_PERMISSION : HAND_PERMISSION;
            String str2 = z ? "asked-eye" : "asked-hand";
            if (z) {
                if (!this.canAskEyes) {
                    continue;
                } else if (granted(str)) {
                    continue;
                } else {
                    sharedPreferences = getSharedPreferences("folia-xr", 0);
                    if (!sharedPreferences.getBoolean(str2, false)) {
                        continue;
                    } else {
                        if (z) {
                            i = EYE_REQUEST;
                        } else {
                            i = HAND_REQUEST;
                        }
                        this.permissionInFlight = i;
                        try {
                            requestPermissions(new String[]{str}, i);
                            sharedPreferences.edit().putBoolean(str2, true).apply();
                            return;
                        } catch (RuntimeException unused) {
                            this.permissionInFlight = 0;
                            Log.w(TAG, "Could not request ".concat(str));
                        }
                    }
                }
            } else if (!this.canAskHands) {
                continue;
            } else if (granted(str)) {
                continue;
            } else {
                sharedPreferences = getSharedPreferences("folia-xr", 0);
                if (!sharedPreferences.getBoolean(str2, false)) {
                    if (z) {
                        i = EYE_REQUEST;
                    } else {
                        i = HAND_REQUEST;
                    }
                    this.permissionInFlight = i;
                    requestPermissions(new String[]{str}, i);
                    sharedPreferences.edit().putBoolean(str2, true).apply();
                    return;
                }
                continue;
            }
        }
    }

    private void resetTargets() {
        this.targetRequest++;
        this.nextTargets = 0L;
        this.targetDeadline = 0L;
    }

    private void restoreWindow() {
        if (this.requestedHeight == 0) {
            return;
        }
        this.requestedHeight = 0;
        Window window = getWindow();
        WindowManager.LayoutParams attributes = window.getAttributes();
        attributes.width = this.originalWidth;
        attributes.height = this.originalHeight;
        attributes.flags = (attributes.flags & (-513)) | this.originalLimits;
        window.setAttributes(attributes);
    }

    private void resumeCapture(long j) {
        this.capturePaused = false;
        this.lastPulse = j;
        this.budget.reset();
        resetTargets();
        this.softwareUntil = 0L;
        this.unmarkedSince = 0L;
        this.missingMarker = 0L;
        this.copyStart = 0L;
        this.readStart = 0L;
        this.nextRead = 0L;
        if (this.copying) {
            this.mirror = null;
        }
        this.reading = false;
        this.copying = false;
        this.dirty = true;
        this.state = new JSONObject();
        if (this.immersive) {
            this.waitingSince = j;
        }
        if (this.gpu != null) {
            this.gpu.gate.resume(j);
        }
        WebView webView = this.web;
        if (webView != null) {
            webView.postInvalidateOnAnimation();
        }
    }

    private native int runSession(long j);

    private native int[] separatedXR(long j);

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX INFO: renamed from: sessionEnded, reason: merged with bridge method [inline-methods] */
    public void m10lambda$startSession$2$topizunafoliamajorXRActivity(long j, int i) {
        if (j != this.session) {
            return;
        }
        Choreographer.getInstance().removeFrameCallback(this.pulse);
        cancelTouch();
        this.panel.setEmpty();
        this.copying = false;
        this.reading = false;
        this.split = false;
        setQuietMode(0); this.immersive = false;
        this.readStart = 0L;
        this.copyStart = 0L;
        stopWatching();
        closeGpu();
        releaseTexture();
        WebView webView = this.web;
        if (webView != null && webView.isAttachedToWindow()) {
            this.web.evaluateJavascript("window.__foliaXRState?.(false)", null);
        }
        restoreWindow();
        boolean z = this.stopping;
        this.session = 0L;
        disposeXR(j);
        this.stage = null;
        this.mirror = null;
        this.web = null;
        boolean z2 = this.active;
        if (z2 && z) {
            startSession();
            return;
        }
        if (!z2 || i == 0) {
            return;
        }
        Log.w(TAG, "OpenXR status " + i);
        Toast.makeText((Context) this, (CharSequence) ("OpenXR 未能启动（" + i + "），当前显示普通播放器"), 1).show();
    }

    private boolean sizeWindow(boolean z) {
        int i = z ? 4000 : 1600;
        if (this.resizeDisabled || i == this.requestedHeight) {
            return false;
        }
        Window window = getWindow();
        WindowManager.LayoutParams attributes = window.getAttributes();
        if (this.requestedHeight == 0) {
            this.originalWidth = attributes.width;
            this.originalHeight = attributes.height;
            this.originalLimits = attributes.flags & 512;
        }
        this.requestedHeight = i;
        cancelTouch();
        this.panel.setEmpty();
        attributes.width = 2560;
        attributes.height = i;
        attributes.flags |= 512;
        try {
            window.setAttributes(attributes);
        } catch (RuntimeException unused) {
            this.resizeDisabled = true;
            restoreWindow();
            Log.i(TAG, "System controls window size, using measured surface");
        }
        this.nextLayoutReport = 0L;
        return true;
    }

    private void softwareCopy(Bitmap bitmap, int i) {
        WebView webView = this.web;
        if (webView == null || webView.getWidth() < 1 || this.web.getHeight() < 1) {
            return;
        }
        Canvas canvas = new Canvas(bitmap);
        bitmap.eraseColor(0);
        canvas.scale(bitmap.getWidth() / this.web.getWidth(), bitmap.getHeight() / this.web.getHeight());
        try {
            this.web.draw(canvas);
            paint(bitmap, i, false);
        } catch (RuntimeException e) {
            if (this.waitingSince == 0) {
                this.waitingSince = SystemClock.uptimeMillis();
            }
            Log.w(TAG, "WebView snapshot unavailable", e);
        }
    }

    private int sourceMode() {
        return (this.triedGpu && (this.gpu == null || this.gpu.hardware())) ? 2 : 1;
    }

    /* JADX WARN: Multi-variable type inference failed */
    private void startSession() {
        if (!this.active || isFinishing() || isDestroyed()) {
            return;
        }
        try {
            System.loadLibrary("foliawall");
            System.loadLibrary("folia_xr");
            linkedWall=true;
            this.triedGpu = false;
            this.stage = null;
            this.lastCopy = 0L;
            this.renderFail = 0;
            this.displayFail = 0;
            this.split = false;
            setQuietMode(0); this.immersive = false;
            this.allowCopy = true;
            this.missingMarker = 0L;
            this.waitingSince = 0L;
            this.softwareUntil = 0L;
            this.lastSource = "";
            this.lastLines = -1;
            this.capturePaused = false;
            this.unmarkedSince = 0L;
            this.lastPulse = 0L;
            this.targetQueryActive = false;
            resetTargets();
            this.resizeDisabled = false;
            this.state = new JSONObject();
            this.stopping = false;
            this.writeSlot = 0;
            this.nextRead = 0L;
            this.budget.reset();
            final long jAllocateXR = allocateXR();
            if (jAllocateXR == 0) {
                this.stage = null;
                Log.e(TAG, "XR buffer initialization failed");
                Toast.makeText((Context) this, (CharSequence) "VR 画面初始化失败，当前显示普通播放器", 1).show();
            } else {
                this.session = jAllocateXR;
                this.nextStatus = 0L;
                checkStatus(SystemClock.uptimeMillis());
                new Thread(new Runnable() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda7
                    @Override // java.lang.Runnable
                    public final void run() {
                        XRActivity.this.m11lambda$startSession$3$topizunafoliamajorXRActivity(jAllocateXR);
                    }
                }, "Folia-OpenXR").start();
                Choreographer.getInstance().postFrameCallback(this.pulse);
            }
        } catch (UnsatisfiedLinkError e) {
            Log.e(TAG, "Native library", e);
            Toast.makeText((Context) this, (CharSequence) "无法加载 VR 组件，当前显示普通播放器", 1).show();
        }
    }

    private void stopWatching() {
        ViewTreeObserver viewTreeObserver = this.watcher;
        if (viewTreeObserver != null && viewTreeObserver.isAlive()) {
            this.watcher.removeOnDrawListener(this.changed);
        }
        this.watcher = null;
    }

    private native void stopXR(long j);

    private native int submitXR(long j, int i, int i2, int i3, boolean z, int i4, Bitmap bitmap, int i5, boolean z2, boolean z3, int i6, int i7, float f, float[] fArr, boolean z4, float[] fArr2);

    private void syncTrackingPermissions() {
        if (!this.active || this.stopping || this.session == 0) {
            return;
        }
        permissionXR(this.session, granted(EYE_PERMISSION));
        handPermissionXR(this.session, this.legacyHands || granted(HAND_PERMISSION));
    }

    private native void targetsXR(long j, float[] fArr);

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Multi-variable type inference failed */
    public void tick(long j) {
        WebView webView;
        if (!this.active || this.session == 0 || this.stopping) {
            return;
        }
        Choreographer.getInstance().postFrameCallback(this.pulse);
        long jUptimeMillis = SystemClock.uptimeMillis();
        if (this.capturePaused) {
            return;
        }
        long j2 = this.lastPulse;
        if (j2 != 0 && jUptimeMillis - j2 > 1800) {
            resumeCapture(jUptimeMillis);
        }
        this.lastPulse = jUptimeMillis;
        int iRate = this.state.optBoolean("xrChecking") ? 45 : this.budget.rate(jUptimeMillis, "player".equals(this.state.optString("view")), this.state.optBoolean("playing"));
        boolean z = false;
        if (!this.budget.due(j, iRate)) {
            if (this.budget.transitioning(jUptimeMillis) && this.gpu != null && this.gpu.hardware() && !this.gpu.gate.ready()) {
                z = true;
            }
            if ((this.budget.takeRetry() || z) && this.immersive && (webView = this.web) != null && webView.isAttachedToWindow() && this.web.getWidth() > 0 && this.web.getHeight() > 0 && this.state.optInt("xrSource") == sourceMode()) {
                boolean zOptBoolean = this.state.optBoolean("split");
                if (zOptBoolean == ((this.gpu == null || !this.gpu.hardware()) ? this.split : this.gpu.gate.split())) {
                    present(jUptimeMillis, zOptBoolean, true);
                    return;
                }
                return;
            }
            return;
        }
        checkStatus(jUptimeMillis);
        if (this.immersive) {
            long j3 = this.waitingSince;
            if (j3 != 0 && jUptimeMillis - j3 > 15000) {
                Log.w(TAG, "Capture source: TIMEOUT");
                Toast.makeText((Context) this, (CharSequence) "VR 画面加载超时，已切回普通播放器", 1).show();
                Choreographer.getInstance().removeFrameCallback(this.pulse);
                stopXR(this.session);
                return;
            }
        }
        if (this.gpu != null && (!this.web.isAttachedToWindow() || this.web.getWidth() < 1 || this.web.getHeight() < 1)) {
            this.gpu.gate.size(jUptimeMillis, false);
            cancelTouch();
            if (this.gpu.gate.expired(jUptimeMillis, iRate == 45)) {
                nextCapture(this.gpu.gate.failure());
                return;
            }
            return;
        }
        WebView webView2 = this.web;
        if (webView2 == null || !webView2.isAttachedToWindow()) {
            WebView webViewFindWeb = findWeb(getWindow().getDecorView());
            this.web = webViewFindWeb;
            if (webViewFindWeb != null) {
                webViewFindWeb.setBackgroundColor(0);
            }
        }
        WebView webView3 = this.web;
        if (webView3 == null || webView3.getWidth() <= 0 || this.web.getHeight() <= 0) {
            return;
        }
        if (jUptimeMillis >= this.nextRead) {
            readPlayer(jUptimeMillis);
            this.nextRead = ((long) ((iRate == 45 && "player".equals(this.state.optString("view"))) ? 0 : 34)) + jUptimeMillis;
        }
        if (this.targetQueryActive) {
            readTargets(jUptimeMillis);
        }
        if (this.immersive) {
            if (this.state.optInt("xrSource") == sourceMode()) {
                present(jUptimeMillis, this.state.optBoolean("split"), iRate == 45);
                return;
            }
            if (this.waitingSince == 0) {
                this.waitingSince = jUptimeMillis;
            }
            if (this.gpu != null) {
                if (this.gpu.gate.expired(jUptimeMillis, iRate == 45)) {
                    nextCapture(this.gpu.gate.failure());
                }
            }
        }
    }

    public boolean dispatchKeyEvent(KeyEvent keyEvent) {
        int keyCode = keyEvent.getKeyCode();
        if (!this.active || this.session == 0 || (keyCode != 96 && keyCode != 23)) {
            return super.dispatchKeyEvent(keyEvent);
        }
        keyXR(this.session, keyEvent.getAction() == 0);
        return true;
    }

    /* JADX INFO: renamed from: lambda$copyWeb$7$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m4lambda$copyWeb$7$topizunafoliamajorXRActivity(long j, Bitmap bitmap, int i, int i2, boolean z, int i3, int i4) {
        WebView webView;
        if (j != this.copyStart) {
            return;
        }
        this.copying = false;
        if (this.active && !this.capturePaused && this.session != 0 && !this.stopping && bitmap == this.mirror && (webView = this.web) != null && i == webView.getWidth() && i2 == this.web.getHeight() && z == this.state.optBoolean("split") && this.state.optInt("xrSource") == 2) {
            if (i4 == 0) {
                paint(bitmap, i3, true);
            } else {
                softwareCopy(bitmap, i3);
            }
        }
    }

    /* JADX INFO: renamed from: lambda$new$0$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m5lambda$new$0$topizunafoliamajorXRActivity() {
        this.dirty = true;
    }

    /* JADX INFO: renamed from: lambda$nextCapture$1$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m6lambda$nextCapture$1$topizunafoliamajorXRActivity() {
        if (this.session == 0 || this.stopping) {
            return;
        }
        discardXR(this.session);
    }

    /* JADX INFO: renamed from: lambda$onXRPlayback$5$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m7lambda$onXRPlayback$5$topizunafoliamajorXRActivity(long j, boolean z, float f, float f2, float f3, float f4, int i) {
        WebView webView;
        if (j == this.session && this.active && !this.stopping && (webView = this.web) != null && this.immersive && webView.getUrl() != null && this.web.getUrl().startsWith("https://localhost/")) {
            int i2 = 0;
            if (z) {
                if ("HARDWARE".equals(this.lastSource)) {
                    i2 = 2;
                } else if ("SURFACE".equals(this.lastSource)) {
                    i2 = 1;
                }
            } else if ("WINDOW".equals(this.lastSource)) {
                i2 = 3;
            } else if ("WEBVIEW".equals(this.lastSource)) {
                i2 = 4;
            }
            this.web.evaluateJavascript("window.__foliaXRPlayback?.(" + f + "," + f2 + "," + f3 + "," + f4 + "," + i + "," + z + "," + i2 + "," + this.displayFail + "," + this.renderFail + ")", null);
        }
    }

    /* JADX INFO: renamed from: lambda$readPlayer$6$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m8lambda$readPlayer$6$topizunafoliamajorXRActivity(long j, JSONArray jSONArray, String str) {
        JSONObject jSONObject;
        float[] fArr;
        WebView webView;
        if (j != this.readStart) {
            return;
        }
        this.reading = false;
        if (str == null || str.length() > 262144 || !str.startsWith("{")) {
            jSONObject = null;
        } else {
            try {
                jSONObject = new JSONObject(str);
            } catch (Exception unused) {
                jSONObject = null;
            }
        }
        if (jSONObject == null) {
            jSONObject = new JSONObject();
        }
        if (jSONObject.has("view") && (!jSONObject.has("xrSource") || !jSONObject.has("xrLine") || jSONObject.optInt("xrSpace") != 15 || jSONObject.optBoolean("xrLegacy"))) {
            if (this.immersive && !this.refreshingBridge && (webView = this.web) != null && webView.getUrl() != null && this.web.getUrl().startsWith("https://localhost/")) {
                this.refreshingBridge = true;
                Log.i(TAG, "Capture source: UPDATE");
                this.web.evaluateJavascript("// SPDX-License-Identifier: AGPL-3.0-only\n// Called once by the Activity when an older XR bridge is still in control.\n(()=>{\n    if(location.hostname!==\"localhost\" || window.__foliaXRRefreshing)return;\n    const snapshot=window.__foliaXRState?.(false,false,true,true,1);\n    // Refresh any earlier revision of the XR bridge and its cached scripts.\n    if(!snapshot || (snapshot.xrSpace===15 && \"xrSource\" in snapshot && Number.isInteger(snapshot.xrLine) &&\n            typeof window.__foliaXRTargets===\"function\"))return;\n    window.__foliaXRRefreshing=true;\n    let reloading=false;\n    const reload=()=>{\n        if(reloading)return;\n        reloading=true;\n        location.reload();\n    };\n    const worker=navigator.serviceWorker;\n    if(!worker?.controller){reload();return}\n    worker.addEventListener(\"controllerchange\",reload,{once:true});\n    // The worker may have finished updating before the bridge was probed.\n    setTimeout(reload,6000);\n    worker.getRegistration(\"/\").then(reg=>reg?.update()).catch(()=>{});\n})();\n", null);
                this.waitingSince = SystemClock.uptimeMillis();
            }
            jSONObject = new JSONObject();
        }
        JSONObject jSONObject2 = jSONObject;
        if (this.immersive && !this.capturePaused && this.active && !this.stopping && this.session != 0 && jSONObject2.has("xrLine")) {
            int iOptInt = jSONObject2.optInt("xrLine", 0);
            int iOptInt2 = jSONObject2.optInt("xrSong", 0);
            JSONArray jSONArrayOptJSONArray = jSONObject2.optJSONArray("xrTrail");
            int iMin = jSONArrayOptJSONArray == null ? 0 : Math.min(16, jSONArrayOptJSONArray.length() & (-2));
            if (iOptInt != this.state.optInt("xrLine", -1) || iOptInt2 != this.state.optInt("xrSong", -1) || iMin > 0 || (jSONArray != null && jSONArray.length() > 0)) {
                if (iMin > 0) {
                    float[] fArr2 = new float[iMin];
                    for (int i = 0; i < iMin; i++) {
                        fArr2[i] = (float) jSONArrayOptJSONArray.optDouble(i, 0.0d);
                    }
                    fArr = fArr2;
                } else {
                    fArr = null;
                }
                lineXR(this.session, iOptInt, iOptInt2, fArr);
                this.dirty = true;
            }
        }
        boolean z = (jSONObject2.optBoolean("split") == this.state.optBoolean("split") && jSONObject2.optString("view").equals(this.state.optString("view"))) ? false : true;
        boolean z2 = z && this.active && !this.stopping && this.immersive && !this.capturePaused && this.session != 0 && jSONObject2.optInt("xrSource") == sourceMode() && this.state.optInt("xrSource") == sourceMode();
        if (jSONObject2.optInt("xrSource") != this.state.optInt("xrSource") || z) {
            this.dirty = true;
            resetTargets();
            if (this.active && !this.stopping && this.session != 0 && this.targetQueryActive) {
                targetsXR(this.session, null);
            }
        }
        int iOptInt3 = jSONObject2.optInt("xrLines", -1);
        if (iOptInt3 != this.lastLines) {
            this.lastLines = iOptInt3;
            if (iOptInt3 >= 0) {
                Log.i(TAG, "Lyric lines: " + iOptInt3);
            }
        }
        this.state = jSONObject2;
        if (this.immersive && !this.capturePaused && !this.stopping && !"player".equals(this.state.optString("view")) && this.state.optBoolean("xrUiActive")) {
            this.budget.interact(SystemClock.uptimeMillis());
        }
        setQuietMode(!active || !"player".equals(state.optString("view")) ? 0 :
            quietMode == 3 ? 3 : state.optBoolean("playing") ? 2 : 1);
        if (z2) {
            prepareTransition(SystemClock.uptimeMillis(), jSONObject2.optBoolean("split"));
        }
    }

    /* JADX INFO: renamed from: lambda$readTargets$4$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m9lambda$readTargets$4$topizunafoliamajorXRActivity(long j, long j2, String str) {
        if (j == this.targetRequest && this.session == j2 && this.active && !this.stopping && !this.capturePaused && this.targetQueryActive && !this.inputDown) {
            this.targetDeadline = 0L;
            float[] fArr = null;
            if (str != null && str.startsWith("[") && str.length() <= 16384) {
                try {
                    JSONArray jSONArray = new JSONArray(str);
                    if (jSONArray.length() <= 400 && jSONArray.length() % 5 == 0) {
                        int length = jSONArray.length();
                        float[] fArr2 = new float[length];
                        for (int i = 0; i < length; i++) {
                            fArr2[i] = (float) jSONArray.getDouble(i);
                        }
                        fArr = fArr2;
                    }
                } catch (JSONException unused) {
                }
            }
            targetsXR(j2, fArr);
        }
    }

    /* JADX INFO: renamed from: lambda$startSession$3$top-izuna-foliamajor-XRActivity, reason: not valid java name */
    /* synthetic */ void m11lambda$startSession$3$topizunafoliamajorXRActivity(final long j) {
        // DEX 006e68: normal and exceptional exits are mutually exclusive.
        sessionLock.acquireUninterruptibly();
        int result = -1;
        try {
            boolean opened=linkedWall&&FramePort.start(this);
            try {
                result = runSession(j);
            } finally {
                if(opened)FramePort.stop();
            }
        } finally {
            sessionLock.release();
            final int status = result;
            this.ui.post(new Runnable() {
                @Override public void run() {
                    XRActivity.this.m10lambda$startSession$2$topizunafoliamajorXRActivity(j, status);
                }
            });
        }
    }

    public void onCreate(Bundle bundle) {
        BundledNetease.seed(this);
        super.onCreate(bundle);
        this.canAskHands = permissionDefined(HAND_PERMISSION);
        this.canAskEyes = permissionDefined(EYE_PERMISSION);
        this.power = (PowerManager) getSystemService("power");
        getWindow().addFlags(1152);
        getWindow().setBackgroundDrawable(new ColorDrawable(0));
        getWindow().setFormat(-3);
    }

    public void onPause() {
        this.active = false;
        setQuietMode(0);
        Choreographer.getInstance().removeFrameCallback(this.pulse);
        cancelTouch();
        stopWatching();
        closeGpu();
        WebView webView = this.web;
        if (webView != null && this.immersive) {
            webView.evaluateJavascript("window.__foliaXRState?.(false)", null);
        }
        restoreWindow();
        this.panel.setEmpty();
        this.reading = false;
        this.copying = false;
        this.readStart = 0L;
        this.copyStart = 0L;
        if (this.session != 0) {
            this.stopping = true;
            permissionXR(this.session, false);
            handPermissionXR(this.session, false);
            stopXR(this.session);
        }
        super.onPause();
    }

    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        if (i != EYE_REQUEST && i != HAND_REQUEST) {
            super.onRequestPermissionsResult(i, strArr, iArr);
            return;
        }
        if (i == this.permissionInFlight) {
            this.permissionInFlight = 0;
        }
        syncTrackingPermissions();
        this.ui.post(new Runnable() { // from class: top.izuna.foliamajor.XRActivity$$ExternalSyntheticLambda6
            @Override // java.lang.Runnable
            public final void run() {
                XRActivity.this.requestNextPermission();
            }
        });
    }

    public void onResume() {
        super.onResume();
        this.active = true;
        if (this.session == 0) {
            startSession();
        }
    }

    public void setRequestedOrientation(int i) {
        super.setRequestedOrientation(0);
    }
}

