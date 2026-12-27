function xrSplitPixi(runtime){
 const {app,options}=runtime,host=options.host;
 if(!xrParent(host,'[data-testid="player-visual-surface"]'))return;
 const sky=xrPanorama(host),renderer=app.renderer,original=renderer.render;
 let busy=false;
 renderer.render=function(...args){
  const scene=args[0]?.container??args[0];
  if(busy||scene!==app.stage||(!sky.active&&!xrFlag()))return original.apply(this,args);
  const restore=[];
  function hide(node){
   if(node&&node.renderable){restore.push(node);node.renderable=false;}
  }
  function reset(){while(restore.length)restore.pop().renderable=true;}
  busy=true;
  try{
   if(sky.active){
    // Render ambient geometry first; text and glyph bursts never enter the sky.
    runtime.sceneCache.forEach(entry=>{
     const s=entry.unit.scene;
     hide(s.text);hide(s.mid);
    });
    hide(runtime.credits.holder);hide(runtime.overlayLayer);
    original.apply(this,args);
    const color=document.documentElement.style.getPropertyValue('--folia-xr-lumiere-dark-color')||'#09090b';
    sky.present(app.canvas,color);
    reset();
   }
   runtime.sceneCache.forEach(entry=>{
    const s=entry.unit.scene;
    hide(s.graphics);hide(s.front);
   });
   hide(runtime.darkField.view);hide(runtime.overlayLayer);
   return original.apply(this,args);
  }finally{reset();busy=false;}
 };
 const stop=xrListen(()=>{if(options.paused&&!runtime.destroyed)runtime.renderOnce();});
 runtime.xrClose=()=>{renderer.render=original;stop();sky.close();};
}
