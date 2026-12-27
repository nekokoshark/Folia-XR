#pragma once
#include <GLES3/gl3.h>
#include <android/log.h>
#include <EGL/egl.h>
#include <jni.h>
// The only panorama cache on this build is an immutable RGBA8 surface.
// Keep its allocation/lifetime in the engine. Record its FBO on the first
// complete normal pass. Do not redirect arbitrary fullscreen triangles.
namespace sharp {
constexpr int W=2560,H=638;
struct Cache {
 GLuint texture=0,fbo=0,atlas=0,program=0;
 GLint location=-1;
 bool pending=false,ready=false,reported=false;
 unsigned copies=0,eyes=0;
 static GLint get(GLenum key){GLint v=0;glGetIntegerv(key,&v);return v;}
 static GLuint attachment(){
  GLint obj=0;
  glGetFramebufferAttachmentParameteriv(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME,&obj);
  return GLuint(obj);
 }
 void storage(GLenum target,GLsizei levels,GLenum format,GLsizei w,GLsizei h){
  if(target==GL_TEXTURE_2D&&levels==1&&format==GL_RGBA8&&w==1920&&h==960){
   *this={};texture=get(GL_TEXTURE_BINDING_2D);
   w=W;h=H;
  }
  glTexStorage2D(target,levels,format,w,h);
 }
 bool triangle(){
  if(!texture)return false;
  GLint v[4];glGetIntegerv(GL_VIEWPORT,v);
  if(v[0]==1600&&v[1]==1601&&v[2]==960&&v[3]==540){
   pending=false;
   if(!fbo||!glIsFramebuffer(fbo)||!get(0x8D67))return false;
   GLuint dst=get(GL_DRAW_FRAMEBUFFER_BINDING);
   if(!dst||dst==fbo||attachment()!=atlas)return false;
   glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);
   glViewport(0,0,W,H);
   glDrawArrays(GL_TRIANGLES,0,3);
   glBindFramebuffer(GL_DRAW_FRAMEBUFFER,dst);
   glViewport(v[0],v[1],v[2],v[3]);
   pending=true;copies++;
   return true;
  }
  if(v[0]||v[1]||v[2]!=1920||v[3]!=960)return false;
  GLuint dst=get(GL_DRAW_FRAMEBUFFER_BINDING);
  if(!dst||attachment()!=texture)return false;
  GLuint src=get(GL_TEXTURE_BINDING_2D);
  bool detail=pending&&dst==fbo&&src==atlas;
  pending=false;fbo=dst;atlas=src;
  if(detail!=ready){
   glBindTexture(GL_TEXTURE_2D,texture);
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,detail?GL_MIRRORED_REPEAT:GL_REPEAT);
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,detail?GL_MIRRORED_REPEAT:GL_CLAMP_TO_EDGE);
   glBindTexture(GL_TEXTURE_2D,src);
  }
  ready=detail;
  if(!ready){
   // CPU/bitmap fallback and first frame still use the equirectangular pass.
   glViewport(0,0,W,H);glDrawArrays(GL_TRIANGLES,0,3);glViewport(0,0,1920,960);
  }
  return true;
 }
 void sphere(GLenum mode,GLint first,GLsizei count,GLsizei instances){
  if(ready&&mode==GL_TRIANGLE_STRIP&&first==0&&count==514&&instances==64&&GLuint(get(GL_TEXTURE_BINDING_2D))==texture){
   GLuint p=get(GL_CURRENT_PROGRAM);
   if(program!=p){program=p;location=glGetUniformLocation(p,"panelSize");}
   if(location>=0){
    // The engine supplies positive UI dimensions on every subsequent draw.
    glUniform2f(location,-1.f,0.f);eyes++;
    if(!reported){
     __android_log_print(ANDROID_LOG_INFO,"FoliaXR","Sky HD 2560x638 single pass; mirror sampling");
     reported=true;
    }
   }
  }
  glDrawArraysInstanced(mode,first,count,instances);
 }
};
}
static thread_local sharp::Cache detailSky;
extern "C" JNIEXPORT void GL_APIENTRY fwStorage(GLenum target,GLsizei levels,GLenum format,GLsizei w,GLsizei h){
 detailSky.storage(target,levels,format,w,h);
}
extern "C" JNIEXPORT void GL_APIENTRY fwSphere(GLenum m,GLint f,GLsizei c,GLsizei n){
 detailSky.sphere(m,f,c,n);
}
