/**
 * 麦克风录音：16kHz / 单声道 / 16bit PCM，产出 DeepSeek ASR 能直接吃的 WAV。
 *
 * 采样率交给 AudioContext 定（Chromium 会自己重采样），这样不用手写重采样器；
 * 音频全程在内存里攒（60 秒约 1.9MB），松手时才补 WAV 头。
 */

const SAMPLE_RATE = 16000;
const MAX_SECONDS = 60;

export interface VoiceClip {
  wav: Blob;
  durationMs: number;
  /** 全段的波形峰值（0~1），用来分辨「真没录到」和「录到一片死寂」 */
  peak: number;
}

export class VoiceRecorder {
  private ctx: AudioContext | null = null;
  private stream: MediaStream | null = null;
  private source: MediaStreamAudioSourceNode | null = null;
  private node: ScriptProcessorNode | null = null;
  private chunks: Float32Array[] = [];
  private samples = 0;
  private active = false;
  /** 实际采样率：AudioContext 不一定听我们的，按它给的真实值写 WAV 头 */
  private rate = SAMPLE_RATE;

  /** 0~1 的实时音量，留给需要的时候看 */
  amplitude = 0;

  get isRecording(): boolean {
    return this.active;
  }

  async start(): Promise<void> {
    if (this.active) throw new Error('还在录');
    if (!navigator.mediaDevices?.getUserMedia) {
      throw new Error('这台机器不支持录音');
    }

    let stream: MediaStream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        audio: {
          channelCount: 1,
          echoCancellation: true,
          noiseSuppression: true,
          autoGainControl: true
        }
      });
    } catch (e: any) {
      throw new Error(micErrorText(e));
    }

    const ctx = new AudioContext({ sampleRate: SAMPLE_RATE });
    if (ctx.state === 'suspended') {
      try { await ctx.resume(); } catch { /* 用户手势里起的，一般不会挂 */ }
    }

    this.stream = stream;
    this.ctx = ctx;
    this.rate = ctx.sampleRate || SAMPLE_RATE;
    this.chunks = [];
    this.samples = 0;
    this.amplitude = 0;

    const source = ctx.createMediaStreamSource(stream);
    // ScriptProcessor 虽被标记废弃，但它是唯一不用额外文件就能拿到 PCM 的路子
    const node = ctx.createScriptProcessor(2048, 1, 1);
    node.onaudioprocess = (event) => {
      if (!this.active) return;
      const input = event.inputBuffer.getChannelData(0);
      if (this.samples + input.length > this.rate * MAX_SECONDS) return;
      this.chunks.push(new Float32Array(input));
      this.samples += input.length;
      let sum = 0;
      for (let i = 0; i < input.length; i += 8) sum += input[i] * input[i];
      this.amplitude = Math.min(1, Math.sqrt(sum / (input.length / 8)) * 4);
    };

    source.connect(node);
    // 不接 destination 就拿不到 onaudioprocess，接一个 0 增益的过去，别把麦克风回放出来
    const mute = ctx.createGain();
    mute.gain.value = 0;
    node.connect(mute);
    mute.connect(ctx.destination);

    this.source = source;
    this.node = node;
    this.active = true;
  }

  stop(): VoiceClip | null {
    if (!this.active) return null;
    this.active = false;

    // 先把统计量取出来：teardown() 会把 this.samples 清零，
    // 如果先 teardown 再判断，就会永远判成"没录到声音"
    const samples = this.samples;
    const rate = this.rate;
    const chunks = this.chunks;
    const durationMs = Math.round((samples / rate) * 1000);

    let peak = 0;
    for (const chunk of chunks) {
      for (let i = 0; i < chunk.length; i += 4) {
        const v = Math.abs(chunk[i]);
        if (v > peak) peak = v;
      }
    }

    this.teardown();
    if (!samples) return null;
    return { wav: encodeWav(resampleTo16k(chunks, rate), SAMPLE_RATE), durationMs, peak };
  }

  cancel(): void {
    this.active = false;
    this.teardown();
  }

  private teardown() {
    if (this.node) {
      this.node.onaudioprocess = null;
      try { this.node.disconnect(); } catch { /* 已经断了就算了 */ }
      this.node = null;
    }
    if (this.source) {
      try { this.source.disconnect(); } catch { /* 同上 */ }
      this.source = null;
    }
    if (this.stream) {
      this.stream.getTracks().forEach(track => track.stop());
      this.stream = null;
    }
    if (this.ctx) {
      void this.ctx.close().catch(() => undefined);
      this.ctx = null;
    }
    this.chunks = [];
    this.samples = 0;
    this.amplitude = 0;
  }
}

function micErrorText(error: any): string {
  switch (error?.name) {
    case 'NotAllowedError':
    case 'SecurityError':
      return '麦克风被系统拦了，去「隐私和安全性 → 麦克风」里放行';
    case 'NotFoundError':
    case 'DevicesNotFoundError':
      return '这台机器没找到麦克风';
    case 'NotReadableError':
      return '麦克风被别的程序占着';
    case 'OverconstrainedError':
      return '麦克风不支持当前参数';
    default:
      return `麦克风打不开：${error?.message || '未知错误'}`;
  }
}

/**
 * 线性插值重采样到 16k。
 *
 * 不能指望 AudioContext 真给 16k：有些设备/驱动会退回 48k，那时候如果还按 16k 写 WAV 头，
 * 音频会被"拉长"三倍，ASR 直接听不懂。统一在这里落到 16k，后面就不用管设备差异。
 */
function resampleTo16k(chunks: Float32Array[], rate: number): Float32Array[] {
  let total = 0;
  for (const chunk of chunks) total += chunk.length;
  if (!total) return [];
  if (rate === SAMPLE_RATE) return chunks;

  const src = new Float32Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    src.set(chunk, offset);
    offset += chunk.length;
  }

  const ratio = rate / SAMPLE_RATE;
  const outLen = Math.max(1, Math.floor(total / ratio));
  const out = new Float32Array(outLen);
  for (let i = 0; i < outLen; i++) {
    const pos = i * ratio;
    const i0 = Math.floor(pos);
    const i1 = i0 + 1 < total ? i0 + 1 : total - 1;
    const t = pos - i0;
    out[i] = src[i0] * (1 - t) + src[i1] * t;
  }
  return [out];
}

/** Float32（-1~1）→ 16bit PCM → 44 字节头 + 数据 */
function encodeWav(chunks: Float32Array[], sampleRate: number): Blob {
  let total = 0;
  for (const chunk of chunks) total += chunk.length;

  const buffer = new ArrayBuffer(44 + total * 2);
  const view = new DataView(buffer);
  const writeText = (offset: number, text: string) => {
    for (let i = 0; i < text.length; i++) view.setUint8(offset + i, text.charCodeAt(i));
  };

  writeText(0, 'RIFF');
  view.setUint32(4, 36 + total * 2, true);
  writeText(8, 'WAVE');
  writeText(12, 'fmt ');
  view.setUint32(16, 16, true);          // fmt 块长度
  view.setUint16(20, 1, true);           // PCM
  view.setUint16(22, 1, true);           // 单声道
  view.setUint32(24, sampleRate, true);
  view.setUint32(28, sampleRate * 2, true); // 字节率
  view.setUint16(32, 2, true);           // 块对齐
  view.setUint16(34, 16, true);          // 位深
  writeText(36, 'data');
  view.setUint32(40, total * 2, true);

  let offset = 44;
  for (const chunk of chunks) {
    for (let i = 0; i < chunk.length; i++) {
      const sample = Math.max(-1, Math.min(1, chunk[i]));
      view.setInt16(offset, sample < 0 ? sample * 0x8000 : sample * 0x7fff, true);
      offset += 2;
    }
  }

  return new Blob([buffer], { type: 'audio/wav' });
}
