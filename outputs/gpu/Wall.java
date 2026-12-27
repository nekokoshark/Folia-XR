package io.local.foliawall;

// One instance per EGL render thread; all methods require the same current GL context.
public final class Wall implements AutoCloseable {
    static { System.loadLibrary("foliawall"); }
    private final Thread owner=Thread.currentThread();
    private boolean closed;
    public Wall(){ openNative(); }
    private void check(){
        if(closed || Thread.currentThread()!=owner) throw new IllegalStateException("wrong render thread or closed");
    }
    // Records [key, contentRevision, left, top, width, height]; navigation first.
    // Crop positions are physical pixels, not CSS px. Returns first omitted record.
    public int layout(int[] records){
        check();
        if(records==null || records.length<6 || records.length%6!=0 || records.length>6*1024)
            throw new IllegalArgumentException("layout records");
        return layoutNative(records);
    }
    // Call after the host has latched its SurfaceTexture. No second updateTexImage.
    public int prepare(int oes,int width,int height,float[] transform,float yaw,
                       float halfHorizontalFov,float preload,float maxEyeDisplacement){
        check();
        if(transform==null || transform.length!=16 || width<1 || height<1)
            throw new IllegalArgumentException("source");
        return prepareNative(oes,width,height,transform,yaw,halfHorizontalFov,preload,maxEyeDisplacement);
    }
    public void draw(float[] viewProjection){
        check();
        if(viewProjection==null || viewProjection.length!=16) throw new IllegalArgumentException("vp");
        drawNative(viewProjection);
    }
    // Output: key, source x, source y, instance ID. Use instance ID to lock drags.
    public boolean hit(float ox,float oy,float oz,float dx,float dy,float dz,int locked,float[] out){
        check();
        if(out==null || out.length<4)throw new IllegalArgumentException("hit result");
        return hitNative(ox,oy,oz,dx,dy,dz,locked,out);
    }
    public void close(){if(!closed){check();closeNative();closed=true;}}
    private static native void openNative();
    private static native int layoutNative(int[] records);
    private static native int prepareNative(int oes,int w,int h,float[] m,float yaw,float fov,float preload,float offset);
    private static native void drawNative(float[] vp);
    private static native boolean hitNative(float ox,float oy,float oz,float dx,float dy,float dz,int locked,float[] out);
    private static native void closeNative();
}
