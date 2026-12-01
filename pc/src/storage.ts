import { filesystem as nFileSystem, os as nOs } from '@neutralinojs/lib';

const CONFIG_FILE_NAME = 'config.json';
const WEB_CONFIG_STORAGE_KEY = 'chirrupTodo.config';
/** 改名前的浏览器调试 key，读到空的就回退查一次 */
const LEGACY_WEB_CONFIG_STORAGE_KEY = 'zectrixPCTools.config';
/** 改名前的应用 ID（com.zectrix.pctools → com.passheep.chirrup），老配置得搬过来 */
const LEGACY_APP_ID = 'com.zectrix.pctools';

/** 待办字号三档，跟手机端 TodoTextSize 一套 */
export type TodoTextSize = 'small' | 'large' | 'auto';

/** 右上角 × 的行为：quit 直接退出进程，tray 只把窗口收进后台（托盘/Alt+C 唤回） */
export type CloseAction = 'quit' | 'tray';

export interface Config {
  mac_address: string;
  api_key: string;
  /** DeepSeek 密钥，只管语音输入；空串表示没配，语音按钮会提示去填 */
  deepseek_api_key: string;
  filter_future: boolean;
  /** 语音极速模式：识别完直接上屏，不弹编辑窗、不选日期和优先级；默认开 */
  voice_fast_mode: boolean;
  text_size: TodoTextSize;
  /** 窗口置顶开关，默认关 */
  always_on_top: boolean;
  /** 点右上角 × 时干什么；默认退出进程，跟老版本行为一致 */
  close_action: CloseAction;
}

function isNeutralinoMode(): boolean {
  if (typeof window === 'undefined') return false;
  const runtime = window as any;
  return typeof runtime.NL_PORT !== 'undefined' || typeof runtime.NL_TOKEN !== 'undefined';
}

/**
 * DeepSeek 密钥只留可见 ASCII：输入法/微信复制常带全角连字符、零宽空格、BOM，
 * 这些东西塞进 Authorization 头会被 fetch 直接拒掉。
 */
export function normalizeDeepSeekKey(input: string): string {
  return (input ?? '').replace(/[^\x21-\x7e]/g, '');
}

export function normalizeMacAddress(input: string): string | null {
  const condensed = input
    .trim()
    .replace(/：/g, ':')
    .replace(/[-:\s]/g, '')
    .toUpperCase();

  if (!/^[0-9A-F]{12}$/.test(condensed)) {
    return null;
  }

  return condensed.match(/.{2}/g)!.join(':');
}

/**
 * 一次性迁移：应用 ID 改过名，配置目录跟着变了。
 * 新目录里没有 config.json 而旧目录里有的话，直接抄一份过去，
 * 免得升级后要重新填 MAC 和 API Key。只在新目录为空时动手，不会覆盖已有配置。
 */
async function migrateLegacyConfig(appDir: string, dataDir: string): Promise<void> {
  const target = `${appDir}\\${CONFIG_FILE_NAME}`;
  try {
    await nFileSystem.getStats(target);
    return;
  } catch {
    // 目标还没有 config.json，正常升级路径
  }
  const legacy = `${dataDir}\\${LEGACY_APP_ID}\\${CONFIG_FILE_NAME}`;
  try {
    const raw = await nFileSystem.readFile(legacy);
    if (raw && raw.trim()) {
      await nFileSystem.writeFile(target, raw);
      console.log('已迁移旧配置:', legacy, '->', target);
    }
  } catch {
    // 没有旧配置：全新安装或已经迁过
  }
}

async function getConfigFilePath(): Promise<string | null> {
  if (!isNeutralinoMode()) return null;
  try {
    const appId = ((window as any).NL_APPID as string | undefined) || 'com.passheep.chirrup';
    const dataDir = await nOs.getPath('data');
    const appDir = `${dataDir}\\${appId}`;
    try {
      await nFileSystem.createDirectory(appDir);
    } catch {
      // Directory may already exist.
    }
    await migrateLegacyConfig(appDir, dataDir);
    return `${appDir}\\${CONFIG_FILE_NAME}`;
  } catch {
    return null;
  }
}

export function parseConfig(raw: string | null): Config | null {
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw) as Partial<Config>;
    if (typeof parsed.mac_address !== 'string' || typeof parsed.api_key !== 'string') {
      return null;
    }
    const normalizedMacAddress = normalizeMacAddress(parsed.mac_address);
    const apiKey = parsed.api_key.trim();
    if (!normalizedMacAddress || !apiKey) {
      return null;
    }
    return {
      mac_address: normalizedMacAddress,
      api_key: apiKey,
      deepseek_api_key: normalizeDeepSeekKey(parsed.deepseek_api_key ?? ''),
      filter_future: !!parsed.filter_future,
      // 缺字段按开算：老配置文件里没有这一项，升级后应该直接是极速模式
      voice_fast_mode: parsed.voice_fast_mode !== false,
      text_size: parsed.text_size === 'small' || parsed.text_size === 'large'
        ? parsed.text_size
        : 'auto',
      always_on_top: parsed.always_on_top === true,
      close_action: parsed.close_action === 'tray' ? 'tray' : 'quit'
    };
  } catch {
    return null;
  }
}

export async function loadConfig(): Promise<Config | null> {
  if (isNeutralinoMode()) {
    const filePath = await getConfigFilePath();
    if (!filePath) return null;

    try {
      const content = await nFileSystem.readFile(filePath);
      return parseConfig(content);
    } catch {
      return null;
    }
  }

  if (typeof window === 'undefined') {
    return null;
  }

  try {
    return parseConfig(
      window.localStorage.getItem(WEB_CONFIG_STORAGE_KEY)
        ?? window.localStorage.getItem(LEGACY_WEB_CONFIG_STORAGE_KEY),
    );
  } catch {
    return null;
  }
}

export async function saveConfig(config: Config): Promise<boolean> {
  const normalizedMacAddress = normalizeMacAddress(config.mac_address);
  const apiKey = config.api_key.trim();
  if (!normalizedMacAddress || !apiKey) {
    return false;
  }

  const normalizedConfig: Config = {
    mac_address: normalizedMacAddress,
    api_key: apiKey,
    deepseek_api_key: normalizeDeepSeekKey(config.deepseek_api_key),
    filter_future: config.filter_future,
    voice_fast_mode: config.voice_fast_mode !== false,
    text_size: config.text_size === 'small' || config.text_size === 'large'
      ? config.text_size
      : 'auto',
    always_on_top: config.always_on_top === true,
    close_action: config.close_action === 'tray' ? 'tray' : 'quit'
  };

  if (isNeutralinoMode()) {
    const filePath = await getConfigFilePath();
    if (!filePath) return false;

    try {
      await nFileSystem.writeFile(filePath, JSON.stringify(normalizedConfig));
      return true;
    } catch (error) {
      console.error('Failed to save config:', error);
      return false;
    }
  }

  if (typeof window === 'undefined') {
    return false;
  }

  try {
    window.localStorage.setItem(WEB_CONFIG_STORAGE_KEY, JSON.stringify(normalizedConfig));
    return true;
  } catch (error) {
    console.error('Failed to save config in browser storage:', error);
    return false;
  }
}

export async function isConfigured(): Promise<boolean> {
  const config = await loadConfig();
  return config !== null && !!config.mac_address && !!config.api_key;
}
