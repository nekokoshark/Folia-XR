async()=>{
 const {program,defaults}=await import('/assets/VisualizerTempera-D3WOk7kZ.js');
 const {TemperaPixiRuntime:R}=await import('/assets/createTemperaPixiRuntime-B8W7E7KD.js');
 const host=document.querySelector('#host');host.style.cssText='width:600px;height:360px';
 host.parentElement.dataset.visualizerStyle='tempera';
 const lines=Array.from({length:8},(_,i)=>({id:String(i),startTime:4*i,endTime:4*i+3.8,fullText:'TEST '+i,words:[],isChorus:false}));
 const pr=program(lines,'xr',{wholeLineLyrics:true});
 let time=2;
 const runtime=await R.create({host,program:pr,currentTime:{get:()=>time},tuning:defaults,theme:{primaryColor:'#ffffff',secondaryColor:'#bbbbbb',backgroundColor:'#202020',fontFamily:'sans-serif',fontWeight:600},renderScale:1,antialias:false,lyricsFontScale:1,staticMode:false,coverColors:[],imageBlobs:new Map(),paused:false,songSeed:'xr',signal:new AbortController().signal});
 const canvas=runtime.app.canvas,ctx=document.createElement('canvas').getContext('2d',{willReadFrequently:true});
 ctx.canvas.width=120;ctx.canvas.height=72;
 const counts=[],deltas=[];
 function diff(){
 const pixels=()=>ctx.getImageData(0,0,120,72).data;
 const before=pixels();
 const scene=runtime.sceneCache.get(0);
 const glyphs=scene.shots.flatMap(s=>s.glyphs);
 const nodes=glyphs.map(g=>g.display).filter(Boolean);
 const alpha=nodes.map(n=>n.alpha);
 nodes.forEach(n=>n.alpha=0);
 runtime.app.render();sample();
 const after=pixels();counts.pop();
 let delta=0;
 for(let i=0;i<before.length;i+=4)if(Math.abs(before[i+3]-after[i+3])>20)delta++;
 nodes.forEach((n,i)=>n.alpha=alpha[i]);
 deltas.push(delta);
 runtime.app.render();
 }

 function sample(){
 ctx.clearRect(0,0,120,72);ctx.drawImage(canvas,0,0,120,72);
 const bytes=ctx.getImageData(0,0,120,72).data;
 counts.push(bytes.filter((b,i)=>i%4===3&&b>32).length);
 }
 for(let i=0;i<6;i++){time+=.05;await new Promise(requestAnimationFrame);sample()}
 diff();runtime.setPaused(true);sample();diff();runtime.setPaused(false);
 for(let i=0;i<6;i++){time+=.05;await new Promise(requestAnimationFrame);sample()}
 const sky=!!document.querySelector('[data-xr-sky]');
 diff();runtime.destroy();
 return {sky,counts,deltas};
}
