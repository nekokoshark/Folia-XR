#include <jni.h>
#include <EGL/egl.h>
#include "WallGL.h"
#include "Seam.h"
using namespace folia::xrwall;
namespace {
struct Session {
 EGLContext ctx=eglGetCurrentContext();
 WallGL gl{true};
 Page page{};
 Frame frame{};
 bool valid=false;
 uint64_t serial=0;
 std::map<int,Tile> inputs;
 std::map<int,uint64_t> generations;
};
thread_local Session* session=nullptr;
Session& current(){
 if(!session || session->ctx!=eglGetCurrentContext())throw std::logic_error("wall context mismatch");
 return *session;
}
void fail(JNIEnv* e,const std::exception& ex){
 if(!e->ExceptionCheck())e->ThrowNew(e->FindClass("java/lang/IllegalStateException"),ex.what());
}
std::array<float,16> matrix(JNIEnv* e,jfloatArray a){
 std::array<float,16> v{};
 e->GetFloatArrayRegion(a,0,16,v.data());
 for(float x:v)if(!std::isfinite(x))throw std::invalid_argument("invalid matrix");
 return v;
}
}
#define JNI(name) JNICALL Java_io_local_foliawall_Wall_##name
extern "C" JNIEXPORT void JNI(openNative)(JNIEnv* e,jclass)try{
 if(session || eglGetCurrentContext()==EGL_NO_CONTEXT)throw std::logic_error("no context or duplicate wall");
 session=new Session;
}catch(const std::exception& x){fail(e,x);}
extern "C" JNIEXPORT jint JNI(layoutNative)(JNIEnv* e,jclass,jintArray records)try{
 auto& s=current();
 std::vector<jint> a(e->GetArrayLength(records));
 e->GetIntArrayRegion(records,0,a.size(),a.data());
 std::vector<Tile> cards;
 Tile nav{};
 std::set<int> keys;
 for(size_t i=0;i<a.size();i+=6){
   if(a[i]<-16777215 || a[i]>16777215 || !keys.insert(a[i]).second ||
      a[i+2]<0 || a[i+3]<0 || a[i+4]<=0 || a[i+5]<=0)
     throw std::invalid_argument("invalid tile record");
   Tile t{a[i],{double(a[i+2]),double(a[i+3]),double(a[i+4]),double(a[i+5])},uint32_t(a[i+1])};
   if(i)cards.push_back(t);else nav=t;
 }
 // Do not reuse stale pixels when a crop moves, disappears or changes size
 // without a content revision change.
 std::map<int,Tile> inputs;
 std::map<int,uint64_t> generations;
 auto track=[&](Tile& t){
   inputs[t.key]=t;
   auto found=s.inputs.find(t.key);
   if(found!=s.inputs.end()){
     const auto& old=found->second;
     if(old.revision==t.revision && old.crop.x==t.crop.x && old.crop.y==t.crop.y &&
        old.crop.w==t.crop.w && old.crop.h==t.crop.h){
       generations[t.key]=t.revision=s.generations.at(t.key);return;
     }
   }
   generations[t.key]=t.revision=++s.serial;
 };
 track(nav);for(auto& t:cards)track(t);
 auto p=nav.key<0?seamLayout(cards,nav):layout(cards,0,nav);
 s.inputs.swap(inputs);s.generations.swap(generations);
 s.valid=false;s.page=std::move(p);
 return s.page.next+1;
}catch(const std::exception& x){fail(e,x);return 0;}
extern "C" JNIEXPORT jint JNI(prepareNative)(JNIEnv* e,jclass,jint tex,jint w,jint h,jfloatArray m,jfloat yaw,jfloat fov,jfloat ahead,jfloat offset)try{
 auto& s=current();s.valid=false;s.gl.cursor({});
 if(s.page.items.empty())throw std::logic_error("layout first");
 auto mat=matrix(e,m);
 // SurfaceTexture's matrix consumes bottom-left UV. Panel records are top-left.
 for(int i=0;i<4;i++){mat[12+i]+=mat[4+i];mat[4+i]*=-1;}
 s.frame=s.gl.prepare(s.page,yaw,fov,ahead,offset,[&](const Tile&){
   return Source{GLuint(tex),w,h,mat.data()};
 });
 s.valid=true;
 return s.frame.uploads.size();
}catch(const std::exception& x){fail(e,x);return -1;}
extern "C" JNIEXPORT void JNI(drawNative)(JNIEnv* e,jclass,jfloatArray m)try{
 auto& s=current();
 if(!s.valid)throw std::logic_error("prepare first");
 auto vp=matrix(e,m);s.gl.draw(s.page,s.frame,vp.data());
}catch(const std::exception& x){fail(e,x);}
extern "C" JNIEXPORT jboolean JNI(hitNative)(JNIEnv* e,jclass,jfloat ox,jfloat oy,jfloat oz,jfloat dx,jfloat dy,jfloat dz,jint lock,jfloatArray out)try{
 auto& s=current();
 if(!s.valid || !std::isfinite(ox+oy+oz+dx+dy+dz))return false;
 V3 eye{ox,oy,oz},dir{dx,dy,dz};
 std::optional<Hit> h;
 if(lock<0)h=hitWall(s.frame.draw,eye,dir);
 else if(size_t(lock)<s.page.items.size()){
   auto c=s.page.items[lock].plane;
   double denom=dot(dir,c.normal);
   if(denom<=1e-10)return false;
   double t=dot(c.centre-eye,c.normal)/denom;
   if(t<=0)return false;
   auto d=eye+dir*t-c.centre;
   h=Hit{lock,c.source.x+std::clamp(.5+dot(d,c.right)/c.width,0.,1.)*(c.source.w-.001),
         c.source.y+std::clamp(.5-dot(d,c.up)/c.height,0.,1.)*(c.source.h-.001),t};
 }
 s.gl.cursor(h);
 if(!h)return false;
 float result[]={float(s.page.items.at(h->id).tile.key),float(h->x),float(h->y),float(h->id)};
 e->SetFloatArrayRegion(out,0,4,result);return true;
}catch(const std::exception& x){fail(e,x);return false;}
extern "C" JNIEXPORT void JNI(closeNative)(JNIEnv* e,jclass)try{
 current();delete session;session=nullptr;
}catch(const std::exception& x){fail(e,x);}
