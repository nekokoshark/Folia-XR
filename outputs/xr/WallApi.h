#pragma once
#include <jni.h>
#include <openxr.h>
// One wall session per EGL thread. Coordinates relative to a stationary wall origin.
// Frame returns number of captures, -1 when unavailable. Check pending Java
// exceptions before falling back. Draw into the currently bound eye surface.
extern "C" {
JNIEXPORT bool foliaWallBind(JNIEnv*,jobject);
JNIEXPORT int foliaWallFrame(JNIEnv*,jobject,const XrViewState*,uint32_t,const XrView*);
JNIEXPORT bool foliaWallEye(JNIEnv*,jobject,int);
JNIEXPORT bool foliaWallPointer(JNIEnv*,jobject,int,const XrPosef*,float);
JNIEXPORT void foliaWallClose(JNIEnv*,jobject);
}
