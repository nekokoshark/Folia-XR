#include "WallApi.h"
#include "WallView.h"
static thread_local folia::WallView view;
bool foliaWallBind(JNIEnv* env,jobject owner){return view.bind(env,owner);}
int foliaWallFrame(JNIEnv* env,jobject owner,const XrViewState* state,uint32_t count,const XrView* eyes){
 constexpr XrViewStateFlags valid=XR_VIEW_STATE_ORIENTATION_VALID_BIT|XR_VIEW_STATE_POSITION_VALID_BIT;
 bool ok=state&&count==2&&eyes&&(state->viewStateFlags&valid)==valid;
 return view.begin(env,owner,ok?eyes:nullptr);
}
bool foliaWallEye(JNIEnv* env,jobject owner,int i){return view.eye(env,owner,i);}
bool foliaWallPointer(JNIEnv* env,jobject owner,int action,const XrPosef* aim,float scroll){
 return aim&&view.pointer(env,owner,action,*aim,scroll);
}
void foliaWallClose(JNIEnv* env,jobject owner){view.end(env,owner);}
