from pathlib import Path
import subprocess,shutil,hashlib,sys,zipfile,io
from xml.etree import ElementTree as ET
out=Path('outputs/mods')
base=Path('work/mods')
files=[n.relative_to(base/'before') for n in (base/'before').rglob('*') if n.is_file()]
assert len(files)==7
for name in ['before','after']:
 manifest=[]
 for f in sorted(files):
  manifest.append(hashlib.sha256((base/name/f).read_bytes()).hexdigest()+'  '+f.as_posix())
 (out/(name+'.sha256')).write_text('\n'.join(manifest)+'\n',encoding='utf8',newline='\n')
p=subprocess.run(['git','-c','core.autocrlf=false','diff','--binary','--no-index','--no-prefix','before','after'],cwd=base,capture_output=True)
assert p.returncode==1 and p.stdout.count(b'diff --git ')==7
(out/'Surface.diff').write_bytes(p.stdout)
with zipfile.ZipFile('outputs/gpu/FoliaWall.aar') as z:
 assert not z.testzip()
 ET.fromstring(z.read('AndroidManifest.xml'))
 assert z.read('jni/arm64-v8a/libfoliawall.so')==Path('work/gpu/aar/jni/arm64-v8a/libfoliawall.so').read_bytes()
 with zipfile.ZipFile(io.BytesIO(z.read('classes.jar'))) as c:
  for name in ['Wall','WebPanel']:assert c.read('io/local/foliawall/'+name+'.class')[:4]==bytes.fromhex('cafebabe')
 assert z.read('assets/WallGeometry.js')==Path('outputs/gpu/WallGeometry.js').read_bytes()
print('PACKAGE_PASS diff=7 aar=Wall+WebPanel+Geometry+arm64')
