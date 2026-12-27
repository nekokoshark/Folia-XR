from pathlib import Path
import zipfile,hashlib,copy,struct,io,re,sys
from elftools.elf.elffile import ELFFile
p=Path('outputs/sharp');w=Path('work/sharp');w.mkdir(exist_ok=True)
apk=Path('outputs/Folia360-611-Town.apk')
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(apk.read_bytes())=='70eef9adcd28e2ad8132f2aa005c2a8358835f67edeb246f0bb08d7ce3a7d6f6'
z=zipfile.ZipFile(apk)
def once(s,a,b):
 assert s.count(a)==1,a
 return s.replace(a,b)
name='lib/arm64-v8a/libfolia_xr.so'
b=z.read(name)
def shader(tag):
 i=b.index(tag);return b[b.rindex(b'#version',0,i):b.index(b'\0',i)]
old=shader(b'gl_InstanceID')
new=old.decode().replace('\r','').replace('    ','').replace('const float radius=2.12;', '').replace('radius','2.12')
new=once(new,'gl_Position.z=0.;','gl_Position.z=0.;if(panelSize.x<0.)sky=(sky-.5)*vec2(4.6199892,4.1066571)+.5;')
assert len(new)<=len(old),(len(new),len(old))
linked=once(b,old,new.encode().ljust(len(old)))
for key,tag in [('base.vert',b'gl_InstanceID'),('pack.vert',b'uv.y*638.'),('pack.frag',b'uniform vec3 baseColor;'),('eq.vert',b'sky=vec2(gl_VertexID'),('eq.frag',b'vec2 mirrorTile'),('draw.frag',b'frag=texture(atlas,sky)')]:
 (w/key).write_bytes(shader(tag))
(w/'sharp.vert').write_text(new,newline='\n')
ds=ELFFile(io.BytesIO(b)).get_section_by_name('.dynstr')
a=ds.data()
for orig,dst in [(b'glDrawArraysInstanced',b'fwSphere'),(b'glTexStorage2D',b'fwStorage')]:
 a=once(a,b'\0'+orig+b'\0',b'\0'+dst.ljust(len(orig),b'\0')+b'\0')
i=ds['sh_offset'];linked=linked[:i]+a+linked[i+len(a):]
def section(data,k):return ELFFile(io.BytesIO(data)).get_section_by_name(k).data()
for k in ['.text','.dynsym']:assert section(b,k)==section(linked,k)
(w/'libfolia_xr.so').write_bytes(linked)
(w/'libopenxr_loader.so').write_bytes(z.read('lib/arm64-v8a/libopenxr_loader.so'))
s=Path('outputs/loop/FrameLoop.cpp').read_text()
s='#include "Sky.h"\n'+s
s=once(s,'    loop={};audit={};','    loop={};audit={};detailSky={};')
s=once(s,'    // Folia', '    if(mode==GL_TRIANGLES&&first==0&&count==3&&detailSky.triangle())return;\n    // Folia')
s=once(s,'    return eglMakeCurrent','    if(ctx==EGL_NO_CONTEXT)detailSky={};\n    return eglMakeCurrent')
(w/'Loop.cpp').write_text(s)
if len(sys.argv)==1:sys.exit(0)
wall=(w/'libfoliawall.so').read_bytes()
def symbols(data):return {s.name for s in ELFFile(io.BytesIO(data)).get_section_by_name('.dynsym').iter_symbols() if s.entry.st_shndx!='SHN_UNDEF'}
assert {'fwStorage','fwSphere','fwPanel','fwViews','fwSpace','fwAction','fwContext','fwEnd'}<=symbols(wall)
code=lambda v:struct.pack('<HBBI',8,0,16,v)
changes={name:linked,'lib/arm64-v8a/libfoliawall.so':wall,'AndroidManifest.xml':once(z.read('AndroidManifest.xml'),code(611),code(612))}
with zipfile.ZipFile(w/'unsigned.apk','w') as target:
 for f in z.infolist():
  if f.filename in ['META-INF/FOLIA360.SF','META-INF/FOLIA360.RSA','META-INF/MANIFEST.MF']:continue
  g=copy.copy(f);g.extra=b''
  target.writestr(g,changes[g.filename] if g.filename in changes else z.read(g.filename))
print('BUILD_PASS unchanged engine text, DEX, web; new sky',sha(linked))
