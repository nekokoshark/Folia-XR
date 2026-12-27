package io.local.foliawall;
import android.webkit.WebView;
import android.webkit.ValueCallback;
import android.content.res.AssetManager;
import android.os.Looper;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

// UI-thread adapter for the local Folia WebView. No JavascriptInterface, no
// document contents in callbacks. Recreate after a navigation or context loss.
public final class WebPanel implements AutoCloseable {
    private final WebView web;
    private final String collect;
    private final int width,height;
    private int[] previous;
    private boolean pending,closed;
    private static final String API="window.__foliaWallGeometryV1";
    private static void ui(){
        if(Looper.myLooper()!=Looper.getMainLooper()) throw new IllegalStateException("UI thread required");
    }
    public WebPanel(WebView web,AssetManager assets,int width,int height,String nav,String cards)
            throws IOException{
        ui();
        if(width<1 || height<1 || nav==null || nav.isEmpty() || cards==null || cards.isEmpty())
            throw new IllegalArgumentException("dimensions and CSS selectors required");
        this.web=web;this.width=width;this.height=height;
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(InputStream in=assets.open("WallGeometry.js")){
            byte[] block=new byte[4096];
            for(int n;(n=in.read(block))!=-1;)bytes.write(block,0,n);
        }
        String script=bytes.toString("UTF-8");
        String args="document.querySelector("+JSONObject.quote(nav)+"),"+width+","+height+
                ",document.querySelectorAll("+JSONObject.quote(cards)+")";
        collect="(()=>{try{const a="+API+"||("+API+"=("+script+"));return a.collect("+args+");}catch(e){return null;}})()";
    }
    // Call on panel invalidation, not on every XR frame. False = coalesced;
    // invoke again on the next capture if the UI changed during a pending call.
    public boolean request(ValueCallback<int[]> callback){
        ui();
        if(closed || pending)return false;
        pending=true;
        try{
            web.evaluateJavascript(collect,value->{
                pending=false;
                if(closed)return;
                int[] next=decode(value);
                if(next==null || !Arrays.equals(previous,next)){
                    previous=next==null?null:next.clone();
                    callback.onReceiveValue(next);
                }
            });
        }catch(RuntimeException ex){pending=false;throw ex;}
        return true;
    }
    private int[] decode(String value){
        if(value==null||value.length()>98304)return null;
        try{
            JSONArray a=new JSONArray(value);
            if(a.length()<12||a.length()>6144||a.length()%6!=0)return null;
            int[] out=new int[a.length()];
            for(int i=0;i<out.length;i++){
                double v=a.getDouble(i);
                if(v!=(int)v)return null;
                out[i]=(int)v;
            }
            for(int i=0;i<out.length;i+=6){
                int x=out[i+2],y=out[i+3],w=out[i+4],h=out[i+5];
                if(x<0||y<0||w<1||h<1||x>width-w||y>height-h)return null;
            }
            return out;
        }catch(JSONException e){return null;}
    }
    public void close(){
        ui();
        if(closed)return;
        closed=true;previous=null;
        web.evaluateJavascript("(()=>{const a="+API+";if(a){a.close();delete "+API+";}})()",null);
    }
}
