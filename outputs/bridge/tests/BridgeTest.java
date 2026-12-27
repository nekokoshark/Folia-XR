package top.izuna.foliamajor;
import java.util.*;
import java.lang.reflect.*;
import java.util.concurrent.Semaphore;
import android.os.*;
public class BridgeTest{
 static void check(boolean ok,String state){if(!ok)throw new AssertionError(state);}
 static Object field(Object owner,String name)throws Exception{
   Field f=XRActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(owner);
 }
 static void lifecycle(XRActivity activity)throws Exception{
   System.loadLibrary("sessionfixture");
   Method loop=null;
   for(Method m:XRActivity.class.getDeclaredMethods())if(m.getName().contains("lambda$startSession$3"))loop=m;
   check(loop!=null,"missing lifecycle");loop.setAccessible(true);
   final List<Integer> results=new ArrayList<>();
   Handler sink=new Handler(Looper.getMainLooper()){
    @Override public boolean sendMessageAtTime(Message msg,long when){
     try{
      Runnable task=msg.getCallback();
      for(Field f:task.getClass().getDeclaredFields())if(f.getType()==int.class){
        f.setAccessible(true);results.add(f.getInt(task));return true;
      }
     }catch(Exception x){throw new AssertionError(x);}
     throw new AssertionError("result missing");
    }
   };
   Field ui=XRActivity.class.getDeclaredField("ui");ui.setAccessible(true);ui.set(activity,sink);
   Semaphore sem=(Semaphore)field(null,"sessionLock");
   loop.invoke(activity,7L);
   check(sem.availablePermits()==1&&results.equals(Arrays.asList(37)),"success "+results+" permits="+sem.availablePermits());
   try{loop.invoke(activity,-1L);throw new AssertionError("failure swallowed");}
   catch(InvocationTargetException x){check(x.getCause() instanceof IllegalStateException,"unexpected failure");}
   check(sem.availablePermits()==1&&results.equals(Arrays.asList(37,-1)),"failure "+results);
   System.out.println("SESSION_PASS posted="+results+" permits=1");
 }
 public static void main(String[] args)throws Exception{
   if(Looper.getMainLooper()==null)Looper.prepareMainLooper();
   CaptureLayout layout=new CaptureLayout();
   layout.measure(2560,4000,true);check(layout.width==2560&&layout.height==1600&&layout.copyHeight==4000,"split");
   layout.measure(2560,1600,false);check(layout.width==2560&&layout.height==1600&&layout.copyHeight==1600,"flat");
   List<Runnable> events=new ArrayList<>();List<Integer> actions=new ArrayList<>();
   TouchQueue q=new TouchQueue(2,events::add,(s,a,x,y,v,t)->actions.add((int)x));
   q.post(1,0,10,1,0,0);q.post(1,2,20,1,0,1);q.post(1,2,30,1,0,2);
   q.post(1,1,40,1,0,3);q.post(2,2,50,1,0,4);
   for(Runnable r:events)r.run();
   check(actions.equals(Arrays.asList(10,30,40,50)),"input "+actions);
   System.out.println("LAYOUT_PASS 2560x1600 2560x4000 INPUT_PASS "+actions);
   Random r=new Random(605);
   SurfaceGate g=new SurfaceGate();FrameBudget b=new FrameBudget();long hash=1,at=10000;
   for(int i=0;i<30000;i++){
    at+=r.nextInt(100);boolean flag=r.nextBoolean();
    switch(r.nextInt(14)){
     case 0:g.change(at,flag);break;case 1:g.frame(at);break;case 2:g.latched();break;
     case 3:g.resume(at);break;case 4:g.size(at,flag);break;case 5:g.stopped();break;
     case 6:g.confirm(g.layout());break;case 7:g.beginDraw(at);break;
     case 8:b.thermal(at,flag);break;case 9:b.interact(at);break;case 10:b.transition(at);break;
     case 11:b.reset();break;case 12:b.deferCapture();break;case 13:g.recoverNotification(at);break;
    }
    int rate=b.rate(at,flag,r.nextBoolean());
    hash=hash*31+g.layout()+g.failure()*7+rate;
    for(boolean value:new boolean[]{g.expired(at,flag),g.ready(),g.redraw(at,flag),g.take(flag),g.split(),b.hot(),b.due(at,rate),b.takeRetry(),b.transitioning(at)})
     hash=hash*31+(value?1:0);
   }
   System.out.println("GATE_TRACE seed=605 steps=30000 hash="+Long.toHexString(hash));
   lifecycle(new XRActivity());
 }
}
