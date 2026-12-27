// Route semantic scene objects, not their colors. The foreground uses the
// original renderer and original display list; only visibility is temporary.
function xrLayers(runtime,kind){
 const back=[],front=[];
 if(kind==='Hanabi'){
  back.push(runtime.sky.view);
  front.push(runtime.credits.holder,runtime.overlayLayer);
  runtime.sceneCache.forEach(entry=>entry.scene.xrPartition(back,front));
 }else{
  if(kind==='Sonnet')front.push(runtime.creditsContainer,runtime.overlayContainer,runtime.swapCover);
  else front.push(runtime.creditsLayer.container,runtime.inkFlash.container,runtime.overlay.container);
  runtime.sceneCache.forEach(scene=>{
   // Paragraph-level backgrounds live outside the animated shot containers.
   const shots=new Set(scene.shots.map(s=>s.container));
   for(const child of scene.container.children)if(!shots.has(child))back.push(child);
   for(const shot of scene.shots){
    if(kind==='Sonnet'){
     back.push(shot.mgLayer);
     for(const child of shot.container.children)if(child!==shot.mgLayer)front.push(child);
    }else{
     const art=[shot.blocks.container,shot.images.back,shot.images.front];
     back.push(...art);
     for(const child of shot.container.children)if(!art.includes(child))front.push(child);
    }
   }
  });
 }
 return {back,front};
}
function xrInstallScene(runtime,kind){
 const owner=runtime.options.host;
 if(!xrParent(owner,'[data-testid="player-visual-surface"]'))return ()=>{};
 const app=runtime.app,sky=xrPanorama(owner),renderer=app.renderer,original=renderer.render;
 let busy=false,closed=false;
 const changed=[];
 function hide(nodes){
  for(const n of nodes)if(n?.renderable){changed.push(n);n.renderable=false;}
 }
 function restore(){while(changed.length)changed.pop().renderable=true;}
 renderer.render=function(...args){
  const target=args[0]?.container??args[0];
  if(closed||busy||target!==app.stage||args[0]?.target||(!sky.active&&!xrFlag()))return original.apply(this,args);
  busy=true;
  try{
   const {back,front}=xrLayers(runtime,kind);
   if(sky.active){
    hide(front);
    original.apply(this,args);
    const accepted=sky.present(app.canvas);
    restore();
    if(!accepted)return original.apply(this,args);
   }
   hide(back);
   return original.apply(this,args);
  }finally{restore();busy=false;}
 };
 const stop=xrListen(()=>{if(!closed&&runtime.options.paused&&!runtime.destroyed)runtime.renderOnce();});
 return ()=>{if(!closed){closed=true;stop();renderer.render=original;sky.close();}};
}
