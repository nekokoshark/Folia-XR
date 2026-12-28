from pathlib import Path
import zipfile,sys,hashlib,json,statistics
sys.path.insert(0,str(Path("work/loop/qa").resolve()))
from playwright.sync_api import sync_playwright
old=Path("outputs/Folia360-614-Layers.apk");new=Path("outputs/Folia360-615-Performance.apk")
asset="assets/public/assets/bootstrap-B7n1Qbe7.js"
def payload(p):
 with zipfile.ZipFile(p) as z:
  return z.read(asset).decode(),{i.filename:hashlib.sha256(z.read(i)).hexdigest() for i in z.infolist() if not i.filename.startswith("META-INF/")}
a,ah=payload(old);b,bh=payload(new)
diff={k for k in ah.keys()|bh.keys() if ah.get(k)!=bh.get(k)}
assert diff=={asset,"assets/public/sw.js","classes2.dex","AndroidManifest.xml"},diff
assert all(ah[k]==bh[k] for k in ah if k.startswith("lib/"))
print("PAYLOAD_PASS native binaries, third-party visuals, shader assets unchanged",len(bh)-len(diff),flush=True)
def code(s):
 start=s.index("const foliaXRWindows =")
 end=s.index("// The WebView animation queue",start)
 dialog=s[start:end]
 i=s.index("function syncFoliaXRAtlas(")
 j=s.index("    document.getElementById(\"folia-xr-atlas\")?.remove();",i)
 atlas=s[i:j]+"\n return false;\n}"
 return dialog+"\nlet foliaXRLayer=null;function syncFoliaXRBudget(){}\n"+atlas
with sync_playwright() as pw:
 browser=pw.chromium.launch(executable_path=r"C:\Program Files\Google\Chrome\Application\chrome.exe",args=["--disable-background-networking","--mute-audio"])
 results=[]
 for s in [a,b]:
  tests=[]
  for run in range(5):
   page=browser.new_page(service_workers="block")
   page.set_content('<div id="root"><div class="fixed inset-0" data-folia-keyboard-window="true" style="background:red;backdrop-filter:blur(5px)">Test</div></div>')
   result=page.evaluate('''source=>{
      const f=new Function(source+`
        return ()=>{
          const el=document.querySelector("[data-folia-keyboard-window]");
          const monitor=new MutationObserver(()=>{});monitor.observe(document.head,{childList:true});
          const start=performance.now();let value=[];
          for(let i=0;i<300;i++){
             syncFoliaXRAtlas(false,false,true,false,false);
             syncFoliaXRDialogs(true);
             const style=getComputedStyle(el);
             value=[style.backgroundColor,style.backdropFilter];
          }
          const records=monitor.takeRecords();monitor.disconnect();
          return {ms:performance.now()-start,mutations:records.length,value,styles:document.querySelectorAll("#folia-xr-dialogs").length};
        }`);
      return f()();
    }''',code(s))
   tests.append(result);page.close()
  results.append(tests)
 print("DOM_BASELINE",results[0]); print("DOM_615",results[1])
 assert all(x["mutations"]==599 and x["styles"]==1 for x in results[0])
 assert all(x["mutations"]==1 and x["styles"]==1 for x in results[1])
 assert all(x["value"]==["rgba(0, 0, 0, 0)","none"] for seq in results for x in seq)
 print("CSS_PASS 599 -> 1 style mutations/300 polls; exact computed styles")
 page=browser.new_page(service_workers="block")
 page.set_content('<div id="root"><div id="test">A</div></div>')
 helper=Path("outputs/perf615/UiMotion.js").read_text()
 result=page.evaluate('''async source=>{
    const run=new Function(source+`return {active:foliaXRUiActive};`)();
    const wait=ms=>new Promise(r=>setTimeout(r,ms));
    const q=document.querySelector("#test");const out=[];
    out.push(run.active(true)); await wait(340);out.push(run.active(true));
    q.setAttribute("data-folia-xr-test","1");out.push(run.active(true));
    q.textContent="B";out.push(run.active(true));await wait(340);out.push(run.active(true));
    const anim=q.animate([{opacity:1},{opacity:.5}],{duration:3000,iterations:Infinity});out.push(run.active(true));anim.cancel();
    await wait(340);out.push(run.active(true)); q.dispatchEvent(new Event("scroll"));out.push(run.active(true));
    out.push(run.active(false));q.textContent="C";out.push(run.active(false));
    return out;
 }''',helper)
 print("MOTION",result);assert result==[True,False,False,True,False,True,False,True,False,False]
 print("MOTION_PASS mutation, unchanged XR markers, animation, scroll, leave")
 browser.close()
