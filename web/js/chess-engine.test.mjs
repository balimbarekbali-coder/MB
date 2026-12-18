import test from "node:test";
import assert from "node:assert/strict";
import {
  ArmyColor,
  ChessEngine,
  GameStatus,
  PieceType,
  fromAlgebraic,
} from "./chess-engine.js";

const sq = (alg) => fromAlgebraic(alg);

test("initial board has 32 pieces and standard FEN", () => {
  const engine = new ChessEngine();
  assert.equal(engine.board.size, 32);
  assert.equal(
    engine.toFen(),
    "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
  );
});

test("castling, en passant, promotion, checkmate, stalemate, and undo", () => {
  const engine = new ChessEngine();
  assert.ok(engine.makeMove(sq("f2"), sq("f3")));
  assert.ok(engine.makeMove(sq("e7"), sq("e5")));
  assert.ok(engine.makeMove(sq("g2"), sq("g4")));
  const mate = engine.makeMove(sq("d8"), sq("h4"));
  assert.equal(mate.san, "Qh4#");
  assert.equal(engine.status, GameStatus.CHECKMATE_SILVER_WINS);

  assert.ok(engine.undo());
  assert.equal(engine.status, GameStatus.ONGOING);

  // En passant
  engine.reset();
  engine.makeMove(sq("e2"), sq("e4"));
  engine.makeMove(sq("a7"), sq("a6"));
  engine.makeMove(sq("e4"), sq("e5"));
  engine.makeMove(sq("d7"), sq("d5"));
  const ep = engine.makeMove(sq("e5"), sq("d6"));
  assert.equal(ep.isEnPassant, true);
  assert.equal(engine.pieceAt(4, 3), null);

  // Promotion
  assert.ok(engine.loadFen("8/4P3/8/8/8/8/7k/4K3 w - - 0 1"));
  assert.equal(engine.isRequiresPromotion(sq("e7"), sq("e8")), true);
  const promo = engine.makeMove(sq("e7"), sq("e8"), PieceType.KNIGHT);
  assert.equal(promo.san, "e8=N");
  assert.equal(engine.pieceAt(7, 4).type, PieceType.KNIGHT);

  // Stalemate
  assert.ok(engine.loadFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"));
  assert.equal(engine.status, GameStatus.STALEMATE);
});
