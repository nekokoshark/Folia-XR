from pathlib import Path
import sys,difflib,re,hashlib
orig=Path(sys.argv[1])/'decompiled-java/sources/top/izuna/foliamajor'
P=Path(__file__).resolve().parent
diff=''
def swap(s,a,b,new):
 i=s.index(a);j=s.index(b,i)
 return s[:i]+new+s[j:]
for path in sorted(orig.glob('*.java')):
 original=path.read_text(encoding='utf8')
 s=original.replace('this.f$0.m2lambda','AnonymousClass2.this.m2lambda').replace('this.f$0.',path.stem+'.this.').replace('R.style.Theme.Material.NoActionBar.Fullscreen','R.style.Theme_Material_NoActionBar_Fullscreen')
 s=re.sub(r'/\* JADX INFO: loaded from: .*? \*/','// Recovered from Folia XR classes2.dex, AGPL-3.0-only',s)
 if path.stem=='XRActivity':
  s=swap(s,'            if (surfaceTexture == null) {','        } catch (RuntimeException unused) {','''            if (surfaceTexture == null) return false;
            surfaceTexture.updateTexImage();
            surfaceTexture.getTransformMatrix(fArr);
            return true;
''')
  s=swap(s,'        Semaphore semaphore = sessionLock;', '    public void onCreate(Bundle bundle)', '''        // DEX 006e68: normal and exceptional exits are mutually exclusive.
        sessionLock.acquireUninterruptibly();
        int result = -1;
        try {
            result = runSession(j);
        } finally {
            sessionLock.release();
            final int status = result;
            this.ui.post(new Runnable() {
                @Override public void run() {
                    XRActivity.this.m10lambda$startSession$2$topizunafoliamajorXRActivity(j, status);
                }
            });
        }
    }

''')
 (P/'src'/path.name).write_text(s,encoding='utf8',newline='\n')
 diff+=''.join(difflib.unified_diff(original.splitlines(True),s.splitlines(True),'a/'+path.name,'b/'+path.name))
assert len(list(orig.glob('*.java')))==10
(P/'Bridge.diff').write_text(diff,encoding='utf8',newline='\n')
