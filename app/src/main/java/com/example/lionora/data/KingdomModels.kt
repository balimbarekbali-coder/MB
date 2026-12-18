package com.example.lionora.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDark
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.Silver
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RoyalShopTheme(
    val id: String,
    val coinPrice: Int,
    val gemPrice: Int,
    val lightSquare: Color,
    val darkSquare: Color,
    val frameColor: Color,
    val borderAccent: Color
) {
    CLASSIC_NAVY(
        id = "classic_navy",
        coinPrice = 0,
        gemPrice = 0,
        lightSquare = Ivory,
        darkSquare = Color(0xFF1A2B4C),
        frameColor = RoyalNavy,
        borderAccent = RoyalGold
    ),
    EMERALD_FOREST(
        id = "emerald_forest",
        coinPrice = 250,
        gemPrice = 0,
        lightSquare = Color(0xFFEAECE0),
        darkSquare = Color(0xFF1D4D38),
        frameColor = Color(0xFF0E291E),
        borderAccent = Color(0xFF54C284)
    ),
    CRIMSON_THRONE(
        id = "crimson_throne",
        coinPrice = 500,
        gemPrice = 10,
        lightSquare = Color(0xFFF2E6DF),
        darkSquare = Color(0xFF5E2025),
        frameColor = Color(0xFF280C10),
        borderAccent = RoyalGoldLight
    ),
    IMPERIAL_GOLD(
        id = "imperial_gold",
        coinPrice = 900,
        gemPrice = 20,
        lightSquare = Color(0xFFFAF1DC),
        darkSquare = Color(0xFF2E2718),
        frameColor = RoyalNavyDeep,
        borderAccent = Silver
    );

    companion object {
        fun fromId(id: String?): RoyalShopTheme =
            entries.firstOrNull { it.id == id } ?: CLASSIC_NAVY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Lionora Knight",
    val rating: Long = 1200L,
    val coins: Long = 500L,
    val gems: Long = 25L,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val draws: Long = 0L,
    val unlockedThemes: List<String> = listOf("classic_navy"),
    val equippedTheme: String = "classic_navy",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchmakingTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val rating: Long = 1200L,
    val timeControl: String = "RAPID_10_5",
    val status: String = "waiting",
    val matchedMatchId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudChessMatch(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val goldUid: String = "",
    val silverUid: String = "",
    val goldName: String = "",
    val silverName: String = "",
    val memberUids: List<String> = emptyList(),
    val mode: String = "online",
    val roomCode: String? = null,
    val tournamentId: String? = null,
    val timeControl: String = "RAPID_10_5",
    val fen: String = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
    val lastMoveAlg: String? = null,
    val movesAlg: List<String> = emptyList(),
    val turn: String = "ROYAL_GOLD",
    val status: String = "waiting",
    val outcome: String = "none",
    val winnerUid: String? = null,
    val goldRemainingMillis: Long = 600_000L,
    val silverRemainingMillis: Long = 600_000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KingdomTournament(
    @DocumentId val id: String = "",
    val title: String = "",
    val creatorUid: String = "",
    val creatorName: String = "",
    val timeControl: String = "BLITZ_5_0",
    val maxPlayers: Long = 4L,
    val entryFeeCoins: Long = 0L,
    val prizeCoins: Long = 200L,
    val participantUids: List<String> = emptyList(),
    val participantNames: List<String> = emptyList(),
    val participantPoints: List<Long> = emptyList(),
    val status: String = "open",
    val championUid: String? = null,
    val championName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
