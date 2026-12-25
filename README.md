# HWCar

HWCar 是运行在安卓车机上的 HiCar 接收端。手机通过 USB 数据线或无线方式连接车机后，画面、声音与触摸控制由车机端负责呈现与回传，把手机上的导航、音乐与通话接到车机屏幕上使用。

- 包名：`com.hwcar.link`
- 版本：1.3.12（versionCode 10312）
- 平台：Android 车机（车机横屏布局，其他分辨率自适应）
- 适配：华为 / 荣耀手机，兼容鸿蒙系统的投屏协议

## 功能

- 有线与无线两种连接方式：USB 数据线直连，或手机扫码后经蓝牙完成握手、认证与 WiFi 数据通道协商。
- 免码回连：连接成功过的手机再次靠近时自动连接，无需重复扫码。
- 投屏与回控：H.264 视频解码上屏，触摸、方向盘按键与媒体键回传手机。
- 音频：媒体与导航分路播放，音频焦点与手机侧联动，支持麦克风上行。
- 车型适配：内置车型列表，凯迪拉克列于首位，安装后自动识别车辆品牌并显示对应车标。
- 外观：日间 / 夜间模式跟随车机系统设置切换；首页提供「支持一下作者」入口。

## 工程结构

```
core/common     通用工具与数据结构
core/nearby     控制通道帧收发与加解密
core/auth       配对、免码认证与会话密钥
core/dmsdp      设备会话：能力交换、服务通告、时间同步、保活、音频与麦克风通道
core/hisight    投屏控制与视频流
core/session    会话编排，串起一次完整连接
platform        USB、网络、解码、蓝牙、WiFi 的安卓适配层
app             应用本体与界面
tools/desktop   在电脑 JVM 上直连真机跑完整会话的开发工具
tools/btprobe   蓝牙实测小工具
```

协议与连接流程详见 `docs/ARCHITECTURE.md`。

## 编译

环境要求：JDK 17、Android SDK（compileSdk 见 `gradle/libs.versions.toml`）。

```bash
./gradlew :app:assembleRelease
```

发布签名不随仓库分发：把 `storeFile`、`storePassword`、`keyAlias`、`keyPassword` 写入一份配置文件，用环境变量 `OPENHC_SIGNING` 指向它。

出发布包时构建脚本会校验密钥库里证书的 SHA-256 是否等于安装包自检常量（`Vault.CERT_SHA256` 与 `hwguard.c` 的 `C0`），不一致直接中止，缺签名配置也中止——避免打出装不上、或装上被判成二次打包的包。

连接参数（`openhc-identity.json`）同样不进仓库，用环境变量 `OPENHC_IDENTITY_DIR` 指向只包含该文件的目录，构建时打包进 assets；格式见 `docs/identity.example.json`。

## 权限与隐私

应用申请的权限用于连接与投屏本身：USB 访问、本地网络、蓝牙、前台服务与悬浮窗。所有数据在手机与车机之间直连传输，不上传服务器。

## 许可与来源

本项目遵循仓库内 `LICENSE` 所载协议（GNU General Public License v3.0）发布。

本项目基于 OpenHC（https://github.com/GGBondLab/OpenHC，GPL-3.0）修改而来，改动包括：包名与应用名改为 HWCar、自有界面与设计系统、车型与车标适配、设置与首连引导、安装包自检的本地实现、诊断导出与本仓库的构建发布脚本。再分发时须一并提供对应源码，并保留原作者与来源说明。

第三方组件与许可声明见 `docs/THIRD_PARTY_NOTICES.md`。
