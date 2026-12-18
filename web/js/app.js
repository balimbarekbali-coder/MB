import {
  ArmyColor,
  ChessEngine,
  GameStatus,
  MATERIAL_VALUES,
  PROMOTION_CHOICES,
  fromAlgebraic,
  isGameOverStatus,
  sqKey,
  toAlgebraic,
} from "./chess-engine.js";
import { AiDifficulty, chooseBestMove } from "./chess-ai.js";
import { LANGUAGES, statusText } from "./i18n.js";
import { SoundManager } from "./sound.js";
import { BoardRenderer, ROYAL_SHOP_THEMES } from "./board-renderer.js";

const PREFS_KEY = "lionora_web_prefs_v2";
const MATCH_KEY = "lionora_web_match_v1";
const WALLET_KEY = "lionora_web_wallet_v1";
const CUP_KEY = "lionora_web_cup_v1";

const TIME_CONTROLS = {
  UNLIMITED: { min: 0, inc: 0 },
  BLITZ_5_0: { min: 5, inc: 0 },
  RAPID_10_5: { min: 10, inc: 5 },
  CLASSICAL_15_10: { min: 15, inc: 10 },
};

class LionoraWebApp {
  constructor() {
    this.engine = new ChessEngine();
    this.sound = new SoundManager();
    this.prefs = this.#loadPrefs();
    this.wallet = this.#loadWallet();
    this.cup = this.#loadCup();
    this.sound.enabled = this.prefs.soundEnabled;

    this.mode = "LOCAL_TWO_PLAYER";
    this.timeControl = this.prefs.timeControl;
    this.aiDifficulty = AiDifficulty.TACTICIAN;
    this.humanArmy = ArmyColor.ROYAL_GOLD;
    this.isAiThinking = false;
    this.aiTimer = null;
    this.aiWatchdog = null;
    this.aiRequestId = 0;
    this.aiWorker = null;
    this.activeCupMatchOpponent = null;
    this.rewardClaimed = false;

    this.goldMs = 0;
    this.silverMs = 0;
    this.selected = null;
    this.legalTargets = new Set();
    this.flipped = false;
    this.pendingPromotion = null;
    this.clockTimer = null;
    this.turnHint = null;
    this.turnHintTimer = null;
    this.lastTick = Date.now();

    this.renderer = new BoardRenderer(
      document.getElementById("chess-canvas"),
      (sq) => this.#onSquareTap(sq)
    );
    this.renderer.viewMode = this.prefs.viewMode;
    this.renderer.reducedEffects = this.prefs.reducedEffects;
    this.renderer.setTheme(this.wallet.equippedTheme);

    this.#bindUi();
    this.#applyLanguage();
    this.#refreshWalletHud();
    this.#refreshResumeButton();
    this.#registerServiceWorker();
    this.#checkSharedFenParam();
  }

  #loadPrefs() {
    try {
      const raw = localStorage.getItem(PREFS_KEY);
      if (raw) {
        return {
          language: "en",
          soundEnabled: true,
          viewMode: "3D",
          autoFlip: false,
          reducedEffects: false,
          timeControl: "RAPID_10_5",
          ...JSON.parse(raw),
        };
      }
    } catch {}
    return {
      language: "en",
      soundEnabled: true,
      viewMode: "3D",
      autoFlip: false,
      reducedEffects: false,
      timeControl: "RAPID_10_5",
    };
  }

  #savePrefs() {
    try {
      localStorage.setItem(PREFS_KEY, JSON.stringify(this.prefs));
    } catch {}
  }

  #loadWallet() {
    try {
      const raw = localStorage.getItem(WALLET_KEY);
      if (raw) {
        return {
          coins: 500,
          unlockedThemes: ["classic_navy"],
          equippedTheme: "classic_navy",
          ...JSON.parse(raw),
        };
      }
    } catch {}
    return { coins: 500, unlockedThemes: ["classic_navy"], equippedTheme: "classic_navy" };
  }

  #saveWallet() {
    try {
      localStorage.setItem(WALLET_KEY, JSON.stringify(this.wallet));
    } catch {}
    this.#refreshWalletHud();
  }

  #refreshWalletHud() {
    const coinsEl = document.getElementById("menu-coins-val");
    const badgeEl = document.getElementById("shop-coins-badge");
    if (coinsEl) coinsEl.textContent = String(this.wallet.coins);
    if (badgeEl) badgeEl.textContent = `${this.wallet.coins} 🪙`;
  }

  #loadCup() {
    try {
      const raw = localStorage.getItem(CUP_KEY);
      if (raw) return JSON.parse(raw);
    } catch {}
    return this.#defaultCup();
  }

  #defaultCup() {
    return {
      title: "Royal Crown Cup",
      players: [
        { id: "you", name: "You", points: 0, difficulty: null },
        { id: "bear", name: "Oak Bear", points: 0, difficulty: "APPRENTICE" },
        { id: "wolf", name: "Frost Wolf", points: 0, difficulty: "TACTICIAN" },
        { id: "lion", name: "King Lion", points: 0, difficulty: "GRANDMASTER" },
      ],
      nextOpponentIdx: 1,
    };
  }

  #saveCup() {
    try {
      localStorage.setItem(CUP_KEY, JSON.stringify(this.cup));
    } catch {}
  }

  #strings() {
    return LANGUAGES[this.prefs.language] || LANGUAGES.en;
  }

  #applyLanguage() {
    const s = this.#strings();
    document.documentElement.lang = s.code;
    document.documentElement.dir = s.rtl ? "rtl" : "ltr";
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (s[key]) el.textContent = s[key];
    });
    document.getElementById("btn-lang").textContent = s.name;
    this.#updateSoundIcons();
    this.#renderArenaHud();
  }

  #updateSoundIcons() {
    const icon = this.prefs.soundEnabled ? "🔊" : "🔇";
    document.getElementById("btn-menu-sound").textContent = icon;
    document.getElementById("btn-arena-sound").textContent = icon;
  }

  #bindUi() {
    document.getElementById("btn-lang").onclick = () => {
      const order = ["en", "ar", "fr"];
      this.prefs.language = order[(order.indexOf(this.prefs.language) + 1) % order.length];
      this.#savePrefs();
      this.#applyLanguage();
    };

    const toggleSound = () => {
      this.prefs.soundEnabled = !this.prefs.soundEnabled;
      this.sound.enabled = this.prefs.soundEnabled;
      this.#savePrefs();
      this.#updateSoundIcons();
    };
    document.getElementById("btn-menu-sound").onclick = toggleSound;
    document.getElementById("btn-arena-sound").onclick = toggleSound;

    document.getElementById("btn-menu-coins").onclick = () => this.#openShopModal();
    document.getElementById("btn-menu-settings").onclick = () => this.#openSettingsModal();
    document.getElementById("btn-arena-settings").onclick = () => this.#openSettingsModal();
    document.getElementById("btn-dock-settings").onclick = () => this.#openSettingsModal();

    const openGallery = () => this.#openGalleryModal();
    document.getElementById("btn-crest-gallery").onclick = openGallery;
    document.getElementById("hero-gallery-trigger").onclick = openGallery;
    document.getElementById("btn-open-gallery").onclick = openGallery;
    document.getElementById("btn-dock-gallery").onclick = openGallery;

    document.getElementById("btn-play-2p").onclick = () => this.#startMatch("LOCAL_TWO_PLAYER");
    document.getElementById("btn-play-practice").onclick = () => this.#startMatch("PRACTICE");
    document.getElementById("btn-resume").onclick = () => this.#resumeMatch();

    document.querySelectorAll("[data-hub]").forEach((btn) => {
      btn.onclick = () => this.#openFeatureHub(btn.getAttribute("data-hub"));
    });

    document.getElementById("btn-back-menu").onclick = () => this.#backToMenu();
    document.getElementById("btn-toggle-view").onclick = () => {
      this.prefs.viewMode = this.prefs.viewMode === "3D" ? "2D" : "3D";
      this.renderer.viewMode = this.prefs.viewMode;
      this.#savePrefs();
      this.#renderArenaHud();
    };
    document.getElementById("btn-undo").onclick = () => {
      if (this.mode !== "PRACTICE") return;
      if (this.engine.undo()) {
        this.sound.play("SELECT");
        this.selected = null;
        this.legalTargets.clear();
        this.#syncRenderer();
        this.#renderArenaHud();
        this.#persistMatch();
      }
    };
    document.getElementById("btn-flip").onclick = () => {
      this.flipped = !this.flipped;
      this.renderer.setFlipped(this.flipped);
      this.#renderArenaHud();
    };
    document.getElementById("btn-reset-cam").onclick = () => this.renderer.resetCamera();
    document.getElementById("btn-restart").onclick = () => this.#openRestartModal();
    document.getElementById("btn-play-again").onclick = () => {
      if (this.mode === "PLAY_VS_AI") {
        this.#startAiMatch(this.aiDifficulty, this.humanArmy, this.timeControl);
      } else {
        this.#startMatch(this.mode);
      }
    };

    document.getElementById("modal-backdrop").onclick = (e) => {
      if (e.target.id === "modal-backdrop") this.#closeModal();
    };
  }

  #checkSharedFenParam() {
    try {
      const url = new URL(window.location.href);
      const fen = url.searchParams.get("fen");
      if (fen && this.engine.loadFen(fen)) {
        this.mode = "FRIENDS";
        this.timeControl = this.prefs.timeControl;
        const ms = TIME_CONTROLS[this.timeControl].min * 60000;
        this.goldMs = ms;
        this.silverMs = ms;
        this.selected = null;
        this.legalTargets.clear();
        this.flipped = this.engine.turn === ArmyColor.ROYAL_SILVER;
        this.renderer.setFlipped(this.flipped);
        this.#showArena();
      }
    } catch {}
  }

  #cancelPendingAi() {
    clearTimeout(this.aiTimer);
    clearTimeout(this.aiWatchdog);
    this.aiRequestId += 1;
    this.isAiThinking = false;
  }

  #startMatch(mode, startArmy = ArmyColor.ROYAL_GOLD, tcOverride = null) {
    this.#cancelPendingAi();
    this.activeCupMatchOpponent = null;
    this.rewardClaimed = false;
    this.mode = mode;
    this.humanArmy = startArmy;
    this.timeControl = tcOverride || (mode === "PRACTICE" ? "UNLIMITED" : this.prefs.timeControl);
    const ms = TIME_CONTROLS[this.timeControl].min * 60000;
    this.goldMs = ms;
    this.silverMs = ms;
    this.engine.reset();
    this.selected = null;
    this.legalTargets.clear();
    this.turnHint = null;
    clearTimeout(this.turnHintTimer);
    this.flipped = startArmy === ArmyColor.ROYAL_SILVER;
    this.renderer.setFlipped(this.flipped);
    this.renderer.resetCamera();
    this.#showArena();
  }

  #startAiMatch(difficulty, humanArmy, timeControl, cupOpponentIdx = null) {
    this.#cancelPendingAi();
    this.rewardClaimed = false;
    this.mode = cupOpponentIdx != null ? "TOURNAMENT" : "PLAY_VS_AI";
    this.aiDifficulty = difficulty;
    this.humanArmy = humanArmy;
    this.activeCupMatchOpponent = cupOpponentIdx;
    this.timeControl = timeControl;
    const ms = TIME_CONTROLS[this.timeControl].min * 60000;
    this.goldMs = ms;
    this.silverMs = ms;
    this.engine.reset();
    this.selected = null;
    this.legalTargets.clear();
    this.turnHint = null;
    clearTimeout(this.turnHintTimer);
    this.flipped = humanArmy === ArmyColor.ROYAL_SILVER;
    this.renderer.setFlipped(this.flipped);
    this.renderer.resetCamera();
    this.#showArena();
    this.#triggerAiTurnIfNeeded();
  }

  #resumeMatch() {
    try {
      const saved = JSON.parse(localStorage.getItem(MATCH_KEY) || "null");
      if (!saved) return this.#startMatch("LOCAL_TWO_PLAYER");
      this.#cancelPendingAi();
      this.rewardClaimed = false;
      this.mode = saved.mode;
      this.timeControl = saved.timeControl;
      this.humanArmy = saved.humanArmy || ArmyColor.ROYAL_GOLD;
      this.aiDifficulty = AiDifficulty[saved.aiDifficulty] || AiDifficulty.TACTICIAN;
      this.goldMs = saved.goldMs;
      this.silverMs = saved.silverMs;
      this.engine.reset();
      for (const mv of saved.moves) {
        const from = fromAlgebraic(mv.from);
        const to = fromAlgebraic(mv.to);
        if (from && to) this.engine.makeMove(from, to, mv.promo || null);
      }
      this.selected = null;
      this.legalTargets.clear();
      this.turnHint = null;
      clearTimeout(this.turnHintTimer);
      this.flipped = this.humanArmy === ArmyColor.ROYAL_SILVER;
      this.renderer.setFlipped(this.flipped);
      this.#showArena();
      this.#triggerAiTurnIfNeeded();
    } catch {
      this.#startMatch("LOCAL_TWO_PLAYER");
    }
  }

  #showArena() {
    document.getElementById("menu-screen").classList.add("hidden");
    document.getElementById("arena-screen").classList.remove("hidden");
    this.#syncRenderer();
    this.#renderArenaHud();
    this.#startClockLoop();
  }

  #backToMenu() {
    this.#cancelPendingAi();
    clearInterval(this.clockTimer);
    this.#persistMatch();
    document.getElementById("arena-screen").classList.add("hidden");
    document.getElementById("menu-screen").classList.remove("hidden");
    this.#refreshWalletHud();
    this.#refreshResumeButton();
  }

  #refreshResumeButton() {
    let has = false;
    try {
      has = Boolean(localStorage.getItem(MATCH_KEY));
    } catch {}
    document.getElementById("btn-resume").classList.toggle("hidden", !has);
  }

  #isAiControlledMode() {
    return this.mode === "PLAY_VS_AI" || this.mode === "TOURNAMENT";
  }

  #showTurnHint(msg) {
    clearTimeout(this.turnHintTimer);
    this.turnHint = msg;
    this.#renderArenaHud();
    this.turnHintTimer = setTimeout(() => {
      if (this.turnHint === msg) {
        this.turnHint = null;
        this.#renderArenaHud();
      }
    }, 2200);
  }

  #onSquareTap(sq) {
    if (isGameOverStatus(this.engine.status) || this.pendingPromotion) return;
    const s = this.#strings();

    if (this.isAiThinking) {
      this.#showTurnHint(`🤖 ${s.aiThinking}`);
      return;
    }

    const key = sqKey(sq.rank, sq.file);
    const piece = this.engine.pieceAt(sq.rank, sq.file);

    if (this.#isAiControlledMode() && this.engine.turn !== this.humanArmy) {
      if (piece) {
        const armyName = this.engine.turn === ArmyColor.ROYAL_GOLD ? s.royalGoldArmy : s.royalSilverArmy;
        const msg =
          this.engine.moveHistory.length === 0 && this.engine.turn === ArmyColor.ROYAL_GOLD
            ? s.goldMovesFirstHint
            : s.turnWaitHint(armyName);
        this.#showTurnHint(msg);
      }
      return;
    }

    if (this.selected && this.legalTargets.has(key)) {
      if (this.engine.isRequiresPromotion(this.selected, sq)) {
        this.turnHint = null;
        this.pendingPromotion = { from: this.selected, to: sq };
        this.#openPromotionModal();
        return;
      }
      this.#executeMove(this.selected, sq, null);
      return;
    }

    if (piece && piece.army === this.engine.turn) {
      clearTimeout(this.turnHintTimer);
      this.turnHint = null;
      if (this.selected && this.selected.rank === sq.rank && this.selected.file === sq.file) {
        this.selected = null;
        this.legalTargets.clear();
      } else {
        this.selected = sq;
        this.legalTargets = new Set(
          this.engine.getLegalMovesFrom(sq.rank, sq.file).map((m) => sqKey(m.to.rank, m.to.file))
        );
        this.sound.play("SELECT");
      }
      this.#renderArenaHud();
    } else {
      if (piece && piece.army !== this.engine.turn) {
        const armyName = this.engine.turn === ArmyColor.ROYAL_GOLD ? s.royalGoldArmy : s.royalSilverArmy;
        const msg =
          this.engine.moveHistory.length === 0 && this.engine.turn === ArmyColor.ROYAL_GOLD
            ? s.goldMovesFirstHint
            : s.turnWaitHint(armyName);
        this.#showTurnHint(msg);
      }
      this.selected = null;
      this.legalTargets.clear();
    }
    this.#syncRenderer();
  }

  #executeMove(from, to, promo) {
    const mover = this.engine.turn;
    const mv = this.engine.makeMove(from, to, promo);
    if (!mv) return;

    const tc = TIME_CONTROLS[this.timeControl];
    if (this.mode !== "PRACTICE" && tc.min > 0 && tc.inc > 0) {
      if (mover === ArmyColor.ROYAL_GOLD) this.goldMs += tc.inc * 1000;
      else this.silverMs += tc.inc * 1000;
    }

    if (isGameOverStatus(this.engine.status)) this.sound.play("GAME_OVER");
    else if (this.engine.status === GameStatus.CHECK) this.sound.play("CHECK");
    else if (mv.isCastlingKingSide || mv.isCastlingQueenSide) this.sound.play("CASTLE");
    else if (mv.capturedPiece) this.sound.play("CAPTURE");
    else this.sound.play("MOVE");

    this.selected = null;
    this.legalTargets.clear();

    if ((this.mode === "LOCAL_TWO_PLAYER" || this.mode === "FRIENDS") && this.prefs.autoFlip && !isGameOverStatus(this.engine.status)) {
      this.flipped = this.engine.turn === ArmyColor.ROYAL_SILVER;
      this.renderer.setFlipped(this.flipped);
    }

    this.renderer.triggerMoveAnimation(mv);
    this.#syncRenderer();
    this.#handleGameEndRewards();
    this.#renderArenaHud();
    this.#persistMatch();
    this.#triggerAiTurnIfNeeded();
  }

  #ensureAiWorker() {
    if (this.aiWorker || typeof Worker === "undefined") return this.aiWorker;
    try {
      const worker = new Worker("./js/ai-worker.js", { type: "module" });
      worker.onmessage = (event) => {
        const { requestId, move, error } = event.data || {};
        if (requestId !== this.aiRequestId) return;
        clearTimeout(this.aiWatchdog);
        this.isAiThinking = false;
        let chosen = move;
        if (!chosen && error) {
          chosen = chooseBestMove(this.engine.snapshot(), AiDifficulty.APPRENTICE);
        }
        this.#applyAiChosenMove(chosen);
      };
      worker.onerror = () => {
        try {
          worker.terminate();
        } catch {}
        this.aiWorker = null;
        if (this.isAiThinking) {
          clearTimeout(this.aiWatchdog);
          const snap = this.engine.snapshot();
          const chosen = chooseBestMove(snap, AiDifficulty.APPRENTICE);
          this.isAiThinking = false;
          this.#applyAiChosenMove(chosen);
        }
      };
      this.aiWorker = worker;
    } catch {
      this.aiWorker = null;
    }
    return this.aiWorker;
  }

  #applyAiChosenMove(mv) {
    if (mv && this.#isAiControlledMode() && !isGameOverStatus(this.engine.status) && this.engine.turn !== this.humanArmy) {
      this.#executeMove(mv.from, mv.to, mv.promotion || null);
    } else {
      this.#renderArenaHud();
    }
  }

  #triggerAiTurnIfNeeded() {
    if (!this.#isAiControlledMode()) return;
    if (isGameOverStatus(this.engine.status) || this.engine.turn === this.humanArmy) return;

    clearTimeout(this.aiTimer);
    clearTimeout(this.aiWatchdog);
    const reqId = ++this.aiRequestId;
    this.isAiThinking = true;
    this.#renderArenaHud();
    const snap = this.engine.snapshot();
    const diff = this.aiDifficulty;

    this.aiTimer = setTimeout(() => {
      if (reqId !== this.aiRequestId) return;
      const worker = this.#ensureAiWorker();
      if (worker) {
        this.aiWatchdog = setTimeout(() => {
          if (reqId !== this.aiRequestId) return;
          this.isAiThinking = false;
          const fallbackMove = chooseBestMove(snap, AiDifficulty.APPRENTICE);
          this.#applyAiChosenMove(fallbackMove);
        }, 2500);
        worker.postMessage({ requestId: reqId, snapshot: snap, difficulty: diff });
      } else {
        const mv = chooseBestMove(snap, diff);
        if (reqId !== this.aiRequestId) return;
        this.isAiThinking = false;
        this.#applyAiChosenMove(mv);
      }
    }, 90);
  }

  #handleGameEndRewards() {
    if (!isGameOverStatus(this.engine.status) || this.rewardClaimed) return;
    if (this.mode !== "PLAY_VS_AI" && this.mode !== "TOURNAMENT") return;
    this.rewardClaimed = true;

    const won =
      (this.humanArmy === ArmyColor.ROYAL_GOLD &&
        (this.engine.status === GameStatus.CHECKMATE_GOLD_WINS || this.engine.status === GameStatus.TIMEOUT_GOLD_WINS)) ||
      (this.humanArmy === ArmyColor.ROYAL_SILVER &&
        (this.engine.status === GameStatus.CHECKMATE_SILVER_WINS || this.engine.status === GameStatus.TIMEOUT_SILVER_WINS));
    const draw =
      this.engine.status === GameStatus.STALEMATE ||
      this.engine.status === GameStatus.DRAW_INSUFFICIENT_MATERIAL ||
      this.engine.status === GameStatus.DRAW_FIFTY_MOVE_RULE ||
      this.engine.status === GameStatus.DRAW_THREEFOLD_REPETITION;

    const bonus = won
      ? this.aiDifficulty.coinWinReward + (this.mode === "TOURNAMENT" ? 60 : 0)
      : draw
      ? this.aiDifficulty.coinDrawReward
      : 10;
    this.wallet.coins += bonus;
    this.#saveWallet();

    if (this.mode === "TOURNAMENT" && this.activeCupMatchOpponent != null) {
      const you = this.cup.players[0];
      const opp = this.cup.players[this.activeCupMatchOpponent];
      if (won && you) you.points += 3;
      else if (draw && you && opp) {
        you.points += 1;
        opp.points += 1;
      } else if (opp) {
        opp.points += 3;
      }
      this.cup.nextOpponentIdx = (this.activeCupMatchOpponent % (this.cup.players.length - 1)) + 1;
      this.#saveCup();
    }
  }

  #syncRenderer() {
    const kingCheckSq =
      this.engine.status === GameStatus.CHECK ||
      this.engine.status === GameStatus.CHECKMATE_GOLD_WINS ||
      this.engine.status === GameStatus.CHECKMATE_SILVER_WINS
        ? this.engine.findKingSquare(this.engine.turn)
        : null;

    this.renderer.setState({
      board: this.engine.board,
      selected: this.selected,
      legalTargets: this.legalTargets,
      lastMove: this.engine.moveHistory[this.engine.moveHistory.length - 1] || null,
      kingCheckSq,
      status: this.engine.status,
    });
  }

  #renderArenaHud() {
    const s = this.#strings();
    const modeName =
      this.mode === "LOCAL_TWO_PLAYER"
        ? s.localTwoPlayer
        : this.mode === "PRACTICE"
        ? s.practiceMode
        : this.mode === "PLAY_VS_AI"
        ? s.playVsAi
        : this.mode === "FRIENDS"
        ? s.friends
        : this.mode === "TOURNAMENT"
        ? s.tournaments
        : s.playOnline;
    document.getElementById("arena-mode-label").textContent = modeName;
    document.getElementById("btn-toggle-view").textContent = this.prefs.viewMode;
    document.getElementById("btn-reset-cam").classList.toggle("hidden", this.prefs.viewMode !== "3D");
    document.getElementById("controls-hint").classList.toggle("hidden", this.prefs.viewMode !== "3D");

    const undoBtn = document.getElementById("btn-undo");
    undoBtn.classList.toggle("hidden", this.mode !== "PRACTICE");
    undoBtn.disabled = !this.engine.canUndo;

    const statusEl = document.getElementById("status-banner");
    const isAlert =
      this.engine.status === GameStatus.CHECK || isGameOverStatus(this.engine.status);
    statusEl.classList.toggle("alert", isAlert);
    const bannerText = this.isAiThinking
      ? `🤖 ${s.aiThinking}`
      : !isGameOverStatus(this.engine.status) && this.turnHint
      ? this.turnHint
      : statusText(s, this.engine.status, this.engine.turn);
    document.getElementById("status-text").textContent = bannerText;
    document.getElementById("btn-play-again").classList.toggle("hidden", !isGameOverStatus(this.engine.status));

    const topArmy = this.flipped ? ArmyColor.ROYAL_GOLD : ArmyColor.ROYAL_SILVER;
    const botArmy = topArmy === ArmyColor.ROYAL_GOLD ? ArmyColor.ROYAL_SILVER : ArmyColor.ROYAL_GOLD;

    this.#renderClockBox("clock-top", topArmy, s);
    this.#renderClockBox("clock-bottom", botArmy, s);

    const historyEl = document.getElementById("move-history-list");
    if (this.engine.moveHistory.length === 0) {
      historyEl.innerHTML = `<div style="opacity:.75">${s.noMovesYet}</div>`;
    } else {
      let html = "";
      for (let i = 0; i < this.engine.moveHistory.length; i += 2) {
        const m1 = this.engine.moveHistory[i].san;
        const m2 = this.engine.moveHistory[i + 1]?.san || "";
        html += `<div class="move-row"><span>${i / 2 + 1}.</span><span>${m1}</span><span>${m2}</span></div>`;
      }
      historyEl.innerHTML = html;
      historyEl.scrollTop = historyEl.scrollHeight;
    }
  }

  #renderClockBox(elId, army, s) {
    const el = document.getElementById(elId);
    const active = !isGameOverStatus(this.engine.status) && this.engine.turn === army;
    el.classList.toggle("active", active);
    let name = army === ArmyColor.ROYAL_GOLD ? s.royalGoldArmy : s.royalSilverArmy;
    if (this.#isAiControlledMode() && army !== this.humanArmy) {
      name = `🤖 ${name}`;
    }
    const ms = army === ArmyColor.ROYAL_GOLD ? this.goldMs : this.silverMs;
    const clockStr =
      this.timeControl === "UNLIMITED"
        ? "∞"
        : `${String(Math.floor(ms / 60000)).padStart(2, "0")}:${String(Math.floor((ms % 60000) / 1000)).padStart(2, "0")}`;

    const gVal = this.engine.capturedByGold.reduce((a, p) => a + MATERIAL_VALUES[p.type], 0);
    const sVal = this.engine.capturedBySilver.reduce((a, p) => a + MATERIAL_VALUES[p.type], 0);
    const lead = army === ArmyColor.ROYAL_GOLD ? Math.max(0, gVal - sVal) : Math.max(0, sVal - gVal);
    const leadHtml = lead > 0 ? `<span style="color:#D6A642;font-weight:700;margin-inline-start:6px">+${lead}</span>` : "";

    el.innerHTML = `<div><strong>${name}</strong>${leadHtml}</div><div class="clock-time">${clockStr}</div>`;
  }

  #startClockLoop() {
    clearInterval(this.clockTimer);
    if (this.timeControl === "UNLIMITED" || this.mode === "PRACTICE") return;
    this.lastTick = Date.now();
    this.clockTimer = setInterval(() => {
      const now = Date.now();
      const dt = now - this.lastTick;
      this.lastTick = now;
      if (isGameOverStatus(this.engine.status) || this.engine.moveHistory.length === 0 || this.pendingPromotion) return;

      if (this.engine.turn === ArmyColor.ROYAL_GOLD) {
        this.goldMs = Math.max(0, this.goldMs - dt);
        if (this.goldMs === 0) {
          this.engine.markTimeout(ArmyColor.ROYAL_GOLD);
          this.sound.play("GAME_OVER");
          this.#handleGameEndRewards();
          this.#persistMatch();
          clearInterval(this.clockTimer);
        }
      } else {
        this.silverMs = Math.max(0, this.silverMs - dt);
        if (this.silverMs === 0) {
          this.engine.markTimeout(ArmyColor.ROYAL_SILVER);
          this.sound.play("GAME_OVER");
          this.#handleGameEndRewards();
          this.#persistMatch();
          clearInterval(this.clockTimer);
        }
      }
      this.#renderArenaHud();
    }, 250);
  }

  #persistMatch() {
    try {
      if (this.mode === "TOURNAMENT") return;
      if (isGameOverStatus(this.engine.status)) {
        localStorage.removeItem(MATCH_KEY);
        return;
      }
      if (this.engine.moveHistory.length === 0) return;
      localStorage.setItem(
        MATCH_KEY,
        JSON.stringify({
          mode: this.mode,
          timeControl: this.timeControl,
          humanArmy: this.humanArmy,
          aiDifficulty: this.aiDifficulty?.id || "TACTICIAN",
          goldMs: this.goldMs,
          silverMs: this.silverMs,
          moves: this.engine.moveHistory.map((m) => ({
            from: toAlgebraic(m.from.rank, m.from.file),
            to: toAlgebraic(m.to.rank, m.to.file),
            promo: m.promotion || null,
          })),
        })
      );
    } catch {}
  }

  #openModal(html) {
    document.getElementById("modal-content").innerHTML = html;
    document.getElementById("modal-backdrop").classList.remove("hidden");
  }

  #closeModal() {
    document.getElementById("modal-backdrop").classList.add("hidden");
  }

  #openFeatureHub(hubKey) {
    if (hubKey === "playVsAi") this.#openAiSetupModal();
    else if (hubKey === "shop") this.#openShopModal();
    else if (hubKey === "friends") this.#openFriendsModal();
    else if (hubKey === "tournaments") this.#openTournamentsModal();
    else if (hubKey === "playOnline") this.#openOnlineHubModal();
  }

  #openAiSetupModal() {
    const s = this.#strings();
    let selDiff = "TACTICIAN";
    let selArmy = ArmyColor.ROYAL_GOLD;

    const render = () => {
      const diffBtns = [
        ["APPRENTICE", s.aiApprentice, AiDifficulty.APPRENTICE.coinWinReward],
        ["TACTICIAN", s.aiTactician, AiDifficulty.TACTICIAN.coinWinReward],
        ["GRANDMASTER", s.aiGrandmaster, AiDifficulty.GRANDMASTER.coinWinReward],
      ]
        .map(
          ([k, label, rw]) =>
            `<button class="chip ${selDiff === k ? "selected" : ""}" data-ai-diff="${k}" type="button">${label} (+${rw} 🪙)</button>`
        )
        .join("");

      const armyBtns = [
        [ArmyColor.ROYAL_GOLD, s.royalGoldArmy],
        [ArmyColor.ROYAL_SILVER, s.royalSilverArmy],
      ]
        .map(
          ([a, label]) =>
            `<button class="chip ${selArmy === a ? "selected" : ""}" data-ai-army="${a}" type="button">${label}</button>`
        )
        .join("");

      this.#openModal(`
        <h3 class="modal-title">🤖 ${s.playVsAi}</h3>
        <div><strong>${s.aiDifficultyTitle}</strong></div>
        <div class="chip-row">${diffBtns}</div>
        <div><strong>${s.chooseArmy}</strong></div>
        <div class="chip-row">${armyBtns}</div>
        <button id="m-ai-start" class="modal-btn-primary" type="button">${s.startBattle}</button>
        <button id="m-close" class="modal-btn-danger" style="background:#2B4170" type="button">${s.cancel}</button>
      `);

      document.querySelectorAll("[data-ai-diff]").forEach((b) => {
        b.onclick = () => {
          selDiff = b.getAttribute("data-ai-diff");
          render();
        };
      });
      document.querySelectorAll("[data-ai-army]").forEach((b) => {
        b.onclick = () => {
          selArmy = b.getAttribute("data-ai-army");
          render();
        };
      });
      document.getElementById("m-ai-start").onclick = () => {
        this.#closeModal();
        this.#startAiMatch(AiDifficulty[selDiff], selArmy, this.prefs.timeControl);
      };
      document.getElementById("m-close").onclick = () => this.#closeModal();
    };
    render();
  }

  #openShopModal() {
    const s = this.#strings();
    const rows = Object.values(ROYAL_SHOP_THEMES)
      .map((theme) => {
        const unlocked = this.wallet.unlockedThemes.includes(theme.id) || theme.coinPrice === 0;
        const equipped = this.wallet.equippedTheme === theme.id;
        const title = s.themeNames[theme.id] || theme.id;
        const actionBtn = equipped
          ? `<span class="coming-badge">${s.equippedLabel}</span>`
          : unlocked
          ? `<button class="chip selected" data-equip-theme="${theme.id}" type="button">${s.equipLabel}</button>`
          : `<button class="chip ${this.wallet.coins >= theme.coinPrice ? "selected" : ""}" data-buy-theme="${theme.id}" type="button" ${this.wallet.coins < theme.coinPrice ? "disabled" : ""}>${theme.coinPrice} 🪙</button>`;
        return `
          <div class="shop-row ${equipped ? "equipped" : ""}">
            <div class="shop-swatch" style="border-color:${theme.borderAccent}">
              <div style="background:${theme.lightSquare}"></div>
              <div style="background:${theme.darkSquare}"></div>
              <div style="background:${theme.darkSquare}"></div>
              <div style="background:${theme.lightSquare}"></div>
            </div>
            <div style="flex:1"><strong>${title}</strong></div>
            ${actionBtn}
          </div>
        `;
      })
      .join("");

    this.#openModal(`
      <h3 class="modal-title">🛒 ${s.shop} — 🪙 ${this.wallet.coins}</h3>
      <div>${rows}</div>
      <button id="m-close" class="modal-btn-primary" type="button">${s.close}</button>
    `);

    document.querySelectorAll("[data-equip-theme]").forEach((b) => {
      b.onclick = () => {
        const id = b.getAttribute("data-equip-theme");
        this.wallet.equippedTheme = id;
        this.renderer.setTheme(id);
        this.#saveWallet();
        this.#openShopModal();
      };
    });
    document.querySelectorAll("[data-buy-theme]").forEach((b) => {
      b.onclick = () => {
        const id = b.getAttribute("data-buy-theme");
        const theme = ROYAL_SHOP_THEMES[id];
        if (!theme || this.wallet.coins < theme.coinPrice) return;
        this.wallet.coins -= theme.coinPrice;
        if (!this.wallet.unlockedThemes.includes(id)) this.wallet.unlockedThemes.push(id);
        this.wallet.equippedTheme = id;
        this.renderer.setTheme(id);
        this.#saveWallet();
        this.#openShopModal();
      };
    });
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #openFriendsModal() {
    const s = this.#strings();
    this.#openModal(`
      <h3 class="modal-title">👥 ${s.friends}</h3>
      <p>${s.friendsChallengeDesc}</p>
      <div id="friend-copy-status" style="color:#F3D17A;font-weight:700;min-height:18px;margin-bottom:6px"></div>
      <button id="m-friend-play" class="modal-btn-primary" type="button">${s.startFriendMatch}</button>
      <button id="m-friend-copy" class="modal-btn-primary" style="background:#3474D4;color:#E9E5DC" type="button">${s.copyChallengeLink}</button>
      <button id="m-close" class="modal-btn-danger" style="background:#2B4170" type="button">${s.close}</button>
    `);

    document.getElementById("m-friend-play").onclick = () => {
      this.#closeModal();
      this.#startMatch("FRIENDS");
    };
    document.getElementById("m-friend-copy").onclick = async () => {
      const shareUrl = new URL(window.location.href);
      shareUrl.searchParams.set("fen", this.engine.toFen());
      const urlStr = shareUrl.toString();
      let copied = false;
      try {
        if (navigator.clipboard?.writeText) {
          await navigator.clipboard.writeText(urlStr);
          copied = true;
        }
      } catch {}
      if (!copied) {
        try {
          const ta = document.createElement("textarea");
          ta.value = urlStr;
          ta.style.position = "fixed";
          ta.style.opacity = "0";
          document.body.appendChild(ta);
          ta.select();
          copied = document.execCommand("copy");
          document.body.removeChild(ta);
        } catch {}
      }
      document.getElementById("friend-copy-status").textContent = copied ? s.copiedLink : urlStr;
    };
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #openTournamentsModal() {
    const s = this.#strings();
    const sorted = [...this.cup.players].sort((a, b) => b.points - a.points);
    const standingsHtml = sorted
      .map(
        (p, idx) =>
          `<div class="shop-row"><span>${idx + 1}. <strong>${p.name}</strong></span><span style="margin-inline-start:auto;color:#F3D17A;font-weight:700">${p.points} ${s.cupPoints}</span></div>`
      )
      .join("");
    const nextOpp = this.cup.players[this.cup.nextOpponentIdx] || this.cup.players[1];

    this.#openModal(`
      <h3 class="modal-title">🏆 ${this.cup.title}</h3>
      <div>${standingsHtml}</div>
      <button id="m-cup-play" class="modal-btn-primary" type="button">⚔️ ${s.challengeCupBot} (${nextOpp.name})</button>
      <button id="m-cup-reset" class="modal-btn-danger" style="background:#2B4170" type="button">${s.resetCup}</button>
      <button id="m-close" class="modal-btn-danger" style="background:#1A2B4C" type="button">${s.close}</button>
    `);

    document.getElementById("m-cup-play").onclick = () => {
      const idx = this.cup.nextOpponentIdx || 1;
      const opp = this.cup.players[idx];
      const diff = AiDifficulty[opp.difficulty || "TACTICIAN"];
      this.#closeModal();
      this.#startAiMatch(diff, ArmyColor.ROYAL_GOLD, "BLITZ_5_0", idx);
    };
    document.getElementById("m-cup-reset").onclick = () => {
      this.cup = this.#defaultCup();
      this.#saveCup();
      this.#openTournamentsModal();
    };
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #openOnlineHubModal() {
    const s = this.#strings();
    this.#openModal(`
      <h3 class="modal-title">🌐 ${s.playOnline}</h3>
      <p>${s.onlineWebInfo}</p>
      <button id="m-online-gm" class="modal-btn-primary" type="button">🤖 ${s.battleGrandmasterNow}</button>
      <button id="m-online-friend" class="modal-btn-primary" style="background:#3474D4;color:#E9E5DC" type="button">👥 ${s.friends}</button>
      <button id="m-close" class="modal-btn-danger" style="background:#2B4170" type="button">${s.close}</button>
    `);

    document.getElementById("m-online-gm").onclick = () => {
      this.#closeModal();
      this.#startAiMatch(AiDifficulty.GRANDMASTER, ArmyColor.ROYAL_GOLD, "RAPID_10_5");
    };
    document.getElementById("m-online-friend").onclick = () => this.#openFriendsModal();
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #openPromotionModal() {
    const s = this.#strings();
    const btns = PROMOTION_CHOICES.map(
      (type) => `<button class="chip" data-promo="${type}" type="button">${s.pieces[type]}</button>`
    ).join("");
    this.#openModal(`<h3 class="modal-title">${s.promotePawnTitle}</h3><div class="chip-row">${btns}</div>`);
    document.querySelectorAll("[data-promo]").forEach((b) => {
      b.onclick = () => {
        const type = b.getAttribute("data-promo");
        const pend = this.pendingPromotion;
        this.pendingPromotion = null;
        this.#closeModal();
        if (pend) this.#executeMove(pend.from, pend.to, type);
      };
    });
  }

  #openRestartModal() {
    const s = this.#strings();
    this.#openModal(`
      <h3 class="modal-title">${s.restartConfirmTitle}</h3>
      <p>${s.restartConfirmBody}</p>
      <button id="m-confirm-restart" class="modal-btn-danger" type="button">${s.confirm}</button>
      <button id="m-cancel" class="modal-btn-primary" type="button">${s.cancel}</button>
    `);
    document.getElementById("m-confirm-restart").onclick = () => {
      this.#closeModal();
      if (this.#isAiControlledMode()) {
        this.#startAiMatch(this.aiDifficulty, this.humanArmy, this.timeControl, this.activeCupMatchOpponent);
      } else {
        this.#startMatch(this.mode);
      }
    };
    document.getElementById("m-cancel").onclick = () => this.#closeModal();
  }

  #openGalleryModal() {
    const s = this.#strings();
    this.#openModal(`
      <h3 class="modal-title">${s.royalGallery}</h3>
      <div class="gallery-grid">
        <div class="gallery-item"><img src="./assets/capture4_armies.png" alt="Armies" /><div>${s.royalGoldArmy} vs ${s.royalSilverArmy}</div></div>
        <div class="gallery-item"><img src="./assets/capture3_royals.png" alt="Royals" /><div>${s.pieces.K} &amp; ${s.pieces.Q}</div></div>
        <div class="gallery-item"><img src="./assets/capture2_kingdom.png" alt="Kingdom" /><div>${s.appName} — ${s.tagline}</div></div>
        <div class="gallery-item"><img src="./assets/capture1_menu.png" alt="Arena" /><div>${s.motto}</div></div>
      </div>
      <button id="m-close" class="modal-btn-primary" type="button">${s.close}</button>
    `);
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #openSettingsModal() {
    const s = this.#strings();
    const langChips = Object.values(LANGUAGES)
      .map(
        (l) =>
          `<button class="chip ${this.prefs.language === l.code ? "selected" : ""}" data-set-lang="${l.code}" type="button">${l.name}</button>`
      )
      .join("");
    const viewChips = ["3D", "2D"]
      .map(
        (v) =>
          `<button class="chip ${this.prefs.viewMode === v ? "selected" : ""}" data-set-view="${v}" type="button">${v === "3D" ? s.view3D : s.view2D}</button>`
      )
      .join("");
    const tcLabels = {
      UNLIMITED: s.unlimited,
      BLITZ_5_0: s.blitz5,
      RAPID_10_5: s.rapid10,
      CLASSICAL_15_10: s.classical15,
    };
    const tcChips = Object.keys(TIME_CONTROLS)
      .map(
        (k) =>
          `<button class="chip ${this.prefs.timeControl === k ? "selected" : ""}" data-set-tc="${k}" type="button">${tcLabels[k]}</button>`
      )
      .join("");

    this.#openModal(`
      <h3 class="modal-title">${s.settings}</h3>
      <div><strong>${s.language}</strong></div>
      <div class="chip-row">${langChips}</div>
      <div><strong>${s.viewMode}</strong></div>
      <div class="chip-row">${viewChips}</div>
      <div><strong>${s.timeControl}</strong></div>
      <div class="chip-row">${tcChips}</div>
      <div class="chip-row">
        <button id="m-toggle-sound" class="chip ${this.prefs.soundEnabled ? "selected" : ""}" type="button">${s.soundEffects}: ${this.prefs.soundEnabled ? "ON" : "OFF"}</button>
        <button id="m-toggle-flip" class="chip ${this.prefs.autoFlip ? "selected" : ""}" type="button">${s.autoFlip2P}: ${this.prefs.autoFlip ? "ON" : "OFF"}</button>
        <button id="m-toggle-fx" class="chip ${this.prefs.reducedEffects ? "selected" : ""}" type="button">${s.reducedEffects}: ${this.prefs.reducedEffects ? "ON" : "OFF"}</button>
      </div>
      <button id="m-close" class="modal-btn-primary" type="button">${s.close}</button>
    `);

    document.querySelectorAll("[data-set-lang]").forEach((b) => {
      b.onclick = () => {
        this.prefs.language = b.getAttribute("data-set-lang");
        this.#savePrefs();
        this.#applyLanguage();
        this.#openSettingsModal();
      };
    });
    document.querySelectorAll("[data-set-view]").forEach((b) => {
      b.onclick = () => {
        this.prefs.viewMode = b.getAttribute("data-set-view");
        this.renderer.viewMode = this.prefs.viewMode;
        this.#savePrefs();
        this.#renderArenaHud();
        this.#openSettingsModal();
      };
    });
    document.querySelectorAll("[data-set-tc]").forEach((b) => {
      b.onclick = () => {
        this.prefs.timeControl = b.getAttribute("data-set-tc");
        this.#savePrefs();
        this.#openSettingsModal();
      };
    });
    document.getElementById("m-toggle-sound").onclick = () => {
      this.prefs.soundEnabled = !this.prefs.soundEnabled;
      this.sound.enabled = this.prefs.soundEnabled;
      this.#savePrefs();
      this.#updateSoundIcons();
      this.#openSettingsModal();
    };
    document.getElementById("m-toggle-flip").onclick = () => {
      this.prefs.autoFlip = !this.prefs.autoFlip;
      this.#savePrefs();
      this.#openSettingsModal();
    };
    document.getElementById("m-toggle-fx").onclick = () => {
      this.prefs.reducedEffects = !this.prefs.reducedEffects;
      this.renderer.reducedEffects = this.prefs.reducedEffects;
      this.#savePrefs();
      this.#openSettingsModal();
    };
    document.getElementById("m-close").onclick = () => this.#closeModal();
  }

  #registerServiceWorker() {
    if ("serviceWorker" in navigator) {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    }
  }
}

new LionoraWebApp();
