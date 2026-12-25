# 腕上智学（WanShangZhiXue）— 安卓智能手表 AI 拍照搜题助手

专为 **CD20 Max（W527）** 等 **Android 9（API 28）** 方形触摸屏智能手表打造的原生 Java + XML 轻量级 AI 学习助手，官方直连 **DeepSeek API**，不依赖 Google Play 服务、不需要 Root 权限、无需绑定手机即可独立使用。

---

## 一、DeepSeek 官方 API 核实说明

根据 DeepSeek 官方文档最新规范：
- **默认 Base URL**：`https://api.deepseek.com`
- **对话与识图接口**：`POST https://api.deepseek.com/chat/completions`
- **默认模型**：`deepseek-flash`（由 `DeepSeek-V4.1-Flash-1214` 提供服务，**原生支持多模态图像理解与深度思考模式**；旧名称 `deepseek-chat` / `deepseek-reasoner` 已停止服务，`deepseek-v4-flash-vision-exp` 已并入 `deepseek-flash`）
- **可选高阶模型**：`deepseek-v4-pro`（也支持在设置中输入任意兼容模型名称）
- **图片上传格式**：OpenAI 兼容 `content` 数组中的 `image_url`（`data:image/jpeg;base64,...`），支持通过设置调节 `detail`（`low` / `auto` / `high`）
- **深度思考参数**：开启时发送 `"thinking": {"type": "enabled"}, "reasoning_effort": "high"`，流式解析 `delta.reasoning_content` 与 `delta.content`；关闭时发送 `"thinking": {"type": "disabled"}` 实现快速响应
- **OCR 备用接口**：当用户切换到不支持图片的模型时，自动或手动调用 `POST https://api.deepseek.com/v1/tools/ocr`（`multipart/form-data`，`purpose=text_recognition`）识别文字后再提交解题

---

## 二、项目结构

```text
WanShangZhiXue/
├── .github/workflows/build-apk.yml          # GitHub Actions 云端一键编译 APK
├── settings.gradle / build.gradle           # Gradle 8.4 + AGP 8.2.2 配置
├── app/
│   ├── build.gradle                         # minSdk 28 / compileSdk 34 / OkHttp 4.12
│   ├── proguard-rules.pro                   # Release R8 混淆与体积压缩（APK 约 2~3MB）
│   └── src/main/
│       ├── AndroidManifest.xml              # 权限、FileProvider、HTTPS 网络安全配置
│       ├── java/com/wanshang/zhixue/
│       │   ├── security/SecureKeyStore.java # Android Keystore AES-256-GCM 密钥保护
│       │   ├── data/
│       │   │   ├── AppPreferences.java      # 全局配置与默认系统提示词构造
│       │   │   ├── Conversation.java        # 会话实体
│       │   │   ├── ChatMessage.java         # 消息实体
│       │   │   └── HistoryDbHelper.java     # 本地 SQLite 历史/收藏/错题本
│       │   ├── api/
│       │   │   ├── DeepSeekClient.java      # OkHttp 异步请求、SSE 流式、Vision、OCR、连通测试
│       │   │   └── ApiErrorMapper.java      # 400/401/402/429/500/503/504 与弱网异常映射
│       │   ├── ime/
│       │   │   ├── PinyinDictionary.java    # 内置离线中文拼音与九宫格 T9 词库
│       │   │   └── WatchKeyboardView.java   # 小屏备用键盘（拼音九宫格选字/英文/数理符号）
│       │   ├── util/
│       │   │   ├── ImageUtils.java          # 防 OOM 采样解码、EXIF 校正、裁剪旋转、智能压缩
│       │   │   └── MathFormatter.java       # LaTeX 公式转易读 Unicode + 分段高亮渲染
│       │   └── ui/
│       │       ├── MainActivity.java        # 手表深色极简首页
│       │       ├── CameraActivity.java      # Camera2 + Camera1 自动降级取景与相册选图
│       │       ├── ImageEditActivity.java   # 题目预览、裁剪、旋转、重拍
│       │       ├── CropOverlayView.java     # 小屏友好四角拖拽裁剪框
│       │       ├── ChatActivity.java        # 连续对话、流式输出、停止/重试/复制/收藏/错题本
│       │       ├── ChatAdapter.java         # 消息列表适配器
│       │       ├── HistoryActivity.java     # 历史记录、收藏夹、错题本管理
│       │       └── SettingsActivity.java    # 12 项完整设置与连接测试
│       └── res/
│           ├── layout/                      # 6 套页面布局 + 2 套列表项布局
│           ├── drawable/ & mipmap-anydpi-v26/ # 矢量自适应图标与深色圆角组件
│           ├── values/ & values-sw240dp/ & values-sw360dp/ & values-sw420dp/ # 多分辨率适配
│           └── xml/                         # HTTPS 安全配置与 FileProvider 路径
```

---

## 三、APK 编译与安装教程

### 方式 A：Android Studio 本地编译（推荐）
1. 解压 `WanShangZhiXue_AndroidProject.zip`。
2. 打开 **Android Studio**（Giraffe / Hedgehog / Jellyfish 及以上，内置 JDK 17）。
3. 选择 **File → Open**，选中解压后的 `WanShangZhiXue` 目录，等待 Gradle Sync 自动下载依赖（仅需 `appcompat`、`recyclerview`、`exifinterface`、`okhttp` 4 个轻量库）。
4. **编译测试版 APK**：点击菜单 **Build → Build Bundle(s) / APK(s) → Build APK(s)**，产出路径：`app/build/outputs/apk/debug/app-debug.apk`。
5. **编译正式压缩版 APK（推荐，体积约 2.5MB）**：点击 **Build → Generate Signed Bundle / APK → APK**，创建或选择 keystore，勾选 **release** 即可产出开启 R8 压缩与资源裁剪的正式包。

### 方式 B：GitHub Actions 云端零环境编译（无需本机安装 Android Studio）
1. 在 GitHub 新建一个私有或公开仓库，将解压后的 `WanShangZhiXue` 内全部文件推送到 `main` 分支。
2. 进入仓库 **Actions** 页面，工作流 **Build Watch APK**（`.github/workflows/build-apk.yml`）会自动使用云端 JDK 17 + Gradle 8.4 编译。
3. 编译完成后（约 2 分钟），在页面底部 **Artifacts** 下载 `WanShangZhiXue-debug-apk` 解压即可得到可安装的 `.apk`。

### 方式 C：命令行编译
在已安装 JDK 17、Android SDK（API 34）与 Gradle 8.4 的电脑上执行：
```bash
cd WanShangZhiXue
gradle assembleDebug
# 输出文件：app/build/outputs/apk/debug/app-debug.apk
```

### 安装到 CD20 Max（W527）手表
- **方法 1（ADB 安装，最稳妥）**：
  1. 在手表【设置 → 关于手表】连续点击“版本号”开启开发者模式，并打开 **USB 调试**（或无线 ADB 调试）。
  2. 用磁吸数据线连接电脑（或 `adb connect <手表IP>:5555`），执行：
     ```bash
     adb devices
     adb install -r app/build/outputs/apk/debug/app-debug.apk
     ```
- **方法 2（手表本地安装）**：
  1. 通过蓝牙、数据线或局域网将 `app-debug.apk` 复制到手表 `Download` 目录。
  2. 在手表文件管理器中点击 APK，允许“安装未知来源应用”完成安装。

---

## 四、Android 9（API 28）兼容性测试方案

| 测试项 | 验证方法 | 预期通过标准 |
| :--- | :--- | :--- |
| 1. 安装与 ABI 兼容 | 在 32 位（armeabi-v7a）与 64 位（arm64-v8a）Android 9 设备安装 | 无 `INSTALL_FAILED_NO_MATCHING_ABIS`，无需 GMS 正常启动 |
| 2. 多分辨率适配 | 在 240×240、320×320、360×360、400×400、480×480 方形屏检查首页与聊天页 | 无横向滚动条、无文字截断、按钮触摸区域清晰 |
| 3. Keystore 密钥保护 | 在设置保存 API Key，重启手表后重新打开 | Key 正常解密加载，Logcat 中无明文 `sk-` 输出 |
| 4. 摄像头与降级 | 打开拍照搜题，测试预览、对焦、拍摄、退出释放；在仅支持 LEGACY 的设备上测试 | Camera2 正常取景或自动切换 Camera1，退出后相机进程释放 |
| 5. 裁剪旋转与 OOM | 连续拍摄 500 万像素照片并旋转、裁剪、发送 5 次 | `RGB_565` 采样与回收生效，无 `OutOfMemoryError` |
| 6. DeepSeek 识图与流式 | 开启流式输出拍摄数学公式题 | 逐步显示答案，LaTeX 自动转 `× ÷ √ ² ≤ ≥`，结构分 5 段高亮 |
| 7. 停止与重新生成 | 生成中途点击【停止】，随后点击【重新生成】 | OkHttp `Call.cancel()` 立即中止连接，无重复消息 |
| 8. 非视觉模型 OCR 备用 | 切换模型并触发图片不支持错误 | 提示切换 `deepseek-flash` 或自动调用 `/v1/tools/ocr` 识字解答 |
| 9. 内置小屏键盘 | 点击输入框旁【键】按钮，使用九宫格拼音（如 `748983`→`shuxue`）选字并插入数学符号 | 候选词正确上屏汉字，英文/数理模式切换顺畅，不遮挡输入框 |
| 10. 弱网与异常提示 | 断网、填写错误 Key、模拟超时 | 给出清晰中文错误提示，不崩溃、不卡死 UI 线程 |

---

## 五、常见故障解决方案

1. **安装提示“解析包出错”或“不兼容”**
   - 确认手表 Android 版本为 **Android 9（API 28）或更高**；确认下载的 APK 完整未损坏；若使用 Release 包请确保已完成 V1+V2 签名（Debug 包默认已签名可直接安装）。
2. **拍照界面黑屏或画面旋转 90°**
   - 请在手表【设置 → 应用管理 → 腕上智学 → 权限】确认已授予**摄像头**权限。
   - 若手表相机驱动对 Camera2 支持不完整，应用会自动回退至 Camera1；拍摄后在预览页点击【旋转】即可一键校正方向，也可直接点击【相册】选图。
3. **提示“HTTPS 安全连接失败 (SSLException)”**
   - 手表断电或未插卡时系统日期可能恢复到出厂年份，导致 SSL 证书校验失败。请在手表【设置 → 日期和时间】开启自动同步网络时间。
4. **提示 401 / 402 / 429 错误**
   - `401`：API Key 填错或已吊销，请重新复制并在设置页点击【测试 API 连接】。
   - `402`：DeepSeek 开放平台余额不足，请充值后重试。
   - `429`：请求过于频繁，等待数秒后重试。
5. **手表没有系统中文输入法**
   - 直接点击聊天页输入框左侧的 **【键】** 按钮，即可呼出应用内置的**中文拼音九宫格 + 英文 + 数学符号小屏键盘**，支持真实汉字候选词转换，无需安装第三方输入法。
6. **图片模糊导致 AI 拒答或识别偏差**
   - 保持手表摄像头距离纸面 15~25cm，点击【对焦】后再拍；在预览页用蓝色裁剪框只框选目标题目；必要时在【设置 → 图片上传清晰度】切换为**高清**。
