from pathlib import Path
import difflib,sys
here=Path(__file__).resolve().parent
src=here.parent/'bridge/src/XRActivity.java'
s=orig=src.read_text(encoding='utf8')
def replace(a,b):
 global s
 assert s.count(a)==1,a
 s=s.replace(a,b)
replace('    private boolean initTextureXR(int i, int i2) {','''    private final WallLink wallLink = new WallLink();

    private int wallFrameXR(float yaw,float halfFov,float offset) {
        int n=wallLink.prepare(yaw,halfFov,offset);
        if(n<0&&wallLink.held()>=0){
            onXRInput(3,0,0,0);
            wallLink.unlock();
        }
        return n;
    }
    private void wallDrawXR(float[] matrix) {wallLink.draw(matrix);}
    private boolean wallInputXR(int action,float ox,float oy,float oz,float dx,float dy,float dz,float scroll) {
        int before=wallLink.held();
        float[] p=wallLink.point(action,ox,oy,oz,dx,dy,dz);
        if(p==null){
            if(before>=0&&(action==1||action==3))onXRInput(3,0,0,0);
            return false;
        }
        onXRInput(action,p[1],p[2],scroll);
        return true;
    }
    private void wallCloseXR(){wallLink.close();}

    private boolean initTextureXR(int i, int i2) {
        wallLink.init(i,i2);''')
replace('            surfaceTexture.getTransformMatrix(fArr);','''            surfaceTexture.getTransformMatrix(fArr);
            wallLink.latch(z,fArr);''')
replace('        int iSubmitXR = submitXR(','''        wallLink.publish(this.state,this.stage.direct&&!this.split,this.capture.width,i);
        int iSubmitXR = submitXR(''')

(here/'XRActivity.java').write_text(s,encoding='utf8',newline='\n')
(here/'XRActivity.diff').write_text(''.join(difflib.unified_diff(orig.splitlines(True),s.splitlines(True),'a/XRActivity.java','b/XRActivity.java')),encoding='utf8',newline='\n')
