from pathlib import Path
import io,zipfile,hashlib
from elftools.elf.elffile import ELFFile
# Restricted to the exact Folia v6 graphics build. Only the six renderer
# imports and its loader dependency change. No instructions are rewritten.
work=Path('work/loop')
work.mkdir(parents=True,exist_ok=True)
def sha(b): return hashlib.sha256(b).hexdigest()
with zipfile.ZipFile('work/mods/integrated-unsigned.apk') as z:
 base=z.read('lib/arm64-v8a/libfolia_xr.so')
 loader=z.read('lib/arm64-v8a/libopenxr_loader.so')
assert sha(base)=='6f245cc334305c28dcc500bd333e761672c2fb0ca9a8cdde6e127b2da972c018'
assert sha(loader)=='5a6853378430b2cbb75ec34a14e7494ed49cb248e516adfa9fe6bd7032eb7750'
(work/'libopenxr_loader.so').write_bytes(loader)
e=ELFFile(io.BytesIO(base))
ds=e.get_section_by_name('.dynstr')
names=ds.data()
imports={'xrLocateViews':'fwViews','xrCreateAction':'fwAction','xrCreateActionSpace':'fwSpace',
         'eglMakeCurrent':'fwContext','glDrawArrays':'fwPanel','xrEndFrame':'fwEnd'}
changes={'libopenxr_loader.so':'libfoliawall.so',**imports}
data=bytearray(names)
for before,after in changes.items():
 assert names.count(b'\0'+before.encode()+b'\0')==1 and len(after)<=len(before)
 k=names.index(b'\0'+before.encode()+b'\0')+1
 data[k:k+len(before)]=after.encode().ljust(len(before),b'\0')
i=ds['sh_offset']
linked=base[:i]+data+base[i+len(names):]
f=ELFFile(io.BytesIO(linked))
assert e.get_section_by_name('.text').data()==f.get_section_by_name('.text').data()
orig=list(e.get_section_by_name('.dynsym').iter_symbols())
new=list(f.get_section_by_name('.dynsym').iter_symbols())
assert [(imports.get(s.name,s.name),s.entry.st_value) for s in orig]==[(s.name,s.entry.st_value) for s in new]
assert all(s.entry.st_shndx=='SHN_UNDEF' for s in orig if s.name in imports)
assert [t.needed for t in f.get_section_by_name('.dynamic').iter_tags('DT_NEEDED')][0]=='libfoliawall.so'
(work/'libfolia_xr.so').write_bytes(linked)
print('FOLIA_LINK_PASS imports=6 text=unchanged loader=unchanged',sha(linked))
