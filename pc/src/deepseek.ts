/**
 * DeepSeek 语音链路：ASR 转写 + chat 整理。跟手机端 DeepSeekClient 一套逻辑、一套提示词。
 *
 * 直接 fetch：DeepSeek 的接口会回显 Origin（access-control-allow-origin: <页面 origin>），
 * WebView2 里的页面能直接跨域打过去，不用绕本地代理。
 */

// >>> GEN deepseek-contract urls   由 _sync_deepseek.py 生成，别手改
const ASR_URL = 'https://api.deepseek.com/v1/tools/asr';
const CHAT_URL = 'https://api.deepseek.com/chat/completions';
const BALANCE_URL = 'https://api.deepseek.com/user/balance';
// <<< GEN deepseek-contract urls

export interface KeyStatus {
  ok: boolean;
  message: string;
}

export interface PolishResult {
  title: string;
  /** 整理失败、直接用了识别原文 */
  fellBackToRaw: boolean;
}

export function normalizeKey(raw: string): string {
  return (raw ?? '').replace(/[^\x21-\x7e]/g, '');
}

async function fetchWithTimeout(url: string, init: RequestInit, timeoutMs: number): Promise<Response> {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    return await fetch(url, { ...init, signal: controller.signal });
  } catch (e: any) {
    if (e?.name === 'AbortError') throw new Error('请求超时，网络太慢');
    throw new Error(`网不通：${e?.message || '检查网络'}`);
  } finally {
    clearTimeout(timer);
  }
}

/**
 * 验密钥：打余额接口。不烧 token，能一次分清「密钥错」「没钱了」「网不通」。
 */
export async function checkKey(raw: string): Promise<KeyStatus> {
  const key = normalizeKey(raw);
  if (!key) return { ok: false, message: '先把密钥填上' };
  const note = key.length !== (raw ?? '').trim().length ? '（已自动去掉空格和全角字符）' : '';
  try {
    const response = await fetchWithTimeout(
      BALANCE_URL,
      { method: 'GET', headers: { Authorization: `Bearer ${key}` } },
      15000
    );
    const payload = await response.text();
    if (response.ok) {
      return { ok: true, message: `密钥可用${balanceSuffix(payload)}${note}` };
    }
    if (response.status === 401) return { ok: false, message: `密钥不对，看看是不是少复制或多粘了字符${note}` };
    if (response.status === 402) return { ok: false, message: '密钥没问题，但账户余额不足' };
    if (response.status === 403) return { ok: false, message: '这个密钥没有调用权限' };
    if (response.status === 429) return { ok: false, message: '请求太频繁，等几秒再试' };
    return { ok: false, message: `连接失败（${response.status}）${payload.slice(0, 60)}` };
  } catch (e: any) {
    return { ok: false, message: e?.message || '连接失败' };
  }
}

function balanceSuffix(payload: string): string {
  try {
    const info = JSON.parse(payload)?.balance_infos?.[0];
    const total = info?.total_balance;
    const currency = info?.currency;
    if (!total) return '';
    return `，余额 ${String(currency || '')} ${total}`.replace('CNY ', '¥');
  } catch {
    return '';
  }
}

function friendlyAsrError(code: number, payload: string): string {
  switch (code) {
    case 400: return '音频格式不对，请重录';
    case 401: return 'DeepSeek 密钥无效，去设置里检查一下';
    case 402: return 'DeepSeek 余额不足';
    case 408:
    case 504: return '识别超时，网络太慢或录音太长';
    case 413: return '录音太大了，说短一点';
    case 429: return '请求太频繁，等几秒再试';
    case 503: return 'DeepSeek 服务繁忙，稍后再试';
    default: return `识别失败（${code}）${payload.slice(0, 80)}`;
  }
}

/** 16k / 单声道 / 16bit 的 WAV，正好是 ASR 的标准输入 */
export async function transcribe(rawKey: string, wav: Blob): Promise<string> {
  const key = normalizeKey(rawKey);
  if (!key) throw new Error('请先在设置里填写 DeepSeek 密钥');

  const form = new FormData();
  form.append('file', wav, 'voice.wav');

  const response = await fetchWithTimeout(
    ASR_URL,
    { method: 'POST', headers: { Authorization: `Bearer ${key}` }, body: form },
    60000
  );
  const payload = await response.text();
  if (!response.ok) {
    throw new Error(friendlyAsrError(response.status, payload));
  }
  let text = '';
  try {
    text = (JSON.parse(payload)?.text ?? '').trim();
  } catch {
    text = '';
  }
  if (!text) throw new Error('没听清，再说一次试试');
  return text;
}

/**
 * 把口述原文压成一条待办标题。失败不抛，降级用原文——录一次不能因为整理挂了就白说。
 */
export async function polish(rawKey: string, raw: string): Promise<PolishResult> {
  const text = raw.trim();
  const key = normalizeKey(rawKey);
  if (!key || !text) return { title: sanitizeTitle(text), fellBackToRaw: true };

  try {
    const response = await fetchWithTimeout(
      CHAT_URL,
      {
        method: 'POST',
        headers: {
          Authorization: `Bearer ${key}`,
          'Content-Type': 'application/json'
        },
        body: JSON.stringify({
          // >>> GEN deepseek-contract chat-params   由 _sync_deepseek.py 生成，别手改
          model: 'deepseek-chat',
          temperature: 0.2,
          max_tokens: 80,
          // <<< GEN deepseek-contract chat-params
          stream: false,
          messages: [
            { role: 'system', content: SYSTEM_PROMPT },
            { role: 'user', content: text }
          ]
        })
      },
      25000
    );
    if (!response.ok) throw new Error(`整理失败 ${response.status}`);
    const payload = await response.json();
    const content: string = payload?.choices?.[0]?.message?.content ?? '';
    const cleaned = sanitizeTitle(content);
    if (!cleaned) throw new Error('整理结果为空');
    return { title: cleaned, fellBackToRaw: false };
  } catch {
    return { title: sanitizeTitle(text), fellBackToRaw: true };
  }
}

/** 模型偶尔会自作主张加引号、"待办："前缀或句号，这里统一剥掉 */
export function sanitizeTitle(source: string): string {
  let text = (source || '')
    .split('\n')
    .map(line => line.trim())
    .find(line => line.length > 0) ?? '';
  text = text.replace(/^["'“”‘’「」\s]+|["'“”‘’「」\s。.，,：:]+$/g, '');
  for (const prefix of ['待办标题：', '待办：', '标题：', '输出：', '答案是', '结果：']) {
    if (text.startsWith(prefix)) text = text.slice(prefix.length).trim();
  }
  return text.replace(/^["'“”「」\s]+|["'“”「」。.\s]+$/g, '');
}

// >>> GEN deepseek-contract system-prompt   由 _sync_deepseek.py 生成，别手改
const SYSTEM_PROMPT = `你把用户口述的一句话改写成一条待办标题。只输出标题本身。

规则：
1. 只输出一行纯文本。不要引号、不要句号、不要前缀、不要解释、不要换行。
2. 删掉"说这句话"的动作：帮我记一下、记一下、添加、新增、待办、提醒我、记到便利贴上、麻烦你、你帮我。
3. 删掉口水话和语气词：嗯、呃、那个、就是说、然后、反正、哈、哦、啊、嘛，以及无意义的重复词。
4. 说了半截又改口的，以改口后的为准。
5. 保留关键信息：人名、地名、物品、数字、时间。不要补充原文没有的内容。
6. 不要改专业词、专有名词的写法。
7. 一句话里塞了好几件事，只留最主要的一件，不要硬拼。
8. 尽量 20 字以内，越短越好。

示例：
输入：帮我记一下明天下午三点去中心医院体检
输出：明天下午三点 中心医院体检

输入：呃那个添加测试叽哩呱啦的环节
输出：测试叽里呱啦环节

输入：嗯我想想啊就是那个把钢笔拿回来交到办公室去
输出：把钢笔拿回来交到办公室`;
// <<< GEN deepseek-contract system-prompt
