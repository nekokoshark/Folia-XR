#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <fstream>
#include <sstream>
void check(bool ok,const char *why){if(!ok){printf("FAIL %s gl=%x\n",why,glGetError());exit(1);}}
GLuint compile(GLenum type,const char* path,bool direct){
 std::ifstream f(path);std::stringstream src;src<<f.rdbuf();auto s=src.str();check(!s.empty(),"file");
 if(direct)s.insert(s.find('\n')+1,"#define FOLIA_DIRECT\n");
 auto id=glCreateShader(type);const char *p=s.c_str();glShaderSource(id,1,&p,nullptr);glCompileShader(id);
 GLint ok;glGetShaderiv(id,GL_COMPILE_STATUS,&ok);char log[2048]={};
 if(!ok){glGetShaderInfoLog(id,sizeof log,nullptr,log);puts(log);}check(ok,"compile");return id;
}
GLuint program(const char* fs,bool direct){
 auto p=glCreateProgram();
 glAttachShader(p,compile(GL_VERTEX_SHADER,"town.vert",direct));glAttachShader(p,compile(GL_FRAGMENT_SHADER,fs,direct));
 glLinkProgram(p);GLint ok;glGetProgramiv(p,GL_LINK_STATUS,&ok);char log[2048]={};
 if(!ok){glGetProgramInfoLog(p,sizeof log,nullptr,log);puts(log);}check(ok,"link");return p;
}
int main(){
 auto d=eglGetDisplay(EGL_DEFAULT_DISPLAY);check(eglInitialize(d,nullptr,nullptr),"display");
 EGLint cfg[]={EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,64,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE};
 EGLConfig c;EGLint n;check(eglChooseConfig(d,cfg,&c,1,&n)&&n,"config");
 EGLint attrs[]={EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},dims[]={EGL_WIDTH,2560,EGL_HEIGHT,1600,EGL_NONE};
 auto ctx=eglCreateContext(d,c,EGL_NO_CONTEXT,attrs);auto surf=eglCreatePbufferSurface(d,c,dims);
 check(eglMakeCurrent(d,surf,surf,ctx),"current");
 printf("GPU %s\n",glGetString(GL_RENDERER));
 float v[]={0,0,1,0,0,1600.f/2144,1,1600.f/2144};
 GLuint b;glGenBuffers(1,&b);glBindBuffer(GL_ARRAY_BUFFER,b);glBufferData(GL_ARRAY_BUFFER,sizeof v,v,GL_STATIC_DRAW);
 glVertexAttribPointer(1,2,GL_FLOAT,false,0,nullptr);glEnableVertexAttribArray(1);
 GLuint tex;glGenTextures(1,&tex);glBindTexture(GL_TEXTURE_2D,tex);
 unsigned pixels[64];for(int i=0;i<64;i++)pixels[i]=i%8<4?0xff0000ff:0xff00ff00;
 glTexImage2D(GL_TEXTURE_2D,0,GL_RGBA,8,8,0,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
 glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
 for(bool after:{false,true}){
  auto file=after?"town.frag":"base.frag";program(file,true);
  auto p=program(file,false);glUseProgram(p);
  auto u=[&](const char* s){return glGetUniformLocation(p,s);};
  glUniform1i(u("saveFrame"),1);
  auto alpha=[](int x,int y){unsigned char c[4];glReadPixels(x,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,c);return int(c[3]);};
  for(int mode=0;mode<3;mode++){
   glUniform2f(u("viewSize"),mode==0?2560:0,1600);
   glUniform2f(u("lyricCenter"),mode==1?.5f:0,.5f);
   glClearColor(0,0,0,0);glClear(GL_COLOR_BUFFER_BIT);glDrawArrays(GL_TRIANGLE_STRIP,0,4);
   int l=alpha(4,800),r=alpha(2555,800),t=alpha(1280,1595),b=alpha(1280,4);
   printf("%s %s edges=%d,%d,%d,%d interior=%d\n",file,mode==0?"controls":mode==1?"animation":"home",l,r,t,b,alpha(1280,800));
   int expected=after&&mode<2?0:255;
   check(l==expected&&r==expected&&t==expected&&b==expected,"edge");
   check(alpha(1280,800)==255&&alpha(32,800)==255&&glGetError()==GL_NO_ERROR,"interior");
  }
 }
 puts("GPU_PASS OES+2D linked");
}
