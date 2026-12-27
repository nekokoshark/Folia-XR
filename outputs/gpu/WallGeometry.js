(()=> {
  // Geometry only. Caller passes the actual navigation element; never guess a
  // navigation role from the playback chrome. No text, URLs or storage access.
  const states=new Map();
  let next=1;
  function dirty(el){
    const state=states.get(el);
    if(state)state.revision=(state.revision+1)|0;
  }
  function drop(el){
    const s=states.get(el);
    if(!s)return;
    s.observer.disconnect();
    for(const name of s.events)el.removeEventListener(name,s.changed,true);
    states.delete(el);
  }
  function watch(el,rect){
    let s=states.get(el);
    if(!s){
      const changed=()=>dirty(el);
      const observer=new MutationObserver(changed);
      observer.observe(el,{subtree:true,childList:true,characterData:true,attributes:true});
      const events=['load','input','change','scroll','pointerover','pointerout','focusin','focusout'];
      for(const name of events)el.addEventListener(name,changed,true);
      s={observer,events,changed,revision:0,rect,key:next++};
      states.set(el,s);

    }
    if(s.rect.some((n,i)=>n!==rect[i])||s.observer.takeRecords().length)dirty(el);
    s.rect=rect;
    const moving=el.getAnimations({subtree:true}).some(a=>a.playState==='running');
    if(moving||s.moving)dirty(el);
    s.moving=moving;
    return [s.key,s.revision,...rect];
  }
  function collect(nav,width,height,items=document.querySelectorAll('.lattice-root article.lattice-poster')){
    if(!nav||!Number.isInteger(width)||!Number.isInteger(height)||width<=0||height<=0||
       !innerWidth||!innerHeight)return null;
    const sx=width/innerWidth,sy=height/innerHeight;
    if(Math.abs(sx-sy)>0.01*Math.max(sx,sy))return null;
    const used=new Set(),records=[];
    for(const el of [nav,...items]){
      if(!el.isConnected||used.has(el)||el!==nav&&(el.contains(nav)||nav.contains(el)))continue;
      const b=el.getBoundingClientRect();
      const x=Math.floor(b.left*sx),y=Math.floor(b.top*sy);
      const w=Math.ceil(b.right*sx)-x,h=Math.ceil(b.bottom*sy)-y;
      if(w<=0||h<=0||x<0||y<0||x+w>width||y+h>height||
         !el.checkVisibility({checkOpacity:true,checkVisibilityCSS:true}))continue;
      if(el!==nav && !used.has(nav))return null;
      // Overlapping crops from one composited buffer cannot be separated.
      for(let i=2;i<records.length;i+=6){
        const [l,t,r,d]=records.slice(i,i+4);
        if(l<x+w && x<l+r && t<y+h && y<t+d)return null;
      }
      used.add(el);
      records.push(...watch(el,[x,y,w,h]));
    }
    for(const el of states.keys())if(!used.has(el))drop(el);
    return records.length>=12?records:null;
  }
  return {collect,dirty,close(){for(const el of states.keys())drop(el);}};
})()
