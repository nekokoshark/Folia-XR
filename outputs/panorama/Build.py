from pathlib import Path
import zipfile,hashlib,copy,struct,subprocess,re,sys
p=Path(__file__).resolve().parent
w=Path('work/mod610')
w.mkdir(exist_ok=True,parents=True)
def sha(b):return hashlib.sha256(b).hexdigest()
def once(t,a,b):
 assert t.count(a)==1,(a,t.count(a))
 return t.replace(a,b,1)
base=Path(sys.argv[1]) if len(sys.argv)>1 else Path('work/takeover609/Folia360-609-Panorama.apk')
assert sha(base.read_bytes())=='5d874d26115796d515507a308150797f2404358c9e11b009748fd645c5de39b5'
z=zipfile.ZipFile(base)
prefix='assets/public/assets/'
def asset(stem):return next(n for n in z.namelist() if n.startswith(prefix+stem+'-') and n.endswith('.js'))
host=(p.parent/'mods/SurfaceHost.js').read_text()
helper=(p/'Scene.js').read_text()
changes={}
def add(n,t):
 subprocess.run(['node','--input-type=module','--check'],input=t.encode(),check=True)
 changes[n]=t.encode()
for kind in ('Hanabi','Tempera','Sonnet'):
 n=asset('create'+kind+'PixiRuntime')
 t=z.read(n).decode()
 if kind=='Sonnet':
  assert t.startswith(host) and 'function xrSplitLayers(' in t
  t=t[t.index('import{'):]
  a=t.index('this.xrClose=xrSplitLayers(')
  t=t[:a]+t[t.index('this.app.canvas.style.cssText=',a):]
 else:
  t=once(t,'this.app.stop(),this.app.ticker.remove(this.renderFrame)','this.xrClose?.(),this.app.stop(),this.app.ticker.remove(this.renderFrame)')
 if kind=='Hanabi':
  t=once(t,'return{view:b,timeline:y,events:R.map','''return{view:b,timeline:y,xrPartition(back,front){
   back.push(O?.back,O?.front,N?.back,N?.front);
   for(const part of R){
    back.push(part.fireworksHolder,part.ornBack,part.ornFront,part.collageBack,part.collageFront);
    front.push(part.mid,part.text?.blocks,part.text?.glyphs);
   }
  },events:R.map''')
 t=once(t,'this.options.host.appendChild(this.app.canvas),','this.options.host.appendChild(this.app.canvas),this.xrClose=xrInstallScene(this,"'+kind+'"),')
 assert t.count('this.xrClose?.()')==1
 add(n,host+helper+t)
n=asset('VisualizerFume')
t=z.read(n).decode()
t=once(t,'let{lines:p,viewport:m,backgroundScene:h','const xrScene=xrFume(d);let{lines:p,viewport:m,backgroundScene:h')
t=once(t,'objectOpacityMultiplier:S*2}),f.restore()),r||','objectOpacityMultiplier:S*2}),f.restore(),xrScene?.split(f)),r||')
t=once(t,'strength:.72}}),f.restore()}f.save()', 'strength:.72}}),f.restore(),xrScene?.split(f)}f.save()')
t=once(t,'return R(),()=>{window.cancelAnimationFrame(I),L=null}', 'return R(),()=>{xrScene?.close(),window.cancelAnimationFrame(I),L=null}')
add(n,host+(p/'Fume.js').read_text()+t)
n=asset('FoliumMountHost')
t=z.read(n).decode()
t=once(t,'const views=new WeakMap();','''const views=new WeakMap();
 let legacy=null,explicit=false;
 queueMicrotask(()=>{
  if(!explicit&&el.isConnected&&el.closest?.('[data-visualizer-style^="mod:"]')){
   legacy=xrLegacyBackground(el,ctx);
   ctx.onDispose(legacy);
  }
 });''')
t=once(t,'const sky=surface.mountPanorama(el);','explicit=true;legacy?.();const sky=surface.mountPanorama(el);')
add(n,(p/'Legacy.js').read_text()+t)
sw=z.read('assets/public/sw.js').decode()
for n,b in changes.items():
 pattern=r'(url:"'+re.escape(n[len('assets/public/'):])+r'",revision:)(null|"[^"]+")'
 sw,count=re.subn(pattern,lambda m:m[1]+'"'+sha(b)+'"',sw)
 assert count==1
changes['assets/public/sw.js']=sw.encode()
code=lambda v:struct.pack('<HBBI',8,0,16,v)
changes['AndroidManifest.xml']=once(z.read('AndroidManifest.xml'),code(609),code(610))
out=w/'unsigned.apk'
skip={'META-INF/FOLIA360.SF','META-INF/FOLIA360.RSA','META-INF/MANIFEST.MF'}
with zipfile.ZipFile(out,'w') as target:
 for item in z.infolist():
  if item.filename in skip:continue
  g=copy.copy(item);g.extra=b''
  target.writestr(g,changes[g.filename] if g.filename in changes else z.read(g.filename))
with zipfile.ZipFile(out) as check:
 assert not check.testzip()
 assert {n for n in check.namelist() if check.read(n)!=z.read(n)}==set(changes)
 assert b'foliaWallRecords' not in check.read(asset('bootstrap'))
 print('BUILD_PASS',sorted(changes),sha(out.read_bytes()))
