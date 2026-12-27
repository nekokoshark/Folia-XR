from pathlib import Path
import sys,json,subprocess,zipfile,hashlib,shutil
p=Path(sys.argv[1])
work=Path('work/native-check').resolve()
(work/'original').mkdir(parents=True,exist_ok=True)
for rel in ['original.apk','original/bootstrap-B7n1Qbe7.js']:
 shutil.copyfile(p/rel,work/rel)
for path,name in [('passthrough-v2','BuildPassthrough.py'),('follow-controls-v2','BuildFollowControls.py')]:
 folder=work/path
 folder.mkdir(exist_ok=True)
 code=(p/path/name).read_text(encoding='utf8')
 assert code.count(str(p))==1
 (folder/name).write_text(code.replace(str(p),str(work)),encoding='utf8')
 run=subprocess.run([sys.executable,str(folder/name)],stdout=subprocess.PIPE,check=True)
 (folder/'run.log').write_bytes(run.stdout)
 report=json.loads((folder/'TestReport.json').read_text())
 assert (folder/'libfolia_xr.so').read_bytes()==(p/path/'libfolia_xr.so').read_bytes()
 print(path,'PASS',report.get('unicorn_tests',len(report.get('results',[]))),'reproducible',flush=True)
with zipfile.ZipFile('work/mods/integrated-unsigned.apk') as z:
 native=z.read('lib/arm64-v8a/libfolia_xr.so')
 assert hashlib.sha256(native).hexdigest()=='6f245cc334305c28dcc500bd333e761672c2fb0ca9a8cdde6e127b2da972c018'
 assert native[0x27870:0x6fe88+report['code_bytes']]==(folder/'libfolia_xr.so').read_bytes()[0x27870:0x6fe88+report['code_bytes']]
 print('FOLLOW_AND_PASS_EXECUTABLE_MATCH')
