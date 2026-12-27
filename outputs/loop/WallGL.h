#pragma once
#include "SpatialWall.h"
#include <GLES3/gl3.h>
#include <string>
#include <array>
namespace folia::xrwall {
constexpr GLenum externalOES=0x8D65;
inline GLuint link(const char* vs,const char* fs){
  GLuint p=glCreateProgram();
  if(!p) throw std::runtime_error("No GLES3 context");
  try {
    for(auto type:{GL_VERTEX_SHADER,GL_FRAGMENT_SHADER}){
      GLuint s=glCreateShader(type);
      auto src=type==GL_VERTEX_SHADER?vs:fs;
      glShaderSource(s,1,&src,nullptr); glCompileShader(s);
      GLint ok=0; glGetShaderiv(s,GL_COMPILE_STATUS,&ok);
      if(!ok){
        char log[2048]={};glGetShaderInfoLog(s,sizeof log,nullptr,log);
        glDeleteShader(s);throw std::runtime_error(log);
      }
      glAttachShader(p,s);glDeleteShader(s);
    }
    glLinkProgram(p);
    GLint ok=0;glGetProgramiv(p,GL_LINK_STATUS,&ok);
    if(!ok){
      char log[2048]={};glGetProgramInfoLog(p,sizeof log,nullptr,log);
      throw std::runtime_error(log);
    }
    return p;
  } catch(...){glDeleteProgram(p);throw;}
}
// Top-left local coordinates. Storage row zero is the card's top row.
constexpr auto copyVS=R"(#version 300 es
uniform mat4 transform;
uniform vec4 crop;
out highp vec2 uv;
void main(){
 vec2 q=vec2(gl_VertexID&1,gl_VertexID>>1);
 uv=(transform*vec4(crop.xy+crop.zw*q,0.,1.)).xy;
 gl_Position=vec4(q*2.-1.,0.,1.);
})";
constexpr auto cardVS=R"(#version 300 es
uniform mat4 vp;
uniform vec3 centre,dx,dy;
out highp vec2 uv;
void main(){
 uv=vec2(gl_VertexID&1,gl_VertexID>>1);
 gl_Position=vp*vec4(centre+dx*(uv.x-.5)+dy*(.5-uv.y),1.);
})";
constexpr auto rgbaFS=R"(#version 300 es
precision highp float;
uniform highp sampler2D src;
in highp vec2 uv;
out vec4 frag;
void main(){frag=texture(src,uv);})";
constexpr auto cardFS=R"(#version 300 es
precision highp float;
uniform highp sampler2D src;
uniform vec4 mark;
in highp vec2 uv;
out vec4 frag;
void main(){
 frag=texture(src,uv);
 if(mark.z>0.){
  float d=length((uv-mark.xy)*vec2(textureSize(src,0)));
  float a=1.-smoothstep(8.,10.,d);
  vec3 ink=mix(vec3(1.),vec3(.10,.15,.22),smoothstep(5.,6.,d));
  frag=mix(frag,vec4(ink,1.),a);
 }
})";
constexpr auto oesFS=R"(#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform highp samplerExternalOES src;
in highp vec2 uv;
out vec4 frag;
void main(){frag=texture(src,uv);})";
struct State {
 GLint program,unit,tex,ext=0,sampler,fb,vp[4],src,dst,srcA,dstA,eq,eqA;
 GLboolean mask[4],enabled[6];
 GLenum caps[6]={GL_CULL_FACE,GL_DEPTH_TEST,GL_SCISSOR_TEST,GL_BLEND,GL_STENCIL_TEST,GL_RASTERIZER_DISCARD};
 bool oes;
 explicit State(bool external):oes(external){
   glGetIntegerv(GL_CURRENT_PROGRAM,&program);glGetIntegerv(GL_ACTIVE_TEXTURE,&unit);
   glActiveTexture(GL_TEXTURE0);
   glGetIntegerv(GL_TEXTURE_BINDING_2D,&tex);
   if(oes)glGetIntegerv(0x8D67,&ext);
   glGetIntegerv(GL_SAMPLER_BINDING,&sampler); glBindSampler(0,0);
   glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING,&fb);glGetIntegerv(GL_VIEWPORT,vp);
   glGetIntegerv(GL_BLEND_SRC_RGB,&src);glGetIntegerv(GL_BLEND_DST_RGB,&dst);
   glGetIntegerv(GL_BLEND_SRC_ALPHA,&srcA);glGetIntegerv(GL_BLEND_DST_ALPHA,&dstA);
   glGetIntegerv(GL_BLEND_EQUATION_RGB,&eq);glGetIntegerv(GL_BLEND_EQUATION_ALPHA,&eqA);
   glGetBooleanv(GL_COLOR_WRITEMASK,mask);glColorMask(1,1,1,1);
   for(int i=0;i<6;i++){enabled[i]=glIsEnabled(caps[i]);glDisable(caps[i]);}
 }
 ~State(){
   glUseProgram(program);glBindTexture(GL_TEXTURE_2D,tex);
   if(oes)glBindTexture(externalOES,ext);
   glBindSampler(0,sampler);glActiveTexture(unit);
   glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fb);glViewport(vp[0],vp[1],vp[2],vp[3]);
   glBlendFuncSeparate(src,dst,srcA,dstA);glBlendEquationSeparate(eq,eqA);
   glColorMask(mask[0],mask[1],mask[2],mask[3]);
   for(int i=0;i<6;i++)if(enabled[i])glEnable(caps[i]);else glDisable(caps[i]);
 }
};
struct Source {
 GLuint name;
 int width,height;
 const float* transform; // maps top-left normalized panel coordinates to texture UV
};
class WallGL {
 struct Image{ GLuint name=0;int width=0,height=0; };
 std::map<int,Image> images;
 Resident resident;
 GLuint fbo=0,copy=0,card=0;
 bool external;
 GLint transform,crop,vp,centre,dx,dy,mark;
 std::optional<Hit> hover;
 static void vec(GLint loc,V3 v){glUniform3f(loc,float(v.x),float(v.y),float(v.z));}
 void upload(const Tile& t,const Source& s){
   auto r=t.crop;
   auto& im=images[t.key];
   int w=int(r.w),h=int(r.h);
   if(w!=im.width || h!=im.height){
     if(im.name)glDeleteTextures(1,&im.name);
     im={};glGenTextures(1,&im.name);glBindTexture(GL_TEXTURE_2D,im.name);
     glTexStorage2D(GL_TEXTURE_2D,1,GL_RGBA8,w,h);
     glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
     glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
     glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
     glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
     glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,im.name,0);
     if(glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER)!=GL_FRAMEBUFFER_COMPLETE)
       throw std::runtime_error("tile framebuffer incomplete");
     im.width=w;im.height=h;
   }else glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,im.name,0);
   glViewport(0,0,w,h);
   glBindTexture(external?externalOES:GL_TEXTURE_2D,s.name);
   glUniformMatrix4fv(transform,1,GL_FALSE,s.transform);
   glUniform4f(crop,float(r.x/s.width),float(r.y/s.height),float(r.w/s.width),float(r.h/s.height));
   glDrawArrays(GL_TRIANGLE_STRIP,0,4);
   if(glGetError()!=GL_NO_ERROR) throw std::runtime_error("capture failed");
   resident.uploaded(t);
 }
public:
 WallGL(const WallGL&)=delete;
 WallGL& operator=(const WallGL&)=delete;
 explicit WallGL(bool oes):external(oes){
   copy=link(copyVS,oes?oesFS:rgbaFS);
   try{card=link(cardVS,cardFS);}catch(...){glDeleteProgram(copy);throw;}
   glGenFramebuffers(1,&fbo);
   transform=glGetUniformLocation(copy,"transform");crop=glGetUniformLocation(copy,"crop");
   vp=glGetUniformLocation(card,"vp");centre=glGetUniformLocation(card,"centre");
   mark=glGetUniformLocation(card,"mark");dx=glGetUniformLocation(card,"dx");dy=glGetUniformLocation(card,"dy");
 }
 ~WallGL(){
   for(auto& it:images)glDeleteTextures(1,&it.second.name);
   glDeleteFramebuffers(1,&fbo);glDeleteProgram(copy);glDeleteProgram(card);
 }
 // Sources must refer to latched textures in this context until prepare returns.
 template<class Resolve>
 Frame prepare(const Page& page,double yaw,double fov,double ahead,double offset,Resolve resolve){
   auto frame=resident.plan(page,yaw,fov,ahead,offset);
   if(frame.uploads.empty() && frame.release.empty())return frame;
   State restore(external);
   glBindFramebuffer(GL_DRAW_FRAMEBUFFER,fbo);glUseProgram(copy);
   for(auto& t:frame.uploads){
     Source s=resolve(t);
     Rect r=t.crop;
     if(!s.name || !s.transform || !glIsTexture(s.name) || r.w<1 || r.h<1 ||
        r.x+r.w>s.width || r.y+r.h>s.height || std::floor(r.w)!=r.w || std::floor(r.h)!=r.h)
       throw std::invalid_argument("invalid texture or crop");
     upload(t,s);
   }
   for(int key:frame.release){
     auto it=images.find(key);
     if(it!=images.end()){glDeleteTextures(1,&it->second.name);images.erase(it);}
     resident.released(key);
   }
   glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,0,0);
   return frame;
 }
 void cursor(std::optional<Hit> h){hover=h;}
 void draw(const Page& page,const Frame& frame,const float* matrix){
   State restore(false);
   glEnable(GL_BLEND);glBlendEquation(GL_FUNC_ADD);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);
   glUseProgram(card);glUniformMatrix4fv(vp,1,GL_FALSE,matrix);
   for(auto& c:frame.draw){
     auto key=page.items.at(c.id).tile.key;
     glBindTexture(GL_TEXTURE_2D,images.at(key).name);
     if(hover&&hover->id==c.id)
       glUniform4f(mark,float((hover->x-c.source.x)/c.source.w),float((hover->y-c.source.y)/c.source.h),1.f,0.f);
     else glUniform4f(mark,0,0,0,0);
     vec(centre,c.centre);vec(dx,c.right*c.width);vec(dy,c.up*c.height);
     glDrawArrays(GL_TRIANGLE_STRIP,0,4);
   }
 }
};
}
