# Folia360：恢复桥与空间渲染组件

本包是工程交付，不是安装包。按 outputs/ 目录结构解压，在上一级 PowerShell 运行。先读 xr/VERIFICATION.txt 与 xr/JNI.txt。旧 INTEGRATION.md 描述第一版 AAR 和通用模组，XR 部分以本文件为准。

## 验证边界

* bridge/src 为修复后的恢复版 10 个文件，bridge/classes2.dex 与原始 DEX 在相同测试中对比。MainActivity 只作为编译与测试占位，正式 DEX 不含它。实际 runSession 没有在测试中启动。
* xr/XRActivity.java 加入纹理、布局及输入接点。xr/classes2.dex 以该文件替代 bridge/src 同名类。xr/libfoliawall.so 包含完整的 WallApi.cpp 和 GLES 绘制代码。它与旧 AAR 是替代关系，不能再打入一份同名 so 或 Wall 类。
* 测试走原 initTextureXR 和 latchXR，两个 SurfaceTexture 均来自 XRActivity。实际设备绘图、读取像素、射线、拖动与取消事件经过原 onXRInput 后由测试 TouchQueue 的接收器核对；未向用户 WebView 发送事件。布局是桌面 Chrome 生成的合成 DOM 数据，测试直接传入 WallLink.publish；不是应用内实际页面采集。未调用真实 xrLocateViews、交换链或头部追踪。
* Page.js 在可见单一导航和独立卡片存在时填充 xrWall。弹窗、播放器、非直接路径、无独立导航、重叠区域、超出一圈的记录会退回原界面。不是所有实际页面都已标注独立卡片与导航。
* Check.py 将上述 DEX、原生库、网页状态和 sw 修订放进 work/xr/stereo-unsigned.apk 供结构核验。原 libfolia_xr.so 尚未调用五个导出函数。它不能作为完成版安装。

## 下一处实际接入

原生渲染线程在创建 EGL 环境后调用 foliaWallBind；锁存主或次纹理后，传入相同预测时间和墙面参考系的两只眼 XrView 及定位状态给 foliaWallFrame。返回值 0 表示可绘制且无上传，不是禁用；-1 才走原面板。每眼绑定目标与视口后用 foliaWallEye 替代固定 UI 面板绘制，不替代天空与播放器。控制器 aim 位姿调用 foliaWallPointer 代替旧面板命中，不重复派发。退出当前 EGL 会话前调用 foliaWallClose。不要把测试 fixture 加入产品。多视图绘制、布局帧配对、设备 90 Hz 与 ETFR 仍要验证。

## 重建

使用 NDK 29、Android 37.0 android.jar、Build Tools 36.0.0、JDK 17、Python 3.12、Node、Chrome。XrHeaders 指向含 Khronos openxr.h 与 openxr_platform_defines.h 的目录。下列本地依赖与交接目录一致。

    $root='F:\Temp\FoliaXR-Panorama-20261226'
    $rec="$root\recovered-xr-bridge"
    $sdk='C:\Users\Administrator\Documents\Codex\2026-12-02\z\work\moonlight-sdk'
    $ndk="$sdk\ndk\29.0.14206865\toolchains\llvm\prebuilt\windows-x86_64"
    $xrHeaders='C:\Users\Administrator\Documents\Codex\2026-12-16\pico-dpvr-steamvr-steamvr\outputs\DPVR-Stereo'
    $adb='C:\Users\Administrator\Documents\Codex\2026-12-19\new-chat\work\platform-tools\adb.exe'
    python outputs/bridge/Recover.py $rec
    .\outputs\bridge\Build.ps1 $sdk $ndk $rec
    .\outputs\bridge\DeviceTest.ps1 $adb
    .\outputs\xr\DomTest.ps1
    .\outputs\xr\Build.ps1 $sdk $ndk $xrHeaders
    .\outputs\xr\Test.ps1 $adb
    python outputs/mods/Build.py $root
    python outputs/xr/Check.py

设备测试需要唯一已连接的 ARM64 测试头显，仅使用新建临时目录，测试后清除。回滚脚本仅用于 XRActivity.java 副本。重新构建不含空间组件的恢复版使用 bridge/Build.ps1。没有覆盖任何原始交接文件或头显应用。
