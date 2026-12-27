from pathlib import Path
import hashlib,zipfile,copy,struct,re,subprocess,io
from elftools.elf.elffile import ELFFile
d=Path(__file__).resolve().parent
w=Path('work/town');w.mkdir(parents=True,exist_ok=True)
apk=Path('outputs/Folia360-610-Panorama.apk')
def sha(data):return hashlib.sha256(data).hexdigest()
assert sha(apk.read_bytes())=='e5f5b7c8d569fbda799238df478b2cbbc1b00c7d252258178c6740349a71e40f'
z=zipfile.ZipFile(apk)
def once(s,a,b):
 assert s.count(a)==1,a
 return s.replace(a,b,1)
def asset(stem):return next(n for n in z.namelist() if n.startswith('assets/public/assets/'+stem+'-') and n.endswith('.js'))
def js(n,t):
 subprocess.run(['node','--input-type=module','--check'],input=t.encode(),check=True)
 changes[n]=t.encode()
changes={}
n=asset('createMachiRuntime')
t=z.read(n).decode()
t=once(t,'this.holding=!1,this.reportDegrade()','this.holding=!1,this.xrTown=xrTown(this),this.reportDegrade()')
t=once(t,'fade:this.fade}),this.adaptQuality(e)','fade:this.fade}),this.xrTown?.present(),this.adaptQuality(e)')
t=once(t,'this.disposed=!0,this.lifetime.abort()','this.disposed=!0,this.xrTown?.close(),this.lifetime.abort()')
js(n,(d.parent/'mods/SurfaceHost.js').read_text()+(d/'Machi.js').read_text()+t)
n=asset('bootstrap')
t=z.read(n).decode()
# Overlays stay intact. Clear only the wrappers between the shell and
# player surface, not the real control widgets or the sky tile.
anchor='        /* Registered background layers'
t=once(t,anchor,'''        html[data-folia-xr-360="player"] :is(body,#root,[data-folia-app-shell="true"],[data-testid="player-visual-surface"],[data-folia-xr-pass],[data-visualizer-style]),
        html[data-folia-xr-360="player"] [data-folia-app-shell="true"] :is(div,main,section):has([data-testid="player-visual-surface"]) {
            background-color:transparent!important;background-image:none!important;
            border-color:transparent!important;box-shadow:none!important;outline-color:transparent!important
        }
'''+anchor)
js(n,t)
sw=z.read('assets/public/sw.js').decode()
for name,b in changes.items():
 sw,c=re.subn(r'(url:"'+re.escape(name[14:])+r'",revision:)(null|"[^"]+")',lambda m:m[1]+'"'+sha(b)+'"',sw)
 assert c==1
changes['assets/public/sw.js']=sw.encode()
n='lib/arm64-v8a/libfolia_xr.so'
lib=z.read(n)
def shader(tag):
 i=lib.index(tag);start=lib.rindex(b'#version',0,i);end=lib.index(b'\0',i)
 return lib[start:end].decode()
old=shader(b'vec4 foregroundMatte')
vs=shader(b'float a=(unit.x-.5)*1.36;')
assert 'uniform vec2 lyricCenter;' in vs
f=once(old,'uniform vec2 viewSize;', 'uniform vec2 viewSize,lyricCenter;')
# For the isolated visual layer the native renderer sets viewSize.x=0;
# lyricCenter.x is nonzero only on the non-control pass. Exclude rows,
# captions and moved controls. Pointer is composed after the guard.
f=once(f,'if(viewSize.x>0.){\nvec2 edge=.5*viewSize-', '''if(viewSize.x>0.||lyricCenter.x>0.&&rowPose.x<=0.&&caption==0){
vec2 edge=(viewSize.x>0.?.5*viewSize:vec2(1280,800))-''')
f=once(f,'smoothstep(.25,3.5,min(edge.x,edge.y))','smoothstep(6.,30.,min(edge.x,edge.y))')
f=once(f,'if(focus.z>focus.x){','if(focus.z>focus.x&&(focus.z-focus.x<2480.||focus.w-focus.y<1520.)){')
for a,b in [('foregroundMatte','fm'),('backingAt','ba'),('halfSize','hs'),('dotAlpha','da'),('offset','os'),('corner','cr'),('bounds','bd'),('pixel','px')]:
 f=re.sub(r'\b'+a+r'\b',b,f)
assert len(f)<=len(old),(len(f),len(old))
changes[n]=once(lib,old.encode(),f.ljust(len(old)).encode())
for section in ['.text','.dynsym','.dynstr']:
 def data(b):return ELFFile(io.BytesIO(b)).get_section_by_name(section).data()
 assert data(changes[n])==data(lib)
for name,body in [('base.frag',old),('town.frag',f),('town.vert',vs)]: (w/name).write_text(body,newline='\n')
code=lambda v:struct.pack('<HBBI',8,0,16,v)
changes['AndroidManifest.xml']=once(z.read('AndroidManifest.xml'),code(610),code(611))
with zipfile.ZipFile(w/'unsigned.apk','w') as out:
 for entry in z.infolist():
  if entry.filename in ['META-INF/FOLIA360.SF','META-INF/FOLIA360.RSA','META-INF/MANIFEST.MF']:continue
  g=copy.copy(entry);g.extra=b''
  out.writestr(g,changes[g.filename] if g.filename in changes else z.read(g.filename))
print('BUILD_PASS',len(f),len(old),sorted(changes))
