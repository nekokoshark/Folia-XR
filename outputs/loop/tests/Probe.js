const info=[];
for(const ms of [2100,2600,3100,3600,4100]){
 setTimeout(()=>{
 const modal=document.querySelector('[data-onboarding-page]');
 const btn=modal?.querySelector('[data-testid="playback-entry-view-prompt-next"],[data-testid="playback-entry-view-prompt-confirm"]');
 info.push([ms,modal?.dataset.onboardingPage,btn?.dataset.testid,btn?.disabled].join(':'));
 btn?.click();
 },ms);
}
const page='SCENE'==='populated'?'queue':'SCENE';
setTimeout(()=>{
 if(page==='control')document.querySelector('[data-testid="panel-toggle"],.lattice-tools button')?.click();
 if(['settings','queue'].includes(page))document.querySelector('[data-bravais-seam-action="'+page+'"]')?.click();
},5500);
setTimeout(()=>{try{window.__foliaXRState?.(true,false,true,true,2,[])}catch(e){info.push(e.name)}},4700)
setTimeout(()=>{
 const out=document.createElement("pre");out.id="xr-report";
 const list=info;
 for(let e of document.querySelectorAll('dialog[open],[aria-modal="true"],[data-folia-keyboard-window="true"],[data-onboarding-page],.lattice-poster,[data-bravais-seam],.lattice-tools,[data-bravais-wall-hint="shown"] .bravais-wall-hint-text')){
   const b=e.getBoundingClientRect();if(b.left<-.1||b.right>innerWidth+1||b.top<-.1||b.bottom>innerHeight+1)continue;
   list.push(JSON.stringify([e.classList[0],e.checkVisibility({checkOpacity:true,checkVisibilityCSS:true}),!!e.closest('[inert]'),b.x,b.y,b.right,b.bottom]));
 }
 for(const e of document.querySelectorAll('[data-onboarding-page],[data-bravais-wall-hint],[data-bravais-seam]')){
  const c=getComputedStyle(e);
  list.push([e.classList[0],c.opacity,c.visibility,c.pointerEvents,document.elementFromPoint(640,400)?.tagName].join('/'));
 }
 const shell=document.querySelector('[data-folia-app-shell]')||document.body;
 let counts={};
 for(const e of document.body.querySelectorAll('*')){
  if(page!=='home'&&e.closest('.bravais-root'))continue;
  if(e.closest('svg')||e.closest('.bravais-tile')&&!e.matches('article'))continue;
  const b=e.getBoundingClientRect();
  if(b.width<5||b.height<5||b.right<=0||b.left>=innerWidth||b.bottom<=0||b.top>=innerHeight)continue;
  const key=(e.dataset.testid||'')+e.tagName+' '+Array.from(e.classList).slice(0,2).join('.');
  if((counts[key]=(counts[key]??0)+1)>3&&!e.matches('article,nav'))continue;
  list.push(key+' '+[b.x,b.y,b.width,b.height].map(Math.round).join(',')+' '+Array.from(e.attributes).map(a=>a.name).filter(k=>k.startsWith('data-')).join(','));
 }
 try{
 const s=window.__foliaXRState?.(true,false,true,true,2,[]);
 if(s?.xrWall)out.setAttribute('data-geometry',s.xrWall.join(','));
 out.textContent=JSON.stringify([s?.view,s?.xrSource,s?.xrWall?.length,...Array.from(shell.querySelectorAll('[data-bravais-seam-action]')).map(e=>e.dataset.bravaisSeamAction)])+'\n'+list.join('\n');
 }catch(e){out.textContent=e.name}
 document.body.append(out);
},9000)

