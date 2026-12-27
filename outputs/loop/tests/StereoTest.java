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
 static native boolean inputTest();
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

 static void pageTest(String name,String csv,int revision,WallLink link,Surface surface,float[] m,ArrayList<float[]> events)throws Exception{
   JSONArray records=new JSONArray("["+csv+"]");
   int count=records.length()/6;
   require(count>1&&records.getInt(0)<0,"pinned nav");
   Paint paint=new Paint();
   Canvas c=surface.lockCanvas(null);
   c.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
   boolean repeat=false;
   for(int i=0;i<count;i++){
     int o=6*i,x=records.getInt(o+2),y=records.getInt(o+3);
     records.put(o+1,revision);
     repeat|=records.getInt(o)>0;
     paint.setColor(Color.rgb(20+10*i,70,130));
     c.drawRect(x,y,x+records.getInt(o+4),y+records.getInt(o+5),paint);
   }
   link.publish(new JSONObject().put("view",name).put("xrWall",records),true,2560,1600);
   surface.unlockCanvasAndPost(c);
   require((boolean)call("latchXR",new Class[]{float[].class,boolean.class},m,second),"page latch");
   int hits=0,rear=0;
   ByteBuffer rgba=ByteBuffer.allocateDirect(4);
   for(int deg=0;deg<360;deg+=3){
     float yaw=(float)Math.toRadians(deg);
     frame(activity,yaw,false);
     glClear(GL_COLOR_BUFFER_BIT);
     require(eye(activity,0),"page left");
     glReadPixels(512,512,1,1,GL_RGBA,GL_UNSIGNED_BYTE,rgba);
     int red=rgba.get(0)&255;
     require((rgba.get(2)&255)!=255,"legacy panel drawn on "+name);
     require(eye(activity,1),"page right");
     events.clear();
     boolean ok=aim(activity,0,yaw);
     if(ok){
       require(aim(activity,1,yaw)&&events.size()==2,"page release");
       hits++;
       int index=-1;
       float x=events.get(0)[1],y=events.get(0)[2];
       for(int i=0;i<count;i++){
         int o=i*6,l=records.getInt(o+2),t=records.getInt(o+3);
         if(x>=l&&y>=t&&x<l+records.getInt(o+4)&&y<t+records.getInt(o+5))index=i;
       }
       require(index>=0,"source rectangle");
       if(deg==0)require(index==0&&red==20,"nav origin "+name);
       if(deg>=120&&deg<=240){
         require(index!=0,"duplicate nav");
         if(records.getInt(6*index)>0)rear++;
       }
     }
   }
   require(hits>=1&&(!repeat||rear>0),"coverage "+name);
   System.out.println("PAGE_PASS "+name+" records="+count+" eyes=240 hits="+hits+" rearCardHits="+rear);
 }
 public static void main(String[] args){try{run(args);}catch(Throwable e){e.printStackTrace(System.out);System.exit(1);}} static void run(String[] args)throws Exception{
   if(Looper.getMainLooper()==null)Looper.prepareMainLooper();
   System.loadLibrary("foliawall");System.loadLibrary("viewfixture");
   activity=new XRActivity();
   System.loadLibrary("folia_xr");
   long handle=(long)call("allocateXR",new Class[0]);
   require(handle!=0,"engine allocate");
   call("disposeXR",new Class[]{long.class},handle);
   System.out.println("ENGINE_LOAD_PASS allocate=1 dispose=1");
   require(FramePort.start(activity),"begin");
   require(inputTest(),"button and drag routing");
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
   int vs=glCreateShader(GL_VERTEX_SHADER),fs=glCreateShader(GL_FRAGMENT_SHADER);
   glShaderSource(vs,"#version 300 es\nvoid main(){int i=gl_VertexID%4;gl_Position=vec4(float(i&1)*2.-1.,float(i>>1)*2.-1.,0.,1.);}");
   glShaderSource(fs,"#version 300 es\nprecision highp float;out vec4 frag;void main(){frag=vec4(0.,0.,1.,1.);}");
   glCompileShader(vs);glCompileShader(fs);
   int program=glCreateProgram();glAttachShader(program,vs);glAttachShader(program,fs);glLinkProgram(program);glUseProgram(program);
   try{
     for(int path=0;path<2;path++){
       second=path==1;
       SurfaceTexture st=(SurfaceTexture)field(second?"secondTexture":"texture").get(activity);
       st.setDefaultBufferSize(2560,4000);
       Surface s=new Surface(st);
       try{
         link.publish(state,true,2560,1600);
         update(st,s,m,240);
         require(frame(activity,0,!second)==1,"first capture");
         render(0,240,10);render(1,240,10);pixel(405,5,200,100);
         require(frame(activity,0,false)==1,"idle");render(0,240,10);render(1,240,10);
         int priorCount=events.size();
         call("onXRInput",new Class[]{int.class,float.class,float.class,float.class},0,1f,1f,0f);
         require(events.size()==priorCount,"legacy double dispatch");
         require(aim(activity,0,0),"down before tracking loss");
         require(frame(activity,Float.NaN,false)==-1,"tracking lost");
         require(!aim(activity,2,0)&&events.size()==priorCount+2&&events.get(priorCount+1)[0]==3,"cancel without draw");
         require(frame(activity,Float.NaN,false)==-1&&events.size()==priorCount+2,"single cancel");
         require(frame(activity,0,false)==1,"tracking resume");render(0,240,10);render(1,240,10);
         events.clear();
         require(aim(activity,0,0)&&aim(activity,2,.4f)&&aim(activity,1,.4f)&&aim(activity,0,.31415927f)&&aim(activity,1,.31415927f),"input");
         require(events.size()==5&&Math.abs(events.get(0)[1]-300)<.1&&Math.abs(events.get(0)[2]-240)<.1&&
                 events.get(1)[1]>595&&events.get(1)[1]<596&&Math.abs(events.get(3)[1]-900)<.1,"input coords");
         tiles.put(7,tiles.getInt(7)+1);link.publish(state,true,2560,1600);
         update(st,s,m,99);
         require(frame(activity,0,false)==1,"revision");render(0,99,10);render(1,99,10);
         for(int k=0;k<20;k++){
           float yaw=(float)(k*Math.PI/10.);
           require(frame(activity,yaw,false)>=0,"prepare");
           int n=((k+1)%20)%12;
           for(int i=0;i<2;i++)render(i,k%12==0?99:(k%12)*10,n==0?99:n*10);
           if(k==10)pixel(405,0,0,0);
         }
         require(aim(activity,0,0),"down before player");
         state.put("view","player");link.publish(state,true,2560,1600);
         require(frame(activity,0,false)==1,"player prepare");
         eye(activity,0);pixel(550,0,0,255);
         require(!aim(activity,0,0),"player bypass");
         require(events.size()==7&&events.get(6)[0]==3,"cancel on player");
         state.put("view","home");
         require(glGetError()==GL_NO_ERROR,"final");
         if(second){
           String[] pages={"home","settings","control","queue","populated"};
           for(int t=0;t<pages.length;t++)pageTest(pages[t],args[1+t],500+t,link,s,m,events);
         }
         System.out.println("STEREO_PASS secondary="+second+" eyes=40 nav=1 input=7 cancel=1 trackingResume=1 cancelWithoutDraw=1 idlePixels=1 dirtyPixels=1 playerBypass=1");
       }finally{s.release();}

     }
   }finally{
     glDeleteProgram(program);glDeleteShader(vs);glDeleteShader(fs);FramePort.stop();call("releaseTexture",new Class[0]);glDeleteTextures(2,tex,0);
     eglMakeCurrent(d,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT);
     eglDestroyContext(d,ctx);eglDestroySurface(d,surf);eglTerminate(d);
   }
 }
}


