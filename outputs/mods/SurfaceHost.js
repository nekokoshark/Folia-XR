// Atlas owner for a foreground and a separately rendered background.
// No sampling of the foreground, no color key, no access to media or storage.
const xrFlag=()=>document.documentElement.hasAttribute('data-folia-xr-passthrough');
const xrListen=fn=>{
 const observer=new MutationObserver(fn);
 observer.observe(document.documentElement,{attributes:true,attributeFilter:['data-folia-xr-passthrough']});
 return ()=>observer.disconnect();
};
function xrParent(node,selector){
 while(node){
  const found=node.closest?.(selector);
  if(found)return found;
  node=node.getRootNode?.().host;
 }
 return null;
}
function xrPanorama(owner){
 const player=xrParent(owner,'[data-testid="player-visual-surface"]');
 const shell=xrParent(owner,'[data-folia-xr-pass]')||xrParent(owner,'[data-visualizer-style]')?.parentElement||player;
 const style=xrParent(owner,'[data-visualizer-style]');
 const canvas=document.createElement('canvas');
 const ctx=canvas.getContext('2d',{alpha:false});
 let disposed=false;
 canvas.setAttribute('data-xr-sky','');
 canvas.setAttribute('aria-hidden','true');
 canvas.style.cssText='position:absolute;inset:0;width:100%;height:100%;pointer-events:none;transform-origin:0 0;transform:translateY(250%) scaleY(-.4);z-index:1';
 const ready=()=>!disposed&&player&&ctx&&owner.isConnected&&shell?.hasAttribute('data-folia-xr-pass')&&
    !style?.hasAttribute('inert')&&!xrFlag()&&!!document.getElementById('folia-xr-atlas');
 function sync(){
   if(!owner.isConnected){close();return;}
   if(!ready())canvas.remove();
 }
 function close(){if(disposed)return;disposed=true;observer.disconnect();canvas.remove();canvas.width=canvas.height=1;}
 const observer=new MutationObserver(sync);
 for(const node of [shell,style,document.documentElement])if(node)
   observer.observe(node,{childList:node===shell,attributes:true,attributeFilter:['inert','data-folia-xr-pass','data-folia-xr-passthrough']});
 return Object.freeze({
  get active(){return !!ready();},
  present(source,base='#09090b'){
   if(!ready()||!source?.width||!source.height){sync();return false;}
   if(canvas.width!==source.width||canvas.height!==source.height){
    canvas.width=source.width;canvas.height=source.height;
   }
   ctx.fillStyle=base;ctx.fillRect(0,0,canvas.width,canvas.height);
   ctx.drawImage(source,0,0);
   if(canvas.parentElement!==shell)shell.appendChild(canvas);
   return true;
  },
  close
 });
}
const xrSurfaces=new WeakMap();
function xrSurface(surface){
 if(!xrSurfaces.has(surface))xrSurfaces.set(surface,Object.freeze({...surface,mountPanorama:xrPanorama}));
 return xrSurfaces.get(surface);
}
