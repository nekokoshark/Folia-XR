#include "WallApi.h"
#include <cmath>

extern "C" JNIEXPORT jint JNICALL Java_top_izuna_foliamajor_StereoTest_frame(JNIEnv* env,jclass,jobject activity,jfloat yaw,jboolean bind){
 if(bind&&!foliaWallBind(env,activity))return -2;
 XrView eyes[2]{};
 for(int i=0;i<2;i++){
   auto& e=eyes[i];
   e.type=XR_TYPE_VIEW;
   e.pose.orientation={0,-std::sin(yaw/2),0,std::cos(yaw/2)};
   float d=i?.032f:-.032f;
   e.pose.position={d*std::cos(yaw),0,d*std::sin(yaw)};
   e.fov={-.66f,.66f,.66f,-.66f};
 }
 XrViewState state{};state.type=XR_TYPE_VIEW_STATE;
 state.viewStateFlags=XR_VIEW_STATE_POSITION_VALID_BIT|XR_VIEW_STATE_ORIENTATION_VALID_BIT;
 if(!std::isfinite(yaw))state.viewStateFlags=0;
 return foliaWallFrame(env,activity,&state,2,eyes);
}
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_StereoTest_eye(JNIEnv* env,jclass,jobject activity,jint idx){
 return foliaWallEye(env,activity,idx);
}
extern "C" JNIEXPORT jboolean JNICALL Java_top_izuna_foliamajor_StereoTest_aim(JNIEnv* env,jclass,jobject activity,jint action,jfloat yaw){
 XrPosef pose{{0,-std::sin(yaw/2),0,std::cos(yaw/2)},{0,0,0}};
 return foliaWallPointer(env,activity,action,&pose,0);
}
extern "C" JNIEXPORT void JNICALL Java_top_izuna_foliamajor_StereoTest_end(JNIEnv* env,jclass,jobject activity){
 foliaWallClose(env,activity);
}
