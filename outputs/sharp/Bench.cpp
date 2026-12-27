#define GL_GLEXT_PROTOTYPES 1
#define EGL_EGLEXT_PROTOTYPES 1
#include <EGL/egl.h>
#include <EGL/eglext.h>
#include <GLES3/gl3.h>
#include <GLES2/gl2ext.h>
#include <fstream>
#include <sstream>
#include <chrono>
#include <cstdio>
#include <algorithm>
#include <vector>
#include <cmath>
extern "C" void fwPanel(GLenum,GLint,GLsizei);
extern "C" void fwSphere(GLenum,GLint,GLsizei,GLsizei);
extern "C" void fwStorage(GLenum,GLsizei,GLenum,GLsizei,GLsizei);
void check(bool ok,const char* msg){if(!ok){printf("FAIL %s gl=%x\n",msg,glGetError());exit(1);}}
GLuint program(const char* a,const char* b){
 GLuint p=glCreateProgram();char log[2048];int status;
 for(auto path:{a,b}){
  std::ifstream f(path);std::stringstream src;src<<f.rdbuf();auto s=src.str();
  auto sh=glCreateShader(path==a?GL_VERTEX_SHADER:GL_FRAGMENT_SHADER);
  const char* str=s.c_str();glShaderSource(sh,1,&str,nullptr);glCompileShader(sh);
  glGetShaderiv(sh,GL_COMPILE_STATUS,&status);if(!status){glGetShaderInfoLog(sh,sizeof log,nullptr,log);puts(log);}check(status,path);
  glAttachShader(p,sh);
 }
 glLinkProgram(p);glGetProgramiv(p,GL_LINK_STATUS,&status);if(!status){glGetProgramInfoLog(p,sizeof log,nullptr,log);puts(log);}check(status,"link");return p;
}
struct Buffer{
 GLuint fbo,tex;
 void create(int w,int h,bool hd=false){
  glGenTextures(1,&tex);glBindTexture(GL_TEXTURE_2D,tex);
  if(hd)fwStorage(GL_TEXTURE_2D,1,GL_RGBA8,w,h);else glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA8,w,h);
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
  glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
  glGenFramebuffers(1,&fbo);glBindFramebuffer(GL_FRAMEBUFFER,fbo);
  glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,tex,0);
  check(glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE,"texture");
 }
};
GLuint pack,eq,external;
Buffer atlas,eye;
struct Path{
 bool hd;Buffer cache;GLuint sphere;GLint size;
 void init(bool flag){
  hd=flag;cache.create(1920,960,hd);sphere=program(hd?"sharp.vert":"base.vert","draw.frag");
  size=glGetUniformLocation(sphere,"panelSize");glUseProgram(sphere);
  float vp[]={1.24,0,0,0,0,2.2,0,0,0,0,0,-1,0,0,0,0};
  glUniformMatrix4fv(glGetUniformLocation(sphere,"vp"),1,0,vp);
 }
 void update(bool capture=true){
  auto draw=hd?fwPanel:glDrawArrays;
  if(capture){
   glBindFramebuffer(GL_FRAMEBUFFER,atlas.fbo);glViewport(1600,1601,960,540);glUseProgram(pack);
   glBindTexture(GL_TEXTURE_EXTERNAL_OES,external);draw(GL_TRIANGLES,0,3);glBindTexture(GL_TEXTURE_EXTERNAL_OES,0);
  }
  glBindFramebuffer(GL_FRAMEBUFFER,cache.fbo);glViewport(0,0,1920,960);glUseProgram(eq);
  glBindTexture(GL_TEXTURE_2D,atlas.tex);draw(GL_TRIANGLES,0,3);glBindTexture(GL_TEXTURE_2D,0);
 }
 void view(){
  glBindFramebuffer(GL_FRAMEBUFFER,eye.fbo);glViewport(0,0,2560,1440);glUseProgram(sphere);
  glUniform2f(size,2560,1600);glBindTexture(GL_TEXTURE_2D,cache.tex);
  (hd?fwSphere:glDrawArraysInstanced)(GL_TRIANGLE_STRIP,0,514,64);
  glBindTexture(GL_TEXTURE_2D,0);
 }
 double mae=0;
 double contrast(){
  view();std::vector<unsigned char> line(1600*4);glReadPixels(480,720,1600,1,GL_RGBA,GL_UNSIGNED_BYTE,line.data());
  double delta=0;for(int i=0;i<1600;i++)delta+=std::abs(line[i*4]-127.5);
  // Compare to ideal projection of the actual 2px pattern. Contrast
  // alone scores incorrectly phased alias stripes as sharp detail.
  mae=0;
  for(int i=0;i<1600;i++){
   double u=1280.+atan((i+480.5-1280.)/(1280.*1.24))*2560./1.36-.5;
   int a=int(floor(u));double w=u-a;
   double ideal=255*((a&2?1.-w:0)+((a+1)&2?w:0));
   mae+=fabs(ideal-line[i*4])/1600;
  }
  check(glGetError()==0&&line[1]>95&&line[1]<105,"color");return delta/1600;
 }
 double bench(bool both){
  glFinish();auto start=std::chrono::steady_clock::now();
  for(int i=0;i<20;i++){update();if(both){view();view();}}
  glFinish();check(!glGetError(),"bench");
  return std::chrono::duration<double,std::milli>(std::chrono::steady_clock::now()-start).count()/20;
 }
};
int main(){
 auto d=eglGetDisplay(EGL_DEFAULT_DISPLAY);check(eglInitialize(d,nullptr,nullptr),"display");
 EGLint cfg[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,64,EGL_NONE};
 EGLConfig c;EGLint n;check(eglChooseConfig(d,cfg,&c,1,&n)&&n,"config");
 EGLint attrs[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},dims[]={EGL_WIDTH,16,EGL_HEIGHT,16,EGL_NONE};
 auto ctx=eglCreateContext(d,c,EGL_NO_CONTEXT,attrs);auto surf=eglCreatePbufferSurface(d,c,dims);
 check(eglMakeCurrent(d,surf,surf,ctx),"current");printf("GPU %s\n",glGetString(GL_RENDERER));
 pack=program("pack.vert","pack.frag");eq=program("eq.vert","eq.frag");
 glUseProgram(pack);float m[]={1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};glUniformMatrix4fv(glGetUniformLocation(pack,"transform"),1,0,m);
 GLuint src;glGenTextures(1,&src);glBindTexture(GL_TEXTURE_2D,src);
 glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA8,2560,4000);
 std::vector<unsigned> px(2560*640);
 for(unsigned i=0;i<px.size();i++)px[i]=0xff006400u|((i&2)?255:0);
 glTexSubImage2D(GL_TEXTURE_2D,0,0,0,2560,640,GL_RGBA,GL_UNSIGNED_BYTE,px.data());
 auto create=(PFNEGLCREATEIMAGEKHRPROC)eglGetProcAddress("eglCreateImageKHR");
 auto bind=(PFNGLEGLIMAGETARGETTEXTURE2DOESPROC)eglGetProcAddress("glEGLImageTargetTexture2DOES");
 check(create&&bind,"extensions");
 EGLint opts[]={EGL_IMAGE_PRESERVED_KHR,EGL_TRUE,EGL_NONE};
 auto image=create(d,ctx,EGL_GL_TEXTURE_2D_KHR,(EGLClientBuffer)(uintptr_t)src,opts);check(image!=EGL_NO_IMAGE_KHR,"image");
 glGenTextures(1,&external);glBindTexture(GL_TEXTURE_EXTERNAL_OES,external);bind(GL_TEXTURE_EXTERNAL_OES,image);
 atlas.create(2560,2144);eye.create(2560,1440);
 Path a,b;a.init(false);b.init(true);
 a.update();b.update();b.update();
 auto x=a.contrast(),y=b.contrast();printf("2px stripe mean deviation baseline=%.2f HD=%.2f\n",x,y);
 printf("contrast_2x=%s angular MAE baseline=%.2f HD=%.2f\n",y>x*2?"yes":"no",a.mae,b.mae);
 check(b.mae<5&&b.mae<a.mae*.10&&y>60,"projection accuracy");
 b.update(false);check(b.contrast()<y*.6,"fallback");b.update();check(b.contrast()>60,"resume");
 for(bool both:{false,true}){
  std::vector<double> l,r;a.bench(both);b.bench(both);
  for(int i=0;i<7;i++){
   if(i%2){r.push_back(b.bench(both));l.push_back(a.bench(both));}
   else{l.push_back(a.bench(both));r.push_back(b.bench(both));}
  }
  std::sort(l.begin(),l.end());std::sort(r.begin(),r.end());
  printf("MEDIAN %s baseline=%.3fms HD=%.3fms\n",both?"update+2views":"update",l[3],r[3]);
 }
 puts("SHARP_PASS restore=1 capture=2560x638");
}
