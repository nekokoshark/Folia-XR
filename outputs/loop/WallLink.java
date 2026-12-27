package top.izuna.foliamajor;

import io.local.foliawall.Wall;
import java.util.Arrays;
import java.util.HashSet;
import org.json.JSONArray;
import org.json.JSONObject;

// publish() is called from the UI thread. All other operations are serialized
// on the session's current EGL thread. No ownership of either SurfaceTexture.
final class WallLink {
    private volatile int[] pending;
    private int primary,secondary,current;
    private int[] source,loaded;
    private boolean valid;
    private int held=-1;
    private final float[] transform=new float[16], hit=new float[4];
    private Wall wall;

    void publish(JSONObject state,boolean direct,int width,int height){
        JSONArray a=state.optJSONArray("xrWall");
        if(!direct || width!=2560 || height!=1600 || state.optBoolean("split")
                || "player".equals(state.optString("view")) || a==null
                || a.length()<12 || a.length()%6!=0 || a.length()>6*128){
            pending=null;return;
        }
        int[] records=new int[a.length()];
        HashSet<Integer> ids=new HashSet<>();
        for(int i=0;i<records.length;i++){
            double value=a.optDouble(i,Double.NaN);
            if(value!=(int)value){pending=null;return;}
            records[i]=(int)value;
        }
        for(int i=0;i<records.length;i+=6){
            int x=records[i+2], y=records[i+3], w=records[i+4], h=records[i+5];
            if(records[i]==0 || records[i]<-16777215 || records[i]>16777215 || !ids.add(records[i]) ||
                w<1 || h<1 || x<0 || y<0 || x>2560-w || y>1600-h){
                pending=null;return;
            }
        }
        if(!Arrays.equals(records,pending))pending=records;
    }

    void init(int first,int second){primary=first;secondary=second;source=null;valid=false;}
    void latch(boolean second,float[] matrix){
        valid=false;
        int name=second?secondary:primary;
        if(name!=current){
            if(wall!=null){wall.close();wall=null;}
            current=name;loaded=null;
        }
        source=pending;
        System.arraycopy(matrix,0,transform,0,16);
    }
    private static boolean sameGeometry(int[] a,int[] b){
        if(a==null||b==null||a.length!=b.length)return false;
        for(int i=0;i<a.length;i++)if(i%6!=1&&a[i]!=b[i])return false;
        return true;
    }
    int prepare(float yaw,float halfFov,float offset){
        valid=false;
        if(source==null||pending==null||current==0)return -1;
        if(wall==null)wall=new Wall();
        if(loaded!=source){
            if(held>=0&&!sameGeometry(loaded,source))return -1;
            if(wall.layout(source)!=source.length/6){loaded=null;return -1;}
            loaded=source;
        }
        int n=wall.prepare(current,2560,4000,transform,yaw,halfFov,.32f,offset);
        valid=true;return n;
    }
    void draw(float[] vp){if(valid)wall.draw(vp);}
    int held(){return held;}
    float[] point(int action,float ox,float oy,float oz,float dx,float dy,float dz){
        if(!valid)return null;
        boolean found=wall.hit(ox,oy,oz,dx,dy,dz,held,hit);
        if(action==0&&found)held=(int)hit[3];
        if(action==1||action==3)held=-1;
        return found?hit:null;
    }
    void unlock(){held=-1;}
    void close(){
        if(wall!=null)wall.close();
        wall=null;source=null;loaded=null;pending=null;held=-1;valid=false;
        primary=secondary=current=0;
    }
}
