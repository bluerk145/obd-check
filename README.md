# OBD 检测 ObdCheck

一个纯粹的 Android OBD-II 检测 App：通过蓝牙 ELM327 适配器连接车辆，实时读取车速、转速、水温、油位等 OBD 数据，做成车载仪表盘。

从 [油耗计 FuelTrack](https://github.com/bluerk145/fuel-track) 删减而来：去掉了 GPS 行程记录、加油记录与油耗统计，只保留 OBD 检测。

无广告、无账号、无云端。

## 功能

- **蓝牙 OBD 连接**：自动连接已配对的 ELM327 适配器（经典蓝牙 RFCOMM）。
- **实时仪表盘**：转速、车速大号仪表，水温、油位次卡，另附全部读数列表（PID 与更新时间）。
- **可调轮询**：设置页可调轮询间隔（0.5–10 秒）。
- **简易行程**：按车速×时间估算本次里程与最高车速，可一键重置。
- **故障码预留**：数据层已支持保存/读取 DTC（后续可接入读取）。
- **隐私**：数据只在本机，不联网。

## 技术栈

- Kotlin 2.0.21 + Jetpack Compose（Material 3）
- 极简依赖：androidx core / lifecycle / activity-compose / compose-bom
- 经典蓝牙 RFCOMM；OBD-II 模式 01 PID 查询（010C 转速 / 010D 车速 / 0105 水温 / 012F 油位）

## 构建

需要 JDK 17、Android SDK（platform 35、build-tools 35）、Gradle 8.14.x：

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
export GRADLE_USER_HOME=/path/to/gradle-home
gradle assembleDebug assembleRelease
```

产物：`app/build/outputs/apk/debug/app-debug.apk` 与 `app/build/outputs/apk/release/app-release.apk`。

release 签名需要 `keystore.properties` 与对应 `.jks`；未提供时使用默认签名。

## 使用

1. 在系统蓝牙里先把 ELM327 适配器配对。
2. 打开 App，「设备」页选中已配对的 OBD 适配器。
3. 切到「仪表盘」点「连接」，开始读取数据；「断开」或「重置行程」在顶部按钮。
4. 注意：与「油耗计」使用同一包名 `com.fueltrack.app`，不能在同一台手机上同时安装。

## 目录结构

```
app/src/main/java/com/fueltrack/app/
├── MainActivity.kt           入口 + 底部导航（仪表盘/设备/设置）
├── data/                     OBD PID 模型、SharedPreferences、轻量仓储
├── bt/                       蓝牙配对监听、ELM327 OBD 客户端
├── root/                     root 辅助执行器（预留）
└── ui/                       仪表盘/设备/设置三个 Compose 页面 + ViewModel
```

## 许可

个人项目，未附带开源许可证。如需使用请先联系作者。
