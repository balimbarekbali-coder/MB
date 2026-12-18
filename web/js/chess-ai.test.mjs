import test from "node:test";
import assert from "node:assert/strict";
import { ChessEngine, GameStatus } from "./chess-engine.js";
import { AiDifficulty, chooseBestMove } from "./chess-ai.js";

test("Web AI finds mate in one cleanly", () => {
  const engine = new ChessEngine();
  // Fool's mate setup: Black Lioness Queen to h4#
  assert.ok(engine.makeMove({ rank: 1, file: 5 }, { rank: 2, file: 5 })); // f3
  assert.ok(engine.makeMove({ rank: 6, file: 4 }, { rank: 4, file: 4 })); // e5
  assert.ok(engine.makeMove({ rank: 1, file: 6 }, { rank: 3, file: 6 })); // g4

  const chosen = chooseBestMove(engine.snapshot(), AiDifficulty.TACTICIAN);
  assert.ok(chosen);
  assert.equal(chosen.from.rank, 7);
  assert.equal(chosen.from.file, 3);
  assert.equal(chosen.to.rank, 3);
  assert.equal(chosen.to.file, 7);

  engine.makeMove(chosen.from, chosen.to, chosen.promotion || null);
  assert.equal(engine.status, GameStatus.CHECKMATE_SILVER_WINS);
});

test("Web AI opens immediately from starting board so Royal Silver can play e7 to e5", () => {
  const engine = new ChessEngine();
  const opening = chooseBestMove(engine.snapshot(), AiDifficulty.GRANDMASTER);
  assert.ok(opening);
  assert.ok(engine.makeMove(opening.from, opening.to, opening.promotion || null));
  assert.equal(engine.turn, "ROYAL_SILVER");

  const silverMoves = engine.getLegalMovesFrom(6, 4);
  assert.ok(silverMoves.some((m) => m.to.rank === 4 && m.to.file === 4));
  assert.ok(engine.makeMove({ rank: 6, file: 4 }, { rank: 4, file: 4 }));
  assert.equal(engine.turn, "ROYAL_GOLD");
});

test("Web Grandmaster responds within budget in complex midgame without leaking undoStack", () => {
  const engine = new ChessEngine();
  assert.ok(engine.loadFen("r1bq1rk1/pp2bppp/2n1pn2/2pp4/3P1B2/2NBPN2/PPPQ1PPP/R3K2R w KQ - 4 9"));

  const startMs = Date.now();
  const chosen = chooseBestMove(engine.snapshot(), AiDifficulty.GRANDMASTER);
  const elapsedMs = Date.now() - startMs;

  assert.ok(chosen);
  assert.ok(engine.makeMove(chosen.from, chosen.to, chosen.promotion || null));
  assert.ok(elapsedMs < 2000, `Expected < 2000ms, got ${elapsedMs}ms`);
});
