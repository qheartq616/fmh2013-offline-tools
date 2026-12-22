# FMH 2013 安卓离线适配工具

本地构建 FMH 2013 v4.3 的离线适配版 4.3.1。仓库仅包含工具、差异指令和坐标测试。需自行提供对应的原始 APK 和纯资源包。无存档导入步骤，不需要上传个人文件。

## 功能

- 首次启动时在应用私有目录准备数据库和高清资源，安装完成后才启用数据目录。
- 保持画面比例，按游戏视图映射触点，过滤黑边点击。在支持的设备上使用 Android 13 及以上的着色器改善非整数缩放。
- 将指定版本 ARM 库的一处加载地址计算改为位置无关形式。仍需 32 位 ARM 支持或系统翻译层。无法由此生成原生 ARM64 游戏引擎。
- 使用独立包名 `com.sigames.fmh2013.offline`，不申请联网和共享存储写入权限。在线服务与内购不在测试范围内。

## 本机构建

使用 Python 3.11+、JDK 17、[Apktool 3.0.3](https://github.com/iBotPeaches/Apktool/releases/tag/v3.0.3)、Android SDK Platform 35 和 Build Tools 35。将 java 和 javac 加入 PATH。将 APK、高清资源、签名材料和产物放在仓库外。脚本按 SHA-256 校验原始 APK、retina_pics.zip 和 Apktool，支持的精确版本见 build.py。不要传入整机备份或包含存档的外层压缩包。

~~~powershell
python -m pip install -r requirements.txt
$tools = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0'
$android = Join-Path $env:ANDROID_HOME 'platforms/android-35/android.jar'
python build.py --apk ../original.apk --retina ../retina_pics.zip --apktool ../apktool_3.0.3.jar --android $android --tools $tools --out ../unsigned.apk
~~~

脚本会执行坐标测试、验证 ZIP 完整性和对齐，输出未签名 APK。用自己的本地签名密钥签名后再安装。请保留签名密钥用于后续更新，切勿提交密钥或密码。

~~~powershell
& "$tools/apksigner.bat" sign --ks ../local.jks --out ../offline.apk ../unsigned.apk
& "$tools/apksigner.bat" verify --verbose ../offline.apk
~~~

同包名应用须使用相同签名才能覆盖更新。卸载会清除私有存档。测试覆盖坐标往返与构建检查，仍需在目标手机上确认启动、读档、画面与触控。
