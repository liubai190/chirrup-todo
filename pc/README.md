# 极雀待办 · 电脑版（ChirrupTodo）

一款基于 Neutralinojs 构建的 Windows 桌面待办窗，与手机端「极雀待办」共用 `cloud.zectrix.com` 的同一套接口。

> 本项目基于 [twinkle10010/zectrixPCTools](https://github.com/twinkle10010/zectrixPCTools) 二次开发。上游作者 **twinkle10010**（另有 [lllll081926i](https://github.com/lllll081926i) 贡献设置与编辑流程），原始项目地址见上方链接；上游未声明开源许可证，本项目对上游代码不主张任何权利，详见文末「来源与许可」。
>
> **非官方项目**：由个人基于公开代码修改，与极趣科技 / Zectrix 官方无关联，不代表其立场，也未获其背书。文中出现「Zectrix」「极趣」仅为说明适配对象。

<img width="1611" height="1323" alt="界面截图（上游版本）" src="https://github.com/user-attachments/assets/2594bb0c-bf2f-4c5e-bd6d-1f1a80cf99b5" />
<img width="2031" height="1296" alt="界面截图（上游版本）" src="https://github.com/user-attachments/assets/1a25b2da-0799-4629-a704-5a271a32b30a" />


## 最近更新（2026-11-30 ~ 12-01）

- **列表不再显示日期**：标题下方那行灰色日期去掉。`dueDate` / `dueTime` 数据照旧提交、照旧参与「只在将来」过滤，只是不显示。
- **列表限高 + 自绘滚动条**：条数超过一屏时右侧出现滚动条，不再把底部喇叭孔和语音圆钮顶出机身。Windows 11 的 Fluent 滚动条不交互时根本不绘制（占位在、像素没有），所以关掉原生、改成自绘；没溢出时整条隐藏。
- **× 关闭行为可选**：设置里可选「关闭并退出」（默认）或「只关窗口」；后者进程、托盘、热键扩展都留着，随时点托盘或按 Alt+C 回来。
- **Alt+C 改成开关**：窗口在前面时再按一下收进后台（不是退出），窗口藏在后台或应用没在跑时按下则唤出/拉起。
- **Alt+V 新建待办 + 回车保存**：只在窗口有焦点时生效，不做全局热键；编辑弹窗里的中文候选上屏不会误触发保存。

## 功能特性

- **快捷键拉起**：`Alt+C` 把窗口叫到前面；**再按一下收进后台**（不退出进程）
- **快捷键新建**：窗口在前台时 `Alt+V` 直接开「创建待办」，光标已落在标题框，打完字按回车即存
- **待办管理**：创建、编辑、完成、删除待办事项
- **优先级支持**：低/中/高三种优先级
- **云端同步**：通过 API 与云端 (cloud.zectrix.com) 同步数据
- **桌面集成**：
  - 窗口可拖拽移动
  - 普通窗口层级，不强制置顶（不会被别的软件遮住也压不住别人）
  - 无边框窗口，尺寸 470×488（最小 380×398，可自己拉）。宽高不等是故意的：底部那道边要比左右厚，圆钮的下边距才追得平右边距
  - 点击关闭按钮的行为可选：**关闭并退出**（默认）或 **只关窗口**（进程、托盘、Alt+C 都留着），见「关闭窗口」一节
  - 拟物外观：纯白塑料机身 + 内凹 LCD 屏幕，左下喇叭孔、右下圆钮、钮侧针孔都照实物做
- **快捷操作**：
  - 双击标题快速编辑
  - 右键菜单删除
  - 点击复选框完成待办

## 系统要求

### 开发环境

- **Node.js**: v18.0.0 或更高版本
- **npm**: v9.0.0 或更高版本
- **Rust** (仅构建热键扩展需要): 最新稳定版
- **操作系统**: Windows 10/11, macOS, Linux

### 运行环境

- **Windows**: Windows 10/11 (x64)
- 无需额外安装运行时（已打包 Neutralinojs）

## 项目结构

```
ChirrupTodo/
├── src/                    # TypeScript 源代码
│   ├── main.ts            # 应用主逻辑
│   ├── controller.ts      # 控制器
│   ├── api.ts             # API 通信
│   └── storage.ts         # 配置存储
├── extensions/            # 扩展程序
│   └── hotkey/            # 热键扩展（源码 hotkey.ahk，编译产物不入库）
│       └── hotkey.ahk     # AutoHotkey v1 脚本，编译命令见「热键扩展」一节
├── bin/                    # Neutralino 运行时（npx neu update 下载，不入库）
├── dist/                   # 构建输出
│   └── ChirrupTodo/        # 打包后的应用
│       └── ChirrupTodo-win_x64.exe     # Windows 可执行文件
├── styles.css             # 样式文件
├── index.html             # HTML 入口
├── neutralino.config.json  # Neutralinojs 配置
├── vite.config.ts         # Vite 配置
├── tsconfig.json          # TypeScript 配置
└── package.json           # npm 依赖配置
```

## 快速开始

### 1. 安装依赖

```bash
npm install
npx neu update    # 下载 Neutralino 运行时到 bin/（仓库不存二进制，跳过这步打包会失败）
```

### 2. 开发模式运行

```bash
npm run dev
```

启动后访问 http://127.0.0.1:5173

### 3. 构建打包

```bash
npm run build
```

打包后的文件位于 `dist/ChirrupTodo/`

### 4. 运行打包后的应用

```bash
# Windows
dist\ChirrupTodo\ChirrupTodo-win_x64.exe

# macOS / Linux
./dist/ChirrupTodo/ChirrupTodo-win_x64.exe
```

## 首次配置

1. 首次运行应用会显示设置弹窗
2. 填写以下信息：
   - **MAC 地址**：设备的 MAC 地址（格式：AA:BB:CC:DD:EE:FF）
   - **API Key**：从云端服务获取的 API 密钥
3. 点击「保存并进入」完成配置

配置信息存储在：
- Windows: `%APPDATA%\com.passheep.chirrup\config.json`
- macOS: `~/Library/Application Support/com.passheep.chirrup/config.json`

## 使用说明

### 界面结构（拟物风）

界面按实物那台电子便签做的，`styles.css` 里对应关系：

| 部位 | DOM | 做法 |
|---|---|---|
| 窗口底 | `html/body` | 透明，透过来的就是桌面；机身直接顶到窗口四边，外面既没有框也没有透明留边 |
| 外框（机身） | `.device` | 圆角 30px、纯白塑料渐变，只用 inset 亮/暗边做倒角（外面不留投影，否则会占掉可拖拽的边）；`::after` 是很淡的磨砂颗粒 |
| 内框（屏幕） | `.screen` / `.screen-inner` | 外层凹槽圆角 20px，用 inset 阴影压深；内层 LCD 圆角 8px，浅灰渐变 + 左上斜向反光（`::after`） |
| 左下 | `.speaker` | 8 列孔（列孔数从左到右 1 3 3 3 3 3 3 1 = 20 个），孔 3.4px、列距 11、行距 10.4（按 470 窗口缩放后的实拍比例）；底栏三个元素靠 `margin-bottom` 对齐到同一条中线。底栏高 118、`padding-bottom: 24`，钮的 `margin-bottom: 2` 合起来正好等于右边距 26 |
| 右下 | `.voice-btn` | 54px 凸起圆钮（径向渐变 + 上亮下暗），`::before` 是机身上一圈凹槽 |
| 圆钮左侧 | `.pinhole` | 那颗针孔小点，离钮心 53px、直径 4px，和钮心、喇叭孔中间一排在同一条水平线上；**纯装饰，录音时不动**（早期做法是变绿色呼吸点，跟圆钮水波纹一起动太吵，已删） |
| 标题栏图标 | `.app-icon` | 电脑版专用图标（`make_pc_icon.py` 自绘，基准 512、4x 超采样）：左下喇叭孔画成 **4 列 1-2-2-1 共 6 个孔**，孔径 20、列距 45、孔阵左端 98、中线 y=390，跟右侧麦克风小孔与圆钮中心共线；不再复用手机端那张（手机端是波峰波谷）。裁掉透明边导出 `public/app_icon.png`，19px、`opacity .86` 压到跟标题字同灰度 |

屏幕内部的时间栏和底部小字没有还原，屏内只有待办列表。录音时只有圆钮自己的水波纹在动，喇叭孔和针孔都不参与动画。

标题栏四个字里 **雀** 在 11.5px 下比同排深 1 像素（字形笔画多、栅格化后底边低一格），用 `.app-title-que` 的 `position: relative; top: -0.5px` 提上来，四字底边才齐平。改字号后要重新量一次，这个偏移跟着字号走。

### 标题栏按钮（从左到右）

| 按钮 | 作用 |
|---|---|
| **+** | 新建待办 |
| 图钉 | 置顶开关，默认关；开着时按钮反黑，状态记在 `config.json` 的 `always_on_top` |
| **−** | 收进任务栏（最小化），点任务栏图标还原 |
| 齿轮 | 设置 |
| **×** | 关闭并退出进程 |

### 创建待办

- 点击标题栏的 **+** 按钮
- 或双击待办列表空白区域
- **默认只显示标题**：日期/时间/优先级默认折起，展开入口是标题栏右侧那个小箭头（只有符号、不带文字，展开后箭头朝上）；新建时收起，改已有待办时自动展开。收起时保存仍带默认值——日期＝今天、时间＝当前时刻、优先级＝中，只是不占版面

### 编辑待办

- **快速编辑**：双击待办标题直接修改

### 完成/删除待办

- **完成**：点击待办左侧的复选框
- **删除**：右键点击待办，选择「删除」

### 语音输入（DeepSeek）

设置里多了一栏 **DeepSeek API Key（语音输入）**，填完点「验证」打 `/user/balance`：不烧 token，能一次分清「密钥错」「余额不足」「网不通」。密钥只写到本机 `%APPDATA%\com.passheep.chirrup\config.json` 的 `deepseek_api_key`，跟平台那把 `api_key` 互不相干。

按住右下圆钮说话，松手后：

1. `src/recorder.ts` 用 `getUserMedia` + `AudioContext({sampleRate:16000})` 收 PCM，攒成 16k / 单声道 / 16bit 的 WAV（60 秒封顶，到点自动收）。**采样率以 `ctx.sampleRate` 实际值为准**——设备不一定听我们的（常见会退回 48k），所以 `stop()` 里统一线性插值重采样到 16k，再写 WAV 头，避免音频被拉长、ASR 听不懂
2. `POST https://api.deepseek.com/v1/tools/asr` 转文字
3. `POST https://api.deepseek.com/chat/completions`（`deepseek-chat`）整理成一条 20 字内的标题，提示词跟手机端 `DeepSeekClient` 一字不差
4. 打开编辑弹窗，标题预填好、下面挂一行「听到：原文」，确认日期/时间/优先级后入库

**语音极速模式**（设置里可关，默认开）：第 4 步改成不弹窗——整理完直接 `createTodo({ title, dueDate: '', dueTime: '', priority: 0 })` 落库，轻提示一句「已添加：xxx」再刷新列表。不带日期、不带优先级，就是一条裸待办（跟手机端一致，服务端 `dueDate` 允许空串，存成 null）。开关存在 `config.json` 的 `voice_fast_mode`，缺字段按开算，所以老配置升级后自动就是极速模式。

**`stop()` 的坑**：`teardown()` 会把 `this.samples` 清零，所以必须在 teardown 之前把 `samples` / `rate` / `chunks` 取到局部变量再判断，否则 `if (!this.samples) return null` 永远成立，每次录音都被误判成「没录到声音」。

空录的三种提示分开：「麦克风没送进音频」（没取到任何帧）、「只录到 x.x 秒」（时长 < 300ms）、「录到的是静音」（时长够但峰值 < 0.004，多半设备被静音或选错）。

失败不白说：整理失败降级用识别原文；识别失败按 401/402/413/429 分类型用轻提示报出来。DeepSeek 接口会回显 Origin，WebView2 里直接 fetch 就行，不用绕本地代理。

**录音时的设备反馈**：只有圆钮自己在动——`.voice-btn.is-recording` 让图标切成停止态、外圈 `.ring` 每 1.4 秒荡开一圈水波纹（`ring-spread`）。针孔和喇叭孔都不参与：针孔早期做过绿色呼吸点，和圆钮同时动观感太吵，已删掉。

### 托盘图标（通知区）

- 运行时常驻系统托盘，用的是 Neutralino 自带的 `os.setTray`
- 右键图标弹菜单：**显示主窗口 / 置顶显示（勾选态跟标题栏图钉同步）/ 退出**
- 退出走 `nApp.exit`，Neutralino 会先 `os::cleanupTray()` 再关进程，图标跟着消失，不留幽灵
- 图标源文件是 `public/tray_icon.png`，代码里写的路径是 `/dist/tray_icon.png`。这一层 `dist` 不能省：Windows 下 `setTray` 是通过 resources 虚拟文件系统读图的，而 `resources.neu` 的虚拟根正是打包时的 `dist` 目录。少写这一层就是读到空数据，系统只会给你画一个黑色空块，看着像有图标，实际啥也没有
- **这张 png 必须「满铺」**：32px 槽位里 Windows 会缩到 20px，而源图四周留了约 22% 透明边，缩完可见部分只剩 16px，摆在微信、QQ 旁边明显小一圈（用户实际提过）。`make_pc_icon.py` 里 `make_tray_icon()` 先按 alpha 裁掉透明边再缩放，别直接用 `src.resize((32,32))`
- Windows 第一次看到这个图标会塞进「隐藏的图标」溢出区（`^`）。把它拖到常显位置，系统就记住了，以后启动直接露在外面。这台机器已经拖好

### 弹窗怎么关 / 快捷键

- **点弹窗外的灰色区域** = 关掉弹窗（新建待办、编辑、设置都行）
- **ESC** 按顺序来：先收右键菜单 → 再关编辑弹窗 → 再关设置弹窗 → 都没有时把窗口收进后台
- 首次设置那个弹窗没有「取消」出口，点灰区和 ESC 都不放行（否则进不去主界面）
- 收进后台后任务栏按钮也一起没了，叫回来有两种方式：**托盘图标右键 → 显示主窗口**，或者按 **Alt+C**
- 行内编辑标题时按 ESC 只还原文字，不会把窗口收走
- **Alt+V** = 新建待办：Alt+C 把窗口叫回来之后直接按，弹窗出来光标已经在标题框里，打完字按 **回车** 就存（不用回鼠标点「保存」）
  - 只做窗口内快捷键，不做全局热键：在别的程序里按 Alt+V 不该蹦出弹窗
  - 编辑弹窗/设置弹窗已经开着时不响应，免得把正在填的内容顶掉
  - 中文输入法正在候选时，第一个回车是选字，候选上屏后再按一次回车才保存（`e.isComposing` 判断）
- 鼠标点「+」也一样：弹窗一出来标题框就有光标

### 关闭窗口

- 点右上角 × 的行为在设置里可选：**关闭并退出**（默认，同时结束 `hotkey-ext.exe`）或 **只关窗口**（进程、托盘、Alt+C 都留着）
- 不管选哪种，**Alt+C 都是收进后台**，不会退出进程
- ESC 也收进后台；托盘菜单的「显示主窗口」和 Alt+C 都能叫回来
- 想再打开：点任务栏/桌面图标即可（重复启动会先把已经在跑的那个亮出来）。不会出现「点了没反应」
- 托盘图标由主程序管，热键扩展不掺和（`#NoTrayIcon`）
- 只允许跑一个实例。重复启动时：新进程先让已经在跑的那个把窗口亮出来（spawn 一个 `hotkey-ext.exe --show`），然后自己退出。所以哪怕窗口正藏在后台，双击桌面图标也有反应
- 窗口配了 `hidden: true` 初始隐藏，由首实例判完重之后主动 `show`。这样重复启动的那个空壳窗口不会闪一下再消失
- 扩展的 `--show` 模式是枚举所有同名窗口、只点亮隐藏的那些。不能用 `WinShow` 一把梭：新实例自己也有个同名窗口，`WinExist` 抓到的往往是那个新的

## 热键扩展

热键扩展 (`hotkey-ext.exe`) 负责全局快捷键 **Alt+C**，做的是开关：

- 窗口不在前面（收在后台或被别的窗口盖着）→ 亮出来并切到前面
- 窗口本来就在前面 → **再按一下收进后台**，不是退出：进程、托盘、热键扩展全都留着，随时再按 Alt+C 或点托盘回来
- 应用没在跑 → 直接把应用拉起来

自建版本源码在 `extensions/hotkey/hotkey.ahk`，要点：

- `#NoTrayIcon` —— 不注册托盘图标。托盘图标由主程序用 `os.setTray` 管，扩展只管热键。上游那份是 AutoHotkey 编译脚本，会自己往托盘塞个图标，被 `taskkill /F` 强杀时来不及注销，托盘里就留下删不掉的幽灵图标（用户实际踩到的 bug）。
- `DetectHiddenWindows, On` —— ESC / Alt+C 都会把窗口 hide 掉，隐藏窗口默认查不到，不打开这个的话 Alt+C 会误判成「没在跑」再拉起一个空进程。
- 收起/唤回的判断要**同时**看 `IsWindowVisible` 和 `WinActive`：`WinHide` 之后前台句柄还赖在这个窗口上（焦点没转走），只判 `WinActive` 会让第二下 Alt+C 又走一次 `WinHide`，窗口永远回不来。
- 唤回时先 `WinShow` 再 `WinRestore` / `WinActivate`：对隐藏窗口直接 WinActivate 是没反应的。
- 用窗口类名 `Neutralinojs_webview` + 标题匹配，不依赖端口和 token。
- 应用退出后 4 秒自我了断，不留看不见的进程。
- 编译：`Ahk2Exe.exe /in hotkey.ahk /out hotkey-ext.exe /bin "C:\Program Files\AutoHotkey\Compiler\Unicode 64-bit.bin"`（参数是 `/bin` 不是 `/base`，写错会弹帮助框）。

### 重新构建热键扩展（可选）

如需修改热键扩展源码：

```bash
cd extensions/hotkey
cargo build --release
# 输出: target/release/hotkey-ext.exe
```

## 打包注意事项

### 必须先清理再打包

每次执行 `npm run build` 前，**必须先删除 `dist` 目录**：

```bash
rm -rf dist
npm run build
```

原因：`neutralino.config.json` 中 `resourcesPath: "dist"` 会将 `dist` 目录内容打包。如果 `dist` 目录中已存在上一次打包的输出文件，会导致循环引用，使 `resources.neu` 文件体积膨胀（从几十KB变成几百MB）。

### 必须把 neutralino.config.json 放到 exe 旁边

`resources.neu` 里虽然也有一份配置，但那是给 CLI 自己看的。**运行时 Neutralino 读的是 exe 同目录下的 `neutralino.config.json`**，少了它程序会用默认配置启动：窗口 800×600、标题「Neutralinojs」、加载默认欢迎页，扩展也不会起。

`npm run build` 末尾挂的 `post_build.mjs` 会自动把配置拷进 `dist/ChirrupTodo/`，部署时**整个目录一起复制**，不要只拷 exe 和 resources.neu。

### exe 清单会写入 DPI 感知

同一个 `post_build.mjs` 用 resedit 把 exe 清单换成 PerMonitorV2：
- 不声明 DPI 感知，125% 缩放下整个窗口是被系统位图拉伸的，字发虚
- 声明之后窗口尺寸变成物理像素，所以 `bootstrap` 里按 `devicePixelRatio` 把 470×488 逻辑像素折算成物理尺寸再 `setSize`（125% 下物理 588×610），CSS 视口仍按逻辑像素排版，字更清楚。**改窗口大小要同时改 `neutralino.config.json` 和 `controller.ts` 里的 `BASE_W` / `BASE_H`**

### 端口必须固定，不能用 0

`neutralino.config.json` 顶层 `"port": 41735`，**不能改回 0**。

页面是从内置 HTTP 服务加载的，origin 就是 `http://127.0.0.1:<端口>`。端口为 `0` 时每次启动随机分配（实测三次：56644 / 56657 / 56678），而 WebView2 的媒体权限是**按 origin（含端口）**存进 `%APPDATA%\ChirrupTodo-win_x64.exe\EBWebView\Default\Preferences` 的 `profile.content_settings.exceptions.media_stream_mic`，格式 `"http://127.0.0.1:41735,*": {"setting": 1}`。端口一变，上次点的「允许」就查不到，于是每次重启按麦克风都要重新授权。

固定端口后 origin 稳定，授权一次永久有效。演示机器上已预置了 41735 的 allow 记录，所以连第一次都不会弹。

两个已知边界：
- 关掉程序后 **5 秒内**重新打开，窗口可能不出来（进程挂着无界面）。这是 WebView2 写回 profile 期间的目录锁，跟端口无关——用随机端口时同样是 1/3 成功率。等 5 秒以上就正常。遇到挂着的情况，任务管理器结束 `ChirrupTodo-win_x64.exe` 再开。
- 端口被别的程序占用时会启动失败。选的是 4 万以上的冷门端口，概率极低；真撞上了换一个端口号即可（同时要清掉 Preferences 里旧的 `media_stream_mic` 记录）。

### 扩展目录保持精简

`extensions/hotkey/` 目录只保留 `hotkey-ext.exe` 文件即可。源码文件（`Cargo.toml`、`src/`、`target/`）不需要也不应该提交到仓库。

## 常见问题

### Q: 构建后 resources.neu 文件过大？

A: 检查 `neutralino.config.json` 中 `resourcesPath` 和 `distributionPath` 配置，确保 Vite 输出目录与 Neutralinojs 打包目录分离，避免循环引用。

### Q: 打包后无法找到页面？

A: 检查 `documentRoot` 和 `url` 配置是否与实际文件路径匹配。

### Q: 窗口显示异常？

A: 确保运行的是打包后的可执行文件，而非开发模式直接访问。

## 技术栈

- **运行时**: Neutralinojs v6.7.0
- **构建工具**: Vite v5.0.0
- **语言**: TypeScript v5.3.0
- **扩展开发**: Rust

## 配置说明

### neutralino.config.json 主要配置

| 字段 | 说明 |
|------|------|
| `applicationId` | 应用唯一标识符 |
| `port` | 内置 HTTP 服务端口，**必须固定（41735）**，不能为 0，原因见「打包注意事项 → 端口必须固定」 |
| `defaultMode` | 默认运行模式（window/browser） |
| `documentRoot` | 静态文件根目录 |
| `url` | 入口页面路径 |
| `enableNativeAPI` | 启用原生 API |
| `cli.resourcesPath` | 资源文件路径 |
| `cli.distributionPath` | 打包输出目录 |

### 窗口配置

- **alwaysOnTop**: false - 不置顶，随普通窗口前后切换
- **borderless**: true - 无边框窗口
- **transparent**: true - 窗口透明，机身自己画圆角，外面不再有方框；`body` 背景也随之透明（原先的 `background: #d3cfc3` 已去掉）
- **center**: true - 启动时居中

## 来源与许可

- **底包**：[twinkle10010/zectrixPCTools](https://github.com/twinkle10010/zectrixPCTools)（TypeScript + Neutralinojs）。上游最后一次提交是 2026-04-20，此后未见更新。
- **上游许可证**：仓库未声明任何开源许可证，按著作权法默认「保留所有权利」。因此本仓库**不对上游代码部分授予任何使用许可**。
- **本项目作者**：Bai。新增与修改的部分（见「最近更新」一节和 git 提交记录）同样保留所有权利，未授权商用或再分发；本仓库仅作个人使用与源码存档。
- 上游作者如认为公开本仓库不妥，联系后立即转为私有或删除。

## 致谢

- [twinkle10010/zectrixPCTools](https://github.com/twinkle10010/zectrixPCTools)：整个窗口形态、拟物外观、云端接口对接都来自这个项目。
- [lllll081926i](https://github.com/lllll081926i)：上游设置弹窗与待办编辑流程。
- [Neutralinojs](https://neutralino.js.org/)：桌面运行时。
- [AutoHotkey](https://www.autohotkey.com/)：全局热键扩展的运行环境。
