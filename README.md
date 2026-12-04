# AI智能学习机 · Android 开发版

适用于 Android 10 及以上。安装调试 APK 后可直接进入学习台，不用注册账号。首次使用可在“数学辅导”输入 `2(x+3)=14`，选择“查看思路”，再展开步骤。选择“加入错题本”后，可在首页的错题本重练。

## 摄像头与图片

“实时识题”按需申请相机权限。对准印刷题目并保持稳定，单区域且数学引擎支持的题会自动进入提示。多区域可以手选，识别文字可编辑。也可导入图片。浅色纸张与较深背景对比清楚时，应用会预选纸张四角。可拖动四角调整，确认后进行透视校正和识别。作业批改支持逐行“算式 = 学生答案”。请核对 OCR 后再确认批改。系统语音需要设备安装离线语音包。

## AI 配置

家长进入“AI模型管理”设置 PIN。支持固定版本 Qwen 候选模型下载、续传与校验，以及自有 MediaPipe 文本模型导入。模型权重独立于 APK。完全离线模式优先使用本机。选择自建服务时请配置带访问控制的 HTTPS OpenAI 兼容完整地址、模型名称及令牌，Ollama 可在家长管理的认证代理后提供该路由。“AI老师”每次发送前提示目的主机及文字范围。摄像头和录音不会作为聊天请求附件发送。

家长可以另行启用 OpenRouter 免费路由，或使用具有服务端硬限额的专用付费密钥。高精度模式每次发送都需家长 PIN。默认完全免费模式不会自动切换到第三方接口。

## 编译与测试

安装 JDK 17、Android SDK Platform 35、Build Tools 35 和 Gradle 8.11.1。在 Windows 工程目录执行 `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest`。设置 ANDROID_HOME 或在本机 local.properties 中指定 SDK。打开 Android Studio 时选择本目录。APK 在 app/build/outputs/apk/debug/。

数学回归入口是 tests/MathTest.java。设备测试入口是 DeviceChecks，须先安装应用与测试 APK，再运行 `adb shell am instrument -w cn.study.machine.test/cn.study.machine.DeviceChecks`。界面回归脚本 tests/ui-smoke.ps1 仅接受专用模拟器序列号。

各阶段证据和待完成项见 docs/DEVELOPMENT_PLAN.md 与 docs/TEST_REPORT.md。

## dev.3 回归入口

tests/PageOutlineTest.java 与 tests/FocusTest.java 分别验证纸张四角定位和清晰度门限。tests/wide-import.ps1 的 -Perspective 开关启用倾斜纸张样图。tests/camera-smoke.ps1 需要将 tests/fixtures/camera-equation.jpg 作为 Android Emulator 的 imagefile 后置摄像头输入。此脚本只用于项目专用模拟器。
