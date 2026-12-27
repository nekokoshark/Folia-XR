function xrBind(el,ctx){
 if(typeof ctx.getSurface!=='function')return ctx;
 const views=new WeakMap();
 function getSurface(){
  const surface=ctx.getSurface();
  if(!surface?.mountPanorama)return surface;
  if(!views.has(surface))views.set(surface,Object.freeze({...surface,mountPanorama:()=>{
   const sky=surface.mountPanorama(el);
   ctx.onDispose(sky.close);
   return sky;
  }}));
  return views.get(surface);
 }
 return Object.freeze({...ctx,getSurface});
}
