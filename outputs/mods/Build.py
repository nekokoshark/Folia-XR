import copy,pathlib,zipfile,re,hashlib,subprocess,json,sys
P=pathlib.Path(__file__).resolve().parent
root=pathlib.Path(sys.argv[1])
out=pathlib.Path('work/mods')
out.mkdir(parents=True,exist_ok=True)
def sha(data):return hashlib.sha256(data).hexdigest()
def once(text,a,b):
 if text.count(a)!=1:raise ValueError(a)
 return text.replace(a,b,1)
base=root/'native-v6/combined-follow-stage-unsigned.apk'
assert sha(base.read_bytes())=='805304e216c6f3120e8802de87942310734cd33636814324f67b26d93f2203e1'
z=zipfile.ZipFile(base)
prefix='assets/public/assets/'
def text(name):return z.read(prefix+name).decode()
host=(P/'SurfaceHost.js').read_text(encoding='utf8')
split=(P/'SplitPixi.js').read_text(encoding='utf8')
def candidate(path,expected):
 data=(root/path).read_bytes()
 assert sha(data)==expected
 return data.decode()
stage='stageLayerView-BwqbLfJh.js'
pixi='createLumierePixiRuntime-C5g9r8aK.js'
boot='bootstrap-B7n1Qbe7.js'
visual='visualizerRender-C1EKNlgf.js'
context='stageContext-Bymt3wpu.js'
s=candidate('mod-surface-adapter-v1/'+stage,'0ff40ce2791c88635b7e8525853ef4db3caac71ac53e07b7fcaafd606fd448fc')
l=candidate('lumiere-background-v2/'+pixi,'3dbf49df50afd36fa35956343f531a91be821c2d09fc525f0d314d4efe008161')
# Keep the original cue curves. The native flare-cut uses alpha/scale/blur, not a white clear.
(out/'upstream-test.mjs').write_text(l,encoding='utf8')
subprocess.run(['node',str(root/'lumiere-background-v2/TestLumiere.cjs'),str(out/'upstream-test.mjs')],check=True)
l=once(l,'xr&&kind===`flare-cut`?`focus-pull`:kind','kind')
l=once(l,"!document.getElementById('folia-xr-alpha')","!root.hasAttribute('data-folia-xr-player-clear')")
l=once(l,'this.options.host.appendChild(this.app.canvas),','this.options.host.appendChild(this.app.canvas),xrSplitPixi(this),')
l=once(l,'this.app.stop(),this.app.ticker.remove(this.renderFrame)','this.xrClose?.(),this.app.stop(),this.app.ticker.remove(this.renderFrame)')
v=once(text(visual),'let a=!!r.background?.transparent,','let xr=(0,d.useSyncExternalStore)(xrListen,xrFlag,()=>false),a=!!r.background?.transparent||xr,')
c=once(text(context),'getSurface:()=>t.current.surface','getSurface:()=>xrSurface(t.current.surface)')
b=candidate('lumiere-background-v2/combined-bootstrap.mjs','46327349036b58fe27080b3933550be738616b2212e93d05942f98633d6b5681')
b=once(b,'syncFoliaXRBackground(!!mode || clear || passthrough);','document.documentElement.toggleAttribute("data-folia-xr-player-clear",!!(clear||passthrough));syncFoliaXRBackground(!!mode || clear || passthrough);')
b=once(b,'        /* Lumiere base field' , '''        html[data-folia-xr-passthrough] [data-xr-sky] {display:none!important}
        [data-folia-xr-pass]:has(> [data-xr-sky]) > [data-visualizer-background] {visibility:hidden!important}
        /* Lumiere base field''')
mount='FoliumMountHost-DB2nlHoC.js'
# Bind each sky to the lifecycle of its actual mod mount, including shadow roots.
mountBody=(P/'Mount.js').read_text(encoding='utf8')+once(text(mount),'let e=i(l,f.ctx);','let e=i(l,xrBind(l,f.ctx));')
updates={pixi:host+split+l,stage:s,visual:host[:host.index('function xrParent')]+v,context:host+c,boot:b,mount:mountBody}
sw=z.read('assets/public/sw.js').decode()
data={}
for name,body in updates.items():
 data[prefix+name]=body.encode()
 (out/name).write_bytes(body.encode())
 subprocess.run(['node','--input-type=module','--check'],input=body.encode(),check=True)
 sw,n=re.subn(r'(url:"assets/'+re.escape(name)+r'",revision:)(null|"[^"]*")',lambda m:m[1]+'"'+sha(body.encode())+'"',sw)
 assert n==1,name
data['assets/public/sw.js']=sw.encode()
for test,asset in [('mod-surface-adapter-v1/TestModSurface.cjs',stage)]:
 subprocess.run(['node',str(root/test),str(out/asset)],check=True)
dest=out/'integrated-unsigned.apk'
with zipfile.ZipFile(dest,'w') as w:
 for f in z.infolist():
  w.writestr(copy.copy(f),data[f.filename] if f.filename in data else z.read(f.filename))
with zipfile.ZipFile(dest) as w:
 assert w.testzip() is None
 for name in updates:
  assert 'url:"assets/'+name+'",revision:"'+sha(w.read(prefix+name))+'"' in w.read('assets/public/sw.js').decode()
 assert w.read('lib/arm64-v8a/libfolia_xr.so')==z.read('lib/arm64-v8a/libfolia_xr.so')
print('INTEGRATED_PASS assets=6 sw=6 followNative=unchanged unsigned='+sha(dest.read_bytes()))
