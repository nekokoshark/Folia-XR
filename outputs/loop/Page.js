const foliaRingGeometry=GEOMETRY;
function foliaWallRecords(panel,immersive){
 const skip=()=>{foliaRingGeometry.close();return null;};
 if(!immersive||!panel.xrSource||panel.split||panel.view==='player')return skip();
 const shown=el=>!!el?.checkVisibility?.({checkOpacity:true,checkVisibilityCSS:true})&&el.getClientRects().length;
 const all=(s,parent=document)=>Array.from(parent.querySelectorAll(s)).filter(shown);
 const settings=all('[data-folia-settings-panel]')[0];
 if(all('dialog[open],[aria-modal="true"],[data-folia-keyboard-window="true"],[data-onboarding-page]').some(el=>
    !settings||!(el===settings||el.contains(settings))))return skip();
 const root=document.querySelector('[data-folia-app-shell="true"]')||document;
 const pinned=[],cards=[];
 function pin(el){if(shown(el)&&!pinned.includes(el))pinned.push(el);}
 function fit(el,clip){
  const b=el.getBoundingClientRect();
  // Permit only a narrow overscan margin on posters. Keep the source
  // coordinates of visible pixels; never resize a clipped crop.
  const margin=el.matches('article.lattice-poster')?Math.min(16,b.width*.04,b.height*.04):.01;
  if(b.width<8||b.height<8||b.left < -margin||b.right>innerWidth+margin||b.top < -margin||b.bottom>innerHeight+margin)return false;
  if(clip&&(b.top<clip.top||b.bottom>clip.bottom||b.left<clip.left||b.right>clip.right))return false;
  return pinned.every(e=>{
   const a=e.getBoundingClientRect();
   return b.right<=a.left||b.left>=a.right||b.bottom<=a.top||b.top>=a.bottom;
  });
 }
 if(settings){
  const body=settings.querySelector('[data-folia-settings-content]');
  if(!body||!shown(body)||all('[data-testid="settings-nav-drawer"]',settings).length)return skip();
  pin(settings.querySelector('aside'));
  pin(settings.querySelector('header'));
  const clip=body.getBoundingClientRect();
  for(const el of all('[data-settings-anchor],.st-page-in > .grid > button',body)){
    if(!el.parentElement.closest('[data-settings-anchor]')&&fit(el,clip))cards.push(el);
  }
  if(!cards.length)cards.push(body);
 }else{
  const seam=all('[data-bravais-seam]',root)[0];
  const queue=all('.lattice-queue-root',root)[0];
  pin(seam||queue?.querySelector('.lattice-back:not(.lattice-refresh)')||
      all('[data-folia-xr-navigation],nav:not(.scratchpad-jump),[role="navigation"]',root)[0]);
  if(!pinned.length)return skip();
  if(queue&&!all('.lattice-poster',queue).length){
   for(const el of all('.lattice-empty > *',queue))if(fit(el))pin(el);
  }
  pin(all('.lattice-tools-panel',root)[0]);
  pin(all('.lattice-tools',root)[0]);
  const hint=all('[data-bravais-wall-hint="shown"] .bravais-wall-hint-text',root)[0];
  if(hint&&fit(hint))pin(hint);
  for(const el of all('[data-folia-xr-card],.lattice-root article.lattice-poster,.bravais-root .bravais-album-poster',root)){
   if(fit(el)&&!el.closest('[inert]')&&!cards.some(a=>a.contains(el)||el.contains(a)))cards.push(el);
  }
 }
 if(!pinned.length||(!cards.length&&!all('.lattice-empty',root).length)||cards.length+pinned.length>128)return skip();
 const records=foliaRingGeometry.collect(pinned[0],2560,1600,[...pinned.slice(1),...cards]);
 if(!records||records.length<6*(pinned.length+(cards.length?1:0)))return null;
 // Negative keys denote fixed, single-instance controls, never recycled posters.
 for(let i=0;i<pinned.length;i++)records[6*i]*=-1;
 return records;
}
