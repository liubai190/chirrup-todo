import {
  loadConfig,
  saveConfig,
  isConfigured,
  normalizeMacAddress,
  normalizeDeepSeekKey
} from './storage.ts';
import type { Config, TodoTextSize, CloseAction } from './storage.ts';
import {
  fetchTodos,
  createTodo,
  updateTodo,
  completeTodo,
  deleteTodo,
  isAbortError
} from './api.ts';
import type { Todo, TodoMutationPayload } from './api.ts';
import { checkKey, transcribe, polish } from './deepseek.ts';
import { VoiceRecorder } from './recorder.ts';
import {
  init as initNeutralino,
  app as nApp,
  window as nWindow,
  os as nOs,
  events as nEvents
} from '@neutralinojs/lib';

/** 自适应：按标题字数缩放，短的放大、长的收小（手机端同一套阈值） */
function autoFontSize(titleLength: number): number {
  if (titleLength <= 6) return 24;
  if (titleLength <= 10) return 20;
  if (titleLength <= 16) return 17;
  return 15;
}

/** 方框跟着字号缩放，18–26px（手机是 fontSize*0.95 再夹住） */
function boxSizeFor(fontSize: number): number {
  return Math.min(26, Math.max(18, fontSize * 0.95));
}

class App {
  private config: Config | null = null;
  private todos: Todo[] = [];
  private currentEditId: string | number | null = null;
  private contextMenuTodoId: string | number | null = null;
  private inlineEditingId: string | number | null = null;
  private abortController: AbortController | null = null;
  private boundHideContextMenu!: () => void;
  private visibilityCheckInterval: number | null = null;
  private wasWindowHidden = true;
  private isSettingsMode = false;

  private setupModal!: HTMLElement;
  private setupTitle!: HTMLElement;
  private setupSaveBtn!: HTMLButtonElement;
  private setupCancelBtn!: HTMLButtonElement;
  private appContainer!: HTMLElement;
  private editModal!: HTMLElement;
  private editExtraToggle!: HTMLButtonElement;
  private editExtra!: HTMLElement;
  private todoList!: HTMLElement;
  private listScroll!: HTMLElement;
  private listScrollThumb!: HTMLElement;
  private contextMenu!: HTMLElement;
  private macInput!: HTMLInputElement;
  private apiKeyInput!: HTMLInputElement;
  private filterFutureInput!: HTMLInputElement;
  private voiceFastInput!: HTMLInputElement;
  private voiceBtn!: HTMLButtonElement;
  private deepseekInput!: HTMLInputElement;
  private deepseekTestBtn!: HTMLButtonElement;
  private deepseekStatus!: HTMLElement;
  private voiceHint!: HTMLElement;
  private toastEl!: HTMLElement;
  private textSizeGroup!: HTMLElement;
  private closeActionGroup!: HTMLElement;
  private closeBtn!: HTMLButtonElement;
  private pinBtn!: HTMLButtonElement;
  /** 窗口是否置顶，默认关；状态记在 config.json 的 always_on_top */
  private isPinned = false;
  /** 退出流程只走一次，避免连点 × 触发两套退出调用 */
  private quitting = false;
  /** 托盘菜单事件只绑一次，但菜单本身要能重建（置顶勾选态会变） */
  private trayBound = false;

  private textSize: TodoTextSize = 'auto';
  /** 点 × 时的行为，默认退出；改了以后立刻生效，不用重启 */
  private closeAction: CloseAction = 'quit';

  /** 语音：录音/识别过程中 voiceBusy 为真，挡住重复触发 */
  private recorder = new VoiceRecorder();
  private voiceBusy = false;
  /** 手指已经在 getUserMedia 返回前松开，等录起来了立刻收 */
  private voicePendingStop = false;
  private voiceStopTimer: number | null = null;
  private toastTimer: number | null = null;

  constructor() {
    if (this.hasNeutralinoRuntime()) {
      initNeutralino();
    }

    this.boundHideContextMenu = () => this.hideContextMenu();

    this.initElements();
    this.bindEvents();
    this.applyTextSize(this.loadTextSize());

    if (!this.hasNeutralinoRuntime()) {
      document.body.classList.add('window-visible');
    }

    void this.bootstrap();

    window.addEventListener('beforeunload', () => this.destroy());
  }

  destroy() {
    this.abortController?.abort();
    this.cancelVoice();
    document.removeEventListener('click', this.boundHideContextMenu);
    if (this.visibilityCheckInterval !== null) {
      clearInterval(this.visibilityCheckInterval);
      this.visibilityCheckInterval = null;
    }
  }

  private hasNeutralinoRuntime(): boolean {
    if (typeof window === 'undefined') return false;
    const runtime = window as any;
    return typeof runtime.NL_PORT !== 'undefined' || typeof runtime.NL_TOKEN !== 'undefined';
  }

  private isNeutralinoMode(): boolean {
    return this.hasNeutralinoRuntime();
  }

  private async bootstrap() {
    if (this.isNeutralinoMode()) {
      try {
        // 先判重：已经有实例在跑就把它叫出来，然后自己退，别叠两个窗口
        if (!(await this.isFirstInstance())) {
          await this.showExistingInstance();
          // 不走 quitApp：那里会 taskkill hotkey-ext.exe，把旧实例的常驻扩展一起带走
          this.quitting = true;
          try {
            await nApp.exit(0);
          } catch {
            await nApp.killProcess().catch(() => undefined);
          }
          return;
        }

        void this.initExtension();

        // 托盘先挂上：窗口还没 show 出来的时候，托盘里已经有这只图标了
        await this.setupTray();

        // 清单里声明了 DPI 感知（托盘图标才能拿到 20px 槽位），代价是窗口尺寸变成物理像素：
        // 125% 缩放下 470 物理像素只剩 376 个 CSS 像素，界面会整体缩水。
        // 按缩放比补回来，CSS 视口仍是 470×488，字反而更清楚。
        // 基准尺寸跟 neutralino.config.json 里的 width/height 必须一致。
        const BASE_W = 470;
        const BASE_H = 488;
        const dpr = window.devicePixelRatio || 1;
        // 每次都按基准尺寸摆一遍：窗口不是正方形了，残留的 .tmp/window_state 里若还存着旧的方窗尺寸，
        // 光靠配置会被带偏，这里统一覆盖
        try {
          await nWindow.setSize({
            width: Math.round(BASE_W * dpr),
            height: Math.round(BASE_H * dpr),
          });
        } catch (err) {
          console.error('按 DPI 调整窗口尺寸失败:', err);
        }

        await nWindow.show();
        await nWindow.center();
        document.body.classList.add('window-visible');
        // 窗口显示前列表高度是 0，滚动条算不出来，露脸后补一次
        this.updateListScrollbar();

        nEvents.on('windowClose', () => {
          // 标题栏的 ×、Alt+F4、任务栏右键关闭都走这里：真退出，别把窗口藏起来
          void this.quitApp();
        });

        this.startVisibilityPolling();
      } catch (err) {
        console.error('Bootstrap error:', err);
        // 窗口配了 hidden 启动，全指着这里 show。上面哪一步炸了也得把窗口亮出来，
        // 不然用户看到的就是「双击图标没反应」
        try {
          await nWindow.show();
          document.body.classList.add('window-visible');
        } catch {
          // show 也失败就没辙了
        }
      }
    }

    await this.checkConfig();
  }

  /** 数一下同名进程；>1 说明前面已经有一个在跑。查不出来就当自己是第一个，别挡住启动 */
  private async isFirstInstance(): Promise<boolean> {
    try {
      // 不带 /FI 过滤：带引号的过滤条件经 cmd 转一层容易失效，直接全量列表自己数
      const res = await nOs.execCommand('tasklist');
      // Neutralino 返回的字段是 stdOut（大写 O），不是 stdout
      const stdout = String((res as any)?.stdOut ?? (res as any)?.stdout ?? '');
      const count = stdout
        .split(/\r?\n/)
        .filter(line => /ChirrupTodo/i.test(line)).length;
      return count <= 1;
    } catch {
      return true;
    }
  }

  private async initExtension() {
    try {
      const nlPath = (window as any).NL_PATH as string;
      const nlPort = (window as any).NL_PORT as number;
      const nlToken = (window as any).NL_TOKEN as string;

      const normalizedPath = nlPath.replace(/\\/g, '/');
      const extPath = `${normalizedPath}/extensions/hotkey/hotkey-ext.exe`;
      const quotedCommand = `"${extPath}" "${nlPort}" "${nlToken.replace(/"/g, '\\"')}"`;

      console.log('Starting hotkey extension:', extPath);
      await nOs.spawnProcess(quotedCommand, {
        cwd: `${normalizedPath}/extensions/hotkey`
      });
      console.log('Hotkey extension started');
    } catch (err) {
      console.error('Failed to start hotkey extension:', err);
    }
  }

  /**
   * 系统托盘。用 Neutralino 自带的 setTray，不走 AutoHotkey 那套。
   *
   * 上一版为了躲「退出后图标赖着不走」，让 AHK 带 #NoTrayIcon 干脆不注册托盘，
   * 结果运行的时候也什么都没有。根子在 AHK 进程是被 taskkill /F 强杀的，
   * 来不及发 NIM_DELETE，图标就成了点不动的幽灵。
   * Neutralino 的 app.exit / killProcess 里都会先调 os::cleanupTray() 再退出，
   * 图标跟主进程同生共死，正常退出就是干净消失。
   *
   * 图标路径要带 dist 这一层：Windows 下 setTray 是走 resources 虚拟文件系统读图的，
   * 而 resources.neu 的虚拟根正是打包时的 dist 目录，所以真路径是 /dist/tray_icon.png。
   * 写成 /tray_icon.png 会读到空数据，系统就给你一个黑色空块——看着像有图标，其实啥也没有。
   * 源图在 public/tray_icon.png，由 vite 复制到 dist 根。
   */
  private async setupTray() {
    if (!this.isNeutralinoMode()) return;
    try {
      await nOs.setTray({
        icon: '/dist/tray_icon.png',
        menuItems: [
          { id: 'SHOW', text: '显示主窗口' },
          { id: 'PIN', text: '置顶显示', isChecked: this.isPinned },
          { id: 'QUIT', text: '退出' }
        ]
      });

      // 菜单可以反复重建，事件只能绑一次，不然点一下就触发好几遍
      if (this.trayBound) return;
      this.trayBound = true;

      nEvents.on('trayMenuItemClicked', (evt) => {
        const id = (evt as any)?.detail?.id;
        if (id === 'SHOW') {
          void this.showFromTray();
        } else if (id === 'PIN') {
          void this.togglePin();
        } else if (id === 'QUIT') {
          void this.quitApp();
        }
      });
    } catch (err) {
      console.error('托盘创建失败:', err);
    }
  }

  /** 从托盘把窗口叫回来：show 只管显示，focus 才把它顶到前台 */
  private async showFromTray() {
    try {
      await nWindow.show();
      await nWindow.focus();
      // Alt+C 收起是扩展直接 WinHide 的，Neutralino 那边可能以为自己还露着。
      // 万一 show 空转，走扩展的 --show 通道再亮一次（它只处理隐藏窗口，亮着的不会被动）
      const visible = await nWindow.isVisible().catch(() => true);
      if (!visible) {
        const nlPath = ((window as any).NL_PATH as string || '').replace(/\\/g, '/');
        await nOs.spawnProcess(`"${nlPath}/extensions/hotkey/hotkey-ext.exe" --show`);
      }
    } catch (e: any) {
      console.error('从托盘恢复窗口失败:', e?.message || e);
    }
  }

  /**
   * 让已经在跑的那个实例把窗口亮出来。
   * 场景：用户按 ESC 收进后台了，又去双击桌面图标——这时新进程要是直接退出，
   * 用户看到的就是"点了没反应"。所以先 spawn 一个带 --show 的扩展实例，
   * 它唤回窗口就自己退出，不常驻也不跟常驻那个抢 Alt+C。
   */
  private async showExistingInstance() {
    try {
      const nlPath = ((window as any).NL_PATH as string || '').replace(/\\/g, '/');
      const extPath = `${nlPath}/extensions/hotkey/hotkey-ext.exe`;
      await nOs.spawnProcess(`"${extPath}" --show`);
      // 给 AHK 留点时间把窗口亮出来，别急着退
      await new Promise(resolve => window.setTimeout(resolve, 800));
    } catch (e: any) {
      console.error('唤起已有实例失败:', e?.message || e);
    }
  }

  private initElements() {
    this.setupModal = document.getElementById('setup-modal')!;
    this.setupTitle = document.getElementById('setup-title')!;
    this.setupSaveBtn = document.getElementById('save-config-btn') as HTMLButtonElement;
    this.setupCancelBtn = document.getElementById('setup-cancel-btn') as HTMLButtonElement;
    this.appContainer = document.getElementById('app')!;
    this.editModal = document.getElementById('edit-modal')!;
    this.editExtraToggle = document.getElementById('edit-extra-toggle') as HTMLButtonElement;
    this.editExtra = document.getElementById('edit-extra')!;
    this.todoList = document.getElementById('todo-list')!;
    this.listScroll = document.getElementById('list-scroll')!;
    this.listScrollThumb = document.getElementById('list-scroll-thumb')!;
    this.contextMenu = document.getElementById('context-menu')!;
    this.macInput = document.getElementById('mac-input') as HTMLInputElement;
    this.apiKeyInput = document.getElementById('api-key-input') as HTMLInputElement;
    this.filterFutureInput = document.getElementById('filter-future-input') as HTMLInputElement;
    this.voiceFastInput = document.getElementById('voice-fast-input') as HTMLInputElement;
    this.voiceBtn = document.getElementById('voice-btn') as HTMLButtonElement;
    this.deepseekInput = document.getElementById('deepseek-key-input') as HTMLInputElement;
    this.deepseekTestBtn = document.getElementById('deepseek-test-btn') as HTMLButtonElement;
    this.deepseekStatus = document.getElementById('deepseek-status') as HTMLElement;
    this.voiceHint = document.getElementById('voice-hint') as HTMLElement;
    this.toastEl = document.getElementById('toast') as HTMLElement;
    this.textSizeGroup = document.getElementById('text-size-group') as HTMLElement;
    this.closeActionGroup = document.getElementById('close-action-group') as HTMLElement;
    this.closeBtn = document.getElementById('close-btn') as HTMLButtonElement;
    this.pinBtn = document.getElementById('pin-btn') as HTMLButtonElement;
  }

  private bindEvents() {
    this.setupSaveBtn.addEventListener('click', () => void this.saveConfig());
    this.setupCancelBtn.addEventListener('click', () => this.hideSetupModal());
    document.getElementById('settings-btn')!.addEventListener('click', () => this.openSettingsDialog());
    document.getElementById('add-btn')!.addEventListener('click', () => this.showCreateDialog());
    document.getElementById('edit-cancel-btn')!.addEventListener('click', () => this.hideEditDialog());
    document.getElementById('edit-save-btn')!.addEventListener('click', () => void this.saveEdit());
    this.editExtraToggle.addEventListener('click', () => {
      this.setEditExtraExpanded(this.editExtra.classList.contains('hidden'));
    });

    // 键盘流收尾：Alt+V 弹出 → 打字 → 回车就存，不用回鼠标去点「保存」
    (document.getElementById('edit-title-input') as HTMLInputElement).addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && !e.isComposing) {
        e.preventDefault();
        void this.saveEdit();
      }
    });

    document.getElementById('minimize-btn')!.addEventListener('click', () => void this.handleMinimize());
    this.pinBtn.addEventListener('click', () => void this.togglePin());
    this.closeBtn.addEventListener('click', () => this.handleClose());

    // 点灰底空白关弹窗。首次设置不放行——那时候还没有主界面，关了等于卡死
    this.setupModal.addEventListener('click', (e) => {
      if (e.target === this.setupModal && this.isSettingsMode) {
        this.hideSetupModal();
      }
    });
    this.editModal.addEventListener('click', (e) => {
      if (e.target === this.editModal) {
        this.hideEditDialog();
      }
    });

    window.addEventListener('keydown', (e) => this.handleEsc(e));
    window.addEventListener('keydown', (e) => this.handleAltV(e));
    window.addEventListener('keydown', (e) => this.handleAltC(e));

    this.macInput.addEventListener('blur', () => this.formatMacInputValue());
    this.macInput.addEventListener('input', () => this.macInput.classList.remove('input-error'));
    this.apiKeyInput.addEventListener('input', () => this.apiKeyInput.classList.remove('input-error'));
    this.deepseekInput.addEventListener('input', () => this.setDeepseekStatus('', ''));
    this.deepseekTestBtn.addEventListener('click', () => void this.testDeepSeekKey());

    this.todoList.addEventListener('dblclick', (e) => {
      const target = e.target as HTMLElement;
      if (!target.closest('.todo-item')) {
        this.showCreateDialog();
      }
    });

    this.contextMenu.querySelectorAll('.menu-item').forEach(item => {
      item.addEventListener('click', (e) => {
        const action = (e.target as HTMLElement).dataset.action;
        this.handleContextAction(action!);
      });
    });

    document.addEventListener('click', this.boundHideContextMenu);

    this.todoList.addEventListener('contextmenu', (e) => {
      const target = e.target as HTMLElement;
      if (!target.closest('.todo-item')) {
        e.preventDefault();
      }
    });

    void this.setupDragToMove();
    this.bindVoiceButton();
    this.bindListScrollbar();
    this.bindTextSize();
    this.bindCloseAction();
  }

  private bindCloseAction() {
    this.closeActionGroup.querySelectorAll<HTMLButtonElement>('.seg').forEach(btn => {
      btn.addEventListener('click', () => {
        const action = btn.dataset.close as CloseAction | undefined;
        if (!action) return;
        this.applyCloseAction(action);
      });
    });
  }

  /** 选了就立刻生效并落盘，跟字号一样不常见项：不点「保存设置」也得记住 */
  private applyCloseAction(action: CloseAction, persist = true) {
    this.closeAction = action;
    this.closeActionGroup.querySelectorAll<HTMLButtonElement>('.seg').forEach(btn => {
      btn.classList.toggle('is-active', btn.dataset.close === action);
    });
    this.closeBtn.title = action === 'tray' ? '关闭到后台（Alt+C 唤回）' : '关闭并退出';
    if (persist && this.config) {
      void this.persistCloseAction(action);
    }
  }

  private async persistCloseAction(action: CloseAction) {
    if (!this.config) return;
    const next: Config = { ...this.config, close_action: action };
    if (await saveConfig(next)) {
      this.config = next;
    }
  }

  private bindTextSize() {
    this.textSizeGroup.querySelectorAll<HTMLButtonElement>('.seg').forEach(btn => {
      btn.addEventListener('click', () => {
        const size = btn.dataset.size as TodoTextSize | undefined;
        if (!size) return;
        this.applyTextSize(size);
        void this.persistTextSize(size);
      });
    });
  }

  /** 字号落在 config.json 里：Neutralino 每次启动端口都变，localStorage 是按 origin 隔离的，存不住 */
  private async persistTextSize(size: TodoTextSize) {
    if (!this.config) return;
    const next: Config = { ...this.config, text_size: size };
    if (await saveConfig(next)) {
      this.config = next;
    }
  }

  private loadTextSize(): TodoTextSize {
    return this.config?.text_size ?? 'auto';
  }

  private applyTextSize(size: TodoTextSize) {
    this.textSize = size;
    this.appContainer.dataset.textSize = size;
    this.textSizeGroup.querySelectorAll<HTMLButtonElement>('.seg').forEach(btn => {
      btn.classList.toggle('is-active', btn.dataset.size === size);
    });
    this.applyTodoTypography();
    this.updateListScrollbar();
  }

  /** 自适应要按每条标题的字数算，所以字号和方框尺寸写在行内 */
  private applyTodoTypography() {
    this.todoList.querySelectorAll<HTMLElement>('.todo-item').forEach(item => {
      const titleEl = item.querySelector<HTMLElement>('.title');
      const boxEl = item.querySelector<HTMLElement>('.checkbox');
      if (!titleEl) return;
      if (this.textSize === 'auto') {
        const size = autoFontSize(titleEl.textContent?.length ?? 0);
        titleEl.style.fontSize = `${size}px`;
        boxEl?.style.setProperty('--box', `${boxSizeFor(size)}px`);
      } else {
        titleEl.style.fontSize = '';
        boxEl?.style.removeProperty('--box');
      }
    });
  }

  /* ── 语音输入：按住说话 → DeepSeek 转写 → 整理成标题 → 编辑弹窗确认后入库 ── */

  /** 按住说话：按下起录，松手收。松手在窗口级监听，按住后滑出按钮再松也收得干净 */
  private bindVoiceButton() {
    this.voiceBtn.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      void this.startVoice();
    });
    this.voiceBtn.addEventListener('contextmenu', (e) => e.preventDefault());
    const release = () => this.stopVoice();
    window.addEventListener('pointerup', release);
    window.addEventListener('pointercancel', release);
    window.addEventListener('blur', release);
  }

  private async startVoice() {
    if (this.voiceBusy) return;

    if (!normalizeDeepSeekKey(this.config?.deepseek_api_key ?? '')) {
      this.showToast('先在设置里填 DeepSeek 密钥，语音靠它转文字', 'warn');
      this.openSettingsDialog();
      this.deepseekInput.focus();
      return;
    }

    this.voiceBusy = true;
    this.voicePendingStop = false;
    try {
      await this.recorder.start();
    } catch (e: any) {
      this.voiceBusy = false;
      this.showToast(e?.message || '麦克风打不开', 'error');
      return;
    }

    this.setVoiceLive(true);
    // 60 秒封顶：到点自动收，别让人一直按着录出个几分钟的包
    this.voiceStopTimer = window.setTimeout(() => {
      this.showToast('已经 60 秒，先按这段识别', 'info');
      void this.finishVoice();
    }, 60000);

    // getUserMedia 还没返回时就松手了，这里补一刀
    if (this.voicePendingStop) {
      this.voicePendingStop = false;
      void this.finishVoice();
    }
  }

  private stopVoice() {
    if (!this.voiceBusy) return;
    if (!this.recorder.isRecording) {
      // 还在等麦克风权限，等录起来了立刻收
      this.voicePendingStop = true;
      return;
    }
    void this.finishVoice();
  }

  private async finishVoice() {
    if (this.voiceStopTimer !== null) {
      clearTimeout(this.voiceStopTimer);
      this.voiceStopTimer = null;
    }

    const clip = this.recorder.stop();
    this.setVoiceLive(false);

    if (!clip) {
      this.voiceBusy = false;
      this.showToast('麦克风没送进音频，检查一下系统输入设备', 'error', 3600);
      return;
    }

    if (clip.durationMs < 300) {
      this.voiceBusy = false;
      this.showToast(`只录到 ${(clip.durationMs / 1000).toFixed(1)} 秒，按住多说一会儿`, 'warn');
      return;
    }

    // 时长够了但一路死寂：多半是麦克风被静音/选错了设备，别再白跑一次识别
    if (clip.peak < 0.004) {
      this.voiceBusy = false;
      this.showToast('录到的是静音，看看麦克风是不是被静音了', 'warn', 3600);
      return;
    }

    const key = normalizeDeepSeekKey(this.config?.deepseek_api_key ?? '');
    this.showToast('正在识别…', 'info', 0);
    try {
      const raw = await transcribe(key, clip.wav);
      const result = await polish(key, raw);
      this.hideToast();
      if (this.config?.voice_fast_mode ?? true) {
        await this.commitVoiceTodo(result.title);
      } else {
        this.openVoicePreview(raw, result.title, result.fellBackToRaw);
      }
    } catch (e: any) {
      this.showToast(e?.message || '语音识别失败', 'error', 3600);
    } finally {
      this.voiceBusy = false;
    }
  }

  /** 极速模式：不弹窗，整理完直接落库。不带日期、不带优先级，就是一条裸待办 */
  private async commitVoiceTodo(title: string) {
    if (!this.config) return;
    const clean = title.trim();
    if (!clean) {
      this.showToast('这句没整理出内容，再说一次', 'warn');
      return;
    }

    try {
      await createTodo(this.config, { title: clean, dueDate: '', dueTime: '', priority: 0 });
      this.showToast(`已添加：${clean}`, 'info');
      await this.refreshTodos();
    } catch (e: any) {
      this.showToast(e?.message || '添加失败', 'error', 3600);
    }
  }

  /** 录音时的设备反馈：只有圆钮自己荡开的水波纹 + 变停止态，其他部件一律不动 */
  private setVoiceLive(on: boolean) {
    this.voiceBtn.classList.toggle('is-recording', on);
    this.voiceBtn.setAttribute('aria-pressed', on ? 'true' : 'false');
    this.voiceBtn.title = on ? '松手结束' : '按住说话';
  }

  /** 收进后台/退出/重开时把录音收干净，别留着麦克风占用 */
  private cancelVoice() {
    if (this.voiceStopTimer !== null) {
      clearTimeout(this.voiceStopTimer);
      this.voiceStopTimer = null;
    }
    this.recorder.cancel();
    this.voiceBusy = false;
    this.voicePendingStop = false;
    this.setVoiceLive(false);
    this.hideToast();
  }

  private openVoicePreview(raw: string, title: string, fellBackToRaw: boolean) {
    this.showCreateDialog();
    (document.getElementById('edit-title') as HTMLElement).textContent = '语音待办';
    const input = document.getElementById('edit-title-input') as HTMLInputElement;
    input.value = title;
    input.focus();
    input.setSelectionRange(title.length, title.length);

    this.voiceHint.textContent = fellBackToRaw
      ? `听到：${raw}（整理没成功，先用原文）`
      : `听到：${raw}`;
    this.voiceHint.classList.remove('hidden');
  }

  private async testDeepSeekKey() {
    const key = this.deepseekInput.value;
    if (!normalizeDeepSeekKey(key)) {
      this.setDeepseekStatus('先把密钥填上', 'err');
      return;
    }
    this.deepseekTestBtn.disabled = true;
    this.setDeepseekStatus('正在验证…', '');
    const status = await checkKey(key);
    this.setDeepseekStatus(status.message, status.ok ? 'ok' : 'err');
    this.deepseekTestBtn.disabled = false;
  }

  private setDeepseekStatus(text: string, kind: '' | 'ok' | 'err') {
    this.deepseekStatus.textContent = text;
    this.deepseekStatus.dataset.kind = kind;
  }

  /** 轻提示：贴在屏幕下方，不抢焦点、不挡操作；durationMs 传 0 就常驻，等 hideToast 收 */
  private showToast(text: string, kind: 'info' | 'warn' | 'error' = 'info', durationMs = 2600) {
    this.toastEl.textContent = text;
    this.toastEl.dataset.kind = kind;
    this.toastEl.classList.remove('hidden');
    // 下一帧再加 is-in，过渡才有起点
    requestAnimationFrame(() => this.toastEl.classList.add('is-in'));
    if (this.toastTimer !== null) clearTimeout(this.toastTimer);
    this.toastTimer = durationMs > 0 ? window.setTimeout(() => this.hideToast(), durationMs) : null;
  }

  private hideToast() {
    if (this.toastTimer !== null) {
      clearTimeout(this.toastTimer);
      this.toastTimer = null;
    }
    this.toastEl.classList.remove('is-in');
    this.toastEl.classList.add('hidden');
  }

  private async setupDragToMove() {
    if (!this.isNeutralinoMode()) return;

    const dragArea = document.getElementById('drag-header') as HTMLElement | null;
    if (!dragArea) return;
    try {
      await nWindow.setDraggableRegion(dragArea, {
        exclude: ['add-btn', 'pin-btn', 'minimize-btn', 'settings-btn', 'close-btn']
      });
    } catch (err) {
      console.error('Setup draggable region failed:', err);
    }
  }

  private async handleMinimize() {
    if (!this.isNeutralinoMode()) return;
    try {
      await nWindow.minimize();
    } catch (e: any) {
      console.error('最小化失败:', e?.message || e);
    }
  }

  /**
   * ESC 的优先级：右键菜单 → 编辑弹窗 → 设置弹窗 → 都没有就收进后台。
   * 行内编辑的输入框自己会 preventDefault（还原原来的文字），这里看到 defaultPrevented 就撒手。
   */
  private handleEsc(e: KeyboardEvent) {
    if (e.key !== 'Escape' || e.defaultPrevented) return;

    if (!this.contextMenu.classList.contains('hidden')) {
      this.hideContextMenu();
      return;
    }
    if (!this.editModal.classList.contains('hidden')) {
      this.hideEditDialog();
      return;
    }
    if (!this.setupModal.classList.contains('hidden')) {
      // 首次设置没有取消出口，ESC 也拦着
      if (this.isSettingsMode) this.hideSetupModal();
      return;
    }
    void this.hideToTray();
  }

  /**
   * Alt+V：新建待办。Alt+C 把窗口叫出来之后，手不用离开键盘就能直接开一条。
   * 只在窗口有焦点时管用（Alt+C 唤回时焦点就在窗口上），不做全局热键，
   * 免得在别的程序里按 Alt+V 也蹦出个弹窗。
   */
  private handleAltV(e: KeyboardEvent) {
    if (!e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
    if (e.key.toLowerCase() !== 'v') return;
    // 行内重命名等控件自己处理过就撒手
    if (e.defaultPrevented) return;
    // 弹窗已经开着就别抢：编辑里的输入框可能正听着这个组合键
    if (!this.editModal.classList.contains('hidden')) return;
    if (!this.setupModal.classList.contains('hidden')) return;

    if (!this.contextMenu.classList.contains('hidden')) {
      this.hideContextMenu();
    }
    e.preventDefault();
    this.showCreateDialog();
  }

  /** 收进后台：窗口藏起来（任务栏按钮跟着没），靠托盘图标或 Alt+C 叫回来 */
  private async hideToTray() {
    if (!this.isNeutralinoMode()) return;
    this.cancelVoice();
    try {
      await nWindow.hide();
    } catch (e: any) {
      console.error('收进后台失败:', e?.message || e);
    }
  }

  /**
   * Alt+C 的窗口内兜底：前面摆着的时候再按一下 = 收进后台（跟 ESC 一样），不是退出。
   * 正常情况下这个组合键被常驻热键扩展吃掉了（它自己 WinHide，更快），走到这里只有
   * 扩展没起来/被强杀的时候——留着这一条，按下去至少不是毫无反应。
   */
  private handleAltC(e: KeyboardEvent) {
    if (!e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
    if (e.key.toLowerCase() !== 'c') return;
    if (e.defaultPrevented) return;
    e.preventDefault();
    void this.hideToTray();
  }

  /** 只切视觉和窗口层级，不动 config（保存走 setPin 的 persist 参数） */
  private async applyPin(on: boolean) {
    this.isPinned = on;
    this.pinBtn.classList.toggle('is-active', on);
    this.pinBtn.setAttribute('aria-pressed', on ? 'true' : 'false');
    this.pinBtn.title = on ? '取消置顶' : '置顶';
    if (!this.isNeutralinoMode()) return;
    try {
      await nWindow.setAlwaysOnTop(on);
    } catch (e: any) {
      console.error('切换置顶失败:', e?.message || e);
    }
  }

  private async togglePin() {
    const next = !this.isPinned;
    await this.applyPin(next);
    // 记进 config.json：localStorage 在 Neutralino 里每次启动都是新 origin，存不住
    if (this.config) {
      const nextConfig: Config = { ...this.config, always_on_top: next };
      if (await saveConfig(nextConfig)) {
        this.config = nextConfig;
      }
    }
    // 托盘菜单里的勾选态跟着一起变，别让两处显示的置顶状态对不上
    void this.setupTray();
  }

  /** 退出：结束进程本身。之前是 hide，藏起来后任务栏图标点不动，等于唤不回 */
  private async quitApp() {
    if (this.quitting) return;
    this.quitting = true;
    this.cancelVoice();

    if (!this.isNeutralinoMode()) {
      try {
        window.close();
      } catch {
        // 浏览器里跑的时候没得退，忽略
      }
      return;
    }

    // 热键扩展是我们 spawn 的，不带走会占着 Alt+C。但不 await：它要是卡住，退出就被拖住，
    // 结果就是「窗口关了、进程还在、任务栏图标不消失」。
    try {
      void nOs.execCommand('taskkill /F /IM hotkey-ext.exe').catch(() => undefined);
    } catch {
      // 没起扩展或已经退了，忽略
    }

    // 保险：万一 exit 只关了窗口、进程还赖着（任务栏图标就挂在那种状态），2 秒后硬杀
    window.setTimeout(() => {
      void nApp.killProcess().catch(() => undefined);
    }, 2000);

    try {
      await nApp.exit(0);
      return;
    } catch (e: any) {
      console.error('app.exit 失败，改用 killProcess:', e?.message || e);
    }

    // 关键：绝不再退化成 hide —— hide 正是「窗口消失、图标残留、点图标没反应」的元凶
    try {
      await nApp.killProcess();
    } catch (e: any) {
      console.error('killProcess 也失败:', e?.message || e);
    }
  }

  private async handleClose() {
    // 「只关窗口」：进程活着，热键扩展也留着，托盘和 Alt+C 都能叫回来。
    // 绝不能走 quitApp —— 那里会 taskkill hotkey-ext.exe，唤回链路就断了。
    if (this.closeAction === 'tray') {
      await this.hideToTray();
      return;
    }
    await this.quitApp();
  }

  private startVisibilityPolling() {
    if (!this.isNeutralinoMode()) return;

    this.visibilityCheckInterval = window.setInterval(async () => {
      try {
        const isVisible = await nWindow.isVisible();
        if (isVisible && this.wasWindowHidden) {
          this.wasWindowHidden = false;
          void this.refreshTodos();
        } else if (!isVisible) {
          // 全局热键 Alt+C 是在扩展里直接 WinHide 的，不经过应用。这里补一次收尾：
          // 停语音，并且把 Neutralino 自己记的窗口状态也对齐（否则托盘里的「显示主窗口」
          // 可能以为自己还露着，点了没反应）
          if (!this.wasWindowHidden) {
            this.cancelVoice();
            void nWindow.hide().catch(() => undefined);
          }
          this.wasWindowHidden = true;
        }
      } catch {
        // Ignore polling errors.
      }
    }, 500);
  }

  private async checkConfig() {
    if (await isConfigured()) {
      this.config = await loadConfig();
      this.applyTextSize(this.loadTextSize());
      this.applyCloseAction(this.config?.close_action ?? 'quit', false);
      await this.applyPin(this.config?.always_on_top === true);
      this.showMainApp();
      void this.refreshTodos();
    } else {
      await this.applyPin(false);
      this.showSetupModal('initial');
    }
  }

  private populateConfigInputs(config: Config | null) {
    this.macInput.value = config?.mac_address ?? '';
    this.apiKeyInput.value = config?.api_key ?? '';
    this.deepseekInput.value = config?.deepseek_api_key ?? '';
    this.filterFutureInput.checked = config?.filter_future ?? false;
    // 极速模式默认开：老配置里没这个字段，也按开算
    this.voiceFastInput.checked = config?.voice_fast_mode ?? true;
    this.macInput.classList.remove('input-error');
    this.apiKeyInput.classList.remove('input-error');
    this.setDeepseekStatus('', '');
  }

  private showSetupModal(mode: 'initial' | 'settings') {
    this.isSettingsMode = mode === 'settings';
    this.setupTitle.textContent = this.isSettingsMode ? '设置' : '首次设置';
    this.setupSaveBtn.textContent = this.isSettingsMode ? '保存设置' : '保存并进入';
    this.setupCancelBtn.classList.toggle('hidden', !this.isSettingsMode);
    this.populateConfigInputs(this.isSettingsMode ? this.config : null);
    this.applyTextSize(this.textSize);
    this.applyCloseAction(this.closeAction, false);
    this.setupModal.classList.remove('hidden');

    if (!this.isSettingsMode) {
      this.appContainer.classList.add('hidden');
    }
  }

  private hideSetupModal() {
    this.setupModal.classList.add('hidden');
    this.isSettingsMode = false;
  }

  private openSettingsDialog() {
    this.showSetupModal('settings');
  }

  private showMainApp() {
    this.hideSetupModal();
    this.appContainer.classList.remove('hidden');
  }

  private formatMacInputValue() {
    const normalized = normalizeMacAddress(this.macInput.value);
    if (normalized) {
      this.macInput.value = normalized;
      this.macInput.classList.remove('input-error');
    }
  }

  private markInputError(input: HTMLInputElement) {
    input.classList.add('input-error');
  }

  private async saveConfig() {
    const normalizedMacAddress = normalizeMacAddress(this.macInput.value);
    const apiKey = this.apiKeyInput.value.trim();

    if (!normalizedMacAddress) {
      this.markInputError(this.macInput);
      alert('MAC 地址格式无效，请输入 12 位十六进制字符，保存后会自动规范为 AA:BB:CC:DD:EE:FF');
      return;
    }

    if (!apiKey) {
      this.markInputError(this.apiKeyInput);
      alert('请输入 API Key');
      return;
    }

    this.macInput.value = normalizedMacAddress;
    const config: Config = {
      mac_address: normalizedMacAddress,
      api_key: apiKey,
      deepseek_api_key: normalizeDeepSeekKey(this.deepseekInput.value),
      filter_future: this.filterFutureInput.checked,
      voice_fast_mode: this.voiceFastInput.checked,
      text_size: this.textSize,
      always_on_top: this.isPinned,
      close_action: this.closeAction
    };
    if (await saveConfig(config)) {
      this.config = config;
      if (this.isSettingsMode) {
        this.hideSetupModal();
      } else {
        this.showMainApp();
      }
      void this.refreshTodos();
    } else {
      alert('保存配置失败');
    }
  }

  async refreshTodos() {
    if (!this.config) return;

    this.abortController?.abort();
    const requestController = new AbortController();
    this.abortController = requestController;

    this.todoList.innerHTML = '';

    try {
      const todos = await fetchTodos(this.config, { signal: requestController.signal });
      if (this.abortController !== requestController || requestController.signal.aborted) return;
      this.todos = todos;
      this.renderTodos();
    } catch (e: any) {
      if (this.abortController !== requestController || isAbortError(e)) return;
      this.todoList.innerHTML = `<div class="empty">加载失败: ${e.message}</div>`;
    }
  }

  private renderTodos() {
    const today = new Date();
    today.setHours(0, 0, 0, 0);
    const tomorrow = new Date(today);
    tomorrow.setDate(tomorrow.getDate() + 1);
    const dayAfterTomorrow = new Date(today);
    dayAfterTomorrow.setDate(dayAfterTomorrow.getDate() + 2);

    const filtered = this.config?.filter_future
      ? this.todos.filter(todo => {
          if (!todo.dueDate) return true;
          const due = new Date(todo.dueDate + 'T00:00:00');
          return due >= today && due < dayAfterTomorrow;
        })
      : this.todos;

    if (filtered.length === 0) {
      this.todoList.innerHTML = '<div class="empty"><div class="empty-icon">📋</div>暂无待办事项</div>';
      return;
    }

    this.todoList.innerHTML = filtered.map(todo => {
      const priorityClass = todo.priority === 2 ? 'priority-high' :
        todo.priority === 0 ? 'priority-low' : 'priority-medium';

      // 日期只在后台保留（dueDate/dueTime 照常提交、照常参与 filter_future 过滤），
      // 界面上不再渲染这一行，避免每条待办下面都挂一串日期时间。
      return `
        <div class="todo-item ${priorityClass}" data-id="${todo.id}">
          <div class="checkbox" title="点击完成"></div>
          <div class="content">
            <div class="title">${this.escapeHtml(todo.title)}</div>
          </div>
        </div>
      `;
    }).join('');

    this.todoList.querySelectorAll('.todo-item').forEach(item => {
      const id = item.getAttribute('data-id');
      if (id === null) return;
      const todo = this.todos.find(t => String(t.id) === id);
      if (!todo) return;

      const checkbox = item.querySelector('.checkbox') as HTMLElement | null;
      const title = item.querySelector('.title') as HTMLElement | null;

      checkbox?.addEventListener('click', (e) => {
        e.stopPropagation();
        void this.handleCompleteById(id);
      });

      title?.addEventListener('dblclick', (e) => {
        e.stopPropagation();
        this.startInlineEdit(title, todo);
      });

      item.addEventListener('contextmenu', (e: Event) => {
        e.preventDefault();
        const mouseEvent = e as MouseEvent;
        this.showContextMenu(mouseEvent.clientX, mouseEvent.clientY, id);
      });
    });

    this.applyTodoTypography();
    this.updateListScrollbar();
  }

  /** 自绘滚动条：内容不溢出就整个隐藏，溢出才显形并跟着列表走 */
  private updateListScrollbar() {
    const list = this.todoList;
    const track = this.listScroll;
    const thumb = this.listScrollThumb;
    if (!track || !thumb) return;

    const maxScroll = list.scrollHeight - list.clientHeight;
    const overflow = maxScroll > 1;
    track.classList.toggle('visible', overflow);
    if (!overflow) {
      list.scrollTop = 0;
      return;
    }

    const trackH = track.clientHeight;
    if (trackH <= 0) return;
    const thumbH = Math.max(30, Math.round(trackH * (list.clientHeight / list.scrollHeight)));
    const maxTop = Math.max(0, trackH - thumbH);
    const top = maxTop * (list.scrollTop / maxScroll);
    thumb.style.height = `${thumbH}px`;
    thumb.style.transform = `translateY(${top}px)`;
  }

  private bindListScrollbar() {
    const list = this.todoList;
    const track = this.listScroll;
    const thumb = this.listScrollThumb;
    if (!track || !thumb) return;

    list.addEventListener('scroll', () => this.updateListScrollbar(), { passive: true });
    window.addEventListener('resize', () => this.updateListScrollbar());

    let dragging = false;
    let startY = 0;
    let startTop = 0;

    thumb.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      e.stopPropagation();
      dragging = true;
      startY = e.clientY;
      startTop = list.scrollTop;
      track.classList.add('dragging');
      thumb.setPointerCapture(e.pointerId);
    });

    thumb.addEventListener('pointermove', (e) => {
      if (!dragging) return;
      const maxScroll = list.scrollHeight - list.clientHeight;
      const maxTop = track.clientHeight - thumb.clientHeight;
      if (maxScroll <= 0 || maxTop <= 0) return;
      list.scrollTop = startTop + (e.clientY - startY) * (maxScroll / maxTop);
    });

    const endDrag = () => {
      dragging = false;
      track.classList.remove('dragging');
    };
    thumb.addEventListener('pointerup', endDrag);
    thumb.addEventListener('pointercancel', endDrag);
  }

  private escapeHtml(text: string): string {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
  }

  private showContextMenu(x: number, y: number, id: string | number) {
    this.contextMenuTodoId = id;
    this.contextMenu.style.left = `${x}px`;
    this.contextMenu.style.top = `${y}px`;
    this.contextMenu.classList.remove('hidden');
  }

  private hideContextMenu() {
    this.contextMenu.classList.add('hidden');
    this.contextMenuTodoId = null;
  }

  private handleContextAction(action: string) {
    if (this.contextMenuTodoId === null) return;
    if (action === 'edit') {
      const todo = this.todos.find(item => String(item.id) === String(this.contextMenuTodoId));
      if (todo) {
        this.showEditDialog(todo);
      }
    }
    if (action === 'delete') {
      void this.handleDelete(this.contextMenuTodoId);
    }
    this.hideContextMenu();
  }

  private async handleCompleteById(id: string | number) {
    if (!this.config) return;
    try {
      await completeTodo(this.config, id);
      await this.refreshTodos();
    } catch (e: any) {
      alert(`操作失败: ${e.message}`);
    }
  }

  private startInlineEdit(titleEl: HTMLElement, todo: Todo) {
    if (this.inlineEditingId !== null) return;

    this.inlineEditingId = todo.id;
    const originalText = todo.title;
    const input = document.createElement('input');
    input.type = 'text';
    input.className = 'inline-edit-input';
    input.value = originalText;

    titleEl.replaceChildren(input);
    input.focus();
    input.select();

    const restoreTitle = (text: string) => {
      titleEl.textContent = text;
      this.inlineEditingId = null;
    };

    let isSaving = false;

    const save = async () => {
      if (isSaving) return;
      isSaving = true;

      const newTitle = input.value.trim();
      if (!newTitle || newTitle === originalText) {
        restoreTitle(originalText);
        return;
      }
      if (!this.config) {
        restoreTitle(originalText);
        return;
      }

      try {
        await updateTodo(this.config, todo.id, {
          title: newTitle,
          dueDate: todo.dueDate ? todo.dueDate.split('T')[0] : '',
          dueTime: todo.dueTime || '',
          priority: todo.priority
        });
        this.inlineEditingId = null;
        await this.refreshTodos();
      } catch (e: any) {
        restoreTitle(originalText);
        alert(`修改失败: ${e.message}`);
      }
    };

    input.addEventListener('blur', () => {
      setTimeout(() => void save(), 0);
    });
    input.addEventListener('keydown', (e: KeyboardEvent) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        input.blur();
      } else if (e.key === 'Escape') {
        e.preventDefault();
        restoreTitle(originalText);
      }
    });
  }

  /** 展开/收起日期、时间、优先级几项；新建默认收起，编辑已有默认展开 */
  private setEditExtraExpanded(open: boolean) {
    this.editExtra.classList.toggle('hidden', !open);
    this.editExtraToggle.setAttribute('aria-expanded', open ? 'true' : 'false');
    const tip = open ? '收起选项' : '更多选项';
    this.editExtraToggle.title = tip;
    this.editExtraToggle.setAttribute('aria-label', open ? '收起日期、时间、优先级' : '展开日期、时间、优先级');
  }

  private showCreateDialog() {
    this.currentEditId = null;
    this.voiceHint.classList.add('hidden');
    (document.getElementById('edit-title') as HTMLElement).textContent = '创建待办';
    (document.getElementById('edit-id') as HTMLInputElement).value = '';
    (document.getElementById('edit-title-input') as HTMLInputElement).value = '';

    const now = new Date();
    const year = now.getFullYear();
    const month = String(now.getMonth() + 1).padStart(2, '0');
    const day = String(now.getDate()).padStart(2, '0');
    const date = `${year}-${month}-${day}`;
    const hours = String(now.getHours()).padStart(2, '0');
    const minutes = String(now.getMinutes()).padStart(2, '0');
    const time = `${hours}:${minutes}`;
    (document.getElementById('edit-date-input') as HTMLInputElement).value = date;
    (document.getElementById('edit-time-input') as HTMLInputElement).value = time;

    const priorityRadio = document.querySelector('input[name="priority"][value="1"]') as HTMLInputElement;
    if (priorityRadio) priorityRadio.checked = true;

    this.setEditExtraExpanded(false);
    this.editModal.classList.remove('hidden');
    // 弹出来就能直接打字：鼠标点「+」和 Alt+V 进来都一样
    (document.getElementById('edit-title-input') as HTMLInputElement).focus();
  }

  private showEditDialog(todo: Todo) {
    this.currentEditId = todo.id;
    this.voiceHint.classList.add('hidden');
    (document.getElementById('edit-title') as HTMLElement).textContent = '编辑待办';
    (document.getElementById('edit-id') as HTMLInputElement).value = String(todo.id);
    (document.getElementById('edit-title-input') as HTMLInputElement).value = todo.title;
    (document.getElementById('edit-date-input') as HTMLInputElement).value = todo.dueDate
      ? todo.dueDate.split('T')[0]
      : '';
    (document.getElementById('edit-time-input') as HTMLInputElement).value = todo.dueTime || '';

    const priorityRadio = document.querySelector(`input[name="priority"][value="${todo.priority}"]`) as HTMLInputElement | null;
    if (priorityRadio) {
      priorityRadio.checked = true;
    }

    // 改已有待办要看得到原日期和优先级，直接展开
    this.setEditExtraExpanded(true);
    this.editModal.classList.remove('hidden');
  }

  private hideEditDialog() {
    this.editModal.classList.add('hidden');
    this.currentEditId = null;
  }

  private async saveEdit() {
    if (!this.config) return;

    const titleInput = document.getElementById('edit-title-input') as HTMLInputElement;
    const dateInput = document.getElementById('edit-date-input') as HTMLInputElement;
    const timeInput = document.getElementById('edit-time-input') as HTMLInputElement;
    const priorityRadio = document.querySelector('input[name="priority"]:checked') as HTMLInputElement;

    const title = titleInput.value.trim();
    const dueDate = dateInput.value;
    const dueTime = timeInput.value;
    const priority = parseInt(priorityRadio.value, 10);
    const payload: TodoMutationPayload = {
      title,
      dueDate,
      dueTime,
      priority
    };

    if (!title) {
      titleInput.classList.add('input-error');
      titleInput.addEventListener('input', function handler() {
        titleInput.classList.remove('input-error');
        titleInput.removeEventListener('input', handler);
      });
      return;
    }

    try {
      if (this.currentEditId !== null) {
        await updateTodo(this.config, this.currentEditId, payload);
      } else {
        await createTodo(this.config, payload);
      }
      this.hideEditDialog();
      await this.refreshTodos();
    } catch (e: any) {
      alert(`操作失败: ${e.message}`);
    }
  }

  private async handleDelete(id?: string | number | null) {
    const targetId = id ?? this.currentEditId;
    if (!this.config || targetId === null) return;

    try {
      await deleteTodo(this.config, targetId);
      await this.refreshTodos();
    } catch (e: any) {
      alert(`删除失败: ${e.message}`);
    }
  }
}

document.addEventListener('DOMContentLoaded', () => {
  new App();
});
