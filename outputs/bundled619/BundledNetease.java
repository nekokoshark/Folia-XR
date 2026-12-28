package top.izuna.foliamajor;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipEntry;
import org.json.JSONObject;

/** Seed a single publisher-bundled, hash-pinned community module before host startup.
 * Do not modify the community-mod permission, enable state, account data, or existing mods.
 */
final class BundledNetease {
    static final String ID="folium-netease";
    static final String ASSET="foliaxr/bundled/folium-netease-1.0.0-android.zip";
    static final String SHA="6d51b3050aeae949e5866c98aec9ae385899c36369300e966b3dda84ef46646d";
    private static final String PREF="folia360_bundled_modules",KEY="netease_1_seeded";
    private static final String[] FILES={"README.md","client.mjs","deps.ccccf03228afe0bd.asar","index.cjs","locales/en.json","locales/in.json","locales/vi.json","locales/zh-CN.json","locales/zh-TW.json","mod.json","worker.cjs"};
    private static final long LIMIT=32L*1024*1024;
    static synchronized void seed(Context context){
        SharedPreferences states=context.getSharedPreferences(PREF,0);
        if(states.getBoolean(KEY,false))return;
        File mods=new File(context.getFilesDir(),"mods"),dest=new File(mods,ID);
        if(dest.exists()){states.edit().putBoolean(KEY,true).commit();return;}
        File archive=null,stage=null;
        try {
            if(!mods.isDirectory()&&!mods.mkdirs()&&!mods.isDirectory())throw new IOException("mods unavailable");
            archive=File.createTempFile("folia-netease-", ".zip",context.getCacheDir());
            MessageDigest sha=MessageDigest.getInstance("SHA-256");byte[] buffer=new byte[65536];
            long copied=0;
            try(InputStream in=context.getAssets().open(ASSET);OutputStream out=new FileOutputStream(archive)){
                int n;while((n=in.read(buffer))!=-1){copied+=n;if(copied>LIMIT)throw new IOException("archive too large");sha.update(buffer,0,n);out.write(buffer,0,n);}
            }
            StringBuilder hex=new StringBuilder();
            for(byte b:sha.digest())hex.append(String.format(Locale.US,"%02x",b&255));
            if(!SHA.equals(hex.toString()))throw new IOException("bundled mod digest mismatch");
            stage=java.nio.file.Files.createTempDirectory(context.getCacheDir().toPath(),"folia-netease-stage-").toFile();
            Set<String> expected=new HashSet<>(Arrays.asList(FILES)),seen=new HashSet<>();
            long expanded=0;
            try(ZipInputStream zip=new ZipInputStream(new FileInputStream(archive))){
                ZipEntry item;
                while((item=zip.getNextEntry())!=null){
                    String name=item.getName();
                    if(item.isDirectory()){if(!name.equals("locales/"))throw new IOException("unexpected directory");continue;}
                    if(!expected.contains(name)||!seen.add(name))throw new IOException("unexpected archive entry");
                    File file=new File(stage,name);
                    if(!file.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))throw new IOException("unsafe entry");
                    if(!file.getParentFile().isDirectory()&&!file.getParentFile().mkdirs())throw new IOException("entry parent");
                    try(OutputStream out=new FileOutputStream(file)){
                        int n;while((n=zip.read(buffer))!=-1){expanded+=n;if(expanded>64L*1024*1024)throw new IOException("archive expansion limit");out.write(buffer,0,n);}
                    }
                }
            }
            if(!seen.equals(expected))throw new IOException("module incomplete");
            JSONObject manifest=new JSONObject(new String(java.nio.file.Files.readAllBytes(new File(stage,"mod.json").toPath()),java.nio.charset.StandardCharsets.UTF_8));
            if(!ID.equals(manifest.getString("id"))||!"1.0.0".equals(manifest.getString("version")))throw new IOException("wrong manifest");
            if(!dest.exists()&&!stage.renameTo(dest))throw new IOException("could not publish module directory");
            states.edit().putBoolean(KEY,true).commit();
            Log.i("FoliaXR","Bundled NetEase module available (activation remains user-controlled)");
        } catch(Exception failure){
            Log.w("FoliaXR","Bundled NetEase installation failed",failure);
        } finally {
            if(archive!=null)archive.delete();
            if(stage!=null&&stage.exists())deleteStaging(stage);
        }
    }
    private static void deleteStaging(File file){
        File[] children=file.listFiles();
        if(children!=null)for(File child:children)deleteStaging(child);
        file.delete();
    }
}