import subprocess
def web(z,changes,p,sha,once):
 prefix='assets/public/assets/'
 host=Path('outputs/mods/SurfaceHost.js').read_text(encoding='utf8')
 def asset(stem):
  return next(n for n in z.namelist() if n.startswith(prefix+stem+'-') and n.endswith('.js'))
 def read(stem):return z.read(asset(stem)).decode()
 def put(stem,s):
  subprocess.run(['node','--input-type=module','--check'],input=s.encode(),check=True)
  changes[asset(stem)]=s.encode()
 def replace(a,b):
  nonlocal t
  t=once(t,a,b)
 t=read('createMetaphorRuntime')
 replace('alpha:e.seeThrough','alpha:e.seeThrough||!!xrParent(e.host,\'[data-testid="player-visual-surface"]\')')
 replace('e.host.appendChild(t);','e.host.appendChild(t);if(xrParent(t,\'[data-testid="player-visual-surface"]\'))this.xrSky=xrPanorama(t);')
 replace('this.renderer.dispose()', 'this.xrSky?.close(),this.renderer.dispose()')
 replace('uniform float uSeeThrough;', 'uniform float uSeeThrough; uniform float uXRText;')
 replace('uSeeThrough:{value:+!!e.seeThrough}', 'uXRText:{value:0},uSeeThrough:{value:+!!e.seeThrough}')
 replace('gl_FragColor = vec4(clamp(color,', '''if(uXRText>0.5) alpha=max(max(ink,accent),max(dots,mark))*smoothstep(0.0,0.09,max(field.r,max(field.g,field.b)));
    gl_FragColor = vec4(clamp(color,''')
 i=t.index('this.renderer.setRenderTarget(this.fieldTarget),this.renderer.setClearColor')
 j=t.index('}};export',i)
 t=t[:i]+'''(()=>{const paint=()=>{'''+t[i:j]+'''};
 const sky=this.xrSky,glyph=d.mesh;
 if(!sky?.active)return paint();
 const visible=glyph?.visible;
 try{
   if(glyph)glyph.visible=false;
   paint();
   if(glyph)glyph.visible=visible;
   if(!sky.present(this.renderer.domElement))return paint();
   this.shapeGeometry.instanceCount=0;
   x.uXRText.value=1;
   x.uFlood.value=0;
   paint();
 }finally{
   if(glyph)glyph.visible=visible;
   x.uXRText.value=0;
   this.shapeGeometry.instanceCount=b;
 }
 })()'''+t[j:]
 put('createMetaphorRuntime',host+t)
 t=read('nebbiaPrograms')
 replace('uniform sampler2D uMask, uDrop, uField;', 'uniform int uXRPass; uniform sampler2D uMask, uDrop, uField;')
 replace('float th = 0.3 + (fine','if(uXRPass==1)m=0.0;\n  float th = 0.3 + (fine')
 replace('float clear = smoothstep(th - 0.05 - 0.12 * melt, th + 0.06 + 0.06 * melt, m);','''float clear = smoothstep(th - 0.05 - 0.12 * melt, th + 0.06 + 0.06 * melt, m);
  if(uXRPass==2){
    float edge=4.0*clear*(1.0-clear);
    vec3 frost=mix(vec3(0.96,0.98,1.0),vec3(0.09,0.16,0.23),edge);
    outColor=vec4(frost*clear,clear);
    return;
  }''')
 put('nebbiaPrograms',t)
 t=read('VisualizerNebbia')
 replace('alpha:t,preserveDrawingBuffer:!1','alpha:t||!!xrParent(e,\'[data-testid="player-visual-surface"]\'),preserveDrawingBuffer:!1')
 replace('this.U=et(e,t,Ze),','this.U=et(e,t,Ze),this.xrPass=e.getUniformLocation(t,"uXRPass"),')
 replace('e.host.appendChild(this.canvas);try','e.host.appendChild(this.canvas);if(xrParent(this.canvas,\'[data-testid="player-visual-surface"]\'))this.xrSky=xrPanorama(this.canvas);try')
 replace('this.gl.destroy(),this.canvas.remove()', 'this.xrSky?.close(),this.gl.destroy(),this.canvas.remove()')
 replace('o.drawArrays(o.TRIANGLE_STRIP,0,4),o.bindVertexArray(null)}setFlakeAtlas','''(()=>{
  const draw=()=>o.drawArrays(o.TRIANGLE_STRIP,0,4);
  if(!this.xrSky?.active||this.seeThrough||this.xrPass==null)return draw();
  try{
   o.uniform1i(this.xrPass,1);draw();
   o.uniform1i(this.xrPass,this.xrSky.present(this.canvas)?2:0);
   draw();
  }finally{o.uniform1i(this.xrPass,0)}
 })(),o.bindVertexArray(null)}setFlakeAtlas''')
 replace('this.gl.render(this.mask.ctx','this.gl.xrSky=this.xrSky,this.gl.render(this.mask.ctx')
 put('VisualizerNebbia',host+t)
 t=read('createTemperaPixiRuntime')
 replace('Yr=(e,t,n,r)=>u(e,t,a(n.textureResolution,r))','''Yr=(e,t,n,r,host)=>{
 const normal=u(e,t,a(n.textureResolution,r));
 if(!xrParent(host,'[data-testid="player-visual-surface"]'))return normal;
 return Math.max(normal,Math.min(2,2560/e,1600/t));
}''')
 replace('Yr(o,s,t.tuning,t.renderScale)','Yr(o,s,t.tuning,t.renderScale,t.host)')
 replace('e,this.options.renderScale)}resizeToHost','e,this.options.renderScale,this.options.host)}resizeToHost')
 replace('   hide(back);','''   hide(back);
   if(kind==='Tempera'){
     // Difference filters require an opaque backdrop, which now lives on the sphere.
     const saved=[];
     const suspend=node=>{if(node?.filters?.length){saved.push([node,node.filters]);node.filters=null;}};
     try{
       runtime.sceneCache.forEach(scene=>{
         suspend(scene.container);
         for(const shot of scene.shots)suspend(shot.textLayer);
       });
       return original.apply(this,args);
     }finally{for(const [node,filters] of saved)node.filters=filters;}
   }''')
 replace('fn=(e,t)=>e.postProcessTextureCompression?pn(t):`inherit`','fn=(e,t)=>!document.getElementById("folia-xr-atlas")&&e.postProcessTextureCompression?pn(t):`inherit`')
 replace('mn=(e,t)=>(e.postProcessTextureCompression?pn(t):t)*.5','mn=(e,t)=>document.getElementById("folia-xr-atlas")?t:(e.postProcessTextureCompression?pn(t):t)*.5')
 put('createTemperaPixiRuntime',t)
 put('bootstrap',once(read('bootstrap'),'panel.xrSpace = 11;', 'panel.xrSpace = 12;'))
 sw=z.read('assets/public/sw.js').decode()
 for n,b in changes.items():
  if not n.endswith('.js'):continue
  sw,k=re.subn(r'(url:"'+re.escape(n[14:])+r'",revision:)(null|"[^"]+")',lambda m:m[1]+'"'+sha(b)+'"',sw)
  assert k==1,n
 changes['assets/public/sw.js']=sw.encode()
from pathlib import Path
import re
