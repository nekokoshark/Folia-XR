#pragma once
#include <openxr.h>
#include <GLES3/gl3.h>
#include <EGL/egl.h>
#include "WallApi.h"
#include "WallView.h"
#include <cstring>
#include <android/log.h>

namespace folia {
struct Hand {
    XrPath path{};
    XrSpace space{};
    bool pinch=false;
};
struct ActionSet {
    XrAction point{},select{},scroll{},hand{},pinch{};
    Hand hands[4]{};
    int count=0;
    void action(const XrActionCreateInfo& info,XrAction handle){
        auto name=info.actionName;
        if(!strcmp(name,"point"))point=handle;
        if(!strcmp(name,"select"))select=handle;
        if(!strcmp(name,"scroll"))scroll=handle;
        if(!strcmp(name,"hand_point"))hand=handle;
        if(!strcmp(name,"hand_pinch"))pinch=handle;
    }
    void space(const XrActionSpaceCreateInfo& info,XrSpace handle){
        if(count<4&&info.action&&(info.action==point||info.action==hand))
            hands[count++]={info.subactionPath,handle,info.action==hand};
    }
};
struct Sample {
    bool valid=false,down=false;
    float wheel=0;
    XrPosef pose{};
};
struct Input {
    int selected=-1,held=-1;
    bool last[4]{};
    XrPosef locked{};
    template<class Emit> void step(const Sample (&samples)[4],Emit emit){
        int pick=-1;
        for(int i=0;i<4;i++){
            const auto& s=samples[i];
            if(!s.valid)continue;
            if(pick<0||i==selected)pick=i;
        }
        // A deliberate wheel gesture should win over an idle hover.
        if(pick>=0&&std::abs(samples[pick].wheel)<=.16f)
            for(int i=0;i<4;i++)if(samples[i].valid&&std::abs(samples[i].wheel)>.16f){pick=i;break;}
        for(int i=0;i<4;i++)if(samples[i].valid&&samples[i].down&&!last[i])pick=i;
        if(held>=0){
            pick=held;
            const auto& s=samples[held];
            if(!s.valid){emit(3,locked,0);held=-1;pick=-1;}
            else if(!s.down){emit(1,s.pose,0);held=-1;}
            else {locked=s.pose;emit(2,s.pose,0);}
        }else if(pick>=0){
            const auto& s=samples[pick];
            if(s.down&&!last[pick]){
                if(emit(0,s.pose,0)){held=pick;locked=s.pose;}
            }else{
                emit(-1,s.pose,0);
                if(std::abs(s.wheel)>.16f)emit(8,s.pose,s.wheel*.18f);
            }
        }
        selected=pick;
        // A lost pose is not a release. Require a valid up before rearming.
        for(int i=0;i<4;i++)if(samples[i].valid)last[i]=samples[i].down;
    }
};
struct Loop {
    JNIEnv* env=nullptr;
    jobject activity=nullptr;
    XrSession session{};
    XrSpace base{};
    XrTime time{};
    XrView views[2]{};
    XrViewState state{};
    ActionSet actions;
    Input input;
    int eye=2,uploads=-1;
    bool bound=false,tracking=false,anchored=false,reported=false;
    float cs=1,sn=0;
    XrVector3f origin{};
    XrQuaternionf inverse{0,0,0,1};
    XrPosef local(XrPosef pose)const{
        float x=pose.position.x-origin.x,z=pose.position.z-origin.z;
        pose.position={cs*x+sn*z,pose.position.y-origin.y,cs*z-sn*x};
        auto q=pose.orientation;
        float a=inverse.w,b=inverse.y;
        pose.orientation={a*q.x+b*q.z,a*q.y+b*q.w,a*q.z-b*q.x,a*q.w-b*q.y};
        return pose;
    }
    void invalidate(){
        eye=2;uploads=-1;
        if(bound&&tracking)foliaWallFrame(env,activity,nullptr,0,nullptr);
        tracking=false;
        // Do not interpret a held trigger as a new press when tracking returns.
        input.held=-1;
    }
    void locate(const XrViewState& flags,const XrView* v){
        eye=0;uploads=-1;
        constexpr auto valid=XR_VIEW_STATE_ORIENTATION_VALID_BIT|XR_VIEW_STATE_POSITION_VALID_BIT;
        if((flags.viewStateFlags&valid)!=valid){invalidate();return;}
        tracking=true;
        if(!anchored){
            auto a=v[0].pose.position,b=v[1].pose.position;
            origin=sum(a,.5f,b,.5f);
            auto back=sum(Basis(v[0].pose.orientation).back,.5f,Basis(v[1].pose.orientation).back,.5f);
            float yaw=std::atan2(-back.x,back.z);
            cs=std::cos(yaw);sn=std::sin(yaw);
            inverse={0,std::sin(yaw/2),0,std::cos(yaw/2)};
            anchored=true;
        }
        state=flags;state.next=nullptr;
        for(int i=0;i<2;i++){
            views[i]=v[i];views[i].next=nullptr;
            views[i].pose=local(v[i].pose);
        }
    }
    Sample sample(int i){
        const auto& h=actions.hands[i];
        XrSpaceLocation loc{};loc.type=XR_TYPE_SPACE_LOCATION;
        constexpr auto valid=XR_SPACE_LOCATION_ORIENTATION_VALID_BIT|XR_SPACE_LOCATION_POSITION_VALID_BIT;
        if(XR_FAILED(xrLocateSpace(h.space,base,time,&loc))||(loc.locationFlags&valid)!=valid)return {};
        XrActionStateGetInfo get{};get.type=XR_TYPE_ACTION_STATE_GET_INFO;
        get.subactionPath=h.path;
        auto analog=[&](XrAction action,float& out){
            XrActionStateFloat value{};value.type=XR_TYPE_ACTION_STATE_FLOAT;
            get.action=action;
            if(!action||XR_FAILED(xrGetActionStateFloat(session,&get,&value))||
               !value.isActive||!std::isfinite(value.currentState))return false;
            out=value.currentState;
            return true;
        };
        bool pressed=false;
        float wheel=0;
        if(h.pinch){
            float strength;
            if(!analog(actions.pinch,strength))return {};
            pressed=strength>(input.last[i]?.55f:.75f);
        }
        else {
            XrActionStateBoolean b{};b.type=XR_TYPE_ACTION_STATE_BOOLEAN;
            get.action=actions.select;
            if(!actions.select||XR_FAILED(xrGetActionStateBoolean(session,&get,&b))||!b.isActive)return {};
            pressed=b.currentState;
            analog(actions.scroll,wheel);
        }
        return {true,pressed,wheel,local(loc.pose)};
    }
    bool draw(){
        if(!bound||eye>=2)return false;
        int index=eye++;
        if(!index){
            uploads=foliaWallFrame(env,activity,tracking?&state:nullptr,2,views);
            if(uploads<0){input.held=-1;return false;}
            if(!reported){
                __android_log_print(ANDROID_LOG_INFO,"FoliaXR","WallLoop: STEREO, first uploads=%d, action spaces=%d",uploads,actions.count);
                reported=true;
            }
            Sample samples[4]{};
            for(int i=0;i<actions.count;i++)samples[i]=sample(i);
            input.step(samples,[&](int a,const XrPosef& p,float scroll){
                return foliaWallPointer(env,activity,a,&p,scroll);
            });
        }
        return uploads>=0&&foliaWallEye(env,activity,index);
    }
    void close(){
        if(bound){foliaWallClose(env,activity);bound=false;}
        if(activity)env->DeleteGlobalRef(activity);
        activity=nullptr;env=nullptr;
    }
};
}
