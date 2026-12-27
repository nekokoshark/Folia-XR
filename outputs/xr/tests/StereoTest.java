package top.izuna.foliamajor;
import android.os.Looper;
import java.lang.reflect.*;
import org.json.*;
import java.util.ArrayList;
import android.opengl.*;
import android.graphics.*;
import android.view.Surface;
import java.nio.ByteBuffer;
import java.util.Arrays;
import static android.opengl.EGL14.*;
import static android.opengl.GLES30.*;
public final class StereoTest {
 static native int frame(XRActivity a,float yaw,boolean bind);
 static native boolean eye(XRActivity a,int i);
 static native boolean aim(XRActivity a,int action,float yaw);
 static native void end(XRActivity a);
 static XRActivity activity;
 static boolean second;
 static Field field(String key)throws Exception{
   Field f=XRActivity.class.getDeclaredField(key);f.setAccessible(true);return f;
 }
 static Object call(String name,Class<?>[] types,Object... args)throws Exception{
   Method m=XRActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(activity,args);
 }

 static void render(int i,int red,int next){
   glClear(GL_COLOR_BUFFER_BIT);
   require(eye(activity,i),"draw");
   pixel(550,red,40,60);pixel(470,20,120,220);
   // The left eye sees the plane's right edge farther right than the right eye.
   pixelAt(615,550,i==0?red:next,40,60);
 }

 static void require(boolean ok,String what){
   if(!ok)throw new AssertionError(what+" egl="+eglGetError()+" gl="+glGetError());
 }
 static void update(SurfaceTexture st,Surface s,float[] m,int top)throws Exception{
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
   require((boolean)call("latchXR",new Class[]{float[].class,boolean.class},m,second),"latch");
 }
 static void pixel(int y,int r,int g,int b){pixelAt(512,y,r,g,b);}
 static void pixelAt(int x,int y,int r,int g,int b){
   ByteBuffer buf=ByteBuffer.allocateDirect(4);
   glReadPixels(x,y,1,1,GL_RGBA,GL_UNSIGNED_BYTE,buf);
   require((buf.get(0)&255)==r && (buf.get(1)&255)==g && (buf.get(2)&255)==b,
     "pixel "+y+" actual="+(buf.get(0)&255)+","+(buf.get(1)&255)+","+(buf.get(2)&255));
 }

 public static void main(String[] args){try{run(args);}catch(Throwable e){e.printStackTrace(System.out);System.exit(1);}} static void run(String[] args)throws Exception{
   if(Looper.getMainLooper()==null)Looper.prepareMainLooper();
   System.loadLibrary("foliawall");System.loadLibrary("viewfixture");
   activity=new XRActivity();
   ArrayList<float[]> events=new ArrayList<>();
   field("inputQueue").set(activity,new TouchQueue(2,task->{task.run();return true;},
     (session,action,x,y,scroll,time)->events.add(new float[]{action,x,y})));
   EGLDisplay d=eglGetDisplay(EGL_DEFAULT_DISPLAY);
   require(eglInitialize(d,null,0,null,0),"eglInitialize");
   EGLConfig[] configs=new EGLConfig[1];
   int[] count=new int[1];
   require(eglChooseConfig(d,new int[]{EGL_SURFACE_TYPE,EGL_PBUFFER_BIT,EGL_RENDERABLE_TYPE,64,
     EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_ALPHA_SIZE,8,EGL_NONE},0,configs,0,1,count,0)&&count[0]>0,"config");
   EGLContext ctx=eglCreateContext(d,configs[0],EGL_NO_CONTEXT,new int[]{EGL_CONTEXT_CLIENT_VERSION,3,EGL_NONE},0);
   EGLSurface surf=eglCreatePbufferSurface(d,configs[0],new int[]{EGL_WIDTH,1024,EGL_HEIGHT,1024,EGL_NONE},0);
   require(eglMakeCurrent(d,surf,surf,ctx),"eglMakeCurrent");
   int[] tex=new int[2];glGenTextures(2,tex,0);
   for(int t:tex)glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,t);
   require((boolean)call("initTextureXR",new Class[]{int.class,int.class},tex[0],tex[1]),"initTextureXR");
   WallLink link=(WallLink)field("wallLink").get(activity);
   JSONArray tiles=new JSONArray("["+args[0]+"]");
   JSONObject state=new JSONObject().put("view","home").put("xrWall",tiles);
   float[] m=new float[16];
   glViewport(0,0,1024,1024);
   try{
     for(int path=0;path<2;path++){
       second=path==1;
       SurfaceTexture st=(SurfaceTexture)field(second?"secondTexture":"texture").get(activity);
       st.setDefaultBufferSize(2560,4000);
       Surface s=new Surface(st);
       try{
         link.publish(state,true,2560,1600);
         update(st,s,m,240);
         require(frame(activity,0,!second)==8,"first capture");
         render(0,240,10);render(1,240,10);pixel(405,5,200,100);
         require(frame(activity,0,false)==0,"idle");
         require(frame(activity,Float.NaN,false)==-1&&!eye(activity,0),"tracking lost");
         require(frame(activity,0,false)==0,"tracking resume");
         events.clear();
         require(aim(activity,0,0)&&aim(activity,2,.4f)&&aim(activity,1,.4f)&&aim(activity,0,.31415927f)&&aim(activity,1,.31415927f),"input");
         require(events.size()==5&&Math.abs(events.get(0)[1]-300)<.1&&Math.abs(events.get(0)[2]-240)<.1&&
                 events.get(1)[1]>595&&events.get(1)[1]<596&&Math.abs(events.get(3)[1]-900)<.1,"input coords");
         tiles.put(7,tiles.getInt(7)+1);link.publish(state,true,2560,1600);
         update(st,s,m,99);
         require(frame(activity,0,false)==1,"revision");
         for(int k=0;k<20;k++){
           float yaw=(float)(k*Math.PI/10.);
           require(frame(activity,yaw,false)>=0,"prepare");
           int n=((k+1)%20)%12;
           for(int i=0;i<2;i++)render(i,k%12==0?99:(k%12)*10,n==0?99:n*10);
           if(k==10)pixel(405,0,0,0);
         }
         require(aim(activity,0,0),"down before player");
         state.put("view","player");link.publish(state,true,2560,1600);
         require(frame(activity,0,false)==-1&&!eye(activity,0)&&!aim(activity,0,0),"player bypass");
         require(events.size()==7&&events.get(6)[0]==3,"cancel on player");
         state.put("view","home");
         require(glGetError()==GL_NO_ERROR,"final");
         System.out.println("STEREO_PASS secondary="+second+" eyes=40 nav=1 input=7 cancel=1 trackingResume=1 static=0 dirty=1 playerBypass=1");
       }finally{s.release();}

     }
   }finally{
     end(activity);call("releaseTexture",new Class[0]);glDeleteTextures(2,tex,0);
     eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
     eglDestroyContext(d,ctx);eglDestroySurface(d,surf);eglTerminate(d);
   }
 }
}


