from pathlib import Path
import zipfile,hashlib,copy,struct,re,subprocess,difflib
p=Path('outputs/layers');w=Path('work/layers')
apk=Path('outputs/Folia360-613-Quiet.apk')
sha=lambda b:hashlib.sha256(b).hexdigest()
assert sha(apk.read_bytes())=='1f5be254a68dff35cffcdababc0b444286801f92ecbfb01cb6ef7695e80cd3a2'
z=zipfile.ZipFile(apk)
changes={}
def once(s,a,b):
 assert s.count(a)==1,(a,s.count(a))
 return s.replace(a,b)
def patch(stem,*pairs):
 n=next(x for x in z.namelist() if x.startswith('assets/public/assets/'+stem+'-') and x.endswith('.js'))
 s=z.read(n).decode()
 for a,b in pairs:s=once(s,a,b)
 subprocess.run(['node','--input-type=module','--check'],input=s.encode(),check=True)
 changes[n]=s.encode()
patch('pixiWebGLContext',('preserveDrawingBuffer:!1','preserveDrawingBuffer:!!a.xrKeepLayer'))
patch('createTemperaPixiRuntime',('useBackBuffer:!0','useBackBuffer:!xrPlayer,xrKeepLayer:xrPlayer,preserveDrawingBuffer:xrPlayer'),('let n=await S(),r={backgroundAlpha:0','let n=await S(),xrPlayer=!!xrParent(t.host,\'[data-testid="player-visual-surface"]\'),r={backgroundAlpha:0'))
patch('VisualizerNebbia',('background:(he||e.background?.transparent)?void 0:`#05070a`','background:(he||e.background?.transparent)?void 0:`var(--xr-nebbia-window,#05070a)`'))
patch('bootstrap',('panel.xrSpace = 12;','panel.xrSpace = 13;'),('[data-folia-xr-pass]:has(> [data-xr-sky]) > [data-visualizer-background]', '''[data-folia-xr-pass]:has(> [data-xr-sky]) {--xr-nebbia-window:transparent}
        [data-folia-xr-pass]:has(> [data-xr-sky]) > [data-visualizer-background]'''))
sw=z.read('assets/public/sw.js').decode()
for n,b in changes.items():
 sw,k=re.subn(r'(url:"'+re.escape(n[14:])+r'",revision:)(null|"[^"]+")',lambda m:m[1]+'"'+sha(b)+'"',sw)
 assert k==1,n
changes['assets/public/sw.js']=sw.encode()
code=lambda v:struct.pack('<HBBI',8,0,16,v)
changes['AndroidManifest.xml']=once(z.read('AndroidManifest.xml'),code(613),code(614))
changes['classes2.dex']=(w/'classes2.dex').read_bytes()
with zipfile.ZipFile(w/'unsigned.apk','w') as target:
 for f in z.infolist():
  if f.filename in ['META-INF/FOLIA360.SF','META-INF/FOLIA360.RSA','META-INF/MANIFEST.MF']:continue
  g=copy.copy(f);g.extra=b''
  target.writestr(g,changes[f.filename] if f.filename in changes else z.read(f.filename))
for n in ('libfoliawall.so','libfolia_xr.so','libopenxr_loader.so'):
 (w/n).write_bytes(z.read('lib/arm64-v8a/'+n))
print('BUILD_PASS',len(changes))
