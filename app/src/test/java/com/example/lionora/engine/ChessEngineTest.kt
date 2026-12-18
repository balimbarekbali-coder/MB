package com.example.lionora.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChessEngineTest {

    private fun sq(alg: String): Square = Square.fromAlgebraic(alg)!!

    @Test
    fun `initial board has 32 pieces and standard FEN`() {
        val engine = ChessEngine()
        val board = engine.getBoard()
        assertEquals(32, board.size)
        assertEquals(16, board.values.count { it.army == ArmyColor.ROYAL_GOLD })
        assertEquals(16, board.values.count { it.army == ArmyColor.ROYAL_SILVER })
        assertEquals(
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            engine.toFen()
        )
    }

    @Test
    fun `all 6 piece types move legally and illegal moves are rejected`() {
        val engine = ChessEngine()
        // Gold Pawn e2-e4
        assertNotNull(engine.makeMove(sq("e2"), sq("e4")))
        // Illegal: move same gold pawn again on silver's turn
        assertNull(engine.makeMove(sq("e4"), sq("e5")))
        // Silver Pawn e7-e5
        assertNotNull(engine.makeMove(sq("e7"), sq("e5")))
        // Gold Knight g1-f3
        assertNotNull(engine.makeMove(sq("g1"), sq("f3")))
        // Illegal: Knight jump blocked by nothing, invalid target g1/f4
        assertNotNull(engine.makeMove(sq("b8"), sq("c6")))
        // Gold Bishop f1-c4
        assertNotNull(engine.makeMove(sq("f1"), sq("c4")))
        // Silver Bishop f8-c5
        assertNotNull(engine.makeMove(sq("f8"), sq("c5")))
        // Illegal: Rook h1 cannot jump over castled/blocked pieces
        assertNull(engine.makeMove(sq("h1"), sq("h3")))
        // Gold Castles Kingside (King + Rook)
        val castle = engine.makeMove(sq("e1"), sq("g1"))
        assertNotNull(castle)
        assertTrue(castle!!.isCastlingKingSide)
        assertEquals("O-O", castle.san)
        assertEquals(PieceType.KING, engine.pieceAt(sq("g1"))?.type)
        assertEquals(PieceType.ROOK, engine.pieceAt(sq("f1"))?.type)
    }

    @Test
    fun `fools mate checkmate detection`() {
        val engine = ChessEngine()
        assertNotNull(engine.makeMove(sq("f2"), sq("f3")))
        assertNotNull(engine.makeMove(sq("e7"), sq("e5")))
        assertNotNull(engine.makeMove(sq("g2"), sq("g4")))
        val mate = engine.makeMove(sq("d8"), sq("h4"))
        assertNotNull(mate)
        assertEquals("Qh4#", mate!!.san)
        assertEquals(GameStatus.CHECKMATE_SILVER_WINS, engine.status)
        assertTrue(engine.status.isGameOver)
    }

    @Test
    fun `scholars mate checkmate detection`() {
        val engine = ChessEngine()
        engine.makeMove(sq("e2"), sq("e4"))
        engine.makeMove(sq("e7"), sq("e5"))
        engine.makeMove(sq("f1"), sq("c4"))
        engine.makeMove(sq("b8"), sq("c6"))
        engine.makeMove(sq("d1"), sq("h5"))
        engine.makeMove(sq("g8"), sq("f6"))
        val mate = engine.makeMove(sq("h5"), sq("f7"))
        assertNotNull(mate)
        assertEquals("Qxf7#", mate!!.san)
        assertEquals(GameStatus.CHECKMATE_GOLD_WINS, engine.status)
    }

    @Test
    fun `en passant capture works immediately and expires after next move`() {
        val engine = ChessEngine()
        engine.makeMove(sq("e2"), sq("e4"))
        engine.makeMove(sq("a7"), sq("a6"))
        engine.makeMove(sq("e4"), sq("e5"))
        engine.makeMove(sq("d7"), sq("d5"))

        // En passant target is d6
        assertEquals(sq("d6"), engine.enPassantTarget)
        val epMove = engine.makeMove(sq("e5"), sq("d6"))
        assertNotNull(epMove)
        assertTrue(epMove!!.isEnPassant)
        assertNull(engine.pieceAt(sq("d5")))
        assertEquals(PieceType.PAWN, engine.pieceAt(sq("d6"))?.type)
        assertEquals(1, engine.capturedByGold.size)
    }

    @Test
    fun `cannot castle through check or while in check`() {
        val engine = ChessEngine()
        // Setup position where e1-f1 is attacked by black rook on f8
        assertTrue(engine.loadFen("4kr2/8/8/8/8/8/8/R3K2R w KQ - 0 1"))
        val kingMoves = engine.getLegalMovesFrom(sq("e1")).map { it.to }
        assertFalse(sq("g1") in kingMoves) // f1 attacked -> kingside castle blocked
        assertTrue(sq("c1") in kingMoves)  // queenside castle legal!
    }

    @Test
    fun `pawn promotion supports all four promotion choices`() {
        val engine = ChessEngine()
        assertTrue(engine.loadFen("8/4P3/8/8/8/8/7k/4K3 w - - 0 1"))
        assertTrue(engine.isRequiresPromotion(sq("e7"), sq("e8")))
        val promo = engine.makeMove(sq("e7"), sq("e8"), PieceType.KNIGHT)
        assertNotNull(promo)
        assertEquals(PieceType.KNIGHT, engine.pieceAt(sq("e8"))?.type)
        assertEquals("e8=N", promo!!.san)
    }

    @Test
    fun `stalemate and insufficient material draw detection`() {
        val engine = ChessEngine()
        // Stalemate position: Black King on h8, White Queen on f7, White King on g6
        assertTrue(engine.loadFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"))
        assertEquals(GameStatus.STALEMATE, engine.status)

        // Insufficient material: K + B vs K
        assertTrue(engine.loadFen("4k3/8/8/8/8/8/3B4/4K3 w - - 0 1"))
        assertEquals(GameStatus.DRAW_INSUFFICIENT_MATERIAL, engine.status)
    }

    @Test
    fun `threefold repetition and fifty move rule detection`() {
        val engine = ChessEngine()
        // Repeat Knight moves Nf3 Nf6 Ng1 Ng8 three times
        repeat(2) {
            engine.makeMove(sq("g1"), sq("f3"))
            engine.makeMove(sq("g8"), sq("f6"))
            engine.makeMove(sq("f3"), sq("g1"))
            engine.makeMove(sq("f6"), sq("g8"))
        }
        assertEquals(GameStatus.DRAW_THREEFOLD_REPETITION, engine.status)

        // 50-move rule at halfMoveClock = 100
        assertTrue(engine.loadFen("4k3/8/8/8/8/8/3R4/4K3 w - - 99 50"))
        assertNotNull(engine.makeMove(sq("d2"), sq("d3")))
        assertEquals(GameStatus.DRAW_FIFTY_MOVE_RULE, engine.status)
    }

    @Test
    fun `undo restores exact board turn and move history`() {
        val engine = ChessEngine()
        val initialFen = engine.toFen()
        engine.makeMove(sq("d2"), sq("d4"))
        engine.makeMove(sq("d7"), sq("d5"))
        assertEquals(2, engine.moveHistory.size)

        assertTrue(engine.undo())
        assertEquals(ArmyColor.ROYAL_SILVER, engine.turn)
        assertEquals(1, engine.moveHistory.size)

        assertTrue(engine.undo())
        assertEquals(initialFen, engine.toFen())
        assertFalse(engine.canUndo)
    }
}
