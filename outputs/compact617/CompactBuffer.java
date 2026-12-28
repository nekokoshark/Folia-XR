package top.izuna.foliamajor;

/** Keep the native sampler's 2560x4000 logical coordinates stable. */
final class CompactBuffer {
    static final int FULL=4000, COMPACT=1728, WIDTH=2560, UI=1600;
    static int height(boolean split){return split?FULL:COMPACT;}
    /** The producer publishes the height before queueing; only one draw is pending.
     * A repeated latch of the same frame must keep its previous physical height.
     * Timestamp and latched height belong to the single EGL consumer thread.
     */
    static final class FrameSize {
        private volatile int queued=FULL;
        private int latched=FULL;
        private long timestamp=Long.MIN_VALUE;
        void queue(int height){
            if(height!=FULL&&height!=COMPACT)throw new IllegalArgumentException("capture size");
            queued=height;
        }
        void transform(float[] matrix,long frameTimestamp){
            if(frameTimestamp>0&&frameTimestamp!=timestamp){timestamp=frameTimestamp;latched=queued;}
            logicalTransform(matrix,latched);
        }
    }
    static void logicalTransform(float[] m,int physicalHeight){
        if(physicalHeight==FULL)return;
        if(physicalHeight!=COMPACT)throw new IllegalArgumentException("unexpected capture size");
        float scale=(float)FULL/physicalHeight;
        // m * affine: y'=scale*y+(1-scale). SurfaceTexture's own flip/crop stays intact.
        for(int i=0;i<4;i++){float old=m[4+i];m[12+i]+=old*(1-scale);m[4+i]=old*scale;}
    }
}