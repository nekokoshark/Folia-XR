from pathlib import Path
import difflib
p=Path(__file__).resolve().parent
def swap(a,b):
 global s
 assert s.count(a)==1,a
 s=s.replace(a,b)
def write(name):
 (p/name).write_text(s,encoding='utf8',newline='\n')
src=p.parent/'xr'
s=orig=(src/'XRActivity.java').read_text(encoding='utf8')
swap('    private final WallLink wallLink', '''    private boolean linkedWall;
    private boolean ringInput;
    private final WallLink wallLink''')
swap('            System.loadLibrary("folia_xr");','''            System.loadLibrary("foliawall");
            System.loadLibrary("folia_xr");
            linkedWall=true;''')
swap('            result = runSession(j);','''            boolean opened=linkedWall&&FramePort.start(this);
            try {
                result = runSession(j);
            } finally {
                if(opened)FramePort.stop();
            }''')
swap('        int n=wallLink.prepare(yaw,halfFov,offset);','''        int n=-1;
        try {
            if(halfFov>0)n=wallLink.prepare(yaw,halfFov,offset);
        }catch(IllegalArgumentException|IllegalStateException err){
            Log.w(TAG,"Wall frame rejected",err);
        }
        ringInput=n>=0;''')
swap('    private void onXRInput(int i, float f, float f2, float f3) {','''    private void onXRInput(int i, float f, float f2, float f3) {
        if(ringInput&&(i==0||i==1||i==2||i==3||i==8))return;
        sendInput(i,f,f2,f3);
    }

    private void sendInput(int i, float f, float f2, float f3) {''')
s=s.replace('onXRInput(3,0,0,0);','sendInput(3,0,0,0);')
swap('        onXRInput(action,p[1],p[2],scroll);','        if(action>=0)sendInput(action,p[1],p[2],scroll);')
swap('    private void wallCloseXR(){wallLink.close();}', '''    private void wallCloseXR(){
        if(wallLink.held()>=0)sendInput(3,0,0,0);
        ringInput=false;
        wallLink.close();
    }''')
write('XRActivity.java')
writeDiff=''.join(difflib.unified_diff(orig.splitlines(True),s.splitlines(True),'a/XRActivity.java','b/XRActivity.java'))
(p/'Loop.diff').write_text(writeDiff,encoding='utf8',newline='\n')
s=(src/'WallView.h').read_text()
swap('        if(!matrix||!views.locate(eyes))return -1;', '''        if(!matrix)return -1;
        if(!views.locate(eyes)){
            env->CallIntMethod(activity,frame,0.f,0.f,0.f);
            return -1;
        }''')
write('WallView.h')
s=(src/'WallApi.cpp').read_text()
write('WallApi.cpp')
s=(p.parent/'gpu/WallGL.h').read_text()
swap('constexpr auto oesFS=', '''constexpr auto cardFS=R"(#version 300 es
precision highp float;
uniform highp sampler2D src;
uniform vec4 mark;
in highp vec2 uv;
out vec4 frag;
void main(){
 frag=texture(src,uv);
 if(mark.z>0.){
  float d=length((uv-mark.xy)*vec2(textureSize(src,0)));
  float a=1.-smoothstep(8.,10.,d);
  vec3 ink=mix(vec3(1.),vec3(.10,.15,.22),smoothstep(5.,6.,d));
  frag=mix(frag,vec4(ink,1.),a);
 }
})";
constexpr auto oesFS=''')
swap('card=link(cardVS,rgbaFS)','card=link(cardVS,cardFS)')
swap('GLint transform,crop,vp,centre,dx,dy;', 'GLint transform,crop,vp,centre,dx,dy,mark;\n std::optional<Hit> hover;')
swap('dx=glGetUniformLocation(card,"dx");','mark=glGetUniformLocation(card,"mark");dx=glGetUniformLocation(card,"dx");')
swap(' void draw(const Page&', ' void cursor(std::optional<Hit> h){hover=h;}\n void draw(const Page&')
swap('     vec(centre,c.centre);','''     if(hover&&hover->id==c.id)
       glUniform4f(mark,float((hover->x-c.source.x)/c.source.w),float((hover->y-c.source.y)/c.source.h),1.f,0.f);
     else glUniform4f(mark,0,0,0,0);
     vec(centre,c.centre);''')
write('WallGL.h')
s=(p.parent/'gpu/WallJNI.cpp').read_text()
swap(' auto& s=current();s.valid=false;', ' auto& s=current();s.valid=false;s.gl.cursor({});')
swap(' if(!h)return false;', ' s.gl.cursor(h);\n if(!h)return false;')
write('WallJNI.cpp')

s=(src/'WallLink.java').read_text()
swap('records[i]<1 || records[i]>16777215','records[i]==0 || records[i]<-16777215 || records[i]>16777215')
write('WallLink.java')
s=(p/'WallJNI.cpp').read_text()
swap('#include "WallGL.h"', '#include "WallGL.h"\n#include "Seam.h"')
swap('auto p=layout(cards,0,nav);','auto p=nav.key<0?seamLayout(cards,nav):layout(cards,0,nav);')
write('WallJNI.cpp')
