# 极雀待办 · chirrup-todo

适配 Zectrix 墨水屏设备的 Android 待办应用改版。在手机上管理待办、勾选完成，通过极趣云平台与设备保持同步；新增了**按住说话、松手入库**的语音输入。

仓库名 `chirrup` 取自英文拟声词 *chirrup*（啁啾）：鸟的短促轻快叫声，也指人欢快地说短话，正好是「极雀」加「说话就能记事」这两件事。

> 本仓库是 [passheep/android_sticky_note](https://github.com/passheep/android_sticky_note) **v0.0.17** 版本的二次开发，按 MIT 协议发布，详见下方「底包来源」。
>
> **非官方项目**：由个人基于开源代码修改，与极趣科技 / Zectrix 官方无关联，不代表其立场，也未获其背书。文中出现「Zectrix」「极趣」仅为说明适配对象。

## 底包来源

| 项 | 内容 |
| --- | --- |
| 上游项目 | [passheep/android_sticky_note](https://github.com/passheep/android_sticky_note) |
| 原作者 | **PASSHEEP**（上游 README 记载：需求、测试与验收由 PASSHEEP 负责，主要通过 Codex + GPT-5.4 协作开发完成） |
| 底包版本 | **v0.0.17**，tag `v0.0.17`，commit `49179a7`（2026-04-28） |
| 开源协议 | MIT，见 [LICENSE](./LICENSE)，保留原作者版权声明 |
| 本项目作者 | Bai |
| 当前版本 | 0.0.40 |

几点说明，避免混淆：

- 本项目从 v0.0.17 这个快照起改，**上游 v0.0.17 之后的提交没有合入**，两条线已经分叉。
- 应用 ID 仍是 `com.passheep.sticky_note`，为的是能在已装 v0.0.17 的设备上直接覆盖升级；只替换了应用显示名称、图标与界面，包名和 `namespace` 没有动。
- 下面「改动清单」里的内容由本项目作者完成，不属于上游。

## 改动清单（v0.0.17 → 0.0.40）

### 界面与交互

- 去掉顶部 ☰ 抽屉按钮、「待办清单」标题和右侧设备名，待办页整屏显示；设备切换改从设置进入。
- 三个分页顺序调整：右滑到「全部」，左滑到「已完成」。
- 长按列表空白处进入设置，短按不触发，避免误触。
- 列表底部保留半个卡片高度的永久占位，滚到底才出现，可长按进设置。
- 待办卡片改成实体墨水屏设备的单行样式：左侧小方框 + 标题；去掉右侧日期、下方优先级行与底部统计。
- 勾选框改为 Canvas 自绘：未完成是空心圆角方框，完成是实心加白色对勾。
- 每条待办（含最后一条）下方加一道中性灰虚线，与方框上下对齐、左右留白对称。
- 新增「待办字号」三档：小 / 大 / 自适应，设置内即时生效。

### 语音输入（新增）

- 右下角白色圆钮，**按住说话、松手即停**；录音时左侧显示实时波峰波谷。
- 录音为 16bit PCM WAV（`AudioRecord`），走 DeepSeek ASR（`/v1/tools/asr`，单次 ≤120 秒 / ≤8 MiB）识别。
- 识别原文再交给 `deepseek-chat` 整理成一句话标题：删掉「帮我记一下」这类套话，保留时间、地点与要做的事。
- **极速版**开关：说完直接入库，不弹预览面板；关掉则先弹面板，可改标题再存。
- **留存语料**开关：录音与转写结果落盘到本机，设置里可看条数与体积，一键导出 zip。
- DeepSeek 密钥只存本机 DataStore，仅用于语音链路，与接入平台的 API Key 相互独立；设置里可「测试连接」，调余额接口，不消耗 token。
- 密钥输入的三道兜底：停手 800ms 自动保存、离开页面强制再存一次、上传前清掉全角与零宽等脏字符。

### 图标与品牌

- 应用更名「极雀待办」（原名「智能便利贴」），共 10 处：应用名、小组件名、推送通知标题、待办长图渲染标题、语料 zip 封面、兜底标题等。
- 新图标按实物设备提取元素自绘：方形机身、屏幕里两行「小方框 + 长短不一的线条」、左下波峰波谷、右下圆形按钮、圆钮左侧小孔。
- 补齐自适应图标（`mipmap-anydpi-v26` + 五档前景），避免 Android 11 启动器把图标裁小、外围糊一圈白边；底色用 `#F0F0F0` 而非纯白，白色机身才能从背景中分出轮廓。

### 设置

- 设置改为二级菜单，一级四项：**设备切换 / API 设置 / 样式与字号 / 关于软件**。
- 「API 设置」把设备接口（平台地址、密钥、同步周期、测试连接）与语音识别（DeepSeek 密钥、极速版、留存语料）收在一页。
- 「关于软件」分三块：版本 / 作者 / 项目页（GitHub，跳本仓库）；原软件 / 原作者 / 原项目（GitHub，跳上游）；相关链接（极趣云平台、极趣科技-Wiki）。版本号改读 `PackageInfo`，不再写死。

## 界面预览

| 待办列表 | 设置 |
| --- | --- |
| ![待办列表](./imgs/todos.jpg) | ![设置](./imgs/settings.jpg) |

| API 设置 | 关于软件 |
| --- | --- |
| ![API 设置](./imgs/api.jpg) | ![关于软件](./imgs/about.jpg) |

| 桌面小组件 |
| --- |
| ![桌面小组件](./imgs/widget.jpg) |

## 使用前提

本应用不是纯离线待办，需要配合极趣云平台与墨水屏设备使用：App 通过平台 Open API 拉取设备与待办数据，并把手机上的操作同步回去。

1. 访问 <https://cloud.zectrix.com/home/api-keys> 创建 API Key。
2. App 内：长按列表空白处 → 设置 → API 设置 → 开启接入平台。
3. 填平台地址（如 `https://cloud.zectrix.com`）、填 API Key，点「测试设备接口」。
4. 回设置 → 设备切换，选要关联的设备。
5. 用语音输入还要一个 DeepSeek 密钥（<https://platform.deepseek.com>），填在 API 设置 → 语音识别，点「测试连接」。
6. 同步不及时时，开启精确闹钟权限、关闭电池优化、允许后台运行。

## 技术栈

- 语言：Kotlin
- UI：Jetpack Compose、Material 3
- 架构：MVVM + 分层数据模块
- 依赖注入：Hilt
- 网络：Retrofit、OkHttp、Kotlinx Serialization
- 配置存储：DataStore Preferences
- 本地数据库：Room
- 后台任务：WorkManager、AlarmManager
- 小组件：AppWidgetProvider、RemoteViews、RemoteViewsService
- 语音：AudioRecord + DeepSeek ASR / Chat Completions

## 项目架构

```text
app/src/main/java/com/passheep/sticky_note
├── core
│   ├── model          # Todo、Device、同步状态等领域模型
│   ├── repository     # 仓库接口
│   └── settings       # 应用配置模型与接口
├── data
│   ├── cloud          # 云端待办状态容器
│   ├── local          # Room 数据库、DAO、Entity
│   ├── network        # Retrofit/OkHttp 网络配置
│   ├── remote         # API Service、DTO、DeepSeek 客户端
│   ├── settings       # DataStore 配置持久化
│   └── sync           # 后台同步、闹钟调度、启动恢复
├── feature
│   └── app            # Compose 主界面、设置与二级页、语音浮层
├── ui
│   └── theme          # 应用主题
├── voice              # 录音器、语料落盘与导出、语音状态机
└── widget             # 桌面小组件、RemoteViews 渲染、点击行为
```

## 编译

需要 JDK 17 与 Android SDK 35：

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleRelease
```

产物在 `app/build/outputs/apk/release/`。

release 签名读取根目录的 `keystore.properties`，该文件不入库；**缺失时会降级为未签名构建**，不影响编译，但装不上。

```properties
storeFile=/absolute/path/to/your.jks
storePassword=******
keyAlias=******
keyPassword=******
```

## 下载

已发布的安装包见 [Releases](https://github.com/liubai190/chirrup-todo/releases)：当前为 `v0.0.40`。

- 文件名：`chirrup-todo-0.0.40.apk`，直接装 `minSdk 26`（Android 8.0）及以上的机器
- 应用 ID 与 v0.0.17 一致，可直接覆盖升级，原有待办与配置保留
- 仓库不存 APK（`.gitignore` 已排除），安装包只走 Release 附件，避免仓库膨胀

## 已知问题

- 平台同步失败时，待办页左下角会残留一个半出屏的加载圈，重启应用不消失；属于同步状态指示的定位问题，待修。
- 语音识别走网络，弱网下会出现「没听清」；录音超过 60 秒会自动截断，先识别这一段。

## 许可证

MIT，见 [LICENSE](./LICENSE)。原始版权归 PASSHEEP 所有，本项目的修改部分版权归 Bai 所有。

## 相关链接

- 上游项目：<https://github.com/passheep/android_sticky_note>
- 极趣云平台：<https://cloud.zectrix.com>
- 极趣科技 Wiki：<https://wiki.zectrix.com>
