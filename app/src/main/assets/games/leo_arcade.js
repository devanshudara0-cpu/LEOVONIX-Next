window.LeoAudio = (() => {
  let ctx = null;
  let muted = localStorage.getItem('leo_arcade_muted') === '1';

  function ensureCtx() {
    if (!ctx) {
      const AC = window.AudioContext || window.webkitAudioContext;
      if (AC) ctx = new AC();
    }
    if (ctx && ctx.state === 'suspended') ctx.resume().catch(() => {});
    return ctx;
  }

  function tone(freq, dur = 0.08, type = 'sine', vol = 0.12, endFreq = null) {
    if (muted) return;
    const c = ensureCtx();
    if (!c) return;
    try {
      const o = c.createOscillator();
      const g = c.createGain();
      o.type = type;
      const now = c.currentTime;
      o.frequency.setValueAtTime(freq, now);
      if (endFreq !== null) o.frequency.exponentialRampToValueAtTime(Math.max(20, endFreq), now + dur);
      g.gain.setValueAtTime(vol, now);
      g.gain.exponentialRampToValueAtTime(0.001, now + dur);
      o.connect(g);
      g.connect(c.destination);
      o.start(now);
      o.stop(now + dur);
    } catch (_) {}
  }

  return {
    isMuted: () => muted,
    toggleMute: () => {
      muted = !muted;
      localStorage.setItem('leo_arcade_muted', muted ? '1' : '0');
      return muted;
    },
    click: () => tone(620, 0.045, 'triangle', 0.08, 420),
    shoot: () => tone(780, 0.07, 'sawtooth', 0.07, 260),
    hit: () => tone(210, 0.09, 'square', 0.09, 80),
    explode: () => tone(140, 0.22, 'sawtooth', 0.14, 38),
    coin: () => {
      tone(880, 0.06, 'sine', 0.1, 1180);
      setTimeout(() => tone(1320, 0.09, 'sine', 0.09), 50);
    },
    combo: (n = 1) => tone(420 + Math.min(n, 8) * 85, 0.12, 'triangle', 0.11, 660 + Math.min(n, 8) * 90),
    win: () => [523, 659, 784, 1046].forEach((f, i) => setTimeout(() => tone(f, 0.14, 'triangle', 0.11), i * 85)),
    lose: () => [360, 270, 190].forEach((f, i) => setTimeout(() => tone(f, 0.18, 'sawtooth', 0.1), i * 110)),
  };
})();

window.LeoArcade = {
  getBest: (key) => parseInt(localStorage.getItem('leo_best_' + key) || '0', 10) || 0,
  setBest: (key, val) => {
    const prev = window.LeoArcade.getBest(key);
    if (val > prev) {
      localStorage.setItem('leo_best_' + key, String(val));
      return val;
    }
    return prev;
  },
  bindMuteButton: (btn) => {
    const sync = () => { btn.textContent = window.LeoAudio.isMuted() ? '🔇' : '🔊'; };
    sync();
    btn.addEventListener('click', () => {
      window.LeoAudio.toggleMute();
      sync();
    });
  },
  fitCanvas: (canvas) => {
    const rect = canvas.parentElement.getBoundingClientRect();
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const w = Math.max(1, Math.floor(rect.width));
    const h = Math.max(1, Math.floor(rect.height));
    if (canvas.width !== Math.floor(w * dpr) || canvas.height !== Math.floor(h * dpr)) {
      canvas.width = Math.floor(w * dpr);
      canvas.height = Math.floor(h * dpr);
    }
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    return { ctx, w, h };
  },
  ParticlePool: class {
    constructor() { this.items = []; }
    burst(x, y, color = '#00e5ff', count = 16, speed = 220) {
      for (let i = 0; i < count; i++) {
        const a = Math.random() * Math.PI * 2;
        const s = (0.35 + Math.random() * 0.85) * speed;
        this.items.push({
          x, y,
          vx: Math.cos(a) * s,
          vy: Math.sin(a) * s,
          r: 2 + Math.random() * 3.2,
          life: 0.4 + Math.random() * 0.35,
          maxLife: 0.75,
          color
        });
      }
    }
    updateAndDraw(ctx, dt) {
      for (let i = this.items.length - 1; i >= 0; i--) {
        const p = this.items[i];
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.vx *= 0.94;
        p.vy *= 0.94;
        p.life -= dt;
        if (p.life <= 0) {
          this.items.splice(i, 1);
          continue;
        }
        ctx.globalAlpha = Math.max(0, p.life / p.maxLife);
        ctx.fillStyle = p.color;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
        ctx.fill();
      }
      ctx.globalAlpha = 1;
    }
  }
};
