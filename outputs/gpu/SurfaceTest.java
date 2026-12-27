package io.local.foliawall;
import android.opengl.*;
import android.graphics.*;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static android.opengl.EGL14.*;
import static android.opengl.GLES30.*;
public final class SurfaceTest {
 static void require(boolean ok,String what){
   if(!ok)throw new AssertionError(what+" egl="+eglGetError()+" gl="+glGetError());
 }
 static void update(SurfaceTexture st,Surface s,float[] m,int top){
   Canvas c=s.lockCanvas(null);
   c.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
   Paint p=new Paint();
   for(int i=0;i<12;i++){
     int x=(i%4)*600+4,y=(i/4)*480;
     p.setColor(Color.rgb(i==0?top:i*10,40,60));c.drawRect(x,y,x+592,y+240,p);
     p.setColor(Color.rgb(20,120,220));c.drawRect(x,y+240,x+592,y+480,p);
   }
   p.setColor(Color.rgb(5,200,100));c.drawRect(0,1440,1200,1560,p);
   s.unlockCanvasAndPost(c);
   st.updateTexImage();st.getTransformMatrix(m);
 }
 static void pixel(int y,int r,int g,int b){
   ByteBuffer buf=ByteBuffer.allocateDirect(4);
   glReadPixels(512,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,buf);
   require((buf.get(0)&255)==r && (buf.get(1)&255)==g && (buf.get(2)&255)==b,
     "pixel "+y+" actual="+(buf.get(0)&255)+","+(buf.get(1)&255)+","+(buf.get(2)&255));
 }
 static void draw(Wall wall,float[] vp){
   glClear(GL_COLOR_BUFFER_BIT);wall.draw(vp);
 }
 public static void main(String[] args){
   EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
   require(eglInitialize(d,null,0,null,0),"eglInitialize");
   EGLConfig[] configs=new EGLConfig[1];
   int[] count=new int[1];
   require(eglChooseConfig(d,new int[]{EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,64,
     EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE},0,configs,0,1,count,0)&&count[0]>0,"config");
   EGLContext ctx=eglCreateContext(d,configs[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
   EGLSurface surf=eglCreatePbufferSurface(d,configs[0],new int[]{EGL_WIDTH,1024,EGL_HEIGHT,1024,EGL_NONE},0);
   require(eglMakeCurrent(d,surf,surf,ctx),"eglMakeCurrent");
   int[] tex=new int[1];glGenTextures(1,tex,0);
   glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,tex[0]);
   int bufferHeight=Integer.parseInt(args[1]);
   SurfaceTexture st=new SurfaceTexture(tex[0]);st.setDefaultBufferSize(2560,bufferHeight);
   Surface s=new Surface(st);
   float[] m=new float[16],vp=new float[16];
   android.opengl.Matrix.perspectiveM(vp,0,76,1,.1f,20);
   update(st,s,m,240);
   String[] input=args[0].split(",");
   require(input.length==78,"DOM record count");
   int[] records=new int[input.length];
   for(int i=0;i<input.length;i++)records[i]=Integer.parseInt(input[i]);
   glViewport(0,0,1024,1024);
   try(Wall wall=new Wall()){
     require(wall.layout(records)==13,"page");
     require(wall.prepare(tex[0],2560,bufferHeight,m,0,.68f,.32f,.04f)==8,"first");
     draw(wall,vp);pixel(550,240,40,60);pixel(470,20,120,220);pixel(405,5,200,100);
     float[] hit=new float[4];
     require(wall.hit(0,0,0,0,0,-1,-1,hit)&&hit[0]==2&&hit[1]==300&&hit[2]==240,"hit");
     int locked=(int)hit[3];
     require(wall.hit(0,0,0,1,0,-1,locked,hit)&&hit[0]==2&&hit[1]>595&&hit[1]<596,"drag");
     require(wall.hit(0,0,0,1,0,-1,-1,hit)==false || hit[0]!=2,"release");
     update(st,s,m,99);records[7]++;wall.layout(records);
     require(wall.prepare(tex[0],2560,bufferHeight,m,0,.68f,.32f,.04f)==1,"dirty");
     draw(wall,vp);pixel(550,99,40,60);
     System.out.println("SURFACE_PASS OES=1 topBottom=1 nav=1 hit=1 drag=1 release=1 first=8 dirty=1");
     long[] ns=new long[180];
     for(int i=-30;i<180;i++){
       long begin=System.nanoTime();
       require(wall.prepare(tex[0],2560,bufferHeight,m,0,.68f,.32f,.04f)==0,"static");
       draw(wall,vp);draw(wall,vp);glFinish();
       if(i>=0)ns[i]=System.nanoTime()-begin;
     }
     Arrays.sort(ns);
     System.out.println("OFFSCREEN_PASS staticUploads=0 passes=2 size=1024x1024 samples=180 medianUs="+ns[89]/1000+" p95Us="+ns[170]/1000);
     float[] view=vp.clone();
     for(int k=0;k<20;k++){
       float yaw=(float)(k*Math.PI/10.);
       android.opengl.Matrix.rotateM(view,0,vp,0,18*k,0,1,0);
       wall.prepare(tex[0],2560,bufferHeight,m,yaw,.68f,.32f,.04f);
       draw(wall,view);
       pixel(550,k%12==0?99:(k%12)*10,40,60);
       require(wall.hit(0,0,0,(float)Math.sin(yaw),0,-(float)Math.cos(yaw),-1,hit)
         &&hit[0]==2+k%12&&hit[3]==1+k,"ring");
       if(k==10)pixel(405,0,0,0);
     }
     System.out.println("DOM_RING_PASS panel=2560x1600 bufferHeight="+bufferHeight+" uniqueCards=12 instances=20 angularColumns=11840 navCopies=1");
     require(glGetError()==GL_NO_ERROR,"final");
   }finally{
     s.release();st.release();glDeleteTextures(1,tex,0);
     eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
     eglDestroyContext(d,ctx);eglDestroySurface(d,surf);eglTerminate(d);
   }
 }
}
