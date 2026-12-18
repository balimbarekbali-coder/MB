import {
  ArmyColor,
  ChessEngine,
  GameStatus,
  PieceType,
  isGameOverStatus,
  oppositeArmy,
} from "./chess-engine.js";

export const AiDifficulty = Object.freeze({
  APPRENTICE: { id: "APPRENTICE", depth: 1, noiseCentipawns: 55, coinWinReward: 40, coinDrawReward: 15 },
  TACTICIAN: { id: "TACTICIAN", depth: 2, noiseCentipawns: 12, coinWinReward: 75, coinDrawReward: 25 },
  GRANDMASTER: { id: "GRANDMASTER", depth: 3, noiseCentipawns: 0, coinWinReward: 130, coinDrawReward: 45 },
});

const PIECE_VALUES = {
  [PieceType.PAWN]: 100,
  [PieceType.KNIGHT]: 320,
  [PieceType.BISHOP]: 330,
  [PieceType.ROOK]: 500,
  [PieceType.QUEEN]: 900,
  [PieceType.KING]: 20000,
};

const PAWN_PST = [
  0, 0, 0, 0, 0, 0, 0, 0,
  5, 10, 10, -20, -20, 10, 10, 5,
  5, -5, -10, 0, 0, -10, -5, 5,
  0, 0, 0, 20, 20, 0, 0, 0,
  5, 5, 10, 25, 25, 10, 5, 5,
  10, 10, 20, 30, 30, 20, 10, 10,
  50, 50, 50, 50, 50, 50, 50, 50,
  0, 0, 0, 0, 0, 0, 0, 0,
];

const KNIGHT_PST = [
  -50, -40, -30, -30, -30, -30, -40, -50,
  -40, -20, 0, 5, 5, 0, -20, -40,
  -30, 5, 10, 15, 15, 10, 5, -30,
  -30, 0, 15, 20, 20, 15, 0, -30,
  -30, 5, 15, 20, 20, 15, 5, -30,
  -30, 0, 10, 15, 15, 10, 0, -30,
  -40, -20, 0, 0, 0, 0, -20, -40,
  -50, -40, -30, -30, -30, -30, -40, -50,
];

const BISHOP_PST = [
  -20, -10, -10, -10, -10, -10, -10, -20,
  -10, 5, 0, 0, 0, 0, 5, -10,
  -10, 10, 10, 10, 10, 10, 10, -10,
  -10, 0, 10, 10, 10, 10, 0, -10,
  -10, 5, 5, 10, 10, 5, 5, -10,
  -10, 0, 5, 10, 10, 5, 0, -10,
  -10, 0, 0, 0, 0, 0, 0, -10,
  -20, -10, -10, -10, -10, -10, -10, -20,
];

const ROOK_PST = [
  0, 0, 5, 10, 10, 5, 0, 0,
  -5, 0, 0, 0, 0, 0, 0, -5,
  -5, 0, 0, 0, 0, 0, 0, -5,
  -5, 0, 0, 0, 0, 0, 0, -5,
  -5, 0, 0, 0, 0, 0, 0, -5,
  -5, 0, 0, 0, 0, 0, 0, -5,
  5, 10, 10, 10, 10, 10, 10, 5,
  0, 0, 0, 0, 0, 0, 0, 0,
];

const QUEEN_PST = [
  -20, -10, -10, -5, -5, -10, -10, -20,
  -10, 0, 5, 0, 0, 0, 0, -10,
  -10, 5, 5, 5, 5, 5, 0, -10,
  0, 0, 5, 5, 5, 5, 0, -5,
  -5, 0, 5, 5, 5, 5, 0, -5,
  -10, 0, 5, 5, 5, 5, 0, -10,
  -10, 0, 0, 0, 0, 0, 0, -10,
  -20, -10, -10, -5, -5, -10, -10, -20,
];

const KING_PST = [
  20, 30, 10, 0, 0, 10, 30, 20,
  20, 20, 0, 0, 0, 0, 20, 20,
  -10, -20, -20, -20, -20, -20, -20, -10,
  -20, -30, -30, -40, -40, -30, -30, -20,
  -30, -40, -40, -50, -50, -40, -40, -30,
  -30, -40, -40, -50, -50, -40, -40, -30,
  -30, -40, -40, -50, -50, -40, -40, -30,
  -30, -40, -40, -50, -50, -40, -40, -30,
];

function collectAllLegalMoves(engine) {
  if (isGameOverStatus(engine.status)) return [];
  const moves = [];
  for (const [k, piece] of engine.board.entries()) {
    if (piece.army !== engine.turn) continue;
    const [r, f] = k.split(",").map(Number);
    const list = engine.getLegalMovesFrom(r, f);
    for (const mv of list) moves.push(mv);
  }
  return moves;
}

function orderMoves(moves) {
  return moves.sort((a, b) => scoreGuess(b) - scoreGuess(a));
}

function scoreGuess(move) {
  let score = 0;
  if (move.capturedPiece) {
    score += 10 * PIECE_VALUES[move.capturedPiece.type] - PIECE_VALUES[move.piece.type];
  }
  if (move.promotion) score += PIECE_VALUES[move.promotion];
  if (move.isCastlingKingSide || move.isCastlingQueenSide) score += 60;
  return score;
}

function evaluateBoard(engine, aiArmy) {
  if (engine.status === GameStatus.CHECKMATE_GOLD_WINS) {
    return aiArmy === ArmyColor.ROYAL_GOLD ? 99999 : -99999;
  }
  if (engine.status === GameStatus.CHECKMATE_SILVER_WINS) {
    return aiArmy === ArmyColor.ROYAL_SILVER ? 99999 : -99999;
  }
  if (
    engine.status === GameStatus.STALEMATE ||
    engine.status === GameStatus.DRAW_INSUFFICIENT_MATERIAL ||
    engine.status === GameStatus.DRAW_FIFTY_MOVE_RULE ||
    engine.status === GameStatus.DRAW_THREEFOLD_REPETITION
  ) {
    return 0;
  }

  let total = 0;
  for (const [k, piece] of engine.board.entries()) {
    const [rank, file] = k.split(",").map(Number);
    const r = piece.army === ArmyColor.ROYAL_GOLD ? rank : 7 - rank;
    const idx = r * 8 + file;
    let pst = 0;
    switch (piece.type) {
      case PieceType.PAWN:
        pst = PAWN_PST[idx];
        break;
      case PieceType.KNIGHT:
        pst = KNIGHT_PST[idx];
        break;
      case PieceType.BISHOP:
        pst = BISHOP_PST[idx];
        break;
      case PieceType.ROOK:
        pst = ROOK_PST[idx];
        break;
      case PieceType.QUEEN:
        pst = QUEEN_PST[idx];
        break;
      case PieceType.KING:
        pst = KING_PST[idx];
        break;
    }
    const val = PIECE_VALUES[piece.type] + pst;
    if (piece.army === aiArmy) total += val;
    else total -= val;
  }
  if (engine.status === GameStatus.CHECK) {
    total += engine.turn === aiArmy ? -35 : 35;
  }
  return total;
}

function shouldAbortSearch(budget) {
  if (budget.aborted) return true;
  budget.nodes += 1;
  if (budget.nodes >= budget.maxNodes) {
    budget.aborted = true;
    return true;
  }
  if (budget.checkTime && (budget.nodes & 63) === 0 && Date.now() >= budget.deadlineMs) {
    budget.aborted = true;
    return true;
  }
  return false;
}

function quiescence(engine, aiArmy, alpha, beta, depthLeft) {
  const standPat = evaluateBoard(engine, aiArmy);
  const maximizing = engine.turn === aiArmy;
  if (depthLeft <= 0 || isGameOverStatus(engine.status)) return standPat;

  const captures = orderMoves(
    collectAllLegalMoves(engine).filter((m) => m.capturedPiece || m.promotion)
  ).slice(0, 6);

  if (maximizing) {
    let best = standPat;
    if (best >= beta) return best;
    alpha = Math.max(alpha, best);
    for (const mv of captures) {
      if (!engine.makeMove(mv.from, mv.to, mv.promotion || null)) continue;
      const score = quiescence(engine, aiArmy, alpha, beta, depthLeft - 1);
      engine.undo();
      if (score > best) best = score;
      alpha = Math.max(alpha, best);
      if (alpha >= beta) break;
    }
    return best;
  } else {
    let best = standPat;
    if (best <= alpha) return best;
    beta = Math.min(beta, best);
    for (const mv of captures) {
      if (!engine.makeMove(mv.from, mv.to, mv.promotion || null)) continue;
      const score = quiescence(engine, aiArmy, alpha, beta, depthLeft - 1);
      engine.undo();
      if (score < best) best = score;
      beta = Math.min(beta, best);
      if (alpha >= beta) break;
    }
    return best;
  }
}

function alphaBeta(engine, aiArmy, depth, alpha, beta, budget) {
  if (budget.checkTime && shouldAbortSearch(budget)) {
    return evaluateBoard(engine, aiArmy);
  }
  if (isGameOverStatus(engine.status)) {
    const base = evaluateBoard(engine, aiArmy);
    return base > 0 ? base + depth * 100 : base < 0 ? base - depth * 100 : 0;
  }
  if (depth <= 0) {
    return quiescence(engine, aiArmy, alpha, beta, 1);
  }

  const moves = orderMoves(collectAllLegalMoves(engine));
  if (moves.length === 0) return evaluateBoard(engine, aiArmy);

  const maximizing = engine.turn === aiArmy;
  if (maximizing) {
    let best = -9999999;
    for (const mv of moves) {
      if (budget.checkTime && budget.aborted) break;
      if (!engine.makeMove(mv.from, mv.to, mv.promotion || null)) continue;
      const score = alphaBeta(engine, aiArmy, depth - 1, alpha, beta, budget);
      engine.undo();
      if (budget.checkTime && budget.aborted) return best > -9999999 ? best : evaluateBoard(engine, aiArmy);
      if (score > best) best = score;
      alpha = Math.max(alpha, best);
      if (alpha >= beta) break;
    }
    return best;
  } else {
    let best = 9999999;
    for (const mv of moves) {
      if (budget.checkTime && budget.aborted) break;
      if (!engine.makeMove(mv.from, mv.to, mv.promotion || null)) continue;
      const score = alphaBeta(engine, aiArmy, depth - 1, alpha, beta, budget);
      engine.undo();
      if (budget.checkTime && budget.aborted) return best < 9999999 ? best : evaluateBoard(engine, aiArmy);
      if (score < best) best = score;
      beta = Math.min(beta, best);
      if (alpha >= beta) break;
    }
    return best;
  }
}

export function chooseBestMove(snapshot, difficulty = AiDifficulty.TACTICIAN) {
  const engine = new ChessEngine();
  engine.restoreSnapshot(snapshot);
  let ordered = orderMoves(collectAllLegalMoves(engine));
  if (ordered.length === 0) return null;
  if (ordered.length === 1) return ordered[0];

  if ((snapshot.moveHistory?.length || 0) === 0 && engine.turn === ArmyColor.ROYAL_GOLD) {
    const bookCoords = [
      [1, 4, 3, 4], // e2 -> e4
      [1, 3, 3, 3], // d2 -> d4
      [1, 2, 3, 2], // c2 -> c4
      [0, 6, 2, 5], // Ng1 -> f3
    ];
    const bookMoves = bookCoords
      .map(([fr, ff, tr, tf]) =>
        ordered.find((m) => m.from.rank === fr && m.from.file === ff && m.to.rank === tr && m.to.file === tf)
      )
      .filter(Boolean);
    if (bookMoves.length > 0) {
      return difficulty.id === "GRANDMASTER"
        ? bookMoves[0]
        : bookMoves[Math.floor(Math.random() * bookMoves.length)];
    }
  }

  const aiArmy = engine.turn;
  const maxNodes = difficulty.id === "APPRENTICE" ? 4000 : difficulty.id === "TACTICIAN" ? 18000 : 36000;
  const timeBudgetMs = difficulty.id === "APPRENTICE" ? 350 : difficulty.id === "TACTICIAN" ? 650 : 900;
  const budget = {
    nodes: 0,
    maxNodes,
    deadlineMs: Date.now() + timeBudgetMs,
    aborted: false,
    checkTime: false,
  };

  let completedScored = null;
  const targetMaxDepth = Math.max(1, difficulty.depth || 2);

  for (let d = 1; d <= targetMaxDepth; d++) {
    if (d >= 2 && (budget.aborted || Date.now() >= budget.deadlineMs)) break;
    budget.checkTime = d >= 2;

    const currentScored = [];
    let alpha = -9999999;

    for (const mv of ordered) {
      if (d >= 2 && shouldAbortSearch(budget)) break;
      if (!engine.makeMove(mv.from, mv.to, mv.promotion || null)) continue;
      const score = alphaBeta(engine, aiArmy, d - 1, alpha, 9999999, budget);
      engine.undo();
      if (d >= 2 && budget.aborted) break;
      currentScored.push({ mv, score });
      if (score > alpha) alpha = score;
    }

    if (currentScored.length > 0 && (!budget.aborted || d === 1)) {
      currentScored.sort((a, b) => b.score - a.score);
      completedScored = currentScored;
      ordered = currentScored.map((entry) => entry.mv);
      if (currentScored[0].score >= 99000) break;
    }
  }

  if (!completedScored || completedScored.length === 0) return ordered[0];

  const jitter = difficulty.noiseCentipawns || 0;
  if (jitter > 0) {
    const bestRaw = completedScored[0].score;
    const withinWindow = completedScored.filter((entry) => entry.score >= bestRaw - jitter);
    return withinWindow[Math.floor(Math.random() * withinWindow.length)].mv;
  }
  return completedScored[0].mv;
}
