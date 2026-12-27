from pathlib import Path
from zipfile import ZipFile
from hashlib import sha256
import sys,struct
p=Path(sys.argv[1])
b=p.read_bytes()
v={ '4d734c739b9e54ecab5c3f8bc1fc17e6263081f7e902b493938f65d60cb84620':612,'1f5be254a68dff35cffcdababc0b444286801f92ecbfb01cb6ef7695e80cd3a2':613 }[sha256(b).hexdigest()]
z=ZipFile(p)
assert z.testzip() is None
assert z.read('AndroidManifest.xml').count(struct.pack('<HBBI',8,0,16,v))==1
flags=[b'quietToggleXR' in z.read('classes2.dex'),b'fwSync' in z.read('lib/arm64-v8a/libfolia_xr.so')]
for k,token in [('createMetaphorRuntime',b'uXRText'),('nebbiaPrograms',b'uXRPass'),('createTemperaPixiRuntime',b'suspend(shot.textLayer)'),('VisualizerNebbia',b'xrSky'),('bootstrap',b'panel.xrSpace = 12;')]:
 n=next(n for n in z.namelist() if '/assets/'+k+'-' in n and n.endswith('.js'))
 flags.append(token in z.read(n))
 if v==613:assert sha256(z.read(n)).hexdigest().encode() in z.read('assets/public/sw.js')
assert flags==[v==613]*7
if v==613:
 u=ZipFile('work/quiet/unsigned.apk')
 assert all(u.read(n)==z.read(n) for n in u.namelist())
print('APK_PASS',v,'quiet+visual12='+str(int(flags[0])))
