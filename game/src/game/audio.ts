// 효과음은 파일 없이 Web Audio로 그 자리에서 합성한다.
export type SfxName =
  | 'dig' | 'crumble' | 'ore' | 'full' | 'boom' | 'sell' | 'upgrade' | 'click'
  | 'alarm' | 'rescue' | 'scan' | 'elevator' | 'deny';

export class Sfx {
  enabled = true;
  private ctx: AudioContext | null = null;
  private noiseBuf: AudioBuffer | null = null;

  // 브라우저는 사용자가 화면을 한 번 건드린 뒤에야 소리를 허용한다
  unlock(): void {
    try {
      if (!this.ctx) {
        const AC = window.AudioContext ?? (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
        if (!AC) return;
        this.ctx = new AC();
      }
      if (this.ctx.state === 'suspended') void this.ctx.resume();
    } catch {
      this.ctx = null;
    }
  }

  private tone(freq: number, dur: number, type: OscillatorType, vol: number, delay = 0, slideTo?: number): void {
    const ctx = this.ctx!;
    const t = ctx.currentTime + delay;
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, t);
    if (slideTo) osc.frequency.exponentialRampToValueAtTime(slideTo, t + dur);
    gain.gain.setValueAtTime(vol, t);
    gain.gain.exponentialRampToValueAtTime(0.001, t + dur);
    osc.connect(gain).connect(ctx.destination);
    osc.start(t);
    osc.stop(t + dur + 0.02);
  }

  private noise(dur: number, vol: number, cutoff: number, delay = 0): void {
    const ctx = this.ctx!;
    if (!this.noiseBuf) {
      this.noiseBuf = ctx.createBuffer(1, ctx.sampleRate, ctx.sampleRate);
      const data = this.noiseBuf.getChannelData(0);
      for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;
    }
    const t = ctx.currentTime + delay;
    const src = ctx.createBufferSource();
    src.buffer = this.noiseBuf;
    const filter = ctx.createBiquadFilter();
    filter.type = 'lowpass';
    filter.frequency.setValueAtTime(cutoff, t);
    filter.frequency.exponentialRampToValueAtTime(Math.max(80, cutoff / 6), t + dur);
    const gain = ctx.createGain();
    gain.gain.setValueAtTime(vol, t);
    gain.gain.exponentialRampToValueAtTime(0.001, t + dur);
    src.connect(filter).connect(gain).connect(ctx.destination);
    src.start(t);
    src.stop(t + dur + 0.02);
  }

  private thrustGain: GainNode | null = null;

  // 부스터 소리: 켜져 있는 동안 낮게 깔리는 분사음
  setThrust(on: boolean): void {
    if (!this.ctx || this.ctx.state !== 'running') return;
    try {
      if (!this.thrustGain) {
        if (!on) return;
        const ctx = this.ctx;
        const buf = ctx.createBuffer(1, ctx.sampleRate, ctx.sampleRate);
        const data = buf.getChannelData(0);
        for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;
        const src = ctx.createBufferSource();
        src.buffer = buf;
        src.loop = true;
        const filter = ctx.createBiquadFilter();
        filter.type = 'bandpass';
        filter.frequency.value = 420;
        filter.Q.value = 0.7;
        this.thrustGain = ctx.createGain();
        this.thrustGain.gain.value = 0;
        src.connect(filter).connect(this.thrustGain).connect(ctx.destination);
        src.start();
      }
      const target = on && this.enabled ? 0.16 : 0;
      this.thrustGain.gain.setTargetAtTime(target, this.ctx.currentTime, 0.05);
    } catch {
      // 소리가 안 나도 게임은 계속된다
    }
  }

  play(name: SfxName): void {
    if (!this.enabled || !this.ctx || this.ctx.state !== 'running') return;
    try {
      switch (name) {
        case 'dig': this.noise(0.09, 0.22, 1800); this.tone(110, 0.08, 'square', 0.05); break;
        case 'crumble': this.noise(0.16, 0.25, 900); break;
        case 'ore': this.tone(660, 0.09, 'triangle', 0.2); this.tone(990, 0.14, 'triangle', 0.2, 0.08); break;
        case 'full': this.tone(220, 0.12, 'square', 0.1); this.tone(165, 0.16, 'square', 0.1, 0.1); break;
        case 'boom': this.noise(0.55, 0.6, 2400); this.tone(90, 0.4, 'sine', 0.5, 0, 35); break;
        case 'sell': [880, 1175, 1568].forEach((f, i) => this.tone(f, 0.12, 'triangle', 0.18, i * 0.07)); break;
        case 'upgrade': [523, 659, 784, 1047].forEach((f, i) => this.tone(f, 0.14, 'square', 0.09, i * 0.08)); break;
        case 'click': this.tone(520, 0.05, 'triangle', 0.12); break;
        case 'alarm': this.tone(880, 0.12, 'square', 0.1); this.tone(880, 0.12, 'square', 0.1, 0.2); break;
        case 'rescue': [523, 392, 330, 262].forEach((f, i) => this.tone(f, 0.2, 'triangle', 0.18, i * 0.15)); break;
        case 'scan': this.tone(400, 0.5, 'sine', 0.2, 0, 1600); break;
        case 'elevator': this.tone(196, 0.35, 'sawtooth', 0.07, 0, 392); this.tone(784, 0.15, 'triangle', 0.15, 0.35); break;
        case 'deny': this.tone(160, 0.1, 'square', 0.1); break;
      }
    } catch {
      // 소리가 안 나도 게임은 계속된다
    }
  }
}
