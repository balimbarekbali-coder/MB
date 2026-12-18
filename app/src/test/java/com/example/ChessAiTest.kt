package com.example

import com.example.lionora.engine.AiDifficulty
import com.example.lionora.engine.ChessAiEngine
import com.example.lionora.engine.ChessEngine
import com.example.lionora.engine.GameStatus
import com.example.lionora.engine.Square
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ChessAiTest {

    @Test
    fun `ai finds mate in one cleanly`() {
        val engine = ChessEngine()
        // Fool's mate setup: Black Lioness Queen plays Qh4#
        assertNotNull(engine.makeMove(Square(1, 5), Square(2, 5))) // f3
        assertNotNull(engine.makeMove(Square(6, 4), Square(4, 4))) // e5
        assertNotNull(engine.makeMove(Square(1, 6), Square(3, 6))) // g4

        val chosen = ChessAiEngine.chooseBestMove(engine.snapshot(), AiDifficulty.TACTICIAN)
        assertNotNull(chosen)
        assertEquals(Square(7, 3), chosen!!.from)
        assertEquals(Square(3, 7), chosen.to)

        engine.makeMove(chosen.from, chosen.to, chosen.promotion)
        assertEquals(GameStatus.CHECKMATE_SILVER_WINS, engine.status)
    }

    @Test
    fun `grandmaster captures hanging queen`() {
        val engine = ChessEngine()
        assert(engine.loadFen("4k3/8/8/3q4/8/3R4/8/4K3 w - - 0 1"))

        val chosen = ChessAiEngine.chooseBestMove(engine.snapshot(), AiDifficulty.GRANDMASTER)
        assertNotNull(chosen)
        assertEquals(Square(2, 3), chosen!!.from)
        assertEquals(Square(4, 3), chosen.to)
    }

    @Test
    fun `grandmaster opens immediately on move 1 so royal silver can play`() {
        val engine = ChessEngine()
        val chosen = ChessAiEngine.chooseBestMove(engine.snapshot(), AiDifficulty.GRANDMASTER)
        assertNotNull(chosen)
        assertNotNull(engine.makeMove(chosen!!.from, chosen.to, chosen.promotion))
        assertEquals(com.example.lionora.engine.ArmyColor.ROYAL_SILVER, engine.turn)

        // Royal Silver can immediately respond e7 -> e5
        val silverMoves = engine.getLegalMovesFrom(Square(6, 4))
        assert(silverMoves.any { it.to == Square(4, 4) })
        assertNotNull(engine.makeMove(Square(6, 4), Square(4, 4)))
        assertEquals(com.example.lionora.engine.ArmyColor.ROYAL_GOLD, engine.turn)
    }

    @Test
    fun `grandmaster responds within time budget in complex midgame`() {
        val engine = ChessEngine()
        assert(engine.loadFen("r1bq1rk1/pp2bppp/2n1pn2/2pp4/3P1B2/2NBPN2/PPPQ1PPP/R3K2R w KQ - 4 9"))

        val startMs = System.currentTimeMillis()
        val chosen = ChessAiEngine.chooseBestMove(engine.snapshot(), AiDifficulty.GRANDMASTER)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertNotNull(chosen)
        assert(elapsedMs < 2500L) { "Grandmaster took ${elapsedMs}ms, exceeding budget" }
    }
}
