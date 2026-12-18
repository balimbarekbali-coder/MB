// Procedural Web Audio API sound effects (zero external assets required)
export class SoundManager {
  constructor() {
    this.enabled = true;
    this.ctx = null;
  }

  #ensureContext() {
    if (!this.ctx && typeof window !== "undefined") {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (AudioCtx) this.ctx = new AudioCtx();
    }
    if (this.ctx && this.ctx.state === "suspended") {
      this.ctx.resume().catch(() => {});
    }
    return this.ctx;
  }

  play(cue) {
    if (!this.enabled) return;
    try {
      const ctx = this.#ensureContext();
      if (!ctx) return;
      const now = ctx.currentTime;
      if (cue === "SELECT") {
        this.#tone(ctx, 540, now, 0.04, 0.12, "sine");
      } else if (cue === "MOVE") {
        this.#tone(ctx, 210, now, 0.07, 0.25, "triangle");
      } else if (cue === "CAPTURE") {
        this.#tone(ctx, 135, now, 0.12, 0.35, "sawtooth");
      } else if (cue === "CASTLE") {
        this.#tone(ctx, 220, now, 0.06, 0.22, "triangle");
        this.#tone(ctx, 265, now + 0.08, 0.07, 0.22, "triangle");
      } else if (cue === "CHECK") {
        this.#tone(ctx, 659.25, now, 0.13, 0.22, "sine");
        this.#tone(ctx, 880, now + 0.08, 0.18, 0.25, "sine");
      } else if (cue === "GAME_OVER") {
        this.#tone(ctx, 523.25, now, 0.15, 0.22, "triangle");
        this.#tone(ctx, 659.25, now + 0.1, 0.15, 0.22, "triangle");
        this.#tone(ctx, 783.99, now + 0.2, 0.28, 0.28, "triangle");
      }
    } catch {
      // Ignore audio failures
    }
  }

  #tone(ctx, freq, startTime, duration, gainPeak, type) {
    const osc = ctx.createOscillator();
    const gain = ctx.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freq, startTime);
    gain.gain.setValueAtTime(0.001, startTime);
    gain.gain.exponentialRampToValueAtTime(gainPeak, startTime + 0.008);
    gain.gain.exponentialRampToValueAtTime(0.001, startTime + duration);
    osc.connect(gain);
    gain.connect(ctx.destination);
    osc.start(startTime);
    osc.stop(startTime + duration + 0.02);
  }
}
