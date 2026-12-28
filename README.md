# Folia XR / Folia360

非官方 Folia XR 全景播放器改造项目，面向 Android/OpenXR 头显（当前开发设备 PICO Space Pro）。
上游项目：[Folia](https://github.com/chthollyphile/folia-major) 和 [Folia for Android](https://github.com/whycfawa/folia-android)；不是官方发行版。

## 当前版本

- 应用版本：0.8.4-xr.30，versionCode 619
- 包名：io.local.folia3d，ARM64，Android API 26+
- 构建：Folia360-619-NetEase.apk
- SHA-256：8D37D56673D74EC2D94B3F48571333D4255B09576E778AA7BF3788A24DF46B6A
- 上游 Android 基线：v0.8.4-android.540（59dd54c3591f9effd9d92ef7c3b2f156e0224f3e）

本版延续全景球幕、独立交互卡片、歌词/背景分层、彩色透视、双眼渲染及第三方动画适配。614 重点修正 Tempera 播放画面分层和 Nebbia 背景在 XR 全景模式下的透明行为。617 在 614 的基础上加入 615 的 UI 性能改动：消除重复 CSS 样式重建，动态菜单刷新，保留原有动画与分辨率。新增紧凑硬件捕获：菜单可见区域仍为 2560×1600，采集缓冲为 2560×1728，分层播放恢复 2560×4000。PSP Adreno 840 离屏真实 DMA-BUF 采集缓冲从 80,440 KiB 降至 34,784 KiB（减少 44.6 MiB、56.8%），来回切换重复验证。像素对比最大 1 个 8-bit 色阶舍入差异，恢复全尺寸时完全一致；双眼和交互回归通过。整体 FPS 仍需实际佩戴验证，未宣称稳定帧率提升。619 保留 617 的全部渲染和性能改动，增加网易云音乐社区模组预装。

## 源码状态（重要）

本仓库保存目前可找到的实际开发源码、Java XR 桥、原生新增的全景墙渲染、网页动画适配脚本、构建脚本和测试。目录沿用开发时的 outputs/ 结构，便于追溯。

这不是从零开始即可编译的完整 Android 工程：早期定制的原生 libfolia_xr.so 的原始工程仍缺失，部分历史构建步骤需要本地已有 APK 作为输入。不能把反编译分析或预编译库冒充成完整对应源码。当前实验 APK 可在 [Release](https://github.com/nekokoshark/Folia-XR/releases/tag/v0.8.4-xr.30-619) 下载。原始 XR 工程、完整构建依赖和可复现流程仍有待补齐；目前的公开源码快照不能视为完整对应源码。

## 目录

- outputs/bridge：Android XR 桥及测试
- outputs/gpu、xr、loop：新增 GPU 全景渲染、双眼帧循环和输入接口
- outputs/mods、panorama、town：模组及全景适配
- outputs/sharp、quiet、layers：612、613、614 迭代的实际构建与测试源码
- outputs/perf615、compact617：UI 调度、紧凑缓冲及实机离屏测试源码；617 的构建固定依赖 615 中间 APK，615 则依赖已发布的 614 APK。仅提供源码快照，不含私有签名材料。
- outputs/bundled619：静态打包、一次性模组导入及启用提示源码和测试。构建固定依赖 617 APK，并从公开 617 Release 的 ZIP、补丁、许可附件读取模组输入；通过 FOLIA_BUNDLED_NETEASE_DIR 指定目录（默认 outputs/bundled619/dependencies）。

历史脚本依赖 Android SDK、NDK、JDK、Python、Node.js、OpenXR headers，版本及参数见各 Build.ps1/Build.py。开发密钥、账号数据、设备标识、二进制中间产物和个人模组数据不纳入仓库。

## 网易云音乐社区模组（619 APK 已内置）

619 的 APK 首次启动自动导入 folium-netease 1.0.0 Android 兼容模组，不需要额外下载 ZIP 或打开文件选择器。首次启用时提示允许社区模组，再使用自己的网易云账号正常登录；不包含用户账号、歌单或音乐内容。已有模组不会被覆盖，主动删除后不会反复安装。已在独立 Android 测试应用的全新数据目录验证 11 个程序文件的精确哈希；完整 XR 新装后的实戴体验仍待反馈。上游：[folium-netease](https://github.com/irtrdr/folium-netease)。许可证、Android 兼容补丁和作者源码引用均内嵌于 APK，也保留在 617 Release。

## 许可

遵循上游 AGPL-3.0，保留原作者、版权及第三方许可，参见 LICENSE、NOTICE.md、THIRD-PARTY-NOTICES.md 和 OpenXR-LICENSE.txt。

