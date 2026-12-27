package top.izuna.foliamajor;

// Recovered from Folia XR classes2.dex, AGPL-3.0-only
final class BridgeRecovery {
    static final String JS = "// SPDX-License-Identifier: AGPL-3.0-only\n// Called once by the Activity when an older XR bridge is still in control.\n(()=>{\n    if(location.hostname!==\"localhost\" || window.__foliaXRRefreshing)return;\n    const snapshot=window.__foliaXRState?.(false,false,true,true,1);\n    // Refresh any earlier revision of the XR bridge and its cached scripts.\n    if(!snapshot || (snapshot.xrSpace===11 && \"xrSource\" in snapshot && Number.isInteger(snapshot.xrLine) &&\n            typeof window.__foliaXRTargets===\"function\"))return;\n    window.__foliaXRRefreshing=true;\n    let reloading=false;\n    const reload=()=>{\n        if(reloading)return;\n        reloading=true;\n        location.reload();\n    };\n    const worker=navigator.serviceWorker;\n    if(!worker?.controller){reload();return}\n    worker.addEventListener(\"controllerchange\",reload,{once:true});\n    // The worker may have finished updating before the bridge was probed.\n    setTimeout(reload,6000);\n    worker.getRegistration(\"/\").then(reg=>reg?.update()).catch(()=>{});\n})();\n";

    BridgeRecovery() {
    }
}
