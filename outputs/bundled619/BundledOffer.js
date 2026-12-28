// Publisher-bundled community module: optional activation, no auto-grant or account migration.
(()=>{
    const key="folia360-bundled-netease-offer-v1",id="folium-netease";
    const read=()=>{try{return localStorage.getItem(key)}catch{return null}};
    const done=()=>{try{localStorage.setItem(key,"done")}catch{}};
    let pending=false;
    async function offer(){
        if(pending||read()||!window.Capacitor?.Plugins?.FoliaMods||document.getElementById("folia360-netease-offer"))return;
        const shell=document.querySelector('[data-folia-app-shell="true"]');
        if(!shell)return;
        pending=true;
        try{
            const {n:mods}=await import('./useModsStore-C0VfrK42.js');
            const {r:settings}=await import('./main-DrkNAMiY.js');
            await mods.getState().refresh();
            const item=mods.getState().mods.find(m=>m.id===id);
            if(!item)return;
            if(item.enabled){done();return;}
            if(read()||document.getElementById("folia360-netease-offer"))return;
            const dialog=document.createElement("section");dialog.id="folia360-netease-offer";dialog.setAttribute("role","dialog");dialog.setAttribute("aria-modal","true");
            dialog.style.cssText="position:fixed;left:50%;top:50%;transform:translate(-50%,-50%);z-index:2147483600;width:min(80vw,640px);padding:28px;border-radius:24px;background:#1f2430;color:#fff;box-shadow:0 12px 56px #0008;font:inherit;text-align:left;";
            const title=document.createElement("h2");title.textContent="网易云音乐";title.style.cssText="font-size:1.4em;margin:0 0 12px;font-weight:600;";
            const desc=document.createElement("p");desc.textContent="此 APK 已预装第三方网易云社区模组 1.0.0。启用后将允许社区模组并开启网易云音源。请使用自己的账号正常登录。";desc.style.cssText="line-height:1.6;margin:0 0 20px;";
            const bar=document.createElement("div");bar.style.cssText="display:flex;gap:12px;justify-content:flex-end;flex-wrap:wrap;";
            const no=document.createElement("button"),yes=document.createElement("button");
            no.textContent="暂不启用";yes.textContent="启用网易云";for(const b of [no,yes]){b.type="button";b.style.cssText="padding:12px 20px;border-radius:12px;color:inherit;font:inherit;background:#434959;border:0;cursor:pointer;";}
            yes.style.background="#d86f98";
            no.onclick=()=>{done();dialog.remove();};
            yes.onclick=async()=>{yes.disabled=no.disabled=true;yes.textContent="正在启用…";try{
                const state=settings.getState();
                if(!state.modCommunityEnabled&& !await state.handleToggleCommunityMods(true))throw Error("community permission not enabled");
                await mods.getState().refresh();
                const result=await mods.getState().toggleMod(id,true);
                if(!result.ok)throw Error(result.error||"enable failed");
                done();dialog.remove();
            }catch(e){desc.textContent="启用未完成，可以重试，或稍后在设置 → 模组中启用网易云。";yes.textContent="重试";yes.disabled=no.disabled=false;}};
            bar.append(no,yes);dialog.append(title,desc,bar);document.body.appendChild(dialog);
        }catch(e){/* normal settings remain available */}finally{pending=false;}
    }
    let attempts=0;
    const timer=setInterval(()=>{if(read()||document.getElementById("folia360-netease-offer")||++attempts>15){clearInterval(timer);return;}void offer();},1000);
    void offer();
})();
