// A legacy mod may mark a background canvas without calling mountPanorama.
// Only accept a single explicitly designated background, never infer text
// from pixels, canvas order, names of songs or opacity.
function xrLegacyBackground(el,ctx){
 const selector='canvas[data-folium-layer="background"],canvas[data-layer="background"],canvas[data-visualizer-background],canvas[data-xr-background]';
 let source=null,sky=null,frame=0,closed=false,saved=null;
 function restore(){
  if(source&&saved){
   if(saved[0])source.style.setProperty('visibility',...saved);
   else source.style.removeProperty('visibility');
  }
  saved=null;
 }
 function clear(){
  if(frame)cancelAnimationFrame(frame);
  frame=0;restore();sky?.close();sky=null;source=null;
 }
 function update(){
  frame=0;
  if(closed||!source||!source.isConnected){clear();return;}
  const pass=document.documentElement.hasAttribute('data-folia-xr-passthrough');
  let hide=pass;
  if(!pass&&sky.active){
   try{hide=sky.present(source);}catch{clear();return;}
  }
  if(hide&&!saved){
   saved=[source.style.getPropertyValue('visibility'),source.style.getPropertyPriority('visibility')];
   source.style.setProperty('visibility','hidden','important');
  }else if(!hide)restore();
  frame=requestAnimationFrame(update);
 }
 function scan(){
  if(closed)return;
  const nodes=el.querySelectorAll(selector);
  const node=nodes.length===1?nodes[0]:null;
  if(node===source)return;
  clear();
  if(!node)return;
  const surface=ctx.getSurface();
  if(!surface?.mountPanorama)return;
  source=node;sky=surface.mountPanorama(el);
  frame=requestAnimationFrame(update);
 }
 const observer=new MutationObserver(scan);
 observer.observe(el,{childList:true,subtree:true,attributes:true,attributeFilter:['data-folium-layer','data-layer','data-visualizer-background','data-xr-background']});
 scan();
 return ()=>{closed=true;observer.disconnect();clear();};
}
