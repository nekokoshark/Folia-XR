package top.izuna.foliamajor;
import android.graphics.*;
import android.opengl.*;
import android.os.*;
import android.view.Surface;
import java.nio.*;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.*;
import static android.opengl.EGL14.*;
import static android.opengl.GLES30.*;
public final class CompactTransitionMemoryTest {
 static final int W=2560,H=1600;
 static void req(boolean x,String msg){if(!x)throw new AssertionError(msg+" gl="+glGetError()+" egl="+eglGetError());}
 static int shader(int t,String s){int a=glCreateShader(t);glShaderSource(a,s);glCompileShader(a);int[] ok={0};glGetShaderiv(a,GL_COMPILE_STATUS,ok,0);req(ok[0]!=0,glGetShaderInfoLog(a));return a;}
 static int program(){
  int p=glCreateProgram();
  glAttachShader(p,shader(GL_VERTEX_SHADER,"#version 300 es\nvoid main(){vec2 p=vec2(gl_VertexID==1?2.:0.,gl_VertexID==2?2.:0.);gl_Position=vec4(p*2.-1.,0.,1.);}"));
  glAttachShader(p,shader(GL_FRAGMENT_SHADER,"#version 300 es\n#extension GL_OES_EGL_image_external_essl3 : require\nprecision highp float;uniform highp samplerExternalOES t;uniform mat4 m;out vec4 c;void main(){vec2 q=vec2(gl_FragCoord.x/2560.,1.-gl_FragCoord.y/4000.);c=texture(t,(m*vec4(q,0.,1.)).xy);}"));
  glLinkProgram(p);int[] ok={0};glGetProgramiv(p,GL_LINK_STATUS,ok,0);req(ok[0]!=0,glGetProgramInfoLog(p));return p;
 }
 static void scene(RenderNode root,int h,int phase){
  Canvas c=root.beginRecording(W,h);c.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
  Paint p=new Paint();p.setAntiAlias(false);
  // Fine source-pixel patterns and alpha boundaries, including last visible row and guard.
  for(int y=0;y<H;y+=16){p.setColor(Color.argb(255,(y+phase*13)%256,80,120));c.drawRect(0,y,W,y+8,p);}
  for(int x=0;x<W;x+=17){p.setColor(Color.argb(192,10,(x+phase*17)%256,200));c.drawRect(x,0,x+3,H,p);}
  p.setColor(Color.rgb(240,50,80));c.drawRect(0,1599,W,1600,p);
  p.setColor(Color.rgb(10,230,70));c.drawRect(0,1600,W,1601,p);
  root.endRecording();
 }
 static byte[] read(int p,float[] m,ByteBuffer buf){
  glUseProgram(p);glUniformMatrix4fv(glGetUniformLocation(p,"m"),1,false,m,0);glUniform1i(glGetUniformLocation(p,"t"),0);
  glViewport(0,0,W,H);glDrawArrays(GL_TRIANGLES,0,3);glFinish();
  buf.position(0);glReadPixels(0,0,W,H,GL_RGBA,GL_UNSIGNED_BYTE,buf);
  byte[] a=new byte[W*H*4];buf.position(0);buf.get(a);req(glGetError()==GL_NO_ERROR,"read");return a;
 }
 static void compare(byte[] a,byte[] b,int cycle){
   long diff=0;int max=0;for(int i=0;i<a.length;i++){int e=Math.abs((a[i]&255)-(b[i]&255));if(e!=0)diff++;max=Math.max(max,e);}
   System.out.println("COMPARE cycle="+cycle+" diffBytes="+diff+" max="+max);req(max<=1,"visible pixels changed "+max);
 }
 public static void main(String[] args)throws Exception{
  EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY);req(eglInitialize(d,null,0,null,0),"egl init");
  EGLConfig[] configs=new EGLConfig[1];int[] count={0};
  req(eglChooseConfig(d,new int[]{EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,64,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE},0,configs,0,1,count,0)&&count[0]>0,"config");
  EGLContext ctx=eglCreateContext(d,configs[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
  EGLSurface es=eglCreatePbufferSurface(d,configs[0],new int[]{EGL_WIDTH,W,EGL_HEIGHT,H,EGL_NONE},0);
  req(eglMakeCurrent(d,es,es,ctx),"context");System.out.println("GPU "+glGetString(GL_RENDERER));
  int[] tex={0};glGenTextures(1,tex,0);glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,tex[0]);
  glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_MIN_FILTER,GL_LINEAR);
  glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_MAG_FILTER,GL_LINEAR);
  glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);
  glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE);
  int targetHeight=Integer.parseInt(args[0]);SurfaceTexture st=new SurfaceTexture(tex[0]);st.setDefaultBufferSize(W,targetHeight);
  Surface surf=new Surface(st);HandlerThread thread=new HandlerThread("compact-fixture");thread.start();
  Semaphore ready=new Semaphore(0);st.setOnFrameAvailableListener(x->ready.release(),new Handler(thread.getLooper()));
  HardwareRenderer r=new HardwareRenderer();r.setOpaque(false);r.setSurface(surf);
  RenderNode root=new RenderNode("compact-test");root.setPosition(0,0,W,targetHeight);r.setContentRoot(root);
  CompactBuffer.FrameSize frameSize=new CompactBuffer.FrameSize();int program=program();ByteBuffer buf=ByteBuffer.allocateDirect(W*H*4);
  try{
   for(int phaseHeight:new int[]{4000,1728,4000,1728}){targetHeight=phaseHeight;st.setDefaultBufferSize(W,targetHeight);root.setPosition(0,0,W,targetHeight);
   for(int k=0;k<12;k++){
     scene(root,targetHeight,k);frameSize.queue(targetHeight);
     int res=r.createRenderRequest().setWaitForPresent(false).syncAndDraw();
     req((res&6)==0&&ready.tryAcquire(5,TimeUnit.SECONDS),"mem draw");
     st.updateTexImage();float[] m=new float[16];st.getTransformMatrix(m);frameSize.transform(m,st.getTimestamp());
     glUseProgram(program);glUniformMatrix4fv(glGetUniformLocation(program,"m"),1,false,m,0);glViewport(0,0,W,H);glDrawArrays(GL_TRIANGLES,0,3);glFinish();
   }
   System.out.println("MEM_READY pid="+android.os.Process.myPid()+" height="+targetHeight);System.out.flush();Thread.sleep(4500);
   }
  }finally{r.destroy();root.discardDisplayList();surf.release();st.release();thread.quitSafely();glDeleteTextures(1,tex,0);eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);eglDestroyContext(d,ctx);eglDestroySurface(d,es);eglTerminate(d);}
 }
}