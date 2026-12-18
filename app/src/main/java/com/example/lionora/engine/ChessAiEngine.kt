package com.example.lionora.engine

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class AiDifficulty(
    val searchDepth: Int,
    val coinWinReward: Int,
    val coinDrawReward: Int,
    val topJitterWindowCp: Int
) {
    APPRENTICE(searchDepth = 1, coinWinReward = 40, coinDrawReward = 15, topJitterWindowCp = 90),
    TACTICIAN(searchDepth = 2, coinWinReward = 80, coinDrawReward = 30, topJitterWindowCp = 25),
    GRANDMASTER(searchDepth = 3, coinWinReward = 140, coinDrawReward = 50, topJitterWindowCp = 0)
}

/**
 * Deterministic tactical chess AI using Minimax with Alpha-Beta Pruning,
 * MVV-LVA capture ordering, promotion priority, and piece-square positional tables.
 */
object ChessAiEngine {

    private const val INF = 1_000_000
    private const val MATE_SCORE = 100_000

    private val PIECE_VALUES = mapOf(
        PieceType.PAWN to 100,
        PieceType.KNIGHT to 320,
        PieceType.BISHOP to 330,
        PieceType.ROOK to 500,
        PieceType.QUEEN to 900,
        PieceType.KING to 20_000
    )

    // Piece-square tables from Royal Gold's perspective (rank 0 = bottom back rank, rank 7 = top back rank).
    // Mirror rank vertically (7 - rank) when evaluating Royal Silver.
    private val PAWN_PST = intArrayOf(
        0,  0,  0,  0,  0,  0,  0,  0,
        5, 10, 10,-20,-20, 10, 10,  5,
        5, -5,-10,  0,  0,-10, -5,  5,
        0,  0,  0, 22, 22,  0,  0,  0,
        5,  5, 10, 28, 28, 10,  5,  5,
        10, 10, 20, 32, 32, 20, 10, 10,
        50, 50, 50, 55, 55, 50, 50, 50,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val KNIGHT_PST = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -30,  5, 12, 16, 16, 12,  5,-30,
        -30,  0, 16, 22, 22, 16,  0,-30,
        -30,  5, 16, 22, 22, 16,  5,-30,
        -30,  0, 12, 16, 16, 12,  0,-30,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )

    private val BISHOP_PST = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  5,  0,  0,  0,  0,  5,-10,
        -10, 10, 10, 12, 12, 10, 10,-10,
        -10,  0, 12, 15, 15, 12,  0,-10,
        -10,  5, 10, 15, 15, 10,  5,-10,
        -10,  0,  8, 12, 12,  8,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )

    private val ROOK_PST = intArrayOf(
        0,  0,  0,  5,  5,  0,  0,  0,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        -5,  0,  0,  0,  0,  0,  0, -5,
        5, 12, 12, 12, 12, 12, 12,  5,
        0,  0,  0,  0,  0,  0,  0,  0
    )

    private val QUEEN_PST = intArrayOf(
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -10,  5,  5,  5,  5,  5,  0,-10,
        0,  0,  5,  5,  5,  5,  0, -5,
        -5,  0,  5,  5,  5,  5,  0, -5,
        -10,  0,  5,  5,  5,  5,  0,-10,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    )

    private val KING_MID_PST = intArrayOf(
        20, 30, 10,  0,  0, 10, 30, 20,
        20, 20,  0,  0,  0,  0, 20, 20,
        -10,-20,-20,-20,-20,-20,-20,-10,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30
    )

    private class SearchBudget(
        val maxNodes: Int,
        val deadlineMillis: Long
    ) {
        var nodes: Int = 0
        var aborted: Boolean = false
        var checkTime: Boolean = false

        fun shouldAbort(): Boolean {
            if (aborted) return true
            nodes++
            if (nodes >= maxNodes) {
                aborted = true
                return true
            }
            if (checkTime && (nodes and 63) == 0 && System.currentTimeMillis() >= deadlineMillis) {
                aborted = true
                return true
            }
            return false
        }
    }

    fun chooseBestMove(
        sourceSnapshot: ChessSnapshot,
        difficulty: AiDifficulty
    ): ChessMove? {
        val searchEngine = ChessEngine(sourceSnapshot)
        if (searchEngine.status.isGameOver) return null

        val aiArmy = searchEngine.turn
        var orderedMoves = orderMoves(searchEngine.getAllLegalMoves(aiArmy))
        if (orderedMoves.isEmpty()) return null
        if (orderedMoves.size == 1) return orderedMoves.first()

        // Instant opening book on move 1 so playing as Royal Silver responds immediately
        if (sourceSnapshot.moveHistory.isEmpty() && aiArmy == ArmyColor.ROYAL_GOLD) {
            val openingCandidates = listOf(
                Square(1, 4) to Square(3, 4), // e2 -> e4
                Square(1, 3) to Square(3, 3), // d2 -> d4
                Square(1, 2) to Square(3, 2), // c2 -> c4
                Square(0, 6) to Square(2, 5)  // Ng1 -> f3
            )
            val bookMoves = openingCandidates.mapNotNull { (from, to) ->
                orderedMoves.firstOrNull { it.from == from && it.to == to }
            }
            if (bookMoves.isNotEmpty()) {
                return if (difficulty == AiDifficulty.GRANDMASTER) {
                    bookMoves.first()
                } else {
                    bookMoves[Random.nextInt(bookMoves.size)]
                }
            }
        }

        val maxNodes = when (difficulty) {
            AiDifficulty.APPRENTICE -> 4_000
            AiDifficulty.TACTICIAN -> 18_000
            AiDifficulty.GRANDMASTER -> 40_000
        }
        val timeBudgetMs = when (difficulty) {
            AiDifficulty.APPRENTICE -> 350L
            AiDifficulty.TACTICIAN -> 700L
            AiDifficulty.GRANDMASTER -> 950L
        }
        val budget = SearchBudget(
            maxNodes = maxNodes,
            deadlineMillis = System.currentTimeMillis() + timeBudgetMs
        )

        var completedScoredMoves: List<Pair<ChessMove, Int>> = emptyList()

        for (targetDepth in 1..difficulty.searchDepth) {
            if (targetDepth >= 2 && (budget.aborted || System.currentTimeMillis() >= budget.deadlineMillis)) {
                break
            }
            budget.checkTime = targetDepth >= 2

            val currentScored = mutableListOf<Pair<ChessMove, Int>>()
            var alpha = -INF
            val beta = INF

            for (move in orderedMoves) {
                if (targetDepth >= 2 && budget.shouldAbort()) break
                searchEngine.makeMove(move.from, move.to, move.promotion) ?: continue
                val score = -negamax(
                    engine = searchEngine,
                    depth = targetDepth - 1,
                    alpha = -beta,
                    beta = -alpha,
                    ply = 1,
                    budget = budget
                )
                searchEngine.undo()
                if (targetDepth >= 2 && budget.aborted) break
                currentScored.add(move to score)
                if (score > alpha) alpha = score
            }

            if (currentScored.isNotEmpty() && (!budget.aborted || targetDepth == 1)) {
                completedScoredMoves = currentScored.sortedByDescending { it.second }
                orderedMoves = completedScoredMoves.map { it.first }
                val bestTop = completedScoredMoves.first().second
                if (bestTop >= MATE_SCORE - 16) break
            }
        }

        val finalScored = if (completedScoredMoves.isNotEmpty()) {
            completedScoredMoves
        } else {
            return orderedMoves.first()
        }

        val bestScore = finalScored.first().second
        val window = difficulty.topJitterWindowCp
        val candidates = finalScored.filter { it.second >= bestScore - window }
        return if (candidates.size > 1 && window > 0) {
            candidates[Random.nextInt(candidates.size)].first
        } else {
            candidates.firstOrNull()?.first ?: finalScored.first().first
        }
    }

    private fun negamax(
        engine: ChessEngine,
        depth: Int,
        alpha: Int,
        beta: Int,
        ply: Int,
        budget: SearchBudget
    ): Int {
        if (budget.checkTime && budget.shouldAbort()) {
            return evaluateBoard(engine, engine.turn)
        }

        when (engine.status) {
            GameStatus.CHECKMATE_GOLD_WINS -> {
                return if (engine.turn == ArmyColor.ROYAL_GOLD) MATE_SCORE - ply else -(MATE_SCORE - ply)
            }
            GameStatus.CHECKMATE_SILVER_WINS -> {
                return if (engine.turn == ArmyColor.ROYAL_SILVER) MATE_SCORE - ply else -(MATE_SCORE - ply)
            }
            GameStatus.STALEMATE,
            GameStatus.DRAW_INSUFFICIENT_MATERIAL,
            GameStatus.DRAW_FIFTY_MOVE_RULE,
            GameStatus.DRAW_THREEFOLD_REPETITION,
            GameStatus.TIMEOUT_GOLD_WINS,
            GameStatus.TIMEOUT_SILVER_WINS -> return 0
            GameStatus.ONGOING,
            GameStatus.CHECK -> Unit
        }

        if (depth <= 0) {
            return quiescenceCaptureBonus(engine)
        }

        val moves = orderMoves(engine.getAllLegalMoves(engine.turn))
        if (moves.isEmpty()) return evaluateBoard(engine, engine.turn)

        var localAlpha = alpha
        var best = -INF

        for (move in moves) {
            if (budget.checkTime && budget.aborted) break
            engine.makeMove(move.from, move.to, move.promotion) ?: continue
            val score = -negamax(
                engine = engine,
                depth = depth - 1,
                alpha = -beta,
                beta = -localAlpha,
                ply = ply + 1,
                budget = budget
            )
            engine.undo()

            if (budget.checkTime && budget.aborted) return best.takeIf { it > -INF } ?: evaluateBoard(engine, engine.turn)
            if (score > best) best = score
            localAlpha = max(localAlpha, score)
            if (localAlpha >= beta) break
        }
        return best
    }

    // Fast static evaluation with capture-only extension (depth 1) to avoid blundering pieces
    private fun quiescenceCaptureBonus(engine: ChessEngine): Int {
        val standPat = evaluateBoard(engine, engine.turn)
        val captures = orderMoves(
            engine.getAllLegalMoves(engine.turn).filter { it.capturedPiece != null || it.promotion != null }
        )
        if (captures.isEmpty()) return standPat

        var best = standPat
        for (cap in captures.take(6)) {
            engine.makeMove(cap.from, cap.to, cap.promotion) ?: continue
            val score = -evaluateBoard(engine, engine.turn)
            engine.undo()
            if (score > best) best = score
        }
        return best
    }

    private fun orderMoves(moves: List<ChessMove>): List<ChessMove> {
        return moves.sortedByDescending { mv ->
            var priority = 0
            if (mv.capturedPiece != null) {
                val victimVal = PIECE_VALUES[mv.capturedPiece.type] ?: 0
                val attackerVal = PIECE_VALUES[mv.piece.type] ?: 100
                priority += 10_000 + (victimVal * 10 - attackerVal)
            }
            if (mv.promotion != null) {
                priority += 9_000 + (PIECE_VALUES[mv.promotion] ?: 0)
            }
            if (mv.isCastlingKingSide || mv.isCastlingQueenSide) {
                priority += 400
            }
            val centerBonus = (3 - kotlin.math.abs(3.5 - mv.to.file)).toInt() * 10
            priority + centerBonus
        }
    }

    private fun evaluateBoard(engine: ChessEngine, perspective: ArmyColor): Int {
        var scoreGold = 0
        for ((sq, piece) in engine.getBoard()) {
            val baseVal = PIECE_VALUES[piece.type] ?: 0
            val pstRank = if (piece.army == ArmyColor.ROYAL_GOLD) sq.rank else (7 - sq.rank)
            val idx = pstRank * 8 + sq.file
            val pst = when (piece.type) {
                PieceType.PAWN -> PAWN_PST[idx]
                PieceType.KNIGHT -> KNIGHT_PST[idx]
                PieceType.BISHOP -> BISHOP_PST[idx]
                PieceType.ROOK -> ROOK_PST[idx]
                PieceType.QUEEN -> QUEEN_PST[idx]
                PieceType.KING -> KING_MID_PST[idx]
            }
            val total = baseVal + pst
            if (piece.army == ArmyColor.ROYAL_GOLD) scoreGold += total else scoreGold -= total
        }
        if (engine.status == GameStatus.CHECK) {
            if (engine.turn == ArmyColor.ROYAL_GOLD) scoreGold -= 45 else scoreGold += 45
        }
        return if (perspective == ArmyColor.ROYAL_GOLD) scoreGold else -scoreGold
    }
}
