from pathlib import Path
import zipfile,hashlib,copy,struct
p=Path("outputs/compact617");w=Path("work/compact617")
apk=Path("outputs/Folia360-615-Performance.apk")
assert hashlib.sha256(apk.read_bytes()).hexdigest()=="a4d008fb7bfae98fb79d05e3b30f43ba81da406560b099358dc8d070a8998284"
with zipfile.ZipFile(apk) as z:
 code=lambda v:struct.pack("<HBBI",8,0,16,v)
 manifest=z.read("AndroidManifest.xml");assert manifest.count(code(615))==1
 changes={"AndroidManifest.xml":manifest.replace(code(615),code(617)),"classes2.dex":(w/"classes2.dex").read_bytes()}
 with zipfile.ZipFile(w/"unsigned.apk","w") as target:
  for f in z.infolist():
   if f.filename in ["META-INF/FOLIA360.SF","META-INF/FOLIA360.RSA","META-INF/MANIFEST.MF"]:continue
   g=copy.copy(f);g.extra=b""
   target.writestr(g,changes.get(f.filename,z.read(f.filename)))
 for n in ("libfoliawall.so","libfolia_xr.so","libopenxr_loader.so"):
  (w/n).write_bytes(z.read("lib/arm64-v8a/"+n))
 print("BUILD_PASS", sorted(changes))
