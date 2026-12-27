// The orthographic town is a single Three.js scene. Its signs, shadows,
// reflections, weather and post effects must move together. Capture in the
// render call, before the browser invalidates the WebGL drawing buffer.
function xrTown(runtime){
 const source=runtime.renderer.domElement,owner=runtime.options.host;
 if(runtime.options.previewMode||!xrParent(owner,'[data-testid="player-visual-surface"]'))return null;
 const sky=xrPanorama(owner),style=xrParent(owner,'[data-visualizer-style]');
 const text=document.createElement('canvas'),ctx=text.getContext('2d');
 text.setAttribute('data-xr-town-board','');
 text.style.cssText='position:absolute;left:15%;width:70%;height:auto;top:50%;transform:translateY(-50%);pointer-events:none';
 let hidden=false,closed=false,prior='';
 function hide(value){
  if(hidden===value)return;
  if(value){prior=source.style.opacity;source.style.opacity='0';}
  else source.style.opacity=prior;
  hidden=value;
 }
 function board(){
  // The native sign painter keeps two transparent rows of the same glyphs:
  // unlit and lit. No backing material or town geometry goes into passthrough.
  const sign=runtime.stage?.signs?.screen,map=sign?.slot?.canvas;
  if(!ctx||!runtime.showText||sign?.target?.kind!=='line'||!map?.width||!map.height){text.remove();return;}
  const w=map.width,h=map.height/2;
  if(text.width!==w||text.height!==h){text.width=w;text.height=h;}
  ctx.clearRect(0,0,w,h);
  ctx.drawImage(map,0,0,w,h,0,0,w,h);
  const u=sign.material.uniforms,rows=u.uRowBottom.value,lit=u.uReveal.value;
  let y=0;
  for(const k of ['x','y','z']){
   const end=Math.round(Math.min(1,rows[k])*h),width=Math.min(w,Math.round(lit[k]*w));
   if(width>0&&end>y){
    ctx.clearRect(0,y,width,end-y);
    ctx.drawImage(map,0,h+y,width,end-y,0,y,width,end-y);
   }
   y=end;if(y>=h)break;
  }
  if(!text.isConnected)owner.appendChild(text);
 }
 function present(){
  if(closed)return;
  if(style?.hasAttribute('inert')){hide(false);text.remove();return;}
  if(xrFlag()){hide(true);board();return;}
  text.remove();
  hide(!!sky.active&&sky.present(source));
 }
 const observer=new MutationObserver(()=>{
  if(closed)return;
  if(!sky.active&&!xrFlag()){hide(false);text.remove();}
  if(!runtime.disposed)runtime.renderOnce();
 });
 for(const node of new Set([document.documentElement,style,style?.parentElement]))if(node)
  observer.observe(node,{attributes:true,attributeFilter:['data-folia-xr-pass','data-folia-xr-passthrough','inert']});
 return {present,close(){
  if(closed)return;
  closed=true;observer.disconnect();hide(false);sky.close();text.remove();text.width=text.height=1;
 }};
}
