#include <jni.h>
#include <openxr.h>
#include <GLES3/gl3.h>
#include <cstring>
#include <cassert>
#include <cstdio>
static struct {
    bool bound=true;
    struct {XrAction select=(XrAction)1,pinch=(XrAction)2;} actions;
    jobject activity{};
    struct Env {
        int state=0,calls=0;
        jclass GetObjectClass(jobject){return nullptr;}
        jfieldID GetFieldID(jclass,const char*,const char*){return nullptr;}
        jmethodID GetMethodID(jclass,const char*,const char*){return nullptr;}
        void DeleteLocalRef(jclass){}
        int GetIntField(jobject,jfieldID){return state;}
        void CallVoidMethod(jobject,jmethodID){calls++;state=state==3?2:3;}
    } mock;
    Env* env=&mock;
} loop;
#define JNIEnv decltype(loop.mock)
#include "Quiet.h"
static int buttons[2]{};
static float strength[2]{};
static XrResult focus=XR_SUCCESS;
extern "C" XrResult XRAPI_CALL xrSyncActions(XrSession,const XrActionsSyncInfo*){return focus;}
extern "C" XrResult XRAPI_CALL xrGetActionStateBoolean(XrSession,const XrActionStateGetInfo* q,XrActionStateBoolean* b){
    int v=buttons[q->subactionPath-1];
    b->isActive=v>=0;b->currentState=!!(v&(q->action==loop.actions.select?1:2));return XR_SUCCESS;
}
extern "C" XrResult XRAPI_CALL xrGetActionStateFloat(XrSession,const XrActionStateGetInfo* q,XrActionStateFloat* f){
    f->currentState=strength[q->subactionPath-1];f->isActive=f->currentState>=0;return XR_SUCCESS;
}
void step(int count,int a=0,int b=0,float l=0,float r=0){
    buttons[0]=a;buttons[1]=b;strength[0]=l;strength[1]=r;
    assert(fwSync(nullptr,nullptr)==focus);assert(loop.mock.calls==count);
}
int main(){
    XrPath paths[]={1,2};
    XrActionCreateInfo info{};info.countSubactionPaths=2;info.subactionPaths=paths;
    strcpy(info.actionName,"move_panel");quiet.action(info,(XrAction)3);
    step(0);step(0,3);loop.mock.state=1;step(0);step(0,3);step(0);
    loop.mock.state=2;step(0,1,2);assert(!quiet.block);
    step(0);step(1,3);assert(quiet.block);
    for(int i=0;i<500;i++)step(1,3);
    step(1,1);step(1,3);step(1);assert(quiet.hidden);
    step(2,0,3);step(2);assert(!quiet.hidden&&!quiet.block);
    step(2,0,0,.8,0);assert(!quiet.block);
    step(3,0,0,.65,.8);step(3,0,0,.6,.6);
    step(3,0,0,.5,.8);step(3,0,0,.8,.8);
    step(3);step(4,0,0,.9,.9);step(4);
    focus=XR_SESSION_NOT_FOCUSED;step(4,3);focus=XR_SUCCESS;
    step(4,3);step(4,-1,-1,-1,-1);step(4,0,0,1,1);
    step(4);step(5,3,3,1,1);step(5);loop.mock.state=0;step(5);assert(!quiet.hidden);
    puts("QUIET_PASS controller=L,R pinch=2 hold=500 cross=0 focus=0 inactive=0 paused=0 exit=visible");
}
