from pathlib import Path
import zipfile,hashlib,copy,struct,re,subprocess,os
p=Path("outputs/bundled619");w=Path("work/bundled619")
sha=lambda b:hashlib.sha256(b).hexdigest()
apk=Path("outputs/Folia360-617-Compact.apk")
assert sha(apk.read_bytes())=="2359cd94c531051782563129ff6bdbb3425c38f22c4a52c8d5d1a9810c76c140"
bundle=Path(os.environ.get("FOLIA_BUNDLED_NETEASE_DIR","outputs/bundled619/dependencies"))
mod=(bundle/"folium-netease-1.0.0-android.zip").read_bytes()
assert sha(mod)=="6d51b3050aeae949e5866c98aec9ae385899c36369300e966b3dda84ef46646d"
with zipfile.ZipFile(apk) as z:
 code=lambda v:struct.pack("<HBBI",8,0,16,v)
 manifest=z.read("AndroidManifest.xml");assert manifest.count(code(617))==1
 n="assets/public/assets/bootstrap-B7n1Qbe7.js"
 # Bump bridge cache revision to force the new bundle on same-signed upgrades.
 s=z.read(n).decode()
 assert s.count("panel.xrSpace = 14;")==1
 s=s.replace("panel.xrSpace = 14;","panel.xrSpace = 15;")+"\n"+(p/"BundledOffer.js").read_text(encoding="utf-8")
 subprocess.run(["node","--input-type=module","--check"],input=s.encode(),check=True)
 sw=z.read("assets/public/sw.js").decode()
 sw,k=re.subn(r'(url:"'+re.escape(n[14:])+r'",revision:)(null|"[^"]+")',lambda m:m[1]+'"'+sha(s.encode())+'"',sw);assert k==1
 changes={"AndroidManifest.xml":manifest.replace(code(617),code(619)),"classes2.dex":(w/"classes2.dex").read_bytes(),n:s.encode(),"assets/public/sw.js":sw.encode()}
 extra={"assets/foliaxr/bundled/folium-netease-1.0.0-android.zip":mod,"assets/foliaxr/bundled/folium-netease-AGPL-3.0-LICENSE.txt":(bundle/"folium-netease-AGPL-3.0-LICENSE.txt").read_bytes(),"assets/foliaxr/bundled/folium-netease-1.0.0-android.patch":(bundle/"folium-netease-1.0.0-android.patch").read_bytes(),"assets/foliaxr/bundled/NOTICE.md":(p/"NETEASE-NOTICE.md").read_bytes()}
 with zipfile.ZipFile(w/"unsigned.apk","w") as target:
  for f in z.infolist():
   if f.filename in ["META-INF/FOLIA360.SF","META-INF/FOLIA360.RSA","META-INF/MANIFEST.MF"]:continue
   g=copy.copy(f);g.extra=b"";target.writestr(g,changes.get(f.filename,z.read(f.filename)))
  for n,b in extra.items():target.writestr(n,b,compress_type=zipfile.ZIP_DEFLATED)
 print("BUILD_PASS",sorted(changes),sorted(extra))
