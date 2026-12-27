# Folia360 606 · XR 帧循环集成
这是开发候选，非已验收的安装版。当前入口 outputs/loop，而不是早期的 xr。包名 io.local.folia3d，0.8.4-xr.30。APK 未签名。不要卸载 605 或清数据。工程包不含开发签名材料、上游 APK、外部模组及 SDK。

## 本机复测
在解压根目录使用 PowerShell。需要 JDK17、Python 3.12、pyelftools、Playwright、Chrome、Node、Android SDK/NDK、OpenXR 头文件及交接目录。变量见 VERIFICATION.txt。先创建 work/gpu 目录。

    python outputs/mods/Build.py $root
    ./outputs/bridge/Build.ps1 $sdk $ndk "$root/recovered-xr-bridge"
    ./outputs/gpu/DomTest.ps1
    ./outputs/loop/Build.ps1 $sdk $ndk $xrHeaders
    python outputs/loop/Check.py
    python outputs/mods/Test.py work/loop/stereo-unsigned.apk
    foreach($page in 'home','settings','control','queue','populated'){ python outputs/loop/tests/Shell.py work/loop/stereo-unsigned.apk $page; if($LASTEXITCODE){throw $page} }
    ./outputs/loop/Test.ps1 $adb

Make.py 生成活动类，修改适配逻辑时改生成器。GraphicsLink.py 从 mods 合并包直接读取指定图形库，校验原始指令段和 loader。Check.py 重组 APK，校验 JNI、Web 资源和缓存 revision。Loop.diff 与 ROLLBACK.sh 只对应 xr 到 loop 的 XRActivity.java 变更；脚本只用于副本，不是设备降级工具。

## 测试含义
隔离浏览器用 APK 原页面。populated 仅在测试服务器给 React 队列传入 36 条合成元数据；真实卡片构建、布局和选取逻辑保持不变。只采集同屏可见区域，海报边缘允许不超过 16 CSS px 且不超过短边 4% 的裁切，不拉伸。循环的是这些卡片，不是 36 张独立纹理。空队列只显示固定控件。
设备测试用上述矩形绘制合成色块，每 3 度采样一次，双眼各画一次，核对像素和命中坐标。视图和输入是合成的，未连接实时 OpenXR。定位无效时立即取消，不再依赖下一次 glDrawArrays。
现有 GPU 面板绘制函数有多个调用点；仍需确认真实会话中非播放页每眼一次 130 顶点绘制、控制器与手势、切页缓存、ETFR、90Hz 及彩透。Pixi 用合成转场，未复现逐句闪白。Lizi、Cinerama、Sandglint 不在本次 APK 内，需独立的模组代码包验证，不能推断为已适配。

606 输入修订版
按住时失去定位或捏合信号会取消本次手势，重新检测到松开后才允许下一次点击。空闲悬停不再吞掉另一只手的滚轮。复测：./outputs/loop/InputTest.ps1 $ndk $xrHeaders $adb 。设备运行 ARM64 测试，OpenXR 动作和空间为合成数据。INPUT_ROLLBACK.sh 仅回退 FrameLoop.h 副本，不改变设备。
