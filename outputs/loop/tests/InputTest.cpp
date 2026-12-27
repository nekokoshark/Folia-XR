#include "FrameLoop.h"
#include "FrameAudit.h"
#include <cstdio>
#include <vector>
static bool active=true,located=true;
static float pinch=0;
extern "C" XrResult XRAPI_CALL xrLocateSpace(XrSpace,XrSpace,XrTime,XrSpaceLocation* loc){
    loc->locationFlags=located?XR_SPACE_LOCATION_POSITION_VALID_BIT|XR_SPACE_LOCATION_ORIENTATION_VALID_BIT:0;
    loc->pose.orientation.w=1;
    return XR_SUCCESS;
}
extern "C" XrResult XRAPI_CALL xrGetActionStateFloat(XrSession,const XrActionStateGetInfo*,XrActionStateFloat* v){
    v->isActive=active;v->currentState=pinch;return XR_SUCCESS;
}
extern "C" XrResult XRAPI_CALL xrGetActionStateBoolean(XrSession,const XrActionStateGetInfo*,XrActionStateBoolean* v){
    v->isActive=true;v->currentState=true;return XR_SUCCESS;
}
int main(){
    folia::Audit audit;
    XrCompositionLayerProjection projection{};
    projection.type=XR_TYPE_COMPOSITION_LAYER_PROJECTION;
    projection.viewCount=2;
    const auto* layer=reinterpret_cast<const XrCompositionLayerBaseHeader*>(&projection);
    XrFrameEndInfo f{};f.type=XR_TYPE_FRAME_END_INFO;
    f.layerCount=1;f.layers=&layer;
    f.environmentBlendMode=XR_ENVIRONMENT_BLEND_MODE_OPAQUE;
    audit.wall=audit.strips=2;audit.submitted(XR_SUCCESS,&f);
    f.environmentBlendMode=XR_ENVIRONMENT_BLEND_MODE_ALPHA_BLEND;
    audit.wall=audit.strips=1;audit.submitted(XR_SUCCESS,&f);
    if(audit.alpha!=0)return 3;
    projection.layerFlags=XR_COMPOSITION_LAYER_BLEND_TEXTURE_SOURCE_ALPHA_BIT;
    audit.strips=3;audit.wall=2;audit.submitted(XR_SUCCESS,&f);
    audit.submitted(XR_ERROR_SESSION_LOST,&f);
    f.layerCount=0;audit.submitted(XR_SUCCESS,&f);
    if(audit.frames!=4||audit.stereo!=3||audit.alpha!=1||audit.extra!=1||audit.pairs!=2||
        audit.missing!=1||audit.errors!=1||audit.empty!=1)return 4;
    puts("AUDIT_PASS stereo=3 alpha=1 extra=1 partial=1 empty=1 error=1");
    folia::Loop l;
    auto& a=l.actions;
    auto add=[&](const char* name,uintptr_t id,bool pose){
        XrActionCreateInfo info{};std::strcpy(info.actionName,name);
        auto action=reinterpret_cast<XrAction>(id);
        a.action(info,action);
        if(pose){
            XrActionSpaceCreateInfo space{};space.action=action;space.subactionPath=id;
            a.space(space,reinterpret_cast<XrSpace>(id+10));
        }
    };
    add("point",1,true);add("select",2,false);add("hand_point",3,true);add("hand_pinch",4,false);
    if(a.count!=2||!a.hands[1].pinch||!l.sample(0).down)return 2;
    std::vector<int> events;
    auto emit=[&](int action,const XrPosef&,float){if(action>=0)events.push_back(action);return true;};
    folia::Sample s[4]{};
    auto hand=[&](float strength){pinch=strength;s[1]=l.sample(1);l.input.step(s,emit);};
    int failed=0;
    auto check=[&](const char* name,std::vector<int> want){
        bool ok=events==want;
        printf("%s %s events=",name,ok?"PASS":"FAIL");
        for(int e:events)printf("%d",e);
        puts("");failed+=!ok;events.clear();l.input={};
    };
    hand(.7f);hand(.8f);hand(.6f);hand(.5f);
    check("HYSTERESIS",{0,2,1});
    hand(.9f);active=false;hand(.9f);active=true;hand(.9f);hand(0);hand(.9f);hand(0);
    check("INACTIVE_PINCH",{0,3,0,1});
    hand(.9f);located=false;hand(.9f);located=true;hand(.9f);hand(0);hand(.9f);hand(0);
    check("POSE_LOSS",{0,3,0,1});
    s[0].valid=true;s[1].valid=true;l.input.step(s,emit);
    s[1].wheel=.8f;l.input.step(s,emit);
    check("OTHER_WHEEL",{8});
    return failed?1:0;
}
