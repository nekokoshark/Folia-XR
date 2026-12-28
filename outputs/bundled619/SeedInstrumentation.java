package top.izuna.foliamajor;
import android.app.Instrumentation;
import android.os.Bundle;
import android.content.Context;
import java.io.File;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.*;
public final class SeedInstrumentation extends Instrumentation {
 @Override public void onCreate(Bundle args){super.onCreate(args);start();}
 static void check(boolean x,String label){if(!x)throw new AssertionError(label);}
 static String digest(File file)throws Exception{
   MessageDigest d=MessageDigest.getInstance("SHA-256");try(java.io.InputStream in=new java.io.FileInputStream(file)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)d.update(b,0,n);}
   StringBuilder h=new StringBuilder();for(byte b:d.digest())h.append(String.format(Locale.US,"%02x",b&255));return h.toString();
 }
 @Override public void onStart(){
  Bundle result=new Bundle();
  try{
   Context c=getTargetContext();File dst=new File(c.getFilesDir(),"mods/folium-netease");
   check(!dst.exists(),"fixture is not fresh");
   BundledNetease.seed(c);
   check(dst.isDirectory(),"missing seeded module");
   String[][] expected={{"client.mjs","18c517e35b5663f07494d2f89614d0e4fbe37385d78cfd382de7a85bef95ed4a"},{"deps.ccccf03228afe0bd.asar","127678a29c43839ce864f298304acf5c6077858f4f7fe5003f477ecea268410c"},{"index.cjs","a0bb4dd71252dd1540738ef79b8780768fbdcba28540d9b79deef63d1f659e2a"},{"locales/en.json","cfb029c1beb319b462eaaae863acd2046e986d5ee7ced7ce7eea4ff06fca6af2"},{"locales/in.json","ad231b367bdca2e1200d2b017001e5251723c9bf14b11f6dfa83678d891c519c"},{"locales/vi.json","cd7c0a52bf3f72e3b71debd132fc0c76c5e8bb6e975ecc08cf58854344208283"},{"locales/zh-CN.json","9f7f6d26c2b46d687e58b29bd4ef082f38e0ea2e13a7d6c6a722fde86afa5b62"},{"locales/zh-TW.json","386755c13d9f3f6e98c3b95c8983fead02acb7c2a94b32ad2c5900a526e1e752"},{"mod.json","f00e2e8ddbfb1b035b18cd2cda61bb6808d7fc9b2853ef851f7efb1d5ac694a7"},{"README.md","5c91e750b41e0b03270d71f45132164a284d45af3ea07abb19abefd85dceffe5"},{"worker.cjs","7298dc87f279ef164fbd88179723bcdf4c33947fc82d836c4a3b5eca750a30c9"}};
   for(String[] item:expected)check(item[1].equals(digest(new File(dst,item[0]))),"hash "+item[0]);
   check(!c.getSharedPreferences("folia_mods",0).getBoolean("enabled:folium-netease",false),"unexpected unsigned auto enable");
   // A user's pre-existing changes and removal are never overwritten.
   File custom=new File(dst,"fixture-marker");check(custom.createNewFile(),"marker");BundledNetease.seed(c);check(custom.isFile(),"existing module overwritten");
   File moved=new File(c.getFilesDir(),"fixture-removed");check(dst.renameTo(moved),"simulate separate app fixture removal");BundledNetease.seed(c);check(!dst.exists(),"removed mod unexpectedly reinstalled");
   result.putString("stream","\nSEED_PASS clean install=11 exact hashes; community state untouched; existing and removed preserved\n");
   finish(0,result);
  }catch(Throwable error){result.putString("stream","\nSEED_FAIL "+error+"\n");finish(1,result);}
 }
}