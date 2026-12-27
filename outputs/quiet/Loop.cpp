#include "Sky.h"
#include "FrameLoop.h"
#include "FrameAudit.h"
#include <time.h>
static thread_local folia::Audit audit;
static thread_local folia::Loop loop;
#include "Quiet.h"
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_FramePort_start(JNIEnv* env,jclass,jobject activity){
    if(loop.bound)return false;
    loop={};audit={};detailSky={};
    quiet={};quiet.bind(env,activity);
    loop.env=env;
    loop.activity=env->NewGlobalRef(activity);
    if(loop.activity)loop.bound=foliaWallBind(env,activity);
    if(!loop.bound)loop.close();
    return loop.bound;
}
extern "C" JNIEXPORT void JNICALL Java_top_izuna_foliamajor_FramePort_stop(JNIEnv*,jclass){
    loop.close();
}
extern "C" JNIEXPORT XrResult XRAPI_CALL fwAction(XrActionSet set,const XrActionCreateInfo* info,XrAction* out){
    auto result=xrCreateAction(set,info,out);
    if(loop.bound&&XR_SUCCEEDED(result)){loop.actions.action(*info,*out);quiet.action(*info,*out);}
    return result;
}
extern "C" JNIEXPORT XrResult XRAPI_CALL fwSpace(XrSession sess,const XrActionSpaceCreateInfo* info,XrSpace* out){
    auto result=xrCreateActionSpace(sess,info,out);
    if(loop.bound&&XR_SUCCEEDED(result))loop.actions.space(*info,*out);
    return result;
}
// Shared submission entry for engines that already located a stereo pair.
extern "C" JNIEXPORT void foliaWallLocated(XrSession sess,const XrViewLocateInfo* info,const XrViewState* state,uint32_t count,const XrView* eyes){
    if(!loop.bound)return;
    loop.eye=2;
    if(count!=2||!eyes||!state||!info||info->viewConfigurationType!=XR_VIEW_CONFIGURATION_TYPE_PRIMARY_STEREO){loop.invalidate();return;}
    loop.session=sess;
    if(info->space!=loop.base)loop.anchored=false;
    loop.base=info->space;loop.time=info->displayTime;
    loop.locate(*state,eyes);
}
extern "C" JNIEXPORT XrResult XRAPI_CALL fwViews(XrSession sess,const XrViewLocateInfo* info,XrViewState* state,uint32_t capacity,uint32_t* count,XrView* eyes){
    auto result=xrLocateViews(sess,info,state,capacity,count,eyes);
    if(capacity>=2&&XR_SUCCEEDED(result)&&count)foliaWallLocated(sess,info,state,*count,eyes);
    else loop.invalidate();
    return result;
}
extern "C" JNIEXPORT void GL_APIENTRY fwPanel(GLenum mode,GLint first,GLsizei count){
    if(mode==GL_TRIANGLES&&first==0&&count==3&&detailSky.triangle())return;
    // Folia's panel is the only 65-pair strip; preserve the atlas/fullscreen passes.
    if(mode==GL_TRIANGLE_STRIP&&first==0&&count==130&&loop.bound){
        audit.strips++;
        if(quiet.hidden&&quiet.skip())return;
        if(loop.draw()){audit.wall++;return;}
    }
    glDrawArrays(mode,first,count);
}
extern "C" JNIEXPORT EGLBoolean EGLAPIENTRY fwContext(EGLDisplay d,EGLSurface draw,EGLSurface read,EGLContext ctx){
    if(loop.bound&&ctx==EGL_NO_CONTEXT&&eglGetCurrentContext()!=EGL_NO_CONTEXT)loop.close();
    if(ctx==EGL_NO_CONTEXT)detailSky={};
    return eglMakeCurrent(d,draw,read,ctx);
}

extern "C" JNIEXPORT XrResult XRAPI_CALL fwEnd(XrSession session,const XrFrameEndInfo* info){
    const auto result=xrEndFrame(session,info);
    if(!loop.bound)return result;
    audit.submitted(result,info);
    timespec now{};
    if(clock_gettime(CLOCK_MONOTONIC,&now)!=0)return result;
    const int64_t t=int64_t(now.tv_sec)*1000000000+now.tv_nsec;
    if(!audit.start){audit={};audit.start=t;return result;}
    if(t-audit.start>=2000000000LL){
        __android_log_print(ANDROID_LOG_INFO,"FoliaXR",
            "XR_AUDIT ms=%lld ok=%d stereo=%d wall=%d alpha=%d extra=%d partial=%d empty=%d errors=%d",
            (long long)((t-audit.start)/1000000),audit.frames,audit.stereo,audit.pairs,audit.alpha,
            audit.extra,audit.missing,audit.empty,audit.errors);
        audit={};audit.start=t;
    }
    return result;
}
