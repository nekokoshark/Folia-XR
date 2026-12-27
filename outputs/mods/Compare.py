from pathlib import Path
import zipfile,hashlib,sys
source=Path(sys.argv[1])
with zipfile.ZipFile(source/'Folia360-v0.29-preview.apk') as z,zipfile.ZipFile('work/mods/integrated-unsigned.apk') as new:
 for p in (source.parent/'FoliaXR-LyricsSymbols-20261225').glob('CANDIDATE-*.js'):
  name='assets/public/assets/'+p.name.removeprefix('CANDIDATE-')
  assert z.read(name)==new.read(name)==p.read_bytes()
 names=[n for n in z.namelist() if n.startswith('assets/public/') and z.read(n)!=new.read(n)]
 assert len(names)==7
 for name in names:
  for sourceZip,folder in [(z,'before'),(new,'after')]:
   out=Path('work/mods')/folder/name
   out.parent.mkdir(parents=True,exist_ok=True)
   out.write_bytes(sourceZip.read(name))
 print('WEB_DIFF_PASS changes=6+sw symbolAssets=unchanged')
