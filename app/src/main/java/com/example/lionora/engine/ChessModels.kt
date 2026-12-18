package com.example.lionora.engine

enum class ArmyColor {
    ROYAL_GOLD,   // Plays first (White equivalent): Gold, Obsidian Black, Royal Red
    ROYAL_SILVER; // Plays second (Black equivalent): Silver, Ivory White, Royal Blue

    fun opposite(): ArmyColor = if (this == ROYAL_GOLD) ROYAL_SILVER else ROYAL_GOLD
    fun fenChar(): Char = if (this == ROYAL_GOLD) 'w' else 'b'
}

enum class PieceType(val symbol: Char, val materialValue: Int) {
    KING('K', 0),     // Lion
    QUEEN('Q', 9),    // Lioness
    ROOK('R', 5),     // Bear
    BISHOP('B', 3),   // Owl
    KNIGHT('N', 3),   // Wolf
    PAWN('P', 1);     // Rabbit

    companion object {
        val PROMOTION_CHOICES = listOf(QUEEN, ROOK, BISHOP, KNIGHT)
    }
}

data class ChessPiece(
    val id: String,
    val army: ArmyColor,
    val type: PieceType
)

data class Square(val rank: Int, val file: Int) {
    init {
        require(rank in 0..7 && file in 0..7) { "Invalid square ($rank, $file)" }
    }

    val isLightSquare: Boolean get() = (rank + file) % 2 != 0

    fun toAlgebraic(): String {
        val f = ('a' + file)
        val r = ('1' + rank)
        return "$f$r"
    }

    companion object {
        fun fromAlgebraic(coord: String): Square? {
            if (coord.length != 2) return null
            val file = coord[0] - 'a'
            val rank = coord[1] - '1'
            return if (rank in 0..7 && file in 0..7) Square(rank, file) else null
        }
    }
}

data class CastlingRights(
    val goldKingSide: Boolean = true,
    val goldQueenSide: Boolean = true,
    val silverKingSide: Boolean = true,
    val silverQueenSide: Boolean = true
) {
    fun toFenPart(): String {
        val sb = StringBuilder()
        if (goldKingSide) sb.append('K')
        if (goldQueenSide) sb.append('Q')
        if (silverKingSide) sb.append('k')
        if (silverQueenSide) sb.append('q')
        return if (sb.isEmpty()) "-" else sb.toString()
    }

    companion object {
        fun fromFenPart(part: String): CastlingRights {
            return CastlingRights(
                goldKingSide = 'K' in part,
                goldQueenSide = 'Q' in part,
                silverKingSide = 'k' in part,
                silverQueenSide = 'q' in part
            )
        }
    }
}

data class ChessMove(
    val from: Square,
    val to: Square,
    val piece: ChessPiece,
    val capturedPiece: ChessPiece? = null,
    val promotion: PieceType? = null,
    val isEnPassant: Boolean = false,
    val isCastlingKingSide: Boolean = false,
    val isCastlingQueenSide: Boolean = false,
    val san: String = ""
)

enum class GameStatus {
    ONGOING,
    CHECK,
    CHECKMATE_GOLD_WINS,
    CHECKMATE_SILVER_WINS,
    STALEMATE,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_FIFTY_MOVE_RULE,
    DRAW_THREEFOLD_REPETITION,
    TIMEOUT_GOLD_WINS,
    TIMEOUT_SILVER_WINS;

    val isGameOver: Boolean
        get() = this != ONGOING && this != CHECK
}

enum class GameMode {
    LOCAL_TWO_PLAYER,
    PRACTICE,
    PLAY_VS_AI,
    ONLINE,
    FRIENDS,
    TOURNAMENT
}

enum class TimeControlOption(val minutes: Int, val incrementSeconds: Int) {
    UNLIMITED(0, 0),
    BLITZ_5_0(5, 0),
    RAPID_10_5(10, 5),
    CLASSICAL_15_10(15, 10)
}

enum class BoardViewMode {
    VIEW_3D,
    VIEW_2D
}

data class ChessSnapshot(
    val board: Map<Square, ChessPiece>,
    val turn: ArmyColor,
    val castlingRights: CastlingRights,
    val enPassantTarget: Square?,
    val halfMoveClock: Int,
    val fullMoveNumber: Int,
    val moveHistory: List<ChessMove>,
    val capturedByGold: List<ChessPiece>,
    val capturedBySilver: List<ChessPiece>,
    val positionCounts: Map<String, Int>,
    val status: GameStatus
)
