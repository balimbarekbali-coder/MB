// LIONORA — Pure FIDE Chess Rules Engine (ES Module)

export const ArmyColor = Object.freeze({
  ROYAL_GOLD: "ROYAL_GOLD",
  ROYAL_SILVER: "ROYAL_SILVER",
});

export const PieceType = Object.freeze({
  KING: "K",
  QUEEN: "Q",
  ROOK: "R",
  BISHOP: "B",
  KNIGHT: "N",
  PAWN: "P",
});

export const PROMOTION_CHOICES = [
  PieceType.QUEEN,
  PieceType.ROOK,
  PieceType.BISHOP,
  PieceType.KNIGHT,
];

export const MATERIAL_VALUES = Object.freeze({
  K: 0,
  Q: 9,
  R: 5,
  B: 3,
  N: 3,
  P: 1,
});

export const GameStatus = Object.freeze({
  ONGOING: "ONGOING",
  CHECK: "CHECK",
  CHECKMATE_GOLD_WINS: "CHECKMATE_GOLD_WINS",
  CHECKMATE_SILVER_WINS: "CHECKMATE_SILVER_WINS",
  STALEMATE: "STALEMATE",
  DRAW_INSUFFICIENT_MATERIAL: "DRAW_INSUFFICIENT_MATERIAL",
  DRAW_FIFTY_MOVE_RULE: "DRAW_FIFTY_MOVE_RULE",
  DRAW_THREEFOLD_REPETITION: "DRAW_THREEFOLD_REPETITION",
  TIMEOUT_GOLD_WINS: "TIMEOUT_GOLD_WINS",
  TIMEOUT_SILVER_WINS: "TIMEOUT_SILVER_WINS",
});

export function isGameOverStatus(status) {
  return status !== GameStatus.ONGOING && status !== GameStatus.CHECK;
}

export function oppositeArmy(army) {
  return army === ArmyColor.ROYAL_GOLD
    ? ArmyColor.ROYAL_SILVER
    : ArmyColor.ROYAL_GOLD;
}

export function sqKey(rank, file) {
  return `${rank},${file}`;
}

export function toAlgebraic(rank, file) {
  return String.fromCharCode(97 + file) + String.fromCharCode(49 + rank);
}

export function fromAlgebraic(coord) {
  if (!coord || coord.length !== 2) return null;
  const file = coord.charCodeAt(0) - 97;
  const rank = coord.charCodeAt(1) - 49;
  if (rank < 0 || rank > 7 || file < 0 || file > 7) return null;
  return { rank, file };
}

export function isLightSquare(rank, file) {
  return (rank + file) % 2 !== 0;
}

export class ChessEngine {
  constructor() {
    this.reset();
  }

  reset() {
    this.board = new Map();
    this.turn = ArmyColor.ROYAL_GOLD;
    this.castling = { gK: true, gQ: true, sK: true, sQ: true };
    this.enPassantTarget = null;
    this.halfMoveClock = 0;
    this.fullMoveNumber = 1;
    this.moveHistory = [];
    this.capturedByGold = [];
    this.capturedBySilver = [];
    this.positionCounts = new Map();
    this.undoStack = [];
    this.status = GameStatus.ONGOING;

    const backRank = [
      PieceType.ROOK,
      PieceType.KNIGHT,
      PieceType.BISHOP,
      PieceType.QUEEN,
      PieceType.KING,
      PieceType.BISHOP,
      PieceType.KNIGHT,
      PieceType.ROOK,
    ];
    backRank.forEach((type, file) => {
      this.board.set(sqKey(0, file), { id: `g_${type}_${file}`, army: ArmyColor.ROYAL_GOLD, type });
      this.board.set(sqKey(7, file), { id: `s_${type}_${file}`, army: ArmyColor.ROYAL_SILVER, type });
    });
    for (let file = 0; file < 8; file++) {
      this.board.set(sqKey(1, file), { id: `g_P_${file}`, army: ArmyColor.ROYAL_GOLD, type: PieceType.PAWN });
      this.board.set(sqKey(6, file), { id: `s_P_${file}`, army: ArmyColor.ROYAL_SILVER, type: PieceType.PAWN });
    }
    this.positionCounts.set(this.#positionKey(), 1);
  }

  pieceAt(rank, file) {
    return this.board.get(sqKey(rank, file)) || null;
  }

  get canUndo() {
    return this.undoStack.length > 0;
  }

  snapshot() {
    return {
      board: new Map(Array.from(this.board.entries()).map(([k, v]) => [k, { ...v }])),
      turn: this.turn,
      castling: { ...this.castling },
      enPassantTarget: this.enPassantTarget ? { ...this.enPassantTarget } : null,
      halfMoveClock: this.halfMoveClock,
      fullMoveNumber: this.fullMoveNumber,
      moveHistory: [...this.moveHistory],
      capturedByGold: [...this.capturedByGold],
      capturedBySilver: [...this.capturedBySilver],
      positionCounts: new Map(this.positionCounts),
      status: this.status,
    };
  }

  restoreSnapshot(snap) {
    this.board = new Map(Array.from(snap.board.entries()).map(([k, v]) => [k, { ...v }]));
    this.turn = snap.turn;
    this.castling = { ...snap.castling };
    this.enPassantTarget = snap.enPassantTarget ? { ...snap.enPassantTarget } : null;
    this.halfMoveClock = snap.halfMoveClock;
    this.fullMoveNumber = snap.fullMoveNumber;
    this.moveHistory = [...snap.moveHistory];
    this.capturedByGold = [...snap.capturedByGold];
    this.capturedBySilver = [...snap.capturedBySilver];
    this.positionCounts = new Map(snap.positionCounts);
    this.status = snap.status;
  }

  getLegalMovesFrom(rank, file) {
    if (isGameOverStatus(this.status)) return [];
    const piece = this.pieceAt(rank, file);
    if (!piece || piece.army !== this.turn) return [];
    return this.#generatePseudoLegal(this.board, { rank, file }, piece, this.castling, this.enPassantTarget)
      .filter((mv) => !this.#leavesKingInCheck(this.board, mv, piece.army));
  }

  isRequiresPromotion(from, to) {
    const piece = this.pieceAt(from.rank, from.file);
    if (!piece || piece.type !== PieceType.PAWN) return false;
    const promoRank = piece.army === ArmyColor.ROYAL_GOLD ? 7 : 0;
    return to.rank === promoRank && this.getLegalMovesFrom(from.rank, from.file).some((m) => m.to.rank === to.rank && m.to.file === to.file);
  }

  makeMove(from, to, promotion = null) {
    if (isGameOverStatus(this.status)) return null;
    const legal = this.getLegalMovesFrom(from.rank, from.file).filter(
      (m) => m.to.rank === to.rank && m.to.file === to.file
    );
    if (legal.length === 0) return null;

    let chosen;
    if (legal.some((m) => m.promotion)) {
      const targetPromo = promotion || PieceType.QUEEN;
      chosen = legal.find((m) => m.promotion === targetPromo);
      if (!chosen) return null;
    } else {
      chosen = legal[0];
    }

    this.undoStack.push(this.snapshot());
    const disambiguation = this.#computeDisambiguation(chosen);
    this.#applyMoveToMap(this.board, chosen);

    if (chosen.capturedPiece) {
      if (chosen.piece.army === ArmyColor.ROYAL_GOLD) {
        this.capturedByGold.push(chosen.capturedPiece);
      } else {
        this.capturedBySilver.push(chosen.capturedPiece);
      }
    }

    this.#updateCastlingRights(chosen);

    if (chosen.piece.type === PieceType.PAWN && Math.abs(chosen.to.rank - chosen.from.rank) === 2) {
      this.enPassantTarget = {
        rank: (chosen.from.rank + chosen.to.rank) / 2,
        file: chosen.from.file,
      };
    } else {
      this.enPassantTarget = null;
    }

    this.halfMoveClock =
      chosen.piece.type === PieceType.PAWN || chosen.capturedPiece
        ? 0
        : this.halfMoveClock + 1;

    if (this.turn === ArmyColor.ROYAL_SILVER) {
      this.fullMoveNumber += 1;
    }

    this.turn = oppositeArmy(this.turn);
    const key = this.#positionKey();
    const repCount = (this.positionCounts.get(key) || 0) + 1;
    this.positionCounts.set(key, repCount);

    this.status = this.#evaluateStatus(repCount);

    const suffix =
      this.status === GameStatus.CHECKMATE_GOLD_WINS ||
      this.status === GameStatus.CHECKMATE_SILVER_WINS
        ? "#"
        : this.status === GameStatus.CHECK
        ? "+"
        : "";

    const recorded = {
      ...chosen,
      san: this.#buildSan(chosen, disambiguation, suffix),
    };
    this.moveHistory.push(recorded);
    return recorded;
  }

  undo() {
    if (this.undoStack.length === 0) return false;
    const prev = this.undoStack.pop();
    this.restoreSnapshot(prev);
    return true;
  }

  markTimeout(loser) {
    if (isGameOverStatus(this.status)) return;
    this.status =
      loser === ArmyColor.ROYAL_GOLD
        ? GameStatus.TIMEOUT_SILVER_WINS
        : GameStatus.TIMEOUT_GOLD_WINS;
  }

  findKingSquare(army) {
    for (const [k, p] of this.board.entries()) {
      if (p.army === army && p.type === PieceType.KING) {
        const [r, f] = k.split(",").map(Number);
        return { rank: r, file: f };
      }
    }
    return null;
  }

  toFen() {
    const ranks = [];
    for (let rank = 7; rank >= 0; rank--) {
      let empty = 0;
      let row = "";
      for (let file = 0; file < 8; file++) {
        const p = this.pieceAt(rank, file);
        if (!p) {
          empty++;
        } else {
          if (empty > 0) {
            row += empty;
            empty = 0;
          }
          row += p.army === ArmyColor.ROYAL_GOLD ? p.type.toUpperCase() : p.type.toLowerCase();
        }
      }
      if (empty > 0) row += empty;
      ranks.push(row);
    }
    const turnChar = this.turn === ArmyColor.ROYAL_GOLD ? "w" : "b";
    let castle = "";
    if (this.castling.gK) castle += "K";
    if (this.castling.gQ) castle += "Q";
    if (this.castling.sK) castle += "k";
    if (this.castling.sQ) castle += "q";
    if (!castle) castle = "-";
    const ep = this.enPassantTarget
      ? toAlgebraic(this.enPassantTarget.rank, this.enPassantTarget.file)
      : "-";
    return `${ranks.join("/")} ${turnChar} ${castle} ${ep} ${this.halfMoveClock} ${this.fullMoveNumber}`;
  }

  loadFen(fen) {
    const parts = fen.trim().split(/\s+/);
    if (parts.length < 4) return false;
    const ranks = parts[0].split("/");
    if (ranks.length !== 8) return false;

    const nextBoard = new Map();
    let idx = 0;
    for (let i = 0; i < 8; i++) {
      const rank = 7 - i;
      let file = 0;
      for (const ch of ranks[i]) {
        if (ch >= "1" && ch <= "8") {
          file += Number(ch);
        } else {
          if (file > 7) return false;
          const army = ch === ch.toUpperCase() ? ArmyColor.ROYAL_GOLD : ArmyColor.ROYAL_SILVER;
          const upper = ch.toUpperCase();
          if (!["K", "Q", "R", "B", "N", "P"].includes(upper)) return false;
          nextBoard.set(sqKey(rank, file), { id: `fen_${idx++}`, army, type: upper });
          file++;
        }
      }
      if (file !== 8) return false;
    }

    this.board = nextBoard;
    this.turn = parts[1] === "b" ? ArmyColor.ROYAL_SILVER : ArmyColor.ROYAL_GOLD;
    this.castling = {
      gK: parts[2].includes("K"),
      gQ: parts[2].includes("Q"),
      sK: parts[2].includes("k"),
      sQ: parts[2].includes("q"),
    };
    this.enPassantTarget = parts[3] === "-" ? null : fromAlgebraic(parts[3]);
    this.halfMoveClock = Number(parts[4] || 0);
    this.fullMoveNumber = Number(parts[5] || 1);
    this.moveHistory = [];
    this.capturedByGold = [];
    this.capturedBySilver = [];
    this.positionCounts = new Map();
    this.undoStack = [];
    const key = this.#positionKey();
    this.positionCounts.set(key, 1);
    this.status = this.#evaluateStatus(1);
    return true;
  }

  #positionKey() {
    return this.toFen().split(" ").slice(0, 4).join(" ");
  }

  #evaluateStatus(repCount) {
    const inCheck = this.#isKingInCheck(this.board, this.turn);
    const hasLegal = this.#hasAnyLegalMove(this.turn);
    if (!hasLegal && inCheck) {
      return this.turn === ArmyColor.ROYAL_SILVER
        ? GameStatus.CHECKMATE_GOLD_WINS
        : GameStatus.CHECKMATE_SILVER_WINS;
    }
    if (!hasLegal && !inCheck) return GameStatus.STALEMATE;
    if (this.#isInsufficientMaterial()) return GameStatus.DRAW_INSUFFICIENT_MATERIAL;
    if (this.halfMoveClock >= 100) return GameStatus.DRAW_FIFTY_MOVE_RULE;
    if (repCount >= 3) return GameStatus.DRAW_THREEFOLD_REPETITION;
    if (inCheck) return GameStatus.CHECK;
    return GameStatus.ONGOING;
  }

  #hasAnyLegalMove(army) {
    for (const [k, p] of this.board.entries()) {
      if (p.army !== army) continue;
      const [rank, file] = k.split(",").map(Number);
      const moves = this.#generatePseudoLegal(this.board, { rank, file }, p, this.castling, this.enPassantTarget);
      if (moves.some((m) => !this.#leavesKingInCheck(this.board, m, army))) return true;
    }
    return false;
  }

  #isInsufficientMaterial() {
    const nonKings = [];
    for (const [k, p] of this.board.entries()) {
      if (p.type !== PieceType.KING) {
        const [r, f] = k.split(",").map(Number);
        nonKings.push({ rank: r, file: f, piece: p });
      }
    }
    if (nonKings.length === 0) return true;
    if (nonKings.length === 1) {
      return nonKings[0].piece.type === PieceType.BISHOP || nonKings[0].piece.type === PieceType.KNIGHT;
    }
    if (nonKings.length === 2) {
      if (nonKings[0].piece.type === PieceType.BISHOP && nonKings[1].piece.type === PieceType.BISHOP) {
        return isLightSquare(nonKings[0].rank, nonKings[0].file) === isLightSquare(nonKings[1].rank, nonKings[1].file);
      }
    }
    return false;
  }

  #computeDisambiguation(move) {
    const p = move.piece;
    if (p.type === PieceType.PAWN || p.type === PieceType.KING) return "";
    const others = [];
    for (const [k, other] of this.board.entries()) {
      if (other.army !== p.army || other.type !== p.type) continue;
      const [r, f] = k.split(",").map(Number);
      if (r === move.from.rank && f === move.from.file) continue;
      const legal = this.#generatePseudoLegal(this.board, { rank: r, file: f }, other, this.castling, this.enPassantTarget)
        .some((c) => c.to.rank === move.to.rank && c.to.file === move.to.file && !this.#leavesKingInCheck(this.board, c, p.army));
      if (legal) others.push({ rank: r, file: f });
    }
    if (others.length === 0) return "";
    const sameFile = others.some((o) => o.file === move.from.file);
    const sameRank = others.some((o) => o.rank === move.from.rank);
    if (!sameFile) return String.fromCharCode(97 + move.from.file);
    if (!sameRank) return String.fromCharCode(49 + move.from.rank);
    return toAlgebraic(move.from.rank, move.from.file);
  }

  #buildSan(move, disambiguation, suffix) {
    if (move.isCastlingKingSide) return `O-O${suffix}`;
    if (move.isCastlingQueenSide) return `O-O-O${suffix}`;
    let out = "";
    if (move.piece.type === PieceType.PAWN) {
      if (move.capturedPiece) {
        out += String.fromCharCode(97 + move.from.file) + "x";
      }
      out += toAlgebraic(move.to.rank, move.to.file);
      if (move.promotion) out += `=${move.promotion}`;
    } else {
      out += move.piece.type + disambiguation;
      if (move.capturedPiece) out += "x";
      out += toAlgebraic(move.to.rank, move.to.file);
    }
    return out + suffix;
  }

  #applyMoveToMap(map, move) {
    map.delete(sqKey(move.from.rank, move.from.file));
    if (move.isEnPassant) {
      map.delete(sqKey(move.from.rank, move.to.file));
    }
    if (move.isCastlingKingSide) {
      const rook = map.get(sqKey(move.from.rank, 7));
      map.delete(sqKey(move.from.rank, 7));
      if (rook) map.set(sqKey(move.from.rank, 5), rook);
    } else if (move.isCastlingQueenSide) {
      const rook = map.get(sqKey(move.from.rank, 0));
      map.delete(sqKey(move.from.rank, 0));
      if (rook) map.set(sqKey(move.from.rank, 3), rook);
    }
    const finalPiece = move.promotion
      ? { ...move.piece, type: move.promotion }
      : move.piece;
    map.set(sqKey(move.to.rank, move.to.file), finalPiece);
  }

  #updateCastlingRights(move) {
    if (move.piece.type === PieceType.KING) {
      if (move.piece.army === ArmyColor.ROYAL_GOLD) {
        this.castling.gK = false;
        this.castling.gQ = false;
      } else {
        this.castling.sK = false;
        this.castling.sQ = false;
      }
    }
    const checkCorner = (r, f) => {
      if (r === 0 && f === 0) this.castling.gQ = false;
      if (r === 0 && f === 7) this.castling.gK = false;
      if (r === 7 && f === 0) this.castling.sQ = false;
      if (r === 7 && f === 7) this.castling.sK = false;
    };
    checkCorner(move.from.rank, move.from.file);
    checkCorner(move.to.rank, move.to.file);
  }

  #leavesKingInCheck(board, move, army) {
    const sim = new Map(board);
    this.#applyMoveToMap(sim, move);
    return this.#isKingInCheck(sim, army);
  }

  #isKingInCheck(board, army) {
    for (const [k, p] of board.entries()) {
      if (p.army === army && p.type === PieceType.KING) {
        const [r, f] = k.split(",").map(Number);
        return this.#isSquareAttacked(board, { rank: r, file: f }, oppositeArmy(army));
      }
    }
    return false;
  }

  #isSquareAttacked(board, target, byArmy) {
    const pawnDir = byArmy === ArmyColor.ROYAL_GOLD ? 1 : -1;
    const atkPawnRank = target.rank - pawnDir;
    if (atkPawnRank >= 0 && atkPawnRank <= 7) {
      for (const df of [-1, 1]) {
        const f = target.file + df;
        if (f >= 0 && f <= 7) {
          const p = board.get(sqKey(atkPawnRank, f));
          if (p && p.army === byArmy && p.type === PieceType.PAWN) return true;
        }
      }
    }

    const knightD = [[2, 1], [2, -1], [-2, 1], [-2, -1], [1, 2], [1, -2], [-1, 2], [-1, -2]];
    for (const [dr, df] of knightD) {
      const r = target.rank + dr;
      const f = target.file + df;
      if (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
        const p = board.get(sqKey(r, f));
        if (p && p.army === byArmy && p.type === PieceType.KNIGHT) return true;
      }
    }

    for (let dr = -1; dr <= 1; dr++) {
      for (let df = -1; df <= 1; df++) {
        if (dr === 0 && df === 0) continue;
        const r = target.rank + dr;
        const f = target.file + df;
        if (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
          const p = board.get(sqKey(r, f));
          if (p && p.army === byArmy && p.type === PieceType.KING) return true;
        }
      }
    }

    for (const [dr, df] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      let r = target.rank + dr;
      let f = target.file + df;
      while (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
        const p = board.get(sqKey(r, f));
        if (p) {
          if (p.army === byArmy && (p.type === PieceType.ROOK || p.type === PieceType.QUEEN)) return true;
          break;
        }
        r += dr;
        f += df;
      }
    }

    for (const [dr, df] of [[1, 1], [1, -1], [-1, 1], [-1, -1]]) {
      let r = target.rank + dr;
      let f = target.file + df;
      while (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
        const p = board.get(sqKey(r, f));
        if (p) {
          if (p.army === byArmy && (p.type === PieceType.BISHOP || p.type === PieceType.QUEEN)) return true;
          break;
        }
        r += dr;
        f += df;
      }
    }
    return false;
  }

  #generatePseudoLegal(board, from, piece, castling, epTarget) {
    const moves = [];
    if (piece.type === PieceType.PAWN) {
      const dir = piece.army === ArmyColor.ROYAL_GOLD ? 1 : -1;
      const startRank = piece.army === ArmyColor.ROYAL_GOLD ? 1 : 6;
      const promoRank = piece.army === ArmyColor.ROYAL_GOLD ? 7 : 0;
      const r1 = from.rank + dir;
      if (r1 >= 0 && r1 <= 7) {
        if (!board.get(sqKey(r1, from.file))) {
          if (r1 === promoRank) {
            PROMOTION_CHOICES.forEach((promo) =>
              moves.push({ from, to: { rank: r1, file: from.file }, piece, promotion: promo })
            );
          } else {
            moves.push({ from, to: { rank: r1, file: from.file }, piece });
            if (from.rank === startRank) {
              const r2 = from.rank + 2 * dir;
              if (!board.get(sqKey(r2, from.file))) {
                moves.push({ from, to: { rank: r2, file: from.file }, piece });
              }
            }
          }
        }
        for (const df of [-1, 1]) {
          const cf = from.file + df;
          if (cf < 0 || cf > 7) continue;
          const cap = board.get(sqKey(r1, cf));
          if (cap && cap.army !== piece.army) {
            if (r1 === promoRank) {
              PROMOTION_CHOICES.forEach((promo) =>
                moves.push({ from, to: { rank: r1, file: cf }, piece, capturedPiece: cap, promotion: promo })
              );
            } else {
              moves.push({ from, to: { rank: r1, file: cf }, piece, capturedPiece: cap });
            }
          } else if (epTarget && epTarget.rank === r1 && epTarget.file === cf) {
            const epCap = board.get(sqKey(from.rank, cf));
            if (epCap && epCap.army !== piece.army && epCap.type === PieceType.PAWN) {
              moves.push({
                from,
                to: { rank: r1, file: cf },
                piece,
                capturedPiece: epCap,
                isEnPassant: true,
              });
            }
          }
        }
      }
    } else if (piece.type === PieceType.KNIGHT) {
      for (const [dr, df] of [[2, 1], [2, -1], [-2, 1], [-2, -1], [1, 2], [1, -2], [-1, 2], [-1, -2]]) {
        const r = from.rank + dr;
        const f = from.file + df;
        if (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
          const occ = board.get(sqKey(r, f));
          if (!occ || occ.army !== piece.army) {
            moves.push({ from, to: { rank: r, file: f }, piece, capturedPiece: occ || null });
          }
        }
      }
    } else if (piece.type === PieceType.BISHOP) {
      this.#addSliding(board, from, piece, [[1, 1], [1, -1], [-1, 1], [-1, -1]], moves);
    } else if (piece.type === PieceType.ROOK) {
      this.#addSliding(board, from, piece, [[1, 0], [-1, 0], [0, 1], [0, -1]], moves);
    } else if (piece.type === PieceType.QUEEN) {
      this.#addSliding(
        board,
        from,
        piece,
        [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [1, -1], [-1, 1], [-1, -1]],
        moves
      );
    } else if (piece.type === PieceType.KING) {
      for (let dr = -1; dr <= 1; dr++) {
        for (let df = -1; df <= 1; df++) {
          if (dr === 0 && df === 0) continue;
          const r = from.rank + dr;
          const f = from.file + df;
          if (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
            const occ = board.get(sqKey(r, f));
            if (!occ || occ.army !== piece.army) {
              moves.push({ from, to: { rank: r, file: f }, piece, capturedPiece: occ || null });
            }
          }
        }
      }
      const homeRank = piece.army === ArmyColor.ROYAL_GOLD ? 0 : 7;
      const opp = oppositeArmy(piece.army);
      if (from.rank === homeRank && from.file === 4 && !this.#isSquareAttacked(board, from, opp)) {
        const canK = piece.army === ArmyColor.ROYAL_GOLD ? castling.gK : castling.sK;
        const canQ = piece.army === ArmyColor.ROYAL_GOLD ? castling.gQ : castling.sQ;
        if (canK) {
          const rook = board.get(sqKey(homeRank, 7));
          if (
            !board.get(sqKey(homeRank, 5)) &&
            !board.get(sqKey(homeRank, 6)) &&
            rook?.army === piece.army &&
            rook.type === PieceType.ROOK &&
            !this.#isSquareAttacked(board, { rank: homeRank, file: 5 }, opp) &&
            !this.#isSquareAttacked(board, { rank: homeRank, file: 6 }, opp)
          ) {
            moves.push({ from, to: { rank: homeRank, file: 6 }, piece, isCastlingKingSide: true });
          }
        }
        if (canQ) {
          const rook = board.get(sqKey(homeRank, 0));
          if (
            !board.get(sqKey(homeRank, 3)) &&
            !board.get(sqKey(homeRank, 2)) &&
            !board.get(sqKey(homeRank, 1)) &&
            rook?.army === piece.army &&
            rook.type === PieceType.ROOK &&
            !this.#isSquareAttacked(board, { rank: homeRank, file: 3 }, opp) &&
            !this.#isSquareAttacked(board, { rank: homeRank, file: 2 }, opp)
          ) {
            moves.push({ from, to: { rank: homeRank, file: 2 }, piece, isCastlingQueenSide: true });
          }
        }
      }
    }
    return moves;
  }

  #addSliding(board, from, piece, dirs, out) {
    for (const [dr, df] of dirs) {
      let r = from.rank + dr;
      let f = from.file + df;
      while (r >= 0 && r <= 7 && f >= 0 && f <= 7) {
        const occ = board.get(sqKey(r, f));
        if (!occ) {
          out.push({ from, to: { rank: r, file: f }, piece });
        } else {
          if (occ.army !== piece.army) {
            out.push({ from, to: { rank: r, file: f }, piece, capturedPiece: occ });
          }
          break;
        }
        r += dr;
        f += df;
      }
    }
  }
}
