# HWCar

HWCar 是运行在安卓车机上的 HiCar 接收端。手机通过 USB 数据线或无线方式连接车机后，画面、声音与触摸控制由车机端负责呈现与回传，把手机上的导航、音乐与通话接到车机屏幕上使用。

- 包名：`com.hwcar.link`
- 版本：0.8（versionCode 800）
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

发布签名不随仓库分发：把 `storeFile`、`storePassword`、`keyAlias`、`keyPassword` 写入一份配置文件，用环境变量 `OPENHC_SIGNING` 指向它；未提供时输出未签名包。

连接参数（`openhc-identity.json`）同样不进仓库，用环境变量 `OPENHC_IDENTITY_DIR` 指向只包含该文件的目录，构建时打包进 assets；格式见 `docs/identity.example.json`。

## 权限与隐私

应用申请的权限用于连接与投屏本身：USB 访问、本地网络、蓝牙、前台服务与悬浮窗。所有数据在手机与车机之间直连传输，不上传服务器。

## 许可

本项目遵循仓库内 `LICENSE` 所载协议发布，第三方组件与许可声明见 `docs/THIRD_PARTY_NOTICES.md`。
