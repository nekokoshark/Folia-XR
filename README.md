# Folia XR / Folia360

非官方 Folia XR 全景播放器改造项目，面向 Android/OpenXR 头显（当前开发设备 PICO Space Pro）。
上游项目：[Folia](https://github.com/chthollyphile/folia-major) 和 [Folia for Android](https://github.com/whycfawa/folia-android)；不是官方发行版。

## 当前版本

- 应用版本：0.8.4-xr.30，versionCode 614
- 包名：io.local.folia3d，ARM64，Android API 26+
- 构建：Folia360-614-Layers.apk
- SHA-256：56F34FA2D0CAB0A0A461EE077C2F90FD3163B773058D7A86C008F9784BC7E6A6
- 上游 Android 基线：v0.8.4-android.540（59dd54c3591f9effd9d92ef7c3b2f156e0224f3e）

本版延续全景球幕、独立交互卡片、歌词/背景分层、彩色透视、双眼渲染及第三方动画适配。614 重点修正 Tempera 播放画面分层和 Nebbia 背景在 XR 全景模式下的透明行为。构建已在 PICO Space Pro 上安装成功，并通过离屏和合成歌词/交互测试；不宣称已完成所有第三方模组的实戴视觉验证。

## 源码状态（重要）

本仓库保存目前可找到的实际开发源码、Java XR 桥、原生新增的全景墙渲染、网页动画适配脚本、构建脚本和测试。目录沿用开发时的 outputs/ 结构，便于追溯。

这不是从零开始即可编译的完整 Android 工程：早期定制的原生 libfolia_xr.so 的原始工程仍缺失，部分历史构建步骤需要本地已有 APK 作为输入。不能把反编译分析或预编译库冒充成完整对应源码。当前实验 APK 可在 [Release](https://github.com/nekokoshark/Folia-XR/releases/tag/v0.8.4-xr.30-614) 下载。原始 XR 工程、完整构建依赖和可复现流程仍有待补齐；目前的公开源码快照不能视为完整对应源码。

## 目录

- outputs/bridge：Android XR 桥及测试
- outputs/gpu、xr、loop：新增 GPU 全景渲染、双眼帧循环和输入接口
- outputs/mods、panorama、town：模组及全景适配
- outputs/sharp、quiet、layers：612、613、614 迭代的实际构建与测试源码

历史脚本依赖 Android SDK、NDK、JDK、Python、Node.js、OpenXR headers，版本及参数见各 Build.ps1/Build.py。开发密钥、账号数据、设备标识、二进制中间产物和个人模组数据不纳入仓库。

## 许可

遵循上游 AGPL-3.0，保留原作者、版权及第三方许可，参见 LICENSE、NOTICE.md、THIRD-PARTY-NOTICES.md 和 OpenXR-LICENSE.txt。

