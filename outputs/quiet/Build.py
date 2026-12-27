from pathlib import Path
import zipfile,hashlib,copy,struct,io,re,sys
from elftools.elf.elffile import ELFFile
p=Path('outputs/quiet');w=Path('work/quiet');w.mkdir(exist_ok=True)
apk=Path('outputs/Folia360-612-HD.apk')
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(apk.read_bytes())=='4d734c739b9e54ecab5c3f8bc1fc17e6263081f7e902b493938f65d60cb84620'
z=zipfile.ZipFile(apk)
def once(s,a,b):
 assert s.count(a)==1,a
 return s.replace(a,b)
name='lib/arm64-v8a/libfolia_xr.so'
b=z.read(name)
linked=b
ds=ELFFile(io.BytesIO(b)).get_section_by_name('.dynstr')
a=ds.data()
for orig,dst in [(b'xrSyncActions',b'fwSync'),(b'xrGetActionStateBoolean',b'fwBool'),(b'xrGetActionStateFloat',b'fwFloat')]:
 a=once(a,b'\0'+orig+b'\0',b'\0'+dst.ljust(len(orig),b'\0')+b'\0')
i=ds['sh_offset'];linked=linked[:i]+a+linked[i+len(a):]
def section(data,k):return ELFFile(io.BytesIO(data)).get_section_by_name(k).data()
for k in ['.text','.dynsym']:assert section(b,k)==section(linked,k)
(w/'libfolia_xr.so').write_bytes(linked)
(w/'libopenxr_loader.so').write_bytes(z.read('lib/arm64-v8a/libopenxr_loader.so'))
if len(sys.argv)==1:sys.exit(0)
wall=(w/'libfoliawall.so').read_bytes()
def symbols(data):return {s.name for s in ELFFile(io.BytesIO(data)).get_section_by_name('.dynsym').iter_symbols() if s.entry.st_shndx!='SHN_UNDEF'}
assert {'fwStorage','fwSphere','fwPanel','fwViews','fwSpace','fwAction','fwContext','fwEnd','fwSync','fwBool','fwFloat'}<=symbols(wall)
code=lambda v:struct.pack('<HBBI',8,0,16,v)
changes={'classes2.dex':(w/'classes2.dex').read_bytes(),name:linked,'lib/arm64-v8a/libfoliawall.so':wall,'AndroidManifest.xml':once(z.read('AndroidManifest.xml'),code(612),code(613))}
from Visual import web
web(z,changes,p,sha,once)
with zipfile.ZipFile(w/'unsigned.apk','w') as target:
 for f in z.infolist():
  if f.filename in ['META-INF/FOLIA360.SF','META-INF/FOLIA360.RSA','META-INF/MANIFEST.MF']:continue
  g=copy.copy(f);g.extra=b''
  target.writestr(g,changes[g.filename] if g.filename in changes else z.read(g.filename))
print('BUILD_PASS unchanged engine text; updated web; quiet',sha(linked))

