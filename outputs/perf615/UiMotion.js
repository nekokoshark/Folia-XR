// Folia360 UI invalidation-driven capture burst. No change to playback or pixel density.
let foliaXRUiRoot=null,foliaXRUiObserver=null,foliaXRUiUntil=0;
function foliaXRUiTouch(){foliaXRUiUntil=performance.now()+300;}
function foliaXRUiRelevant(records){
    return records.some(r=>r.type!=="attributes"||!r.attributeName?.startsWith("data-folia-xr-"));
}
function foliaXRUiActive(enabled){
    const root=enabled&&!document.hidden?document.getElementById("root"):null;
    if(root!==foliaXRUiRoot){
        foliaXRUiObserver?.disconnect();
        foliaXRUiRoot?.removeEventListener("scroll",foliaXRUiTouch,true);
        foliaXRUiRoot?.removeEventListener("load",foliaXRUiTouch,true);
        foliaXRUiRoot=null;foliaXRUiObserver=null;foliaXRUiUntil=0;
        if(root){
            foliaXRUiRoot=root;
            foliaXRUiObserver=new MutationObserver(records=>{if(foliaXRUiRelevant(records))foliaXRUiTouch();});
            foliaXRUiObserver.observe(root,{subtree:true,childList:true,characterData:true,attributes:true});
            root.addEventListener("scroll",foliaXRUiTouch,true);
            root.addEventListener("load",foliaXRUiTouch,true);
            foliaXRUiTouch();
        }
    }
    if(!root)return false;
    if(foliaXRUiRelevant(foliaXRUiObserver.takeRecords()))foliaXRUiTouch();
    if(performance.now()<foliaXRUiUntil)return true;
    // Active CSS / Web Animations can change pixels without a DOM mutation.
    // Query only outside the recent-change burst; never lower the old idle floor.
    if(typeof root.getAnimations==="function"&&root.getAnimations({subtree:true}).some(a=>a.playState==="running"||a.pending)){
        foliaXRUiTouch();return true;
    }
    return false;
}
