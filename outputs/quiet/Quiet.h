#include "Gesture.h"
struct Quiet {
    Gesture gesture{};
    XrPath paths[2]{};
    XrAction grip{};
    jfieldID mode{};
    jmethodID toggle{};
    bool hidden=false,block=false;
    void bind(JNIEnv* e,jobject activity){
        auto c=e->GetObjectClass(activity);
        mode=e->GetFieldID(c,"quietMode","I");
        toggle=e->GetMethodID(c,"quietToggleXR","()V");
        e->DeleteLocalRef(c);
    }
    void action(const XrActionCreateInfo& info,XrAction a){
        if(!strcmp(info.actionName,"move_panel"))grip=a;
        if((a==grip||a==loop.actions.select||a==loop.actions.pinch)&&
           info.countSubactionPaths==2&&info.subactionPaths){
            paths[0]=info.subactionPaths[0];paths[1]=info.subactionPaths[1];
        }
    }
    void sync(XrSession s,XrResult status){
        int state=loop.env->GetIntField(loop.activity,mode);
        hidden=state==3;
        block=hidden;
        if(!state||status!=XR_SUCCESS||!paths[0]||!paths[1]||paths[0]==paths[1]){
            gesture={};return;
        }
        int buttons[2]={-1,-1};
        float pinch[2]={-1,-1};
        for(int i=0;i<2;i++){
            XrActionStateGetInfo q{};q.type=XR_TYPE_ACTION_STATE_GET_INFO;q.subactionPath=paths[i];
            auto read=[&](XrAction a){
                XrActionStateBoolean b{};b.type=XR_TYPE_ACTION_STATE_BOOLEAN;q.action=a;
                if(!a||xrGetActionStateBoolean(s,&q,&b)!=XR_SUCCESS||!b.isActive)return -1;
                return b.currentState?1:0;
            };
            int t=read(loop.actions.select),g=read(grip);
            if(t>=0&&g>=0)buttons[i]=t+2*g;
            XrActionStateFloat f{};f.type=XR_TYPE_ACTION_STATE_FLOAT;q.action=loop.actions.pinch;
            if(q.action&&xrGetActionStateFloat(s,&q,&f)==XR_SUCCESS&&f.isActive)pinch[i]=f.currentState;
        }
        bool fire=gesture.step(buttons[0],buttons[1],pinch[0],pinch[1]);
        if(fire&&state>=2)loop.env->CallVoidMethod(loop.activity,toggle);
        for(auto& p:gesture.pair)block|=p.held;
    }
    GLint program=0,view=-1,bar=-1,row=-1,caption=-1,pointer=-1;
    bool skip(){
        GLint id=0;glGetIntegerv(GL_CURRENT_PROGRAM,&id);
        if(!id)return false;
        if(program!=id){
            program=id;
            view=glGetUniformLocation(id,"viewSize");bar=glGetUniformLocation(id,"barPass");
            row=glGetUniformLocation(id,"rowPose");caption=glGetUniformLocation(id,"caption");
            pointer=glGetUniformLocation(id,"pointer");
        }
        GLfloat size[4]{},pose[4]{};GLint moved=0,sub=0;
        if(view>=0)glGetUniformfv(id,view,size);
        if(row>=0)glGetUniformfv(id,row,pose);
        if(bar>=0)glGetUniformiv(id,bar,&moved);
        if(caption>=0)glGetUniformiv(id,caption,&sub);
        if(pointer>=0)glUniform4f(pointer,0,0,0,0);
        return moved>0||(size[0]>0&&pose[0]<=0&&!sub);
    }
};
static thread_local Quiet quiet;
extern "C" JNIEXPORT XrResult XRAPI_CALL fwSync(XrSession s,const XrActionsSyncInfo* info){
    auto r=xrSyncActions(s,info);
    if(loop.bound)quiet.sync(s,r);
    return r;
}
extern "C" JNIEXPORT XrResult XRAPI_CALL fwBool(XrSession s,const XrActionStateGetInfo* q,XrActionStateBoolean* out){
    auto r=xrGetActionStateBoolean(s,q,out);
    if(r==XR_SUCCESS&&loop.bound&&quiet.block&&(q->action==loop.actions.select||q->action==quiet.grip))
        out->currentState=out->changedSinceLastSync=XR_FALSE;
    return r;
}
extern "C" JNIEXPORT XrResult XRAPI_CALL fwFloat(XrSession s,const XrActionStateGetInfo* q,XrActionStateFloat* out){
    auto r=xrGetActionStateFloat(s,q,out);
    if(r==XR_SUCCESS&&loop.bound&&quiet.block&&q->action==loop.actions.pinch){
        out->currentState=0;out->changedSinceLastSync=XR_FALSE;
    }
    return r;
}
