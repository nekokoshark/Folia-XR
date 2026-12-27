#pragma once
#include <jni.h>
#include <openxr.h>
#include <algorithm>
#include <array>
#include <cmath>
namespace folia {
// XrViews and action poses must be located at the same display time relative
// to the wall origin. GLES column-major matrices; OpenXR looks down -Z.
struct Basis {
    XrVector3f right,up,back;
    explicit Basis(XrQuaternionf q){
        float x=q.x,y=q.y,z=q.z,w=q.w;
        right={1-2*(y*y+z*z),2*(x*y+z*w),2*(x*z-y*w)};
        up={2*(x*y-z*w),1-2*(x*x+z*z),2*(y*z+x*w)};
        back={2*(x*z+y*w),2*(y*z-x*w),1-2*(x*x+y*y)};
    }
};
using Matrix=std::array<float,16>;
inline float length(XrVector3f p){return std::sqrt(p.x*p.x+p.y*p.y+p.z*p.z);}
inline void row(Matrix& m,int i,XrVector3f v,XrVector3f p,float extra=0){
    m[i]=v.x;m[i+4]=v.y;m[i+8]=v.z;
    m[i+12]=extra-(v.x*p.x+v.y*p.y+v.z*p.z);
}
inline XrVector3f sum(XrVector3f a,float s,XrVector3f b,float t){
    return {a.x*s+b.x*t,a.y*s+b.y*t,a.z*s+b.z*t};
}
struct Stereo {
    Matrix vp[2];
    float yaw=0,half=0,offset=0;
    bool locate(const XrView* eyes){
        if(!eyes)return false;
        constexpr float pi=3.1415925f;
        half=offset=0;
        Basis l(eyes[0].pose.orientation),r(eyes[1].pose.orientation);
        yaw=std::atan2(-l.back.x-r.back.x,l.back.z+r.back.z);
        for(int i=0;i<2;i++){
            const auto& e=eyes[i];const auto p=e.pose.position;
            Basis b(e.pose.orientation);
            const auto q=e.pose.orientation;
            float norm=q.x*q.x+q.y*q.y+q.z*q.z+q.w*q.w;
            if(!(std::abs(norm-1)<.001f&&length(p)<2.12f))return false;
            float left=std::tan(e.fov.angleLeft),right=std::tan(e.fov.angleRight);
            float down=std::tan(e.fov.angleDown),up=std::tan(e.fov.angleUp);
            if(!(left<right&&down<up&&std::isfinite(left+right+down+up)))return false;
            offset=std::max(offset,length(p));
            for(float x:{left,right})for(float y:{down,up}){
                auto ray=sum(sum(b.right,x,b.up,y),1,b.back,-1);
                float angle=std::abs(std::remainder(std::atan2(ray.x,-ray.z)-yaw,2*pi));
                // Looking past a pole can span all azimuths.
                half=std::max(half,angle>=pi/2?pi:angle);
            }
            auto& m=vp[i];
            row(m,0,sum(b.right,2/(right-left),b.back,(right+left)/(right-left)),p);
            row(m,1,sum(b.up,2/(up-down),b.back,(up+down)/(up-down)),p);
            constexpr float n=.05f,f=100.f;
            row(m,2,sum(b.back,-(f+n)/(f-n),b.up,0),p,-2*f*n/(f-n));
            row(m,3,sum(b.back,-1,b.up,0),p);
        }
        return half>0;
    }
};
// Render-thread object, lifetime strictly inside a single EGL session.
// Keep no local JNI refs across calls. Caller owns env and activity.
class WallView {
    jmethodID frame=nullptr,draw=nullptr,input=nullptr,close=nullptr;
    Stereo views{};
    jfloatArray matrix=nullptr;
    bool active=false;
public:
    bool bind(JNIEnv* env,jobject activity){
        if(matrix)return false;
        auto cls=env->GetObjectClass(activity);
        if(!cls)return false;
        frame=env->GetMethodID(cls,"wallFrameXR","(FFF)I");
        if(frame)draw=env->GetMethodID(cls,"wallDrawXR","([F)V");
        if(draw)input=env->GetMethodID(cls,"wallInputXR","(IFFFFFFF)Z");
        if(input)close=env->GetMethodID(cls,"wallCloseXR","()V");
        env->DeleteLocalRef(cls);
        if(!close||env->ExceptionCheck())return false;
        auto a=env->NewFloatArray(16);
        if(!a)return false;
        matrix=static_cast<jfloatArray>(env->NewGlobalRef(a));
        env->DeleteLocalRef(a);
        return matrix!=nullptr;
    }
    int begin(JNIEnv* env,jobject activity,const XrView* eyes){
        active=false;
        if(!matrix)return -1;
        if(!views.locate(eyes)){
            env->CallIntMethod(activity,frame,0.f,0.f,0.f);
            return -1;
        }
        jint n=env->CallIntMethod(activity,frame,views.yaw,views.half,views.offset);
        if(env->ExceptionCheck())return -1;
        active=n>=0;
        return n;
    }
    bool eye(JNIEnv* env,jobject activity,int idx){
        if(!active||idx<0||idx>1)return false;
        env->SetFloatArrayRegion(matrix,0,16,views.vp[idx].data());
        if(!env->ExceptionCheck())env->CallVoidMethod(activity,draw,matrix);
        return !env->ExceptionCheck();
    }
    bool pointer(JNIEnv* env,jobject activity,int action,const XrPosef& aim,float scroll=0){
        if(!active)return false;
        auto p=aim.position;auto b=Basis(aim.orientation).back;
        return env->CallBooleanMethod(activity,input,action,p.x,p.y,p.z,-b.x,-b.y,-b.z,scroll);
    }
    void end(JNIEnv* env,jobject activity){
        active=false;
        if(close)env->CallVoidMethod(activity,close);
        if(matrix)env->DeleteGlobalRef(matrix);
        matrix=nullptr;close=nullptr;
    }
};
}
