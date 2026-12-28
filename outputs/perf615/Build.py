from pathlib import Path
import zipfile,hashlib,copy,struct,re,subprocess,difflib
p=Path("outputs/perf615");w=Path("work/perf615")
apk=Path("outputs/Folia360-614-Layers.apk")
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(apk.read_bytes())=="56f34fa2d0cab0a0a461ee077c2f90fd3163b773058d7a86c008f9784bc7e6a6"
def once(s,a,b):
 assert s.count(a)==1,(a,s.count(a))
 return s.replace(a,b)
with zipfile.ZipFile(apk) as z:
 n="assets/public/assets/bootstrap-B7n1Qbe7.js"
 original=z.read(n).decode();s=original
 s=once(s,"    syncFoliaXRDialogs(enabled);\n    const background", "    if(enabled)syncFoliaXRDialogs(true);\n    const background")
 s=once(s,'    html.setAttribute("data-folia-xr-passthrough","true");','    if(html.getAttribute("data-folia-xr-passthrough")!=="true")html.setAttribute("data-folia-xr-passthrough","true");')
 s=once(s,';Object.defineProperty(window, "__foliaXRState", {', (p/"UiMotion.js").read_text(encoding="utf-8")+'\n;Object.defineProperty(window, "__foliaXRState", {')
 s=once(s,'                panel.xrSpace = 13;','                panel.xrSpace = 14;\n                panel.xrUiActive = foliaXRUiActive(immersive && view !== "player" && !checking);')
 # __foliaXRState(false) is called with mode=0 on termination.
 s=once(s,'        const passthrough = !!(mode && readFoliaXRPassthrough());','        if(!mode||!immersive)foliaXRUiActive(false);\n        const passthrough = !!(mode && readFoliaXRPassthrough());')
 subprocess.run(["node","--input-type=module","--check"],input=s.encode(),check=True)
 changes={n:s.encode()}
 sw=z.read("assets/public/sw.js").decode()
 sw,k=re.subn(r'(url:"'+re.escape(n[14:])+r'",revision:)(null|"[^"]+")',lambda m:m[1]+'"'+sha(changes[n])+'"',sw)
 assert k==1
 changes["assets/public/sw.js"]=sw.encode()
 code=lambda v:struct.pack("<HBBI",8,0,16,v)
 changes["AndroidManifest.xml"]=once(z.read("AndroidManifest.xml"),code(614),code(615))
 changes["classes2.dex"]=(w/"classes2.dex").read_bytes()
 (p/"bootstrap.diff").write_text("".join(difflib.unified_diff(original.splitlines(True),s.splitlines(True))),encoding="utf-8")
 with zipfile.ZipFile(w/"unsigned.apk","w") as target:
  for f in z.infolist():
   if f.filename in ["META-INF/FOLIA360.SF","META-INF/FOLIA360.RSA","META-INF/MANIFEST.MF"]:continue
   g=copy.copy(f);g.extra=b""
   target.writestr(g,changes.get(f.filename,z.read(f.filename)))
 print("BUILD_PASS",sorted(changes))
