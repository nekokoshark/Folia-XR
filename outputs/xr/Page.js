const foliaRingGeometry=GEOMETRY;
function foliaWallRecords(panel,immersive){
 if(!immersive||!panel.xrSource||panel.split||panel.view==='player'||
    document.querySelector('dialog[open],[aria-modal="true"],[data-folia-keyboard-window="true"]')){
   foliaRingGeometry.close();return null;
 }
 const visible=el=>el.checkVisibility?.({checkOpacity:true,checkVisibilityCSS:true});
 const root=document.querySelector('[data-folia-app-shell="true"]')||document;
 const nav=Array.from(root.querySelectorAll('[data-folia-xr-navigation],nav:not(.scratchpad-jump),[role="navigation"]')).filter(visible);
 if(nav.length!==1){foliaRingGeometry.close();return null;}
 const cards=Array.from(root.querySelectorAll('[data-folia-xr-card],.lattice-root article.lattice-poster,.bravais-root .bravais-album-poster')).filter(visible);
 if(!cards.length||cards.length>127){foliaRingGeometry.close();return null;}
 return foliaRingGeometry.collect(nav[0],2560,1600,cards);
}
