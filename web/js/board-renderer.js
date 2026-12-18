import { ArmyColor, PieceType, isGameOverStatus, isLightSquare } from "./chess-engine.js";

export const ROYAL_SHOP_THEMES = {
  classic_navy: {
    id: "classic_navy",
    coinPrice: 0,
    lightSquare: "#E9E5DC",
    darkSquare: "#1A2B4C",
    framePrimary: "#101B32",
    frameWallA: "#0B1426",
    frameWallB: "#0F1B33",
    borderAccent: "#D6A642",
  },
  emerald_forest: {
    id: "emerald_forest",
    coinPrice: 250,
    lightSquare: "#EDEAD9",
    darkSquare: "#1D5E3A",
    framePrimary: "#113724",
    frameWallA: "#0B2418",
    frameWallB: "#15462D",
    borderAccent: "#E2C063",
  },
  crimson_throne: {
    id: "crimson_throne",
    coinPrice: 400,
    lightSquare: "#F3E7D8",
    darkSquare: "#6E1D26",
    framePrimary: "#3D0D14",
    frameWallA: "#28080D",
    frameWallB: "#4C121B",
    borderAccent: "#F3D17A",
  },
  imperial_gold: {
    id: "imperial_gold",
    coinPrice: 700,
    lightSquare: "#FAF0CA",
    darkSquare: "#574018",
    framePrimary: "#241908",
    frameWallA: "#160F04",
    frameWallB: "#34240B",
    borderAccent: "#FFE599",
  },
};

function paletteFor(army) {
  if (army === ArmyColor.ROYAL_GOLD) {
    return {
      primary: "#D6A642",
      highlight: "#F3D17A",
      shadow: "#8C6318",
      trim: "#141824",
      accent: "#A82424",
      outline: "#2B1C06",
      eyeGlow: "#FFE599",
    };
  }
  return {
    primary: "#C8CDD5",
    highlight: "#F2F6FC",
    shadow: "#727C8E",
    trim: "#F2EFE9",
    accent: "#285AA8",
    outline: "#1A253A",
    eyeGlow: "#4F82CC",
  };
}

export function drawAnimalPiece(ctx, army, type, cx, baseY, unitSize, isSelected = false, is3D = true, reducedFx = false) {
  const pal = paletteFor(army);
  const s = unitSize;
  const lift = isSelected ? s * 0.14 : 0;
  const y = baseY - lift;

  ctx.save();

  // Cast shadow
  if (!reducedFx) {
    ctx.fillStyle = isSelected ? "rgba(0,0,0,0.48)" : "rgba(0,0,0,0.35)";
    ctx.beginPath();
    ctx.ellipse(cx, baseY, s * 0.40, s * 0.13, 0, 0, Math.PI * 2);
    ctx.fill();
  }

  // Selection halo
  if (isSelected) {
    ctx.strokeStyle = "rgba(243, 209, 122, 0.72)";
    ctx.lineWidth = Math.max(2, s * 0.045);
    ctx.beginPath();
    ctx.ellipse(cx, baseY, s * 0.46, s * 0.16, 0, 0, Math.PI * 2);
    ctx.stroke();
  }

  // Sculpted 3D Pedestal
  const baseW =
    type === PieceType.KING || type === PieceType.QUEEN
      ? s * 0.72
      : type === PieceType.ROOK
      ? s * 0.70
      : type === PieceType.BISHOP || type === PieceType.KNIGHT
      ? s * 0.64
      : s * 0.56;
  const baseH = s * (is3D ? 0.22 : 0.18);

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.ellipse(cx, y, baseW / 2, baseH / 2, 0, 0, Math.PI * 2);
  ctx.fill();

  const pedGrad = ctx.createLinearGradient(cx - baseW / 2, y - baseH, cx + baseW / 2, y);
  pedGrad.addColorStop(0, pal.highlight);
  pedGrad.addColorStop(0.5, pal.primary);
  pedGrad.addColorStop(1, pal.shadow);
  ctx.fillStyle = pedGrad;
  ctx.beginPath();
  ctx.ellipse(cx, y - baseH * 0.35, baseW * 0.46, baseH * 0.42, 0, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.ellipse(cx, y - baseH * 0.68, baseW * 0.36, baseH * 0.24, 0, 0, Math.PI * 2);
  ctx.fill();

  const bodyTopY = y - baseH * 0.75;

  // Flowing Royal Cape (Capture2/Capture3/Capture4 inspired)
  const cs =
    type === PieceType.KING || type === PieceType.QUEEN
      ? 1.0
      : type === PieceType.PAWN
      ? 0.72
      : 0.88;
  ctx.fillStyle = pal.accent;
  ctx.strokeStyle = pal.highlight;
  ctx.lineWidth = Math.max(1, s * 0.018);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.16 * cs, bodyTopY - s * 0.42 * cs);
  ctx.quadraticCurveTo(cx - s * 0.34 * cs, bodyTopY - s * 0.14 * cs, cx - s * 0.30 * cs, y - baseH * 0.25);
  ctx.lineTo(cx + s * 0.30 * cs, y - baseH * 0.25);
  ctx.quadraticCurveTo(cx + s * 0.34 * cs, bodyTopY - s * 0.14 * cs, cx + s * 0.16 * cs, bodyTopY - s * 0.42 * cs);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  if (type === PieceType.KING) drawLion(ctx, cx, bodyTopY, s, pal);
  else if (type === PieceType.QUEEN) drawLioness(ctx, cx, bodyTopY, s, pal);
  else if (type === PieceType.ROOK) drawBear(ctx, cx, bodyTopY, s, pal);
  else if (type === PieceType.KNIGHT) drawWolf(ctx, cx, bodyTopY, s, pal);
  else if (type === PieceType.BISHOP) drawOwl(ctx, cx, bodyTopY, s, pal);
  else drawRabbit(ctx, cx, bodyTopY, s, pal);

  ctx.restore();
}

function bodyGrad(ctx, cx, s, pal) {
  const g = ctx.createLinearGradient(cx - s * 0.25, 0, cx + s * 0.25, 0);
  g.addColorStop(0, pal.shadow);
  g.addColorStop(0.35, pal.primary);
  g.addColorStop(0.6, pal.highlight);
  g.addColorStop(1, pal.shadow);
  return g;
}

function drawLion(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.024);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.27, by);
  ctx.lineTo(cx - s * 0.20, by - s * 0.48);
  ctx.lineTo(cx + s * 0.20, by - s * 0.48);
  ctx.lineTo(cx + s * 0.27, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.14, by - s * 0.44);
  ctx.lineTo(cx, by - s * 0.08);
  ctx.lineTo(cx + s * 0.14, by - s * 0.44);
  ctx.closePath();
  ctx.fill();

  const mcY = by - s * 0.66;
  const spikes = 12;
  ctx.fillStyle = pal.shadow;
  ctx.beginPath();
  for (let i = 0; i < spikes * 2; i++) {
    const a = (i * Math.PI) / spikes - Math.PI / 2;
    const r = i % 2 === 0 ? s * 0.30 : s * 0.21;
    const px = cx + Math.cos(a) * r;
    const py = mcY + Math.sin(a) * r;
    if (i === 0) ctx.moveTo(px, py);
    else ctx.lineTo(px, py);
  }
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.primary;
  ctx.beginPath();
  ctx.arc(cx, mcY, s * 0.16, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx - s * 0.055, mcY - s * 0.02, s * 0.025, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.055, mcY - s * 0.02, s * 0.025, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.eyeGlow;
  ctx.beginPath();
  ctx.arc(cx - s * 0.055, mcY - s * 0.025, s * 0.013, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.055, mcY - s * 0.025, s * 0.013, 0, Math.PI * 2);
  ctx.fill();

  // Crown + Cross
  const cy = mcY - s * 0.22;
  ctx.fillStyle = pal.highlight;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.16, cy + s * 0.08);
  ctx.lineTo(cx - s * 0.19, cy - s * 0.08);
  ctx.lineTo(cx - s * 0.08, cy - s * 0.01);
  ctx.lineTo(cx, cy - s * 0.14);
  ctx.lineTo(cx + s * 0.08, cy - s * 0.01);
  ctx.lineTo(cx + s * 0.19, cy - s * 0.08);
  ctx.lineTo(cx + s * 0.16, cy + s * 0.08);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.strokeStyle = pal.highlight;
  ctx.lineWidth = Math.max(1.5, s * 0.032);
  ctx.beginPath();
  ctx.moveTo(cx, cy - s * 0.14);
  ctx.lineTo(cx, cy - s * 0.24);
  ctx.moveTo(cx - s * 0.045, cy - s * 0.20);
  ctx.lineTo(cx + s * 0.045, cy - s * 0.20);
  ctx.stroke();
}

function drawLioness(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.022);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.25, by);
  ctx.quadraticCurveTo(cx - s * 0.12, by - s * 0.30, cx - s * 0.15, by - s * 0.50);
  ctx.lineTo(cx + s * 0.15, by - s * 0.50);
  ctx.quadraticCurveTo(cx + s * 0.12, by - s * 0.30, cx + s * 0.25, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.ellipse(cx, by - s * 0.48, s * 0.16, s * 0.05, 0, 0, Math.PI * 2);
  ctx.fill();

  const hy = by - s * 0.65;
  ctx.fillStyle = pal.shadow;
  ctx.beginPath();
  ctx.arc(cx - s * 0.14, hy - s * 0.10, s * 0.075, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.14, hy - s * 0.10, s * 0.075, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.primary;
  ctx.beginPath();
  ctx.arc(cx, hy, s * 0.17, 0, Math.PI * 2);
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx - s * 0.055, hy - s * 0.02, s * 0.022, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.055, hy - s * 0.02, s * 0.022, 0, Math.PI * 2);
  ctx.fill();

  // Tiara
  const ty = hy - s * 0.16;
  ctx.fillStyle = pal.highlight;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.15, ty + s * 0.03);
  ctx.lineTo(cx - s * 0.10, ty - s * 0.10);
  ctx.lineTo(cx - s * 0.04, ty - s * 0.03);
  ctx.lineTo(cx, ty - s * 0.16);
  ctx.lineTo(cx + s * 0.04, ty - s * 0.03);
  ctx.lineTo(cx + s * 0.10, ty - s * 0.10);
  ctx.lineTo(cx + s * 0.15, ty + s * 0.03);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.arc(cx, ty - s * 0.07, s * 0.032, 0, Math.PI * 2);
  ctx.fill();
}

function drawBear(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.024);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.24, by);
  ctx.lineTo(cx - s * 0.21, by - s * 0.44);
  ctx.lineTo(cx + s * 0.21, by - s * 0.44);
  ctx.lineTo(cx + s * 0.24, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.trim;
  ctx.fillRect(cx - s * 0.25, by - s * 0.50, s * 0.50, s * 0.09);

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.10, by - s * 0.36);
  ctx.lineTo(cx + s * 0.10, by - s * 0.36);
  ctx.lineTo(cx + s * 0.08, by - s * 0.18);
  ctx.lineTo(cx, by - s * 0.11);
  ctx.lineTo(cx - s * 0.08, by - s * 0.18);
  ctx.closePath();
  ctx.fill();

  const hy = by - s * 0.62;
  ctx.fillStyle = pal.primary;
  ctx.beginPath();
  ctx.arc(cx - s * 0.15, hy - s * 0.12, s * 0.07, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.15, hy - s * 0.12, s * 0.07, 0, Math.PI * 2);
  ctx.fill();

  ctx.beginPath();
  ctx.arc(cx, hy, s * 0.18, 0, Math.PI * 2);
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.highlight;
  ctx.beginPath();
  ctx.ellipse(cx, hy + s * 0.05, s * 0.085, s * 0.06, 0, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx - s * 0.065, hy - s * 0.05, s * 0.02, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.065, hy - s * 0.05, s * 0.02, 0, Math.PI * 2);
  ctx.fill();

  ctx.fillStyle = pal.highlight;
  for (let i = -1; i <= 1; i++) {
    ctx.fillRect(cx + i * s * 0.085 - s * 0.028, hy - s * 0.23, s * 0.056, s * 0.07);
  }
}

function drawWolf(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.024);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.22, by);
  ctx.quadraticCurveTo(cx - s * 0.24, by - s * 0.35, cx - s * 0.06, by - s * 0.62);
  ctx.lineTo(cx - s * 0.11, by - s * 0.85);
  ctx.lineTo(cx + s * 0.01, by - s * 0.72);
  ctx.lineTo(cx + s * 0.09, by - s * 0.86);
  ctx.lineTo(cx + s * 0.12, by - s * 0.66);
  ctx.lineTo(cx + s * 0.27, by - s * 0.56);
  ctx.lineTo(cx + s * 0.24, by - s * 0.47);
  ctx.lineTo(cx + s * 0.10, by - s * 0.46);
  ctx.lineTo(cx + s * 0.16, by - s * 0.32);
  ctx.quadraticCurveTo(cx + s * 0.18, by - s * 0.15, cx + s * 0.21, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.17, by - s * 0.28);
  ctx.lineTo(cx + s * 0.15, by - s * 0.24);
  ctx.lineTo(cx + s * 0.18, by - s * 0.16);
  ctx.lineTo(cx - s * 0.19, by - s * 0.20);
  ctx.closePath();
  ctx.fill();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx + s * 0.07, by - s * 0.61, s * 0.03, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.25, by - s * 0.54, s * 0.028, 0, Math.PI * 2);
  ctx.fill();
  ctx.fillStyle = pal.eyeGlow;
  ctx.beginPath();
  ctx.arc(cx + s * 0.075, by - s * 0.61, s * 0.017, 0, Math.PI * 2);
  ctx.fill();
}

function drawOwl(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.022);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.21, by);
  ctx.quadraticCurveTo(cx - s * 0.26, by - s * 0.34, cx - s * 0.13, by - s * 0.55);
  ctx.lineTo(cx + s * 0.13, by - s * 0.55);
  ctx.quadraticCurveTo(cx + s * 0.26, by - s * 0.34, cx + s * 0.21, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.moveTo(cx, by - s * 0.44);
  ctx.lineTo(cx + s * 0.09, by - s * 0.27);
  ctx.lineTo(cx, by - s * 0.10);
  ctx.lineTo(cx - s * 0.09, by - s * 0.27);
  ctx.closePath();
  ctx.fill();

  const hy = by - s * 0.62;
  ctx.fillStyle = pal.primary;
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.16, hy + s * 0.04);
  ctx.lineTo(cx - s * 0.21, hy - s * 0.19);
  ctx.lineTo(cx - s * 0.07, hy - s * 0.11);
  ctx.lineTo(cx, hy - s * 0.18);
  ctx.lineTo(cx + s * 0.07, hy - s * 0.11);
  ctx.lineTo(cx + s * 0.21, hy - s * 0.19);
  ctx.lineTo(cx + s * 0.16, hy + s * 0.04);
  ctx.quadraticCurveTo(cx, hy + s * 0.16, cx - s * 0.16, hy + s * 0.04);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx - s * 0.068, hy - s * 0.02, s * 0.052, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.068, hy - s * 0.02, s * 0.052, 0, Math.PI * 2);
  ctx.fill();
  ctx.fillStyle = pal.eyeGlow;
  ctx.beginPath();
  ctx.arc(cx - s * 0.068, hy - s * 0.02, s * 0.026, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.068, hy - s * 0.02, s * 0.026, 0, Math.PI * 2);
  ctx.fill();
}

function drawRabbit(ctx, cx, by, s, pal) {
  ctx.fillStyle = bodyGrad(ctx, cx, s, pal);
  ctx.strokeStyle = pal.outline;
  ctx.lineWidth = Math.max(1, s * 0.022);
  ctx.beginPath();
  ctx.moveTo(cx - s * 0.17, by);
  ctx.quadraticCurveTo(cx - s * 0.18, by - s * 0.25, cx - s * 0.10, by - s * 0.36);
  ctx.lineTo(cx + s * 0.10, by - s * 0.36);
  ctx.quadraticCurveTo(cx + s * 0.18, by - s * 0.25, cx + s * 0.17, by);
  ctx.closePath();
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.accent;
  ctx.beginPath();
  ctx.arc(cx, by - s * 0.19, s * 0.042, 0, Math.PI * 2);
  ctx.fill();

  const hy = by - s * 0.45;
  ctx.fillStyle = pal.primary;
  // Ears
  ctx.beginPath();
  ctx.ellipse(cx - s * 0.07, hy - s * 0.20, s * 0.045, s * 0.14, -0.15, 0, Math.PI * 2);
  ctx.fill();
  ctx.stroke();
  ctx.beginPath();
  ctx.ellipse(cx + s * 0.07, hy - s * 0.20, s * 0.045, s * 0.14, 0.15, 0, Math.PI * 2);
  ctx.fill();
  ctx.stroke();

  ctx.beginPath();
  ctx.ellipse(cx, hy, s * 0.135, s * 0.115, 0, 0, Math.PI * 2);
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = pal.trim;
  ctx.beginPath();
  ctx.arc(cx - s * 0.05, hy - s * 0.02, s * 0.02, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.05, hy - s * 0.02, s * 0.02, 0, Math.PI * 2);
  ctx.fill();
  ctx.fillStyle = pal.eyeGlow;
  ctx.beginPath();
  ctx.arc(cx - s * 0.05, hy - s * 0.024, s * 0.01, 0, Math.PI * 2);
  ctx.arc(cx + s * 0.05, hy - s * 0.024, s * 0.01, 0, Math.PI * 2);
  ctx.fill();
}

export class BoardRenderer {
  constructor(canvas, onSquareTap) {
    this.canvas = canvas;
    this.ctx = canvas.getContext("2d");
    this.onSquareTap = onSquareTap;
    this.viewMode = "3D";
    this.flipped = false;
    this.reducedEffects = false;
    this.boardTheme = ROYAL_SHOP_THEMES.classic_navy;

    this.yaw = 0;
    this.targetYaw = 0;
    this.pitch = 46;
    this.targetPitch = 46;
    this.zoom = 1.0;
    this.targetZoom = 1.0;

    this.animMove = null;
    this.animProgress = 1;
    this.state = null;

    this.#bindEvents();
    this.#loop();
  }

  setTheme(themeId) {
    this.boardTheme = ROYAL_SHOP_THEMES[themeId] || ROYAL_SHOP_THEMES.classic_navy;
  }

  setFlipped(flipped) {
    this.flipped = flipped;
    this.targetYaw = flipped ? 180 : 0;
  }

  resetCamera() {
    this.targetYaw = this.flipped ? 180 : 0;
    this.targetPitch = 46;
    this.targetZoom = 1.0;
  }

  triggerMoveAnimation(move) {
    if (move) {
      this.animMove = move;
      this.animProgress = 0;
    }
  }

  setState(state) {
    this.state = state;
  }

  #bindEvents() {
    let dragging = false;
    let maxDistFromDown = 0;
    let downX = 0;
    let downY = 0;
    let lastX = 0;
    let lastY = 0;
    const activePointers = new Map();
    let lastPinchDist = null;

    this.canvas.addEventListener("pointerdown", (e) => {
      try {
        this.canvas.setPointerCapture(e.pointerId);
      } catch {}
      activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (activePointers.size === 1) {
        dragging = true;
        maxDistFromDown = 0;
        downX = e.clientX;
        downY = e.clientY;
        lastX = e.clientX;
        lastY = e.clientY;
      } else if (activePointers.size === 2) {
        const pts = Array.from(activePointers.values());
        lastPinchDist = Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y);
        maxDistFromDown = 999;
      }
    });

    this.canvas.addEventListener("pointermove", (e) => {
      if (!activePointers.has(e.pointerId)) return;
      activePointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

      if (activePointers.size === 2 && this.viewMode === "3D") {
        const pts = Array.from(activePointers.values());
        const dist = Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y);
        if (lastPinchDist) {
          this.targetZoom = Math.min(1.55, Math.max(0.75, this.targetZoom * (dist / lastPinchDist)));
        }
        lastPinchDist = dist;
        maxDistFromDown = 999;
        return;
      }

      if (dragging) {
        const distFromDown = Math.hypot(e.clientX - downX, e.clientY - downY);
        if (distFromDown > maxDistFromDown) maxDistFromDown = distFromDown;
        if (this.viewMode === "3D" && maxDistFromDown > 10) {
          const dx = e.clientX - lastX;
          const dy = e.clientY - lastY;
          this.targetYaw -= dx * 0.35;
          this.targetPitch = Math.min(76, Math.max(24, this.targetPitch + dy * 0.25));
        }
        lastX = e.clientX;
        lastY = e.clientY;
      }
    });

    const handleUp = (e) => {
      const distFromDown = Math.hypot(e.clientX - downX, e.clientY - downY);
      if (distFromDown > maxDistFromDown) maxDistFromDown = distFromDown;
      const wasTap = e.type === "pointerup" && maxDistFromDown <= 12 && activePointers.size <= 1;
      activePointers.delete(e.pointerId);
      if (activePointers.size < 2) lastPinchDist = null;
      if (activePointers.size === 0) dragging = false;

      if (wasTap) {
        const rect = this.canvas.getBoundingClientRect();
        const x = e.clientX - rect.left;
        const y = e.clientY - rect.top;
        const hit = this.#hitTest(x, y, rect.width, rect.height);
        if (hit) this.onSquareTap(hit);
      }
    };

    this.canvas.addEventListener("pointerup", handleUp);
    this.canvas.addEventListener("pointercancel", handleUp);

    this.canvas.addEventListener(
      "wheel",
      (e) => {
        if (this.viewMode !== "3D") return;
        e.preventDefault();
        const factor = e.deltaY > 0 ? 0.92 : 1.08;
        this.targetZoom = Math.min(1.55, Math.max(0.75, this.targetZoom * factor));
      },
      { passive: false }
    );
  }

  #projection(w, h) {
    const cx = w * 0.5;
    const cy = h * 0.53;
    const yawRad = (this.yaw * Math.PI) / 180;
    const pitchRad = (this.pitch * Math.PI) / 180;
    const cosY = Math.cos(yawRad);
    const sinY = Math.sin(yawRad);
    const cosP = Math.cos(pitchRad);
    const sinP = Math.sin(pitchRad);
    const camDist = 17.5;
    const focal = Math.min(w, h) * 1.32 * this.zoom;

    return {
      project(wx, wy, wz) {
        const x1 = wx * cosY - wy * sinY;
        const y1 = wx * sinY + wy * cosY;
        const depth = Math.max(2.5, camDist + y1 * cosP - wz * sinP);
        const screenY = -(y1 * sinP + wz * cosP);
        return {
          x: cx + (x1 / depth) * focal,
          y: cy + (screenY / depth) * focal,
          depth,
        };
      },
      unproject(sx, sy) {
        const u = (sx - cx) / focal;
        const v = (sy - cy) / focal;
        const denom = sinP + v * cosP;
        if (Math.abs(denom) < 0.05) return null;
        const y1 = -(v * camDist) / denom;
        const depth = camDist + y1 * cosP;
        if (depth <= 2.0) return null;
        const x1 = u * depth;
        return {
          wx: x1 * cosY + y1 * sinY,
          wy: -x1 * sinY + y1 * cosY,
        };
      },
      scaleAt(depth) {
        return focal / Math.max(2.5, depth);
      },
    };
  }

  #hitTest(sx, sy, w, h) {
    if (this.viewMode === "2D") {
      const size = Math.min(w, h) - 20;
      const ox = (w - size) / 2;
      const oy = (h - size) / 2;
      if (sx < ox || sx > ox + size || sy < oy || sy > oy + size) return null;
      const cell = size / 8;
      const col = Math.min(7, Math.max(0, Math.floor((sx - ox) / cell)));
      const row = Math.min(7, Math.max(0, Math.floor((sy - oy) / cell)));
      const file = this.flipped ? 7 - col : col;
      const rank = this.flipped ? row : 7 - row;
      return { rank, file };
    }
    const proj = this.#projection(w, h);
    const hit = proj.unproject(sx, sy);
    let groundSq = null;
    if (hit) {
      const file = Math.floor(hit.wx + 4);
      const rank = Math.floor(hit.wy + 4);
      if (rank >= 0 && rank <= 7 && file >= 0 && file <= 7) {
        groundSq = { rank, file };
      }
    }

    let pieceSq = null;
    const board = this.state?.board;
    const legalTargets = this.state?.legalTargets;
    if (board && board.size > 0) {
      const projected = [];
      for (const [k] of board.entries()) {
        const [rank, file] = k.split(",").map(Number);
        const base = proj.project(file - 3.5, rank - 3.5, 0.02);
        projected.push({ rank, file, base });
      }
      projected.sort((a, b) => a.base.depth - b.base.depth);
      for (const item of projected) {
        const unit = proj.scaleAt(item.base.depth) * 0.94;
        const halfW = unit * 0.36;
        const topY = item.base.y - unit * 0.90;
        const bottomY = item.base.y + unit * 0.14;
        if (sx >= item.base.x - halfW && sx <= item.base.x + halfW && sy >= topY && sy <= bottomY) {
          pieceSq = { rank: item.rank, file: item.file };
          break;
        }
      }
    }

    if (pieceSq && legalTargets?.has(`${pieceSq.rank},${pieceSq.file}`)) return pieceSq;
    if (groundSq && legalTargets?.has(`${groundSq.rank},${groundSq.file}`)) return groundSq;
    return pieceSq || groundSq;
  }

  #loop = () => {
    this.yaw += (this.targetYaw - this.yaw) * 0.16;
    this.pitch += (this.targetPitch - this.pitch) * 0.16;
    this.zoom += (this.targetZoom - this.zoom) * 0.18;

    if (this.animProgress < 1) {
      this.animProgress = Math.min(1, this.animProgress + 0.065);
      if (this.animProgress >= 1) this.animMove = null;
    }

    this.#render();
    requestAnimationFrame(this.#loop);
  };

  #render() {
    const rect = this.canvas.getBoundingClientRect();
    if (!rect.width || !rect.height) return;
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const cw = Math.round(rect.width * dpr);
    const ch = Math.round(rect.height * dpr);
    if (this.canvas.width !== cw || this.canvas.height !== ch) {
      this.canvas.width = cw;
      this.canvas.height = ch;
    }
    const ctx = this.ctx;
    ctx.save();
    ctx.scale(dpr, dpr);
    ctx.clearRect(0, 0, rect.width, rect.height);

    if (this.state) {
      if (this.viewMode === "3D") this.#render3D(ctx, rect.width, rect.height);
      else this.#render2D(ctx, rect.width, rect.height);
    }
    ctx.restore();
  }

  #render3D(ctx, w, h) {
    const proj = this.#projection(w, h);
    const { board, selected, legalTargets, lastMove, kingCheckSq, status } = this.state;

    // Frame
    const outer = 4.48;
    const thickness = 0.42;
    const tl = proj.project(-outer, outer, 0);
    const tr = proj.project(outer, outer, 0);
    const br = proj.project(outer, -outer, 0);
    const bl = proj.project(-outer, -outer, 0);
    const tlB = proj.project(-outer, outer, -thickness);
    const trB = proj.project(outer, outer, -thickness);
    const brB = proj.project(outer, -outer, -thickness);
    const blB = proj.project(-outer, -outer, -thickness);

    const theme = this.boardTheme || ROYAL_SHOP_THEMES.classic_navy;
    const walls = [
      { pts: [bl, br, brB, blB], d: (bl.depth + br.depth) / 2, c: theme.frameWallA },
      { pts: [br, tr, trB, brB], d: (br.depth + tr.depth) / 2, c: theme.frameWallB },
      { pts: [tr, tl, tlB, trB], d: (tr.depth + tl.depth) / 2, c: theme.frameWallA },
      { pts: [tl, bl, blB, tlB], d: (tl.depth + bl.depth) / 2, c: theme.frameWallB },
    ].sort((a, b) => b.d - a.d);

    for (const wall of walls) {
      ctx.fillStyle = wall.c;
      ctx.beginPath();
      wall.pts.forEach((p, idx) => (idx === 0 ? ctx.moveTo(p.x, p.y) : ctx.lineTo(p.x, p.y)));
      ctx.closePath();
      ctx.fill();
      ctx.strokeStyle = theme.borderAccent;
      ctx.globalAlpha = 0.58;
      ctx.lineWidth = 1.5;
      ctx.stroke();
      ctx.globalAlpha = 1;
    }

    ctx.fillStyle = theme.framePrimary;
    ctx.beginPath();
    [tl, tr, br, bl].forEach((p, i) => (i === 0 ? ctx.moveTo(p.x, p.y) : ctx.lineTo(p.x, p.y)));
    ctx.closePath();
    ctx.fill();
    ctx.strokeStyle = theme.borderAccent;
    ctx.lineWidth = 2.5;
    ctx.stroke();

    // 64 Squares
    for (let rank = 0; rank < 8; rank++) {
      for (let file = 0; file < 8; file++) {
        const p00 = proj.project(file - 4, rank - 4, 0);
        const p10 = proj.project(file - 3, rank - 4, 0);
        const p11 = proj.project(file - 3, rank - 3, 0);
        const p01 = proj.project(file - 4, rank - 3, 0);

        ctx.beginPath();
        ctx.moveTo(p00.x, p00.y);
        ctx.lineTo(p10.x, p10.y);
        ctx.lineTo(p11.x, p11.y);
        ctx.lineTo(p01.x, p01.y);
        ctx.closePath();
        ctx.fillStyle = isLightSquare(rank, file) ? theme.lightSquare : theme.darkSquare;
        ctx.fill();

        const key = `${rank},${file}`;
        if (lastMove && ((lastMove.from.rank === rank && lastMove.from.file === file) || (lastMove.to.rank === rank && lastMove.to.file === file))) {
          ctx.fillStyle = "rgba(214,166,66,0.36)";
          ctx.fill();
        }
        if (selected && selected.rank === rank && selected.file === file) {
          ctx.fillStyle = "rgba(243,209,122,0.48)";
          ctx.fill();
          ctx.strokeStyle = "#F3D17A";
          ctx.lineWidth = 2.5;
          ctx.stroke();
        }
        if (kingCheckSq && kingCheckSq.rank === rank && kingCheckSq.file === file) {
          const pulse = isGameOverStatus(status) ? 0.78 : 0.45 + 0.35 * Math.sin(Date.now() / 180);
          ctx.fillStyle = `rgba(168,58,58,${pulse})`;
          ctx.fill();
        }
        if (legalTargets.has(key)) {
          const c = proj.project(file - 3.5, rank - 3.5, 0.02);
          const rad = proj.scaleAt(c.depth) * (board.has(key) ? 0.36 : 0.16);
          ctx.beginPath();
          ctx.arc(c.x, c.y, rad, 0, Math.PI * 2);
          if (board.has(key)) {
            ctx.strokeStyle = "rgba(168,58,58,0.9)";
            ctx.lineWidth = Math.max(2.5, rad * 0.22);
            ctx.stroke();
          } else {
            ctx.fillStyle = "rgba(63,163,108,0.9)";
            ctx.fill();
          }
        }
      }
    }

    // Coordinates
    ctx.fillStyle = "rgba(214,166,66,0.9)";
    ctx.font = `bold ${Math.max(10, Math.round(Math.min(w, h) * 0.026))}px sans-serif`;
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    for (let i = 0; i < 8; i++) {
      const f = String.fromCharCode(65 + i);
      const pb = proj.project(i - 3.5, -4.25, 0.01);
      const pt = proj.project(i - 3.5, 4.25, 0.01);
      ctx.fillText(f, pb.x, pb.y);
      ctx.fillText(f, pt.x, pt.y);
      const r = String(i + 1);
      const pl = proj.project(-4.25, i - 3.5, 0.01);
      const pr = proj.project(4.25, i - 3.5, 0.01);
      ctx.fillText(r, pl.x, pl.y);
      ctx.fillText(r, pr.x, pr.y);
    }

    // Depth-sorted 3D Pieces
    const list = [];
    for (const [k, piece] of board.entries()) {
      const [rank, file] = k.split(",").map(Number);
      let wx = file - 3.5;
      let wy = rank - 3.5;
      let wz = 0.02;
      if (this.animMove && this.animMove.to.rank === rank && this.animMove.to.file === file && this.animProgress < 1) {
        const fx = this.animMove.from.file - 3.5;
        const fy = this.animMove.from.rank - 3.5;
        wx = fx + (wx - fx) * this.animProgress;
        wy = fy + (wy - fy) * this.animProgress;
        wz = 0.02 + Math.sin(this.animProgress * Math.PI) * 0.85;
      }
      const p = proj.project(wx, wy, wz);
      list.push({
        piece,
        p,
        isSelected: selected && selected.rank === rank && selected.file === file,
      });
    }
    list.sort((a, b) => b.p.depth - a.p.depth);

    for (const item of list) {
      const unit = proj.scaleAt(item.p.depth) * 0.94;
      drawAnimalPiece(ctx, item.piece.army, item.piece.type, item.p.x, item.p.y, unit, item.isSelected, true, this.reducedEffects);
    }
  }

  #render2D(ctx, w, h) {
    const { board, selected, legalTargets, lastMove, kingCheckSq } = this.state;
    const size = Math.min(w, h) - 20;
    const ox = (w - size) / 2;
    const oy = (h - size) / 2;
    const cell = size / 8;

    const theme = this.boardTheme || ROYAL_SHOP_THEMES.classic_navy;
    ctx.fillStyle = theme.frameWallA;
    ctx.strokeStyle = theme.borderAccent;
    ctx.lineWidth = 3;
    ctx.fillRect(ox - 8, oy - 8, size + 16, size + 16);
    ctx.strokeRect(ox - 8, oy - 8, size + 16, size + 16);

    for (let row = 0; row < 8; row++) {
      for (let col = 0; col < 8; col++) {
        const file = this.flipped ? 7 - col : col;
        const rank = this.flipped ? row : 7 - row;
        const x = ox + col * cell;
        const y = oy + row * cell;
        ctx.fillStyle = isLightSquare(rank, file) ? theme.lightSquare : theme.darkSquare;
        ctx.fillRect(x, y, cell, cell);

        const key = `${rank},${file}`;
        if (lastMove && ((lastMove.from.rank === rank && lastMove.from.file === file) || (lastMove.to.rank === rank && lastMove.to.file === file))) {
          ctx.fillStyle = "rgba(214,166,66,0.36)";
          ctx.fillRect(x, y, cell, cell);
        }
        if (selected && selected.rank === rank && selected.file === file) {
          ctx.fillStyle = "rgba(243,209,122,0.48)";
          ctx.fillRect(x, y, cell, cell);
        }
        if (kingCheckSq && kingCheckSq.rank === rank && kingCheckSq.file === file) {
          ctx.fillStyle = "rgba(168,58,58,0.68)";
          ctx.fillRect(x, y, cell, cell);
        }
        if (legalTargets.has(key)) {
          ctx.beginPath();
          ctx.arc(x + cell / 2, y + cell / 2, board.has(key) ? cell * 0.42 : cell * 0.16, 0, Math.PI * 2);
          if (board.has(key)) {
            ctx.strokeStyle = "rgba(168,58,58,0.9)";
            ctx.lineWidth = Math.max(2.5, cell * 0.08);
            ctx.stroke();
          } else {
            ctx.fillStyle = "rgba(63,163,108,0.9)";
            ctx.fill();
          }
        }
      }
    }

    for (let row = 0; row < 8; row++) {
      for (let col = 0; col < 8; col++) {
        const file = this.flipped ? 7 - col : col;
        const rank = this.flipped ? row : 7 - row;
        const piece = board.get(`${rank},${file}`);
        if (!piece) continue;
        drawAnimalPiece(
          ctx,
          piece.army,
          piece.type,
          ox + col * cell + cell * 0.5,
          oy + row * cell + cell * 0.85,
          cell * 0.82,
          selected && selected.rank === rank && selected.file === file,
          false,
          this.reducedEffects
        );
      }
    }
  }
}
