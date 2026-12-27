import sys,struct,zipfile,io,hashlib,copy,subprocess,re
from pathlib import Path
from elftools.elf.elffile import ELFFile
p=Path('outputs/loop')
w=Path('work/loop')
def sha(b):return hashlib.sha256(b).hexdigest()
def api(b):
 def u(i):return struct.unpack_from('<I',b,i)[0]
 def leb(i):
  a=shift=0
  while True:
   v=b[i];i+=1;a|=(v&127)<<shift
   if v<128:return a,i
   shift+=7
 def string(i):
  _,a=leb(u(u(60)+i*4));return b[a:b.index(0,a)].decode(errors='replace')
 def typ(i):return string(u(u(68)+i*4))
 def method(i):
  c,k,s=struct.unpack_from('<HHI',b,u(92)+8*i)
  h=u(76)+k*12;l=u(h+8)
  params=''.join(typ(j) for j in struct.unpack_from('<%dH'%u(l),b,l+4)) if l else ''
  return string(s),'('+params+')'+typ(u(h+4))
 native={};callbacks={};classes=set()
 for j in range(u(96)):
  i=u(100)+32*j;name=typ(u(i));classes.add(name)
  if name!='Ltop/izuna/foliamajor/XRActivity;':continue
  assert typ(u(i+8))=='Ltop/izuna/foliamajor/MainActivity;'
  pos=u(i+24);lengths=[]
  for _ in range(4):
   n,pos=leb(pos);lengths.append(n)
  for _ in range(2*sum(lengths[:2])):_,pos=leb(pos)
  for n in lengths[2:]:
   idx=0
   for _ in range(n):
    delta,pos=leb(pos);flags,pos=leb(pos);off,pos=leb(pos)
    idx+=delta;key,sig=method(idx)
    if flags&256:
     assert off==0 and not flags&8
     native[key]=sig
    elif key.endswith('XR') or key in ('onXRInput','onXRPlayback'):callbacks[key]=sig
 return native,callbacks,classes
old=Path('work/bridge-build/baseline.dex').read_bytes()
assert sha(old)=='310f0762eab35636d51f313b6bdc0f029574488ae6eb794f3f0827b772096c4d'
n,c,_=api(old)
assert len(n)==12
for dex in [Path('outputs/bridge/classes2.dex'),p/'classes2.dex']:
 nn,cc,classes=api(dex.read_bytes())
 assert n==nn and c.items()<=cc.items()
 assert all(not x.endswith(('MainActivity;','StereoTest;','BridgeTest;')) for x in classes)
assert {'wallFrameXR':'(FFF)I','wallDrawXR':'([F)V','wallInputXR':'(IFFFFFFF)Z','wallCloseXR':'()V'}.items()<=cc.items()
with zipfile.ZipFile('work/mods/integrated-unsigned.apk') as z:
 so=z.read('lib/arm64-v8a/libfolia_xr.so')
 symbols={x.name for x in ELFFile(io.BytesIO(so)).get_section_by_name('.dynsym').iter_symbols()}
 assert all('Java_top_izuna_foliamajor_XRActivity_'+k in symbols for k in n)
 assert z.read('classes2.dex')==old
 prefix='assets/public/'
 boot=prefix+'assets/bootstrap-B7n1Qbe7.js'
 sw=prefix+'sw.js'
 js=z.read(boot).decode()
 marker='html[data-folia-xr-360] :is(body,#root'
 assert js.count(marker)==1
 css=('html[data-folia-xr-360=ui] .bravais-wall-hint{align-items:flex-end!important;padding-bottom:8px!important}'
      'html[data-folia-xr-360=ui] .bravais-wall-hint-text{translate:-32px 0!important}'
      'html[data-folia-xr-360=ui]:has(.lattice-tools-panel) .bravais-wall-hint{visibility:hidden!important}')
 js=js.replace(marker,css+marker)
 geom=Path('outputs/gpu/WallGeometry.js').read_text()
 # Quantize shared boundaries symmetrically so adjacent UI columns share
 # one edge, without overlapping the next card by a texel.
 for op in ['floor','ceil']:geom=geom.replace('Math.'+op+'(', 'Math.round(')
 for edge,bound,fn in [('left','0','max'),('top','0','max'),('right','width','min'),('bottom','height','min')]:
  token='Math.round(b.'+edge+('*sx)' if edge in ('left','right') else '*sy)')
  assert geom.count(token)==1
  geom=geom.replace(token,'Math.'+fn+'('+bound+','+token+')')
 page=(p/'Page.js').read_text().replace('GEOMETRY',geom)
 anchor='function syncFoliaXRAtlas('
 call='panel.xrSource = ready ? mode : 0;'
 assert js.count(anchor)==1 and js.count(call)==1
 js=js.replace(anchor,page+'\n'+anchor).replace(call,call+'\n                const ring=foliaWallRecords(panel,immersive);if(ring)panel.xrWall=ring;')
 subprocess.run(['node','--input-type=module','--check'],input=js.encode(),check=True)
 worker,count=re.subn(r'(url:"assets/bootstrap-B7n1Qbe7.js",revision:)"[a-f0-9]+"',lambda m:m[1]+'"'+sha(js.encode())+'"',z.read(sw).decode())
 assert count==1
 updates={'lib/arm64-v8a/libfolia_xr.so':(w/'libfolia_xr.so').read_bytes(),boot:js.encode(),sw:worker.encode(),'classes2.dex':(p/'classes2.dex').read_bytes()}
 dest=w/'stereo-unsigned.apk'
 with zipfile.ZipFile(dest,'w') as out:
  for f in z.infolist():out.writestr(copy.copy(f),updates[f.filename] if f.filename in updates else z.read(f.filename))
  out.writestr('lib/arm64-v8a/libfoliawall.so',(p/'libfoliawall.so').read_bytes(),compress_type=zipfile.ZIP_STORED)
with zipfile.ZipFile(dest) as out:
 assert not out.testzip()
 wall=ELFFile(io.BytesIO(out.read('lib/arm64-v8a/libfoliawall.so')))
 assert {x.name for x in wall.get_section_by_name('.dynsym').iter_symbols() if x.name.startswith('foliaWall') and x.name!='foliaWallLocated'}=={'foliaWallBind','foliaWallFrame','foliaWallEye','foliaWallPointer','foliaWallClose'}
 assert sha(out.read(boot)).encode() in out.read(sw)
 assert out.read('lib/arm64-v8a/libfolia_xr.so')==(w/'libfolia_xr.so').read_bytes()
 engine=ELFFile(io.BytesIO(out.read('lib/arm64-v8a/libfolia_xr.so')))
 names={'fwAction','fwSpace','fwContext','fwViews','fwPanel','fwEnd'}
 assert names<={s.name for s in engine.get_section_by_name('.dynsym').iter_symbols() if s.entry.st_shndx=='SHN_UNDEF'}
 assert names<={s.name for s in wall.get_section_by_name('.dynsym').iter_symbols() if s.entry.st_shndx!='SHN_UNDEF'}
 assert 'libopenxr_loader.so' in [t.needed for t in wall.get_section_by_name('.dynamic').iter_tags('DT_NEEDED')]
 assert not any('fixture' in x.lower() for x in out.namelist())
 assert api(out.read('classes2.dex'))[0]==n
(p/'JNI.txt').write_text('\n'.join(k+v for k,v in sorted({**nn,**cc}.items()))+'\n')
print('JNI_PASS native=12 callbacks='+str(len(c))+' wall=4 testClasses=0')
print('STAGING_PASS bootstrap=1 sw=1 dex=1 libfoliawall=1 graphicsImports=6 sha256='+sha(dest.read_bytes()))
