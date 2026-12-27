#include "FrameLoop.h"
extern "C" void foliaWallLocated(XrSession,const XrViewLocateInfo*,const XrViewState*,uint32_t,const XrView*);
extern "C" void fwPanel(GLenum,GLint,GLsizei);
static XrPosef at(float yaw,float x=0){
    // Nonzero initial orientation and position exercise the reference transform.
    float a=yaw+.43f;
    return {{0,-std::sin(a/2),0,std::cos(a/2)},{.2f+x*std::cos(a),1.57f,.1f+x*std::sin(a)}};
}
extern "C" JNIEXPORT jint JNICALL Java_top_izuna_foliamajor_StereoTest_frame(JNIEnv*,jclass,jobject,jfloat yaw,jboolean){
 XrView eyes[2]{};
 for(int i=0;i<2;i++){
   auto& e=eyes[i];e.type=XR_TYPE_VIEW;
   e.pose=at(yaw,i?.032f:-.032f);e.fov={-.66f,.66f,.66f,-.66f};
 }
 XrViewState state{};state.type=XR_TYPE_VIEW_STATE;
 state.viewStateFlags=XR_VIEW_STATE_POSITION_VALID_BIT|XR_VIEW_STATE_ORIENTATION_VALID_BIT;
 XrViewLocateInfo info{};info.type=XR_TYPE_VIEW_LOCATE_INFO;
 info.viewConfigurationType=XR_VIEW_CONFIGURATION_TYPE_PRIMARY_STEREO;
 if(!std::isfinite(yaw))state.viewStateFlags=0;
 foliaWallLocated(XR_NULL_HANDLE,&info,&state,2,eyes);
 if(!state.viewStateFlags)return -1;
 return 1;
}
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_StereoTest_eye(JNIEnv*,jclass,jobject,jint){
 fwPanel(GL_TRIANGLE_STRIP,0,130);
 return glGetError()==GL_NO_ERROR;
}
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_StereoTest_aim(JNIEnv* env,jclass,jobject activity,jint action,jfloat yaw){
 XrPosef pose{{0,-std::sin(yaw/2),0,std::cos(yaw/2)},{0,0,0}};
 return foliaWallPointer(env,activity,action,&pose,0);
}
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_StereoTest_inputTest(JNIEnv*,jclass){
 folia::Input input;
 folia::Sample samples[4]{};
 int events[16]{},n=0;
 auto emit=[&](int a,const XrPosef&,float){events[n++]=a;return true;};
 samples[0].valid=true;samples[0].down=true;input.step(samples,emit);
 samples[1].valid=true;samples[1].down=true;input.step(samples,emit);
 if(input.held!=0)return false;
 samples[0].down=false;input.step(samples,emit);
 samples[1].down=false;samples[0].valid=false;samples[1].wheel=.9f;input.step(samples,emit);
 samples[1].down=true;input.step(samples,emit);
 samples[1].valid=false;input.step(samples,emit);
 int expected[]={0,2,1,-1,8,0,3};
 return n==7&&std::equal(events,events+7,expected);
}
