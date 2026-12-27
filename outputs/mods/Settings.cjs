const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
const code=fs.readFileSync('work/mods/bootstrap-B7n1Qbe7.js','utf8');
let values=[];
const start=code.indexOf('let foliaXRPassthroughEnabled=false;');
const end=code.indexOf('let foliaXRPassthroughPage=',start);
assert(start>0&&end>start);
const ctx=vm.createContext({clearFoliaXRExits(){},syncFoliaXRMonet(){},notify:()=>values.push(true)});
vm.runInContext(code.slice(start,end),ctx);
const call=s=>vm.runInContext(s,ctx);
assert.equal(call('readFoliaXRLyricScale()'),1);
assert.equal(call('readFoliaXRPassthrough()'),false);
call('const off=subscribeFoliaXRPassthrough(notify);setFoliaXRPassthroughEnabled(true);setFoliaXRPassthroughEnabled(true)');
assert.equal(call('readFoliaXRPassthrough()'),true);
call('off();setFoliaXRPassthroughEnabled(false)');
assert.equal(values.length,1);
for(const [input,want] of [[0,.5],[.8,.8],[1.26,1.25],[2,1.5],[NaN,1.5],[Infinity,1.5],[1,1]]){
 assert.equal(call('setFoliaXRLyricScale('+input+');readFoliaXRLyricScale()'),want);
}
assert(code.includes('button[data-testid="scratchpad-handle"]'));
console.log('SETTINGS_PASS passthroughDefault=false scale=0.50..1.50 default=1.00 step=0.05 scratchpadHideRule=present');
