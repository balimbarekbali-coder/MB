package com.example.lionora.engine

import kotlin.math.abs

/**
 * Pure Kotlin FIDE-compliant chess rules engine.
 * Handles all 6 piece movements, castling, en passant, promotion, check, checkmate,
 * stalemate, 50-move rule, insufficient material, threefold repetition, SAN generation, and undo.
 */
class ChessEngine(initialSnapshot: ChessSnapshot? = null) {

    private var board: MutableMap<Square, ChessPiece> = mutableMapOf()
    var turn: ArmyColor = ArmyColor.ROYAL_GOLD
        private set
    var castlingRights: CastlingRights = CastlingRights()
        private set
    var enPassantTarget: Square? = null
        private set
    var halfMoveClock: Int = 0
        private set
    var fullMoveNumber: Int = 1
        private set
    private val moveHistoryMutable: MutableList<ChessMove> = mutableListOf()
    private val capturedByGoldMutable: MutableList<ChessPiece> = mutableListOf()
    private val capturedBySilverMutable: MutableList<ChessPiece> = mutableListOf()
    private val positionCountsMutable: MutableMap<String, Int> = mutableMapOf()
    private val undoStack: MutableList<ChessSnapshot> = mutableListOf()

    var status: GameStatus = GameStatus.ONGOING
        private set

    val moveHistory: List<ChessMove> get() = moveHistoryMutable.toList()
    val capturedByGold: List<ChessPiece> get() = capturedByGoldMutable.toList()
    val capturedBySilver: List<ChessPiece> get() = capturedBySilverMutable.toList()
    val canUndo: Boolean get() = undoStack.isNotEmpty()

    init {
        if (initialSnapshot != null) {
            restoreFromSnapshot(initialSnapshot)
        } else {
            reset()
        }
    }

    fun reset() {
        board.clear()
        turn = ArmyColor.ROYAL_GOLD
        castlingRights = CastlingRights()
        enPassantTarget = null
        halfMoveClock = 0
        fullMoveNumber = 1
        moveHistoryMutable.clear()
        capturedByGoldMutable.clear()
        capturedBySilverMutable.clear()
        positionCountsMutable.clear()
        undoStack.clear()

        setupBackRank(0, ArmyColor.ROYAL_GOLD)
        for (file in 0..7) {
            board[Square(1, file)] = ChessPiece("g_p_$file", ArmyColor.ROYAL_GOLD, PieceType.PAWN)
            board[Square(6, file)] = ChessPiece("s_p_$file", ArmyColor.ROYAL_SILVER, PieceType.PAWN)
        }
        setupBackRank(7, ArmyColor.ROYAL_SILVER)

        val key = positionKey()
        positionCountsMutable[key] = 1
        status = GameStatus.ONGOING
    }

    private fun setupBackRank(rank: Int, army: ArmyColor) {
        val prefix = if (army == ArmyColor.ROYAL_GOLD) "g" else "s"
        val order = listOf(
            PieceType.ROOK, PieceType.KNIGHT, PieceType.BISHOP, PieceType.QUEEN,
            PieceType.KING, PieceType.BISHOP, PieceType.KNIGHT, PieceType.ROOK
        )
        order.forEachIndexed { file, type ->
            board[Square(rank, file)] = ChessPiece("${prefix}_${type.symbol}_$file", army, type)
        }
    }

    fun getBoard(): Map<Square, ChessPiece> = board.toMap()

    fun pieceAt(square: Square): ChessPiece? = board[square]

    fun snapshot(): ChessSnapshot = ChessSnapshot(
        board = board.toMap(),
        turn = turn,
        castlingRights = castlingRights,
        enPassantTarget = enPassantTarget,
        halfMoveClock = halfMoveClock,
        fullMoveNumber = fullMoveNumber,
        moveHistory = moveHistoryMutable.toList(),
        capturedByGold = capturedByGoldMutable.toList(),
        capturedBySilver = capturedBySilverMutable.toList(),
        positionCounts = positionCountsMutable.toMap(),
        status = status
    )

    fun restoreFromSnapshot(snap: ChessSnapshot) {
        board = snap.board.toMutableMap()
        turn = snap.turn
        castlingRights = snap.castlingRights
        enPassantTarget = snap.enPassantTarget
        halfMoveClock = snap.halfMoveClock
        fullMoveNumber = snap.fullMoveNumber
        moveHistoryMutable.clear()
        moveHistoryMutable.addAll(snap.moveHistory)
        capturedByGoldMutable.clear()
        capturedByGoldMutable.addAll(snap.capturedByGold)
        capturedBySilverMutable.clear()
        capturedBySilverMutable.addAll(snap.capturedBySilver)
        positionCountsMutable.clear()
        positionCountsMutable.putAll(snap.positionCounts)
        status = snap.status
    }

    fun getLegalMovesFrom(square: Square): List<ChessMove> {
        if (status.isGameOver) return emptyList()
        val piece = board[square] ?: return emptyList()
        if (piece.army != turn) return emptyList()
        return generatePseudoLegalMoves(board, square, piece, castlingRights, enPassantTarget)
            .filter { move -> !leavesKingInCheck(board, move, piece.army) }
    }

    fun getAllLegalMoves(army: ArmyColor = turn): List<ChessMove> {
        if (status.isGameOver) return emptyList()
        val result = mutableListOf<ChessMove>()
        for ((sq, piece) in board) {
            if (piece.army == army) {
                val moves = generatePseudoLegalMoves(board, sq, piece, castlingRights, enPassantTarget)
                    .filter { move -> !leavesKingInCheck(board, move, army) }
                result.addAll(moves)
            }
        }
        return result
    }

    fun isRequiresPromotion(from: Square, to: Square): Boolean {
        val piece = board[from] ?: return false
        if (piece.type != PieceType.PAWN) return false
        val promoRank = if (piece.army == ArmyColor.ROYAL_GOLD) 7 else 0
        return to.rank == promoRank && getLegalMovesFrom(from).any { it.to == to }
    }

    fun makeMove(from: Square, to: Square, promotion: PieceType? = null): ChessMove? {
        if (status.isGameOver) return null
        val legalMoves = getLegalMovesFrom(from).filter { it.to == to }
        if (legalMoves.isEmpty()) return null

        val chosen = if (legalMoves.any { it.promotion != null }) {
            val targetPromo = promotion ?: PieceType.QUEEN
            legalMoves.firstOrNull { it.promotion == targetPromo } ?: return null
        } else {
            legalMoves.first()
        }

        // Save undo snapshot before mutating
        undoStack.add(snapshot())

        // Compute SAN before mutating board
        val disambiguation = computeDisambiguation(chosen)

        // Apply move to board
        applyMoveToMap(board, chosen)

        // Track captures
        chosen.capturedPiece?.let { cap ->
            if (chosen.piece.army == ArmyColor.ROYAL_GOLD) {
                capturedByGoldMutable.add(cap)
            } else {
                capturedBySilverMutable.add(cap)
            }
        }

        // Update castling rights
        castlingRights = updatedCastlingRights(castlingRights, chosen)

        // Update en passant target
        enPassantTarget = if (
            chosen.piece.type == PieceType.PAWN &&
            abs(chosen.to.rank - chosen.from.rank) == 2
        ) {
            val midRank = (chosen.from.rank + chosen.to.rank) / 2
            Square(midRank, chosen.from.file)
        } else {
            null
        }

        // Update half-move & full-move clocks
        halfMoveClock = if (chosen.piece.type == PieceType.PAWN || chosen.capturedPiece != null) {
            0
        } else {
            halfMoveClock + 1
        }
        if (turn == ArmyColor.ROYAL_SILVER) {
            fullMoveNumber += 1
        }

        // Switch turn
        turn = turn.opposite()

        // Update position repetition map
        val key = positionKey()
        val count = (positionCountsMutable[key] ?: 0) + 1
        positionCountsMutable[key] = count

        // Evaluate resulting game status
        status = evaluateGameStatus(count)

        val suffix = when (status) {
            GameStatus.CHECKMATE_GOLD_WINS, GameStatus.CHECKMATE_SILVER_WINS -> "#"
            GameStatus.CHECK -> "+"
            else -> ""
        }
        val san = buildSan(chosen, disambiguation, suffix)
        val recordedMove = chosen.copy(san = san)
        moveHistoryMutable.add(recordedMove)

        return recordedMove
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        val previous = undoStack.removeAt(undoStack.lastIndex)
        restoreFromSnapshot(previous)
        return true
    }

    fun markTimeout(loser: ArmyColor) {
        if (status.isGameOver) return
        status = if (loser == ArmyColor.ROYAL_GOLD) {
            GameStatus.TIMEOUT_SILVER_WINS
        } else {
            GameStatus.TIMEOUT_GOLD_WINS
        }
    }

    fun findKingSquare(army: ArmyColor): Square? {
        return board.entries.firstOrNull { (_, p) ->
            p.army == army && p.type == PieceType.KING
        }?.key
    }

    fun isInCheck(army: ArmyColor): Boolean = isKingInCheck(board, army)

    private fun evaluateGameStatus(repetitionCount: Int): GameStatus {
        val inCheck = isKingInCheck(board, turn)
        val hasLegalMoves = hasAnyLegalMove(turn)

        return when {
            !hasLegalMoves && inCheck -> {
                if (turn == ArmyColor.ROYAL_SILVER) GameStatus.CHECKMATE_GOLD_WINS
                else GameStatus.CHECKMATE_SILVER_WINS
            }
            !hasLegalMoves && !inCheck -> GameStatus.STALEMATE
            isInsufficientMaterial() -> GameStatus.DRAW_INSUFFICIENT_MATERIAL
            halfMoveClock >= 100 -> GameStatus.DRAW_FIFTY_MOVE_RULE
            repetitionCount >= 3 -> GameStatus.DRAW_THREEFOLD_REPETITION
            inCheck -> GameStatus.CHECK
            else -> GameStatus.ONGOING
        }
    }

    private fun hasAnyLegalMove(army: ArmyColor): Boolean {
        for ((sq, piece) in board) {
            if (piece.army == army) {
                val moves = generatePseudoLegalMoves(board, sq, piece, castlingRights, enPassantTarget)
                if (moves.any { !leavesKingInCheck(board, it, army) }) return true
            }
        }
        return false
    }

    private fun isInsufficientMaterial(): Boolean {
        val nonKings = board.entries.filter { it.value.type != PieceType.KING }
        if (nonKings.isEmpty()) return true
        if (nonKings.size == 1) {
            val type = nonKings.first().value.type
            return type == PieceType.BISHOP || type == PieceType.KNIGHT
        }
        if (nonKings.size == 2) {
            val first = nonKings[0]
            val second = nonKings[1]
            if (first.value.type == PieceType.BISHOP && second.value.type == PieceType.BISHOP) {
                return first.key.isLightSquare == second.key.isLightSquare
            }
        }
        return false
    }

    private fun computeDisambiguation(move: ChessMove): String {
        val piece = move.piece
        if (piece.type == PieceType.PAWN || piece.type == PieceType.KING) return ""
        val others = board.entries.filter { (sq, p) ->
            sq != move.from && p.army == piece.army && p.type == piece.type
        }.filter { (sq, p) ->
            generatePseudoLegalMoves(board, sq, p, castlingRights, enPassantTarget)
                .any { candidate ->
                    candidate.to == move.to && !leavesKingInCheck(board, candidate, piece.army)
                }
        }.map { it.key }

        if (others.isEmpty()) return ""
        val sameFile = others.any { it.file == move.from.file }
        val sameRank = others.any { it.rank == move.from.rank }
        return when {
            !sameFile -> ('a' + move.from.file).toString()
            !sameRank -> ('1' + move.from.rank).toString()
            else -> move.from.toAlgebraic()
        }
    }

    private fun buildSan(move: ChessMove, disambiguation: String, suffix: String): String {
        if (move.isCastlingKingSide) return "O-O$suffix"
        if (move.isCastlingQueenSide) return "O-O-O$suffix"
        val sb = StringBuilder()
        if (move.piece.type == PieceType.PAWN) {
            if (move.capturedPiece != null) {
                sb.append('a' + move.from.file)
                sb.append('x')
            }
            sb.append(move.to.toAlgebraic())
            move.promotion?.let {
                sb.append('=')
                sb.append(it.symbol)
            }
        } else {
            sb.append(move.piece.type.symbol)
            sb.append(disambiguation)
            if (move.capturedPiece != null) sb.append('x')
            sb.append(move.to.toAlgebraic())
        }
        sb.append(suffix)
        return sb.toString()
    }

    fun toFen(): String {
        val boardPart = buildString {
            for (rank in 7 downTo 0) {
                var emptyCount = 0
                for (file in 0..7) {
                    val piece = board[Square(rank, file)]
                    if (piece == null) {
                        emptyCount++
                    } else {
                        if (emptyCount > 0) {
                            append(emptyCount)
                            emptyCount = 0
                        }
                        val ch = piece.type.symbol
                        append(if (piece.army == ArmyColor.ROYAL_GOLD) ch.uppercaseChar() else ch.lowercaseChar())
                    }
                }
                if (emptyCount > 0) append(emptyCount)
                if (rank > 0) append('/')
            }
        }
        val epPart = enPassantTarget?.toAlgebraic() ?: "-"
        return "$boardPart ${turn.fenChar()} ${castlingRights.toFenPart()} $epPart $halfMoveClock $fullMoveNumber"
    }

    fun loadFen(fen: String): Boolean {
        val parts = fen.trim().split(Regex("\\s+"))
        if (parts.size < 4) return false
        val ranks = parts[0].split('/')
        if (ranks.size != 8) return false

        val newBoard = mutableMapOf<Square, ChessPiece>()
        var pieceCounter = 0
        for (i in 0..7) {
            val rank = 7 - i
            var file = 0
            for (ch in ranks[i]) {
                if (ch.isDigit()) {
                    file += ch.digitToInt()
                } else {
                    if (file > 7) return false
                    val army = if (ch.isUpperCase()) ArmyColor.ROYAL_GOLD else ArmyColor.ROYAL_SILVER
                    val type = when (ch.uppercaseChar()) {
                        'K' -> PieceType.KING
                        'Q' -> PieceType.QUEEN
                        'R' -> PieceType.ROOK
                        'B' -> PieceType.BISHOP
                        'N' -> PieceType.KNIGHT
                        'P' -> PieceType.PAWN
                        else -> return false
                    }
                    newBoard[Square(rank, file)] = ChessPiece("fen_${pieceCounter++}", army, type)
                    file++
                }
            }
            if (file != 8) return false
        }

        board = newBoard
        turn = if (parts[1] == "b") ArmyColor.ROYAL_SILVER else ArmyColor.ROYAL_GOLD
        castlingRights = CastlingRights.fromFenPart(parts[2])
        enPassantTarget = if (parts[3] == "-") null else Square.fromAlgebraic(parts[3])
        halfMoveClock = parts.getOrNull(4)?.toIntOrNull() ?: 0
        fullMoveNumber = parts.getOrNull(5)?.toIntOrNull() ?: 1
        moveHistoryMutable.clear()
        capturedByGoldMutable.clear()
        capturedBySilverMutable.clear()
        positionCountsMutable.clear()
        undoStack.clear()
        val key = positionKey()
        positionCountsMutable[key] = 1
        status = evaluateGameStatus(1)
        return true
    }

    private fun positionKey(): String {
        val boardPart = toFen().substringBeforeLast(' ').substringBeforeLast(' ')
        return boardPart
    }

    companion object {
        private fun applyMoveToMap(map: MutableMap<Square, ChessPiece>, move: ChessMove) {
            map.remove(move.from)
            if (move.isEnPassant) {
                val capSquare = Square(move.from.rank, move.to.file)
                map.remove(capSquare)
            }
            if (move.isCastlingKingSide) {
                val rookFrom = Square(move.from.rank, 7)
                val rookTo = Square(move.from.rank, 5)
                val rook = map.remove(rookFrom)
                if (rook != null) map[rookTo] = rook
            } else if (move.isCastlingQueenSide) {
                val rookFrom = Square(move.from.rank, 0)
                val rookTo = Square(move.from.rank, 3)
                val rook = map.remove(rookFrom)
                if (rook != null) map[rookTo] = rook
            }
            val finalPiece = if (move.promotion != null) {
                move.piece.copy(type = move.promotion)
            } else {
                move.piece
            }
            map[move.to] = finalPiece
        }

        private fun updatedCastlingRights(current: CastlingRights, move: ChessMove): CastlingRights {
            var gK = current.goldKingSide
            var gQ = current.goldQueenSide
            var sK = current.silverKingSide
            var sQ = current.silverQueenSide

            if (move.piece.army == ArmyColor.ROYAL_GOLD && move.piece.type == PieceType.KING) {
                gK = false; gQ = false
            }
            if (move.piece.army == ArmyColor.ROYAL_SILVER && move.piece.type == PieceType.KING) {
                sK = false; sQ = false
            }
            if (move.from == Square(0, 0) || move.to == Square(0, 0)) gQ = false
            if (move.from == Square(0, 7) || move.to == Square(0, 7)) gK = false
            if (move.from == Square(7, 0) || move.to == Square(7, 0)) sQ = false
            if (move.from == Square(7, 7) || move.to == Square(7, 7)) sK = false

            return CastlingRights(gK, gQ, sK, sQ)
        }

        private fun leavesKingInCheck(
            board: Map<Square, ChessPiece>,
            move: ChessMove,
            army: ArmyColor
        ): Boolean {
            val sim = board.toMutableMap()
            applyMoveToMap(sim, move)
            return isKingInCheck(sim, army)
        }

        fun isKingInCheck(board: Map<Square, ChessPiece>, army: ArmyColor): Boolean {
            val kingSquare = board.entries.firstOrNull { (_, p) ->
                p.army == army && p.type == PieceType.KING
            }?.key ?: return false
            return isSquareAttacked(board, kingSquare, army.opposite())
        }

        fun isSquareAttacked(
            board: Map<Square, ChessPiece>,
            target: Square,
            byArmy: ArmyColor
        ): Boolean {
            // 1. Pawns
            val pawnDir = if (byArmy == ArmyColor.ROYAL_GOLD) 1 else -1
            val attackerPawnRank = target.rank - pawnDir
            if (attackerPawnRank in 0..7) {
                for (df in listOf(-1, 1)) {
                    val f = target.file + df
                    if (f in 0..7) {
                        val p = board[Square(attackerPawnRank, f)]
                        if (p != null && p.army == byArmy && p.type == PieceType.PAWN) return true
                    }
                }
            }

            // 2. Knights
            val knightOffsets = listOf(
                2 to 1, 2 to -1, -2 to 1, -2 to -1,
                1 to 2, 1 to -2, -1 to 2, -1 to -2
            )
            for ((dr, df) in knightOffsets) {
                val r = target.rank + dr
                val f = target.file + df
                if (r in 0..7 && f in 0..7) {
                    val p = board[Square(r, f)]
                    if (p != null && p.army == byArmy && p.type == PieceType.KNIGHT) return true
                }
            }

            // 3. King
            for (dr in -1..1) {
                for (df in -1..1) {
                    if (dr == 0 && df == 0) continue
                    val r = target.rank + dr
                    val f = target.file + df
                    if (r in 0..7 && f in 0..7) {
                        val p = board[Square(r, f)]
                        if (p != null && p.army == byArmy && p.type == PieceType.KING) return true
                    }
                }
            }

            // 4. Orthogonal sliding (Rook / Queen)
            val orthoDirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            for ((dr, df) in orthoDirs) {
                var r = target.rank + dr
                var f = target.file + df
                while (r in 0..7 && f in 0..7) {
                    val p = board[Square(r, f)]
                    if (p != null) {
                        if (p.army == byArmy && (p.type == PieceType.ROOK || p.type == PieceType.QUEEN)) {
                            return true
                        }
                        break
                    }
                    r += dr
                    f += df
                }
            }

            // 5. Diagonal sliding (Bishop / Queen)
            val diagDirs = listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1)
            for ((dr, df) in diagDirs) {
                var r = target.rank + dr
                var f = target.file + df
                while (r in 0..7 && f in 0..7) {
                    val p = board[Square(r, f)]
                    if (p != null) {
                        if (p.army == byArmy && (p.type == PieceType.BISHOP || p.type == PieceType.QUEEN)) {
                            return true
                        }
                        break
                    }
                    r += dr
                    f += df
                }
            }

            return false
        }

        private fun generatePseudoLegalMoves(
            board: Map<Square, ChessPiece>,
            from: Square,
            piece: ChessPiece,
            castling: CastlingRights,
            enPassantTarget: Square?
        ): List<ChessMove> {
            val moves = mutableListOf<ChessMove>()
            when (piece.type) {
                PieceType.PAWN -> {
                    val dir = if (piece.army == ArmyColor.ROYAL_GOLD) 1 else -1
                    val startRank = if (piece.army == ArmyColor.ROYAL_GOLD) 1 else 6
                    val promoRank = if (piece.army == ArmyColor.ROYAL_GOLD) 7 else 0

                    val oneAheadRank = from.rank + dir
                    if (oneAheadRank in 0..7) {
                        val oneAhead = Square(oneAheadRank, from.file)
                        if (board[oneAhead] == null) {
                            if (oneAheadRank == promoRank) {
                                PieceType.PROMOTION_CHOICES.forEach { promo ->
                                    moves.add(ChessMove(from, oneAhead, piece, promotion = promo))
                                }
                            } else {
                                moves.add(ChessMove(from, oneAhead, piece))
                                if (from.rank == startRank) {
                                    val twoAhead = Square(from.rank + 2 * dir, from.file)
                                    if (board[twoAhead] == null) {
                                        moves.add(ChessMove(from, twoAhead, piece))
                                    }
                                }
                            }
                        }

                        for (df in listOf(-1, 1)) {
                            val capFile = from.file + df
                            if (capFile in 0..7) {
                                val targetSq = Square(oneAheadRank, capFile)
                                val targetPiece = board[targetSq]
                                if (targetPiece != null && targetPiece.army != piece.army) {
                                    if (oneAheadRank == promoRank) {
                                        PieceType.PROMOTION_CHOICES.forEach { promo ->
                                            moves.add(
                                                ChessMove(
                                                    from, targetSq, piece,
                                                    capturedPiece = targetPiece,
                                                    promotion = promo
                                                )
                                            )
                                        }
                                    } else {
                                        moves.add(ChessMove(from, targetSq, piece, capturedPiece = targetPiece))
                                    }
                                } else if (enPassantTarget == targetSq) {
                                    val epCapturedSq = Square(from.rank, capFile)
                                    val epPiece = board[epCapturedSq]
                                    if (epPiece != null && epPiece.army != piece.army && epPiece.type == PieceType.PAWN) {
                                        moves.add(
                                            ChessMove(
                                                from, targetSq, piece,
                                                capturedPiece = epPiece,
                                                isEnPassant = true
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PieceType.KNIGHT -> {
                    val offsets = listOf(
                        2 to 1, 2 to -1, -2 to 1, -2 to -1,
                        1 to 2, 1 to -2, -1 to 2, -1 to -2
                    )
                    for ((dr, df) in offsets) {
                        val r = from.rank + dr
                        val f = from.file + df
                        if (r in 0..7 && f in 0..7) {
                            val target = Square(r, f)
                            val occ = board[target]
                            if (occ == null || occ.army != piece.army) {
                                moves.add(ChessMove(from, target, piece, capturedPiece = occ))
                            }
                        }
                    }
                }

                PieceType.BISHOP -> addSlidingMoves(board, from, piece, listOf(1 to 1, 1 to -1, -1 to 1, -1 to -1), moves)
                PieceType.ROOK -> addSlidingMoves(board, from, piece, listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1), moves)
                PieceType.QUEEN -> addSlidingMoves(
                    board, from, piece,
                    listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1, 1 to 1, 1 to -1, -1 to 1, -1 to -1),
                    moves
                )

                PieceType.KING -> {
                    for (dr in -1..1) {
                        for (df in -1..1) {
                            if (dr == 0 && df == 0) continue
                            val r = from.rank + dr
                            val f = from.file + df
                            if (r in 0..7 && f in 0..7) {
                                val target = Square(r, f)
                                val occ = board[target]
                                if (occ == null || occ.army != piece.army) {
                                    moves.add(ChessMove(from, target, piece, capturedPiece = occ))
                                }
                            }
                        }
                    }

                    // Castling
                    val homeRank = if (piece.army == ArmyColor.ROYAL_GOLD) 0 else 7
                    if (from == Square(homeRank, 4) && !isSquareAttacked(board, from, piece.army.opposite())) {
                        val canKingSide = if (piece.army == ArmyColor.ROYAL_GOLD) castling.goldKingSide else castling.silverKingSide
                        val canQueenSide = if (piece.army == ArmyColor.ROYAL_GOLD) castling.goldQueenSide else castling.silverQueenSide

                        if (canKingSide) {
                            val f1 = Square(homeRank, 5)
                            val f2 = Square(homeRank, 6)
                            val rook = board[Square(homeRank, 7)]
                            if (board[f1] == null && board[f2] == null &&
                                rook?.army == piece.army && rook.type == PieceType.ROOK &&
                                !isSquareAttacked(board, f1, piece.army.opposite()) &&
                                !isSquareAttacked(board, f2, piece.army.opposite())
                            ) {
                                moves.add(ChessMove(from, f2, piece, isCastlingKingSide = true))
                            }
                        }

                        if (canQueenSide) {
                            val d1 = Square(homeRank, 3)
                            val d2 = Square(homeRank, 2)
                            val b1 = Square(homeRank, 1)
                            val rook = board[Square(homeRank, 0)]
                            if (board[d1] == null && board[d2] == null && board[b1] == null &&
                                rook?.army == piece.army && rook.type == PieceType.ROOK &&
                                !isSquareAttacked(board, d1, piece.army.opposite()) &&
                                !isSquareAttacked(board, d2, piece.army.opposite())
                            ) {
                                moves.add(ChessMove(from, d2, piece, isCastlingQueenSide = true))
                            }
                        }
                    }
                }
            }
            return moves
        }

        private fun addSlidingMoves(
            board: Map<Square, ChessPiece>,
            from: Square,
            piece: ChessPiece,
            directions: List<Pair<Int, Int>>,
            out: MutableList<ChessMove>
        ) {
            for ((dr, df) in directions) {
                var r = from.rank + dr
                var f = from.file + df
                while (r in 0..7 && f in 0..7) {
                    val target = Square(r, f)
                    val occ = board[target]
                    if (occ == null) {
                        out.add(ChessMove(from, target, piece))
                    } else {
                        if (occ.army != piece.army) {
                            out.add(ChessMove(from, target, piece, capturedPiece = occ))
                        }
                        break
                    }
                    r += dr
                    f += df
                }
            }
        }
    }
}
