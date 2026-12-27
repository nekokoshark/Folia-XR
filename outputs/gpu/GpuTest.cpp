#define NOMINMAX
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include "WallGL.h"
#include <iostream>
#include <cstring>
using namespace folia::xrwall;
void check(bool ok,const char* msg){
 if(!ok){std::cerr<<msg<<" EGL="<<std::hex<<eglGetError()<<" GL="<<glGetError()<<"\n";std::exit(1);}
}
constexpr int W=801,H=501;
int main()try{
 auto d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
 check(eglInitialize(d,nullptr,nullptr),"init");
 EGLint req[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,EGL_OPENGL_ES3_BIT_KHR,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE};
 EGLint num=0; EGLConfig conf;
 check(eglChooseConfig(d,req,&conf,1,&num)&&num,"config");
 EGLint surf[]={EGL_WIDTH,W,EGL_HEIGHT,H,EGL_NONE};
 auto p=eglCreatePbufferSurface(d,conf,surf);
 EGLint attr[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE};
 auto ctx=eglCreateContext(d,conf,EGL_NO_CONTEXT,attr);
 check(eglMakeCurrent(d,p,p,ctx),"context");
 std::cout<<glGetString(GL_RENDERER)<<"\n"<<glGetString(GL_VERSION)<<"\n";
 const int sw=2400,sh=2560;
 std::vector<unsigned char> data(sw*sh*4);
 std::vector<Tile> cards;
 Tile nav{-1,{0,2400,1200,120},1};
 for(int i=0;i<=20;i++){
   Rect r=i==20?nav.crop:Rect{double(i%4*600+4),double(i/4*480),592,480};
   if(i!=20)cards.push_back({i,r,1});
   for(int y=0;y<r.h;y++)for(int x=0;x<r.w;x++){
     auto a=&data[((int(r.y)+y)*sw+int(r.x)+x)*4];
     a[0]=10+i*10;a[1]=int(x*255/r.w);a[2]=int(y*255/r.h);a[3]=255;
   }
 }
 GLuint tex;glGenTextures(1,&tex);glBindTexture(GL_TEXTURE_2D,tex);
 glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA8,sw,sh);
 glTexSubImage2D(GL_TEXTURE_2D,0,0,0,sw,sh,GL_RGBA,GL_UNSIGNED_BYTE,data.data());
 glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
 check(!glGetError(),"source");
 float id[]={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};
 auto page=layout(cards,0,nav);
 auto run=[&](bool oes,GLuint src){
   WallGL wall(oes);
   int copies=0,hits=0,blank=0,navigation=0;
   auto resolve=[&](Tile){++copies;return Source{src,sw,sh,id};};
   glViewport(0,0,W,H);glActiveTexture(GL_TEXTURE2);glEnable(GL_CULL_FACE);
   std::vector<unsigned char> read(W*H*4);
   for(int deg=-180;deg<=180;deg+=9){
     double yaw=deg*pi/180;
     auto frame=wall.prepare(page,yaw,.68,.32,.04,resolve);
     auto again=wall.prepare(page,yaw,.68,.32,.04,resolve);
     check(again.uploads.empty(),"static");
     V3 right{cos(yaw),0,sin(yaw)},forward{sin(yaw),0,-cos(yaw)};
     double fx=1/tan(.68),fy=fx*W/H;
     for(double ex:{-.032,.032}){
       V3 origin=right*ex;
       float vp[]={float(right.x*fx),0,0,float(forward.x),0,float(fy),0,0,float(right.z*fx),0,0,float(forward.z),float(-ex*fx),0,0,0};
       glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);
       wall.draw(page,frame,vp);
       GLint active,box[4]; glGetIntegerv(GL_ACTIVE_TEXTURE,&active);glGetIntegerv(GL_VIEWPORT,box);
       check(active==GL_TEXTURE2 && glIsEnabled(GL_CULL_FACE)&&box[2]==W&&box[3]==H,"restore");
       glReadPixels(0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,read.data());
       check(!glGetError(),"read");
       for(int y=8;y<H;y+=17)for(int x=6;x<W;x+=13){
         auto pix=&read[(y*W+x)*4];
         auto ray=forward+right*(((2*x+1.)/W-1)/fx)+V3{0,((2*y+1.)/H-1)/fy,0};
         auto h=hitWall(frame.draw,origin,ray);
         if(!h){check(!pix[3],"outside alpha");blank++;continue;}
         auto tile=page.items[h->id].tile;
         auto r=tile.crop;
         int k=tile.key<0?20:tile.key;
         if(k==20)navigation++;
         check(pix[0]==10+10*k && pix[3]==255 &&
           std::abs(pix[1]-255*(h->x-r.x)/r.w)<4 &&
           std::abs(pix[2]-255*(h->y-r.y)/r.h)<4,"UV/hit");
         hits++;
       }
     }
   }
   check(navigation>0&&hits>0&&blank>0,"coverage");
   auto changed=cards;changed[10].revision++;
   auto next=layout(changed,0,nav);
   auto delta=wall.prepare(next,pi,.68,.32,.04,resolve);
   check(delta.uploads.size()==1 && delta.uploads[0].key==10,"dirty");
   std::cout<<(oes?"OES":"RGBA")<<" PASS eyes=82 hit="<<hits<<" nav="<<navigation<<" clear="<<blank<<" captures="<<copies<<" static=0 dirty=1\n";
 };
 run(false,tex);
 auto ext=(const char*)glGetString(GL_EXTENSIONS);
 if(strstr(ext,"GL_OES_EGL_image_external_essl3")){
   auto create=(PFNEGLCREATEIMAGEKHRPROC)eglGetProcAddress("eglCreateImageKHR");
   auto destroy=(PFNEGLDESTROYIMAGEKHRPROC)eglGetProcAddress("eglDestroyImageKHR");
   using Target=void(GL_APIENTRY*)(GLenum,void*);
   auto bind=(Target)eglGetProcAddress("glEGLImageTargetTexture2DOES");
   check(create&&bind&&destroy,"image functions");
   EGLint at[]={EGL_IMAGE_PRESERVED_KHR,EGL_TRUE,EGL_NONE};
   auto im=create(d,ctx,EGL_GL_TEXTURE_2D_KHR,(EGLClientBuffer)(uintptr_t)tex,at);
   check(im!=EGL_NO_IMAGE_KHR,"image");
   GLuint name;glGenTextures(1,&name);glBindTexture(externalOES,name);bind(externalOES,im);
   check(!glGetError(),"external");
   run(true,name);glDeleteTextures(1,&name);destroy(d,im);
 }else std::cout<<"OES skipped: driver extension absent\n";
 glDeleteTextures(1,&tex);
 eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
 eglDestroySurface(d,p);eglDestroyContext(d,ctx);eglTerminate(d);
 return 0;
}catch(std::exception& e){std::cerr<<e.what()<<"\n";return 2;}
