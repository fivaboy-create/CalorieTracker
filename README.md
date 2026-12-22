# 一餐记 1.0.1

Android 8.0 及以上，简体中文。使用 Kotlin、Jetpack Compose、Room 和 DataStore。当前交付为个人试用的 Debug 包，使用本机调试签名，未作商店发布签名。

## 开始使用

1. 从源码生成并安装 `app-debug.apk`，首次打开后填写身体数据，选择活动强度和目标。无需注册。
2. 首页「手动补记」可直接添加食物。填写某个重量对应的**总热量**，可选填三项营养素。空白营养素按 0 统计。保存前可调整餐次和实吃比例。
3. 点击餐次右侧的加号可指定餐次。拍照或从系统相册选图后，可手动记录，也可点「识别」发送压缩图片。确认页点击食材名称修改基准数据，点克重修改整份重量。手动指定的重量优先于份量倍率，实吃比例仍然生效。
4. 在首页或历史页切换日期，点击日期回到今天。历史图显示截至今天的七天，点击柱子查看对应日期。点餐食记录可编辑，垃圾桶按钮会先显示删除确认。
5. 设置支持调整档案、切换 kcal/kJ、导出 JSON 明细或 CSV 汇总、清空历史。录入热量时统一使用 kcal。清空历史会保留档案和模型配置。导出文件不含照片和密钥，但含饮食记录，请妥善保管。应用不提供云同步或导入恢复。

## 照片识别

在「设置 → 照片识别」选择 OpenAI 兼容接口或 Gemini Flash，填写可信的 HTTPS 服务根地址、可用的视觉模型 ID 和自己的 API Key。点「测试连接」发送纯文本测试请求，再点「保存配置」。测试连接不能验证模型的图片理解能力。服务商可能计费，模型是否可用取决于账户和供应商。

- OpenAI 兼容接口默认使用 `https://api.openai.com`，自动补齐 `/v1/chat/completions`。若根地址已包含版本后缀，则仅追加 `/chat/completions`。
- 使用 [DeepSeek 图像理解](https://api-docs.deepseek.com/zh-cn/guides/vision/)时，选择「OpenAI 兼容」，将服务地址设为 `https://api.deepseek.com`，模型填写 `deepseek-flash`。应用会使用官方的 `/chat/completions` 路径。粘贴完整的 Chat Completions 地址时也会消除重复后缀。
- Gemini 默认使用 `https://generativelanguage.googleapis.com`，请求路径为 `/v1beta/models/{model}:generateContent`。
- 密钥保存在 Android Keystore 保护的加密偏好中。切换地址或服务时请重新填写密钥。留空保存可移除当前地址的密钥。应用未启用 HTTP 内容日志。
- 如果保存的密钥无法解密，应用会重建本地识别密钥存储并显示重置提示。此时需重新填写先前保存的各服务密钥。档案、模型地址和饮食记录会保留。
- 点击识别才会把压缩图片发给所选服务商。处理时校正 EXIF、限制长边 1280 像素、以 JPEG 质量 80 编码。应用私有副本随记录删除，系统相册原图不受影响。
- 未配置密钥、网络出错、未发现食物或响应无法解析时可以转手动录入。解析失败或超时最多自动重试一次。遇到 HTTP 429 或 5xx 会等待 1 秒再重试一次，遇到明确的安全拦截或输出截断则直接提示。

本应用提供的热量与营养素数据由 AI 视觉估算生成，仅供日常饮食记录参考，不构成医疗诊断、营养处方或临床控糖/称重指导。

## 从源码构建

需要 Android SDK Platform 35、Build Tools、JDK 17 或兼容版本。可在 Android Studio 打开项目根目录。命令行构建前设置 ANDROID_HOME 或在项目根的 local.properties 指定 sdk.dir。Gradle Wrapper 为 8.11.1，Java/Kotlin 字节码目标为 17，本次构建使用本机 JDK 21。

Windows 推荐从项目根目录运行以下命令。脚本遇到中文路径时会在 TEMP 创建指向项目的英文路径联接，避免 Java 测试进程读错类路径。首次运行需联网获取依赖。

```powershell
.\build.ps1
```

如果 Maven Central 直连不可用，可以使用 `.\build.ps1 -Mirror` 让 Gradle 优先从阿里云公共仓库解析 Maven Central 依赖。Google Maven 仍使用官方源。标准 Gradle 命令如下。

```sh
./gradlew testDebugUnitTest assembleDebug lintDebug
```

- 安装包位于 `app/build/outputs/apk/debug/app-debug.apk`。
- 单元测试和 Lint 报告位于 `app/build/reports/`。
- Room v1 结构位于 `app/schemas/`。包名为 `com.example.calorietracker`。
- 摄像与确认页共享草稿 ViewModel，首页和历史页共享日期与数据库订阅。应用被系统终止后，已保存记录保留，未保存的草稿不会恢复。
- 按需求文本约定，清淡模式下每个子项减少 15% 脂肪，最多减少 5 g。份量和实吃比例始终由基准值重算。

- 增删食材或修改基础营养后，热量区间按当前合计值的 85%–115% 重算。更改基础重量会清除该食材的手动重量覆盖。
- 执行 `./gradlew connectedDebugAndroidTest` 可在已连接的测试设备上验证密钥损坏及丢失恢复。测试使用独立的偏好文件与密钥别名。
- 执行 `./gradlew assembleRelease` 可构建开启 R8 和资源收缩的未签名 Release 包。正式分发前需自行签名。仓库不包含密钥、APK 或测试照片。

## 本次验证

- 35 项 JVM 测试通过，另有 2 项 Android 密钥恢复测试通过。JVM 测试覆盖目标计算、调整、时间边界、异常响应、两种协议请求与重试。PRD 示例得到 2233 kcal，蛋白质 167 g、碳水 225 g、脂肪 74 g。
- Lint 为 0 错误、14 条版本相关提示。Debug 构建和测试已通过。Release 首次收缩时缺少 Tink 引用的静态检查注解，已补充编译依赖，仍需重新验证 Release 构建。
- Android 16 模拟器验证了首次建档、拍照、相册选图、无密钥转手动、克重与比例修改、重启持久化、趋势、JSON/CSV 导出、单条删除和历史清空。压缩后的竖图实测为 591 × 1280。
- 网络协议回归测试使用模拟响应，不需要真实 API Key。少量样本的识别结果不能说明可靠的准确率。尚未验证实体手机相机兼容性。
