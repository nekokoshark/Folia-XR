package top.izuna.foliamajor;

import android.R;
import android.app.Activity;
import android.app.Presentation;
import android.content.DialogInterface;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.ColorDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.webkit.WebView;
import android.widget.FrameLayout;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
class GpuPanel {
    private static final int COMPACT = 1728;
    static final int H = 1600;
    static final int T = 4000;
    static final int W = 2560;
    boolean closed;
    private long compactWait;
    private VirtualDisplay display;
    private boolean fullOnly;
    final SurfaceGate gate;
    FrameLayout host;
    final int index;
    private long lastPoll;
    private View marker;
    private final int[] offset;
    final ViewGroup.LayoutParams original;
    final ViewGroup parent;
    private Presentation presentation;
    Surface surface;
    final SurfaceTexture texture;
    private Handler ui;
    private boolean visualReady;
    private boolean visualRequested;
    final WebView web;
    private int windowHeight;

    /* JADX INFO: renamed from: top.izuna.foliamajor.GpuPanel$2, reason: invalid class name */
    class AnonymousClass2 extends WebView.VisualStateCallback {
        final /* synthetic */ int val$generation;

        AnonymousClass2(int i) {
            this.val$generation = i;
        }

        /* JADX INFO: renamed from: lambda$onComplete$0$top-izuna-foliamajor-GpuPanel$2, reason: not valid java name */
        /* synthetic */ void m2lambda$onComplete$0$topizunafoliamajorGpuPanel$2(int i, long j) {
            if (GpuPanel.this.closed || i != GpuPanel.this.gate.layout() || j != i || GpuPanel.this.visualReady) {
                return;
            }
            GpuPanel.this.visualReady = true;
            GpuPanel.this.web.invalidate();
        }

        @Override // android.webkit.WebView.VisualStateCallback
        public void onComplete(final long j) {
            Handler handler = GpuPanel.this.ui;
            final int i = this.val$generation;
            handler.post(new Runnable() { // from class: top.izuna.foliamajor.GpuPanel$2$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    AnonymousClass2.this.m2lambda$onComplete$0$topizunafoliamajorGpuPanel$2(i, j);
                }
            });
        }
    }

    GpuPanel(SurfaceTexture surfaceTexture, WebView webView) {
        this(surfaceTexture, webView, 0);
    }

    GpuPanel(SurfaceTexture surfaceTexture, WebView webView, int i) {
        this.offset = new int[2];
        this.compactWait = -1L;
        this.gate = new SurfaceGate(i);
        this.texture = surfaceTexture;
        this.web = webView;
        ViewGroup viewGroup = (ViewGroup) webView.getParent();
        this.parent = viewGroup;
        this.original = webView.getLayoutParams();
        this.index = viewGroup.indexOfChild(webView);
    }

    private void requestVisual() {
        this.visualRequested = true;
        int iLayout = this.gate.layout();
        this.web.postVisualStateCallback(iLayout, new AnonymousClass2(iLayout));
    }

    void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.gate.stopped();
        try {
            this.texture.setOnFrameAvailableListener(null);
        } catch (RuntimeException unused) {
            Log.w("FoliaXR", "Texture already removed");
        }
        try {
            if (this.host != null) {
                ViewParent parent = this.web.getParent();
                FrameLayout frameLayout = this.host;
                if (parent == frameLayout) {
                    frameLayout.removeView(this.web);
                }
            }
            FrameLayout frameLayout2 = this.host;
            if (frameLayout2 != null) {
                ViewParent parent2 = frameLayout2.getParent();
                ViewGroup viewGroup = this.parent;
                if (parent2 == viewGroup) {
                    viewGroup.removeView(this.host);
                }
            }
            if (this.web.getParent() == null) {
                ViewGroup viewGroup2 = this.parent;
                viewGroup2.addView(this.web, Math.min(this.index, viewGroup2.getChildCount()), this.original);
            }
        } catch (RuntimeException unused2) {
            Log.w("FoliaXR", "Original window unavailable");
        }
        try {
            Presentation presentation = this.presentation;
            if (presentation != null) {
                presentation.dismiss();
            }
        } catch (RuntimeException unused3) {
            Log.w("FoliaXR", "Presentation already removed");
        }
        try {
            VirtualDisplay virtualDisplay = this.display;
            if (virtualDisplay != null) {
                virtualDisplay.release();
            }
        } catch (RuntimeException unused4) {
            Log.w("FoliaXR", "Display already removed");
        }
        try {
            Surface surface = this.surface;
            if (surface != null) {
                surface.release();
            }
        } catch (RuntimeException unused5) {
            Log.w("FoliaXR", "Surface already removed");
        }
    }

    boolean hardware() {
        return false;
    }

    /* JADX INFO: renamed from: lambda$start$0$top-izuna-foliamajor-GpuPanel, reason: not valid java name */
    /* synthetic */ void m0lambda$start$0$topizunafoliamajorGpuPanel(SurfaceTexture surfaceTexture) {
        if (this.closed || !this.visualReady) {
            return;
        }
        this.gate.frame(SystemClock.uptimeMillis());
    }

    /* JADX INFO: renamed from: lambda$start$1$top-izuna-foliamajor-GpuPanel, reason: not valid java name */
    /* synthetic */ void m1lambda$start$1$topizunafoliamajorGpuPanel(DialogInterface dialogInterface) {
        if (this.closed) {
            return;
        }
        this.gate.stopped();
    }

    void latched() {
    }

    void layout(boolean z) {
        this.gate.change(SystemClock.uptimeMillis(), z);
        this.visualReady = false;
        this.visualRequested = false;
        this.compactWait = -1L;
        int i = T;
        int i2 = (z || this.fullOnly) ? T : COMPACT;
        if (i2 != this.windowHeight) {
            Window window = this.presentation.getWindow();
            try {
                window.setLayout(W, i2);
            } catch (RuntimeException e) {
                if (i2 == T) {
                    throw e;
                }
                this.fullOnly = true;
                window.setLayout(W, T);
                i2 = T;
            }
            this.windowHeight = i2;
        }
        this.marker.setVisibility(z ? 4 : 0);
        ViewGroup.LayoutParams layoutParams = this.web.getLayoutParams();
        if (!z) {
            i = H;
        }
        layoutParams.height = i;
        this.web.setLayoutParams(layoutParams);
        this.web.invalidate();
    }

    /* JADX WARN: Code duplicated, block: B:20:0x0045  */
    boolean next(long j, boolean z) {
        boolean z2;
        if (this.closed) {
            return false;
        }
        if (this.gate.redraw(j, z)) {
            this.web.invalidate();
        }
        if (this.web.isAttachedToWindow() && this.web.isHardwareAccelerated() && this.web.getWidth() == W) {
            if (this.web.getHeight() == (this.gate.split() ? T : H)) {
                z2 = true;
            } else {
                z2 = false;
            }
        } else {
            z2 = false;
        }
        boolean z3 = this.host.getWidth() == W && this.host.getHeight() == this.windowHeight;
        if (this.windowHeight == COMPACT) {
            this.host.getLocationOnScreen(this.offset);
            int[] iArr = this.offset;
            z3 &= iArr[0] == 0 && iArr[1] == 0;
            if (!z3 || (z2 && !this.gate.ready())) {
                long j2 = this.compactWait;
                if (j2 < 0 || j - this.lastPoll > 1800) {
                    this.compactWait = j;
                } else if (j - j2 >= 1000) {
                    this.fullOnly = true;
                    layout(false);
                    return false;
                }
            } else {
                this.compactWait = -1L;
            }
            this.lastPoll = j;
        }
        boolean z4 = z2 & z3;
        this.gate.size(j, z4);
        if (z4 && !this.visualRequested) {
            requestVisual();
        }
        return this.gate.take(z4);
    }

    void start(Activity activity, Handler handler, boolean z) {
        this.ui = handler;
        DisplayManager displayManager = (DisplayManager) activity.getSystemService("display");
        SurfaceTexture surfaceTexture = this.texture;
        int i = T;
        surfaceTexture.setDefaultBufferSize(W, T);
        this.texture.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() { // from class: top.izuna.foliamajor.GpuPanel$$ExternalSyntheticLambda0
            @Override // android.graphics.SurfaceTexture.OnFrameAvailableListener
            public final void onFrameAvailable(SurfaceTexture surfaceTexture2) {
                GpuPanel.this.m0lambda$start$0$topizunafoliamajorGpuPanel(surfaceTexture2);
            }
        }, handler);
        this.surface = new Surface(this.texture);
        VirtualDisplay virtualDisplayCreateVirtualDisplay = displayManager.createVirtualDisplay("Folia XR", W, T, activity.getResources().getDisplayMetrics().densityDpi, this.surface, 10, new VirtualDisplay.Callback() { // from class: top.izuna.foliamajor.GpuPanel.1
            @Override // android.hardware.display.VirtualDisplay.Callback
            public void onStopped() {
                if (GpuPanel.this.closed) {
                    return;
                }
                GpuPanel.this.gate.stopped();
            }
        }, handler);
        this.display = virtualDisplayCreateVirtualDisplay;
        if (virtualDisplayCreateVirtualDisplay == null) {
            throw new IllegalStateException("Virtual display unavailable");
        }
        Presentation presentation = new Presentation(activity, this.display.getDisplay(), R.style.Theme_Material_NoActionBar_Fullscreen);
        this.presentation = presentation;
        presentation.setOnDismissListener(new DialogInterface.OnDismissListener() { // from class: top.izuna.foliamajor.GpuPanel$$ExternalSyntheticLambda1
            @Override // android.content.DialogInterface.OnDismissListener
            public final void onDismiss(DialogInterface dialogInterface) {
                GpuPanel.this.m1lambda$start$1$topizunafoliamajorGpuPanel(dialogInterface);
            }
        });
        Window window = this.presentation.getWindow();
        window.setGravity(51);
        window.clearFlags(2);
        window.addFlags(16778240);
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setFormat(-3);
        window.getDecorView().setSystemUiVisibility(5894);
        FrameLayout frameLayout = new FrameLayout(this.presentation.getContext());
        this.host = frameLayout;
        this.presentation.setContentView(frameLayout);
        this.presentation.show();
        FrameLayout frameLayout2 = new FrameLayout(this.host.getContext());
        frameLayout2.setBackgroundColor(-65434);
        View view = new View(this.host.getContext());
        view.setBackgroundColor(-16711715);
        frameLayout2.addView(view, new FrameLayout.LayoutParams(26, 32, 5));
        FrameLayout.LayoutParams layoutParams = new FrameLayout.LayoutParams(52, 32, 53);
        layoutParams.topMargin = SourceMark.row(T, true) - 16;
        this.marker = frameLayout2;
        this.host.addView(frameLayout2, layoutParams);
        this.parent.removeView(this.web);
        FrameLayout frameLayout3 = this.host;
        WebView webView = this.web;
        if (!z) {
            i = H;
        }
        frameLayout3.addView(webView, 0, new FrameLayout.LayoutParams(W, i, 51));
        layout(z);
    }
}
