package top.izuna.foliamajor;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.HardwareRenderer;
import android.graphics.RenderNode;
import android.graphics.SurfaceTexture;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.Surface;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.FrameLayout;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class HardwarePanel extends GpuPanel {
    private final Runnable discard;
    private int drawing;
    private int configuredHeight=CompactBuffer.FULL;
    private boolean resizeLocked;
    private final CompactBuffer.FrameSize frameSize=new CompactBuffer.FrameSize();
    private HardwareRenderer renderer;
    private RenderNode root;
    private final Sink sink;

    interface Sink {
        boolean submit(GpuPanel gpuPanel);
    }

    HardwarePanel(SurfaceTexture surfaceTexture, WebView webView, Sink sink, Runnable runnable) {
        super(surfaceTexture, webView, 1000000);
        this.sink = sink;
        this.discard = runnable;
    }

    private void available() {
        int i;
        if (this.closed || (i = this.drawing) == 0) {
            return;
        }
        this.drawing = 0;
        if (i != this.gate.layout() || !valid() || !this.sink.submit(this)) {
            this.discard.run();
        } else {
            this.gate.frame(SystemClock.uptimeMillis());
            this.gate.take(true);
        }
    }

    void logicalTransform(float[] matrix,long timestamp){frameSize.transform(matrix,timestamp);}

    private boolean valid() {
        if (this.web.isAttachedToWindow() && this.web.isHardwareAccelerated() && this.web.getWidth() == 2560) {
            if (this.web.getHeight() == (this.gate.split() ? 4000 : 1600)) {
                return true;
            }
        }
        return false;
    }

    @Override // top.izuna.foliamajor.GpuPanel
    void close() {
        if (this.closed) {
            return;
        }
        try {
            HardwareRenderer hardwareRenderer = this.renderer;
            if (hardwareRenderer != null) {
                hardwareRenderer.destroy();
            }
        } catch (RuntimeException unused) {
            Log.w("FoliaXR", "Renderer already stopped");
        }
        try {
            RenderNode renderNode = this.root;
            if (renderNode != null) {
                renderNode.discardDisplayList();
            }
        } catch (RuntimeException unused2) {
            Log.w("FoliaXR", "Display list already removed");
        }
        super.close();
    }

    @Override // top.izuna.foliamajor.GpuPanel
    boolean hardware() {
        return true;
    }

    /* JADX INFO: renamed from: lambda$start$0$top-izuna-foliamajor-HardwarePanel, reason: not valid java name */
    /* synthetic */ void m3lambda$start$0$topizunafoliamajorHardwarePanel(SurfaceTexture surfaceTexture) {
        available();
    }

    @Override // top.izuna.foliamajor.GpuPanel
    void latched() {
        this.gate.latched();
    }

    @Override // top.izuna.foliamajor.GpuPanel
    void layout(boolean z) {
        this.gate.change(SystemClock.uptimeMillis(), z);
        ViewGroup.LayoutParams layoutParams = this.web.getLayoutParams();
        layoutParams.height = z ? 4000 : 1600;
        this.web.setLayoutParams(layoutParams);
        this.web.invalidate();
    }

    @Override // top.izuna.foliamajor.GpuPanel
    boolean next(long j, boolean z) {
        if (this.closed) {
            return false;
        }
        boolean zValid = valid();
        this.gate.size(j, zValid);
        if (!zValid) {
            return false;
        }
        if (this.drawing != 0) {
            if (this.gate.recoverNotification(j)) {
                this.drawing = 0;
                // Lost notification makes old/new size attribution uncertain.
                // Keep the current size until a fresh hardware producer is established.
                this.resizeLocked=true;
                this.discard.run();
            }
            return false;
        }
        int desired=CompactBuffer.height(this.gate.split());
        if(this.resizeLocked&&desired!=this.configuredHeight){
            // Existing fallback path is safer than interpreting a late buffer at the wrong scale.
            this.gate.stopped();
            return false;
        }
        if (!this.gate.beginDraw(j)) {
            return false;
        }
        this.drawing = this.gate.layout();
        try {
            // beginDraw only succeeds after the previous SurfaceTexture latch.
            // Do not resize in layout() while a draw is still pending.
            if(desired!=this.configuredHeight){
                this.texture.setDefaultBufferSize(CompactBuffer.WIDTH,desired);
                this.root.setPosition(0,0,CompactBuffer.WIDTH,desired);
                this.configuredHeight=desired;
            }
            this.frameSize.queue(this.configuredHeight);
            this.web.draw(this.root.beginRecording());
            this.root.endRecording();
            if ((this.renderer.createRenderRequest().setWaitForPresent(false).syncAndDraw() & 6) == 0) {
                return true;
            }
            this.gate.stopped();
            return true;
        } catch (Throwable th) {
            this.root.endRecording();
            throw th;
        }
    }

    @Override // top.izuna.foliamajor.GpuPanel
    void start(Activity activity, Handler handler, boolean z) {
        this.configuredHeight=CompactBuffer.height(z);
        this.texture.setDefaultBufferSize(CompactBuffer.WIDTH,this.configuredHeight);
        this.texture.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() { // from class: top.izuna.foliamajor.HardwarePanel$$ExternalSyntheticLambda0
            @Override // android.graphics.SurfaceTexture.OnFrameAvailableListener
            public final void onFrameAvailable(SurfaceTexture surfaceTexture) {
                HardwarePanel.this.m3lambda$start$0$topizunafoliamajorHardwarePanel(surfaceTexture);
            }
        }, handler);
        this.surface = new Surface(this.texture);
        HardwareRenderer hardwareRenderer = new HardwareRenderer();
        this.renderer = hardwareRenderer;
        hardwareRenderer.setOpaque(false);
        this.renderer.setSurface(this.surface);
        RenderNode renderNode = new RenderNode("Folia XR");
        this.root = renderNode;
        renderNode.setPosition(0,0,CompactBuffer.WIDTH,this.configuredHeight);
        this.renderer.setContentRoot(this.root);
        this.host = new FrameLayout(this.web.getContext()) { // from class: top.izuna.foliamajor.HardwarePanel.1
            @Override // android.view.ViewGroup, android.view.View
            protected void dispatchDraw(Canvas canvas) {
            }
        };
        this.parent.removeView(this.web);
        this.parent.addView(this.host, this.index, this.original);
        this.host.addView(this.web, new FrameLayout.LayoutParams(2560, z ? 4000 : 1600, 51));
        layout(z);
    }
}
