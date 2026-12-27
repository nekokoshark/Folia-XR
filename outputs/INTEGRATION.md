# Folia360：空间卡片与视觉模组接入说明

**这是开发组件和可重建的差异，不是覆盖安装包。** 已用 PICO B3110 的 Adreno 840 验证离屏 GLES、真实 Android SurfaceTexture 及 JNI。未启动应用、未安装、未改存储。头显仍为 io.local.folia3d / 605。原版 0.29 APK SHA256 43712B1D13D9E4078C7A932D444464E347F36B8E03A36CF2D3B13B760C80A65A。

## 两条不同的产物

1. gpu/FoliaWall.aar 是 ARM64 Android 29+ 库，含 Wall、WebPanel、WallGeometry.js 和 libfoliawall.so。不是现有 APK 的一部分。当前 605 的 minSdk 是 26，集成到主工程前须处理 26–28 的兼容性。测试设备 API 36。
2. mods/Build.py 从交接的 native-v6 未签名构建生成 work/mods/integrated-unsigned.apk，仅用于验证随动、透视和 6 个 Web 模块及对应 sw.js 修订。**其中没有接入上述 AAR，不应签发或安装。** mods/Surface.diff 是相对 0.29 的 Web 层差异，不含原生库。

## XR 工程待接入位置

* 在原 XRActivity 对应的 UI 线程为本地 WebView 创建 WebPanel(web, assets, 2560, 1600, navSelector, cardSelector)。导航必须是独立节点。Lattice 卡片选择器为 .lattice-root article.lattice-poster；设置、控制和歌单需由各页提供独立非重叠区域。不要把播放 chrome 当成主导航。页面或 EGL 会话销毁时关闭并重建。WebPanel.request 应在内容变动时触发。返回 null 表示不可分割，不能作为已支持页面。Canvas 动画还需内容拥有者显式 dirty。
* 将几何记录与对应捕获帧配对，再送 GL 线程；未配对不切换。XRActivity.initTextureXR(II) 创建主/次 SurfaceTexture，latchXR([FZ) 更新画面并读取变换。只用已经锁存的主纹理和对应矩阵；不要再 updateTexImage。Wall.layout 以导航为首项，返回未用记录的起始下标。超出单圈需分页；不足一圈时重复实例，不重复源纹理。静止场景避免重复 layout。
* 在渲染线程创建 Wall。每帧 Wall.prepare(oesName,2560,实际缓冲高度,transform,yaw,双眼水平半视角包络,预取角,眼位偏移上界)。本次测试高度 1600 和 4000，角度均为弧度。顶行是卡片源；不要把 4000 行全部当成 UI。每眼在原 XR 交换链的颜色目标上调用 draw(viewProjection)，替代原固定面板的绘制，不叠加。保留原生眼动与投影配置。命中使用相同空间的射线及 Wall.hit；按下保存实例号，拖动传入它，松开恢复 -1。手动移动播放条和播放器控制仍走旧播放分支。GL 上下文释放前调用 close。
* 实际输入事件回传、页面切换同步、多视图交换链绑定和 OpenXR 90Hz/ETFR 仍需真实工程接入验收。只有把 AAR 放进 APK 不会触发这些调用。离屏 1024×1024 两次 draw 的耗时不代表 XR 帧率。

## 模组接口

普通 visualizer 和独立 stage layer 订阅彩透开关。已分离的模组可在 mount 时使用：

    const sky = ctx.getSurface()?.mountPanorama?.();
    // 背景必须是独立图层；WebGL 源在背景绘制完成的同一帧提交
    if (sky?.active) sky.present(ambientCanvas, '#09090b');
    // 字幕/联动粒子继续绘制在透明前景，host 卸载时会调用 close
    // 当 ctx.getSurface().transparent 为 true 时不要再往前景画不透明底。

Lumiere 在 Pixi 合成前分离 graphics/front 与 text/mid，抑制平面装饰边框，恢复每帧 renderable 状态。沿用既有天空图集采样，仍是镜像铺开的场景，不等同于独立球面摄像机。保留原 flare-cut 时间、透明度、缩放、模糊。测试使用应用自带 Pixi 和 U 函数，但场景图形为合成矩形；未复现原逐句闪白。未接入协议的单张不透明 Canvas 仍需模组源码。没有取得 Lizi、Cinerama、Sandglint 对应实现，不声明覆盖。

## 重建与回滚

从解压后的上级运行，目录需含 outputs/。保留交接文件原目录。命令和实际结果见 mods/VERIFICATION.txt。设备脚本只复制临时合成测试，结束后清理。

    $sdk='C:\Users\Administrator\Documents\Codex\2026-12-02\z\work\moonlight-sdk'
    $ndk="$sdk\ndk\29.0.14206865\toolchains\llvm\prebuilt\windows-x86_64"
    .\outputs\gpu\Build.ps1 $sdk $ndk 'C:\Program Files\Java\jdk-17'
    .\outputs\gpu\DomTest.ps1
    .\outputs\gpu\PicoTest.ps1 <adb.exe路径>
    $root='F:\Temp\FoliaXR-Panorama-20261226'
    python outputs/mods/Build.py $root
    python outputs/mods/Test.py
    python outputs/mods/CheckNative.py $root
    python outputs/mods/Compare.py $root
    node outputs/mods/Settings.cjs

回滚仅针对解压出的 Web 资源副本；它不会操作设备。使用 Git Bash，参数目录中需包含 assets/public。仅在七个文件的散列与 after.sha256 一致时反向应用差异，随后比对 before.sha256。另一个顶层 ROLLBACK.sh 属于第一版 SpatialWall.h，与模组脚本不同。

    cp -r work/mods/after work/mods/rollback-copy
    bash outputs/mods/ROLLBACK.sh work/mods/rollback-copy
