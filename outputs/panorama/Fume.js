// Fume draws ambient objects first, then its animated glyphs. Hand off
// the canvas exactly between the two passes, preserving the camera matrix.
function xrFume(canvas){
 if(!xrParent(canvas,'[data-testid="player-visual-surface"]'))return null;
 const sky=xrPanorama(canvas);
 return {close:sky.close,split(ctx){
  if(!xrFlag()&&!(sky.active&&sky.present(canvas)))return;
  ctx.save();
  try{ctx.resetTransform();ctx.clearRect(0,0,canvas.width,canvas.height);}
  finally{ctx.restore();}
 }};
}
