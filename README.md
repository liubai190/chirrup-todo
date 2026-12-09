# 极雀待办 · chirrup-todo

适配 Zectrix 墨水屏设备的 Android 待办应用改版。在手机上管理待办、勾选完成，通过极趣云平台与设备保持同步；新增了**按住说话、松手入库**的语音输入。

仓库名 `chirrup` 取自英文拟声词 *chirrup*（啁啾）：鸟的短促轻快叫声，也指人欢快地说短话，正好是「极雀」加「说话就能记事」这两件事。

> 本仓库包含两端：**Android 版**在仓库根目录，**电脑版**（Windows / Neutralinojs）在 [`pc/`](./pc/)。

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
| 当前版本 | 0.0.56 |

几点说明，避免混淆：

- 本项目从 v0.0.17 这个快照起改，**上游 v0.0.17 之后的提交没有合入**，两条线已经分叉。
- 应用 ID 仍是 `com.passheep.sticky_note`，为的是能在已装 v0.0.17 的设备上直接覆盖升级；只替换了应用显示名称、图标与界面，包名和 `namespace` 没有动。
- 下面「改动清单」里的内容由本项目作者完成，不属于上游。

## 改动清单（v0.0.17 → 0.0.56）

### 界面与交互

- 去掉顶部 ☰ 抽屉按钮、「待办清单」标题和右侧设备名，待办页整屏显示；设备切换改从设置进入。
- 分页从左到右：**所有项 / 待办项 / 设置中心**，开机停在中间的「待办项」；右滑看全部，左滑进设置，设置页再右滑退回。
- 「已完成」独立分页取消（0.0.53）：完成的事留在「所有项」里、排在未完成之后（`sortedBy { completed }` 稳定排序）。
- 长按进设置的旧手势和它预留的底部空白一并删掉（0.0.53）；设置页从 0.0.54 起并入主页翻页器第三页，不再有独立标题栏。
- 设置页去掉白色卡片与「进入」二字，四项直接落在页面背景上，字号放大到 18sp / 13sp；实体返回键先退回待办页，不会退出应用。
- 下拉新建阈值收紧到 60dp（M3 自带的下拉刷新写死 80dp），自己接管 `NestedScrollConnection`，只累计手指拖动、松手清零，设置页不接这个手势。
- 待办卡片改成实体墨水屏设备的单行样式：左侧小方框 + 标题；去掉右侧日期、下方优先级行与底部统计。
- 勾选框改为 Canvas 自绘：未完成是空心圆角方框，完成是实心加白色对勾。
- 每条待办（含最后一条）下方加一道中性灰虚线，与方框上下对齐、左右留白对称。
- 新增「待办字号」三档：小 / 大 / 自适应，设置内即时生效。
- 新建**和编辑**都默认只显示标题：日期/时间/优先级/重复/关联信息默认折叠，展开入口是标题栏右侧那一个箭头符号（和电脑版一致，不占一行文字）。折叠状态下弹层高度贴合内容（不再固定 96% 屏高、留一大片空白），展开后才拉到 96% 并支持滚动。
- 「打开待办时自动弹键盘」开关（样式与字号页，字号下面，默认开）：打开后新建或编辑待办，光标直接落在标题末尾并拉起键盘。
- 底部弹层是自建的（`AnimatedVisibility` + `WindowInsets.ime`），不再用 M3 的 `ModalBottomSheet`。原因：后者跑在独立 Dialog 窗口里，键盘一起那个窗口就被 resize，弹层位置和高度同帧重算，怎么调时机都会「顿」一下；自建版直接在 Activity 窗口内，位移交给 EnterTransition、键盘高度交给 ime inset 逐帧推动，两者同帧起步。

### 离线只读（v0.0.55）

- 断网时不再白屏：每次同步成功把整份列表写成 `filesDir/todos_snapshot.json`（`AtomicFile`，写到一半断电也不会把旧快照弄坏），冷启动先把快照摆上来，联网成功后照常覆盖。原来拉取失败会 `clearOnFailure = true` 直接把内存列表清空，现在改成保留。
- 离线判定看两件事：系统网络可用性（`ConnectivityManager` 默认网络回调，断网即时切）和最近一次拉取结果。网络通但请求失败，先给一次机会，连挂两次才认；恢复联网一次成功就退出只读。平台没配置不算离线，那是「未配置」，另有引导。
- 只读是真只读：点卡片弹「待办详情」，全字段文字版、右上角「离线只读」角标、底部只有「关闭」，没有输入框；勾选框、下拉新建、语音都不响应。
- 左下角挂一条「离线 · 上次同步 MM-dd HH:mm」，位置就是录音波峰波谷那一格——离线录不了音，两者不会同时出现。这个时间取的是**最后一次同步成功**，不是退出 App 的时刻，可能差几小时。
- 麦克风离线时变灰，点一下提示「离线状态，语音整理用不了」。
- 恢复联网后以云端为准：离线期间别的设备改过的东西这一下会刷过来，属于预期行为，不是数据丢失。
- 桌面小组件这一轮没做，离线时仍不显示（它走的是另一个网络快照接口 `snapshotTodos`）。

### 语音输入（新增）

- 右下角白色圆钮，**按住说话、松手即停**；录音时左侧显示实时波峰波谷。
- 录音为 16bit PCM WAV（`AudioRecord`），走 DeepSeek ASR（`/v1/tools/asr`，单次 ≤120 秒 / ≤8 MiB）识别。
- 识别原文再交给 `deepseek-chat` 整理成一句话标题：删掉「帮我记一下」这类套话，保留时间、地点与要做的事。
- **极速版**开关：说完直接入库，不弹预览面板；关掉则先弹面板，可改标题再存。
- **留存语料**开关：录音与转写结果落盘到本机，设置里可看条数与体积，一键导出 zip。
- DeepSeek 密钥只存本机 DataStore，仅用于语音链路，与接入平台的 API Key 相互独立；设置里可「测试连接」，调余额接口，不消耗 token。
- 密钥输入的三道兜底：停手 800ms 自动保存、离开页面强制再存一次、上传前清掉全角与零宽等脏字符。

### 选中文字添加（新增，v0.0.43）

- 在浏览器、阅读类应用里长按选中一段文字，系统选择菜单里会多出 **极雀待办**（跟「便签」「百度地图」同一个 PROCESS_TEXT 入口，可能要展开右侧「更多」才看得到）。
- 点它先弹一个半透明小窗：文字已经填好，**一下「保存」就入库**，不切界面、不复制粘贴；想挑日期或优先级点「更多选项」，转去主界面的新增弹层，文字带过去。
- 弹窗里标题可改；选中多段带换行的文字在保存时会压成一行（`\s+` → 空格）。
- 实现：`feature/process/ProcessTextActivity.kt` + 清单里注册 `android.intent.action.PROCESS_TEXT`；主界面新增 `EXTRA_OPEN_QUICK_EDITOR_TITLE`，`MainViewModel.openQuickEditor(initialTitle)` 预填标题。
- 顺带修了一个老问题：主界面已经在跑时，外部 intent（小组件「新建/打开待办/设置」、选字转过来）原来**不生效**——Compose 里直接读 `activity.intent`，`onNewIntent` 换了 intent 也不重走那段逻辑。现在改成 `onCreate`/`onNewIntent` 统一消费 extra、落成状态位再由 `LaunchedEffect` 处理，并且转主界面时补 `CLEAR_TOP|SINGLE_TOP`（只给 `NEW_TASK` 时系统只把 task 提前台，`onNewIntent` 根本不调用）。

### 图标与品牌

- 应用更名「极雀待办」（原名「智能便利贴」），共 10 处：应用名、小组件名、推送通知标题、待办长图渲染标题、语料 zip 封面、兜底标题等。
- 新图标按实物设备提取元素自绘：方形机身、屏幕里两行「小方框 + 长短不一的线条」、左下波峰波谷、右下圆形按钮、圆钮左侧小孔。
- 补齐自适应图标（`mipmap-anydpi-v26` + 五档前景），避免 Android 11 启动器把图标裁小、外围糊一圈白边；底色用 `#F0F0F0` 而非纯白，白色机身才能从背景中分出轮廓。

### 墨水屏图标（v0.0.44 ~ v0.0.52）

- 墨水屏上灰度色块容易糊成一片，屏幕区域用 `#E9E9E9` 会和机身白底拉不开。另出一版**屏幕纯白**的图标，机身、描边、喇叭孔、圆钮、外框位置与彩色版逐像素一致（不是重画的，是对现版 PNG 的屏幕区域做换色）。
- 描边最终定档：**机身外框与屏幕框同为 14 单位**（真机约 3.2px，与系统相机图标的 4px 观感对齐）。中途试过 5 / 8 / 10 / 16 / 18 / 22 六档，教训是**内外框必须一起加粗**——只加粗屏幕那圈，观感立刻变成「内框比外框粗」，用户一眼就看出来。
- 两行待办的小方框保持原来的细描边，不跟着加粗；描边变粗后待办方框与横线整体右移，避免被边框压住。
- 判断依据是厂商白名单（文石 `onyx`/`boox`、掌阅 `zhangyue`/`ireader`、海信 `hisense`、大我 `bigme`），但**只在出图时参考，运行时不再切换**：
  - 试过用两个 `activity-alias` 在首次启动时切图标，三次踩坑后放弃——alias 的启用状态是**持久化**的，覆盖安装不重置（会把桌面入口关没）；系统在卸载界面 / 文件管理器 / 多任务里只认包级 `android:icon`，alias 切不到那些位置。
  - 定案（v0.0.49）：桌面入口直接挂在 `MainActivity` 上，`application` 与入口统一用白底那版；`EinkIconSwitcher` / `EinkIconRefreshReceiver` 已删除。灰底那套资源留在 mipmap 里备查，不再引用。

### 设置

- 设置改为二级菜单，一级四项：**设备切换 / API 设置 / 样式与字号 / 关于软件**。
- 「API 设置」把设备接口（平台地址、密钥、同步周期、测试连接）与语音识别（DeepSeek 密钥、极速版、留存语料）收在一页。
- 「关于软件」分三块：版本 / 作者 / 项目页（GitHub，跳本仓库）；原软件 / 原作者 / 原项目（GitHub，跳上游）；相关链接（极趣云平台、极趣科技-Wiki）。版本号改读 `PackageInfo`，不再写死。

### 内部整理（v0.0.56，无功能变化）

- `AppShellScreen.kt` 从 **2991 行**拆成同 package 的 11 个文件：`AppShellScreen` 252 / `TodosPage` 586 / `TodoSheets` 636 / `SettingsPages` 333 / `VoicePanel` 333 / `DeviceSwitchPage` 186 / `PickerField` 183 / `TodoFormat` 134 等。
- 删掉整层 `data/local/`（Room 数据库、DAO、Entity、`Converters`、`DatabaseModule`）与 `SyncQueue` / `Device` 系列仓储。云端同步早就是唯一路径，这套本地库建了不用，一直空转。
- 删掉 Glance 桌面小组件（`StickyNoteGlanceWidget` / `StickyNoteWidgetActions`），与上面一套去掉的 Room 依赖同步移除。
- 新增 `TodoFormatTest` 单测；新增 `tools/`：图标生成、DeepSeek 契约同步（`_sync_deepseek.py` 写 `>>> GEN` 标记段）、PC 副本一致性校验。
- 合计 54 个文件、+3347 / −4883 行。**界面、交互、网络行为与本版 0.0.55 完全一致**，可原地覆盖升级。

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
2. App 内：左滑进入设置 → API 设置 → 开启接入平台。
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

已发布的安装包见 [Releases](https://github.com/liubai190/chirrup-todo/releases)：当前为 `v0.0.56`，一个 Release 里同时放两端。

- 手机端：`chirrup-todo-0.0.56.apk`，直接装 `minSdk 26`（Android 8.0）及以上的机器
- 电脑端：`ChirrupTodo-1.2.1-win_x64.zip`，Windows 10/11 x64，解压后运行 `ChirrupTodo/ChirrupTodo-win_x64.exe`（依赖 WebView2）
- 应用 ID 与 v0.0.17 一致，可直接覆盖升级，原有待办与配置保留
- 仓库不存 APK / zip（`.gitignore` 已排除），安装包只走 Release 附件，避免仓库膨胀

## 后端字段约定

`PUT /open/v1/todos/{id}` 的响应里 `status` 是 `null`（`GET /open/v1/todos` 与 `POST /open/v1/todos` 会给数字）。因此：

- `RemoteTodoDto.status` 声明为可空，判断完成状态一律用 `completed`，不要依赖 `status`；
- OkHttp 的 `Json` 开了 `coerceInputValues = true`，非空字段收到显式 `null` 时回落到默认值，不会再因为一个 `null` 让整个响应解析失败；
- 序列化异常不再原样弹给用户，统一转成中文提示（原因仍打到 logcat）。

## 已知问题

- 语音识别走网络，弱网下会出现「没听清」；录音超过 60 秒会自动截断，先识别这一段。

> 旧版这里记过一条「同步失败时左下角残留半出屏加载圈」。2026-11-30 实测：那个彩色圆环是 `com.fooview.android.fooview`（FV 文件管理器）的悬浮球，窗口 `mFrame=[-27,1750][111,1888]`，左边 27px 本来就在屏幕外，与本应用无关，条目已删。

## 许可证

MIT，见 [LICENSE](./LICENSE)。原始版权归 PASSHEEP 所有，本项目的修改部分版权归 Bai 所有。

## 相关链接

- 上游项目：<https://github.com/passheep/android_sticky_note>
- 极趣云平台：<https://cloud.zectrix.com>
- 极趣科技 Wiki：<https://wiki.zectrix.com>
