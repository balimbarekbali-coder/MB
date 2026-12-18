package com.example.lionora.controller

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lionora.audio.SoundCue
import com.example.lionora.audio.SoundManager
import com.example.lionora.data.CloudChessMatch
import com.example.lionora.data.LocalPreferencesRepository
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.data.SavedMatchData
import com.example.lionora.data.SavedMove
import com.example.lionora.data.UserPreferences
import com.example.lionora.engine.AiDifficulty
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.BoardViewMode
import com.example.lionora.engine.ChessAiEngine
import com.example.lionora.engine.ChessEngine
import com.example.lionora.engine.ChessMove
import com.example.lionora.engine.ChessPiece
import com.example.lionora.engine.GameMode
import com.example.lionora.engine.GameStatus
import com.example.lionora.engine.PieceType
import com.example.lionora.engine.Square
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.i18n.AppLanguage
import com.example.lionora.i18n.LanguageManager
import com.example.lionora.i18n.LionoraStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class AppScreen {
    MAIN_MENU,
    GAME_ARENA
}

enum class FeatureHubKey {
    PLAY_ONLINE,
    PLAY_VS_AI,
    FRIENDS,
    TOURNAMENTS,
    SHOP,
    ACCOUNT
}

data class PendingPromotion(
    val from: Square,
    val to: Square,
    val army: ArmyColor
)

data class CloudMoveSubmission(
    val eventId: Long,
    val matchId: String,
    val fen: String,
    val lastMoveAlg: String,
    val movesAlg: List<String>,
    val nextTurn: ArmyColor,
    val status: String,
    val outcome: String,
    val winnerUid: String?,
    val goldRemainingMillis: Long,
    val silverRemainingMillis: Long
)

data class CloudFinishEvent(
    val eventId: Long,
    val matchId: String,
    val outcome: String,
    val winnerUid: String?,
    val goldRemainingMillis: Long,
    val silverRemainingMillis: Long
)

data class MatchRewardEvent(
    val eventId: Long,
    val won: Boolean,
    val draw: Boolean,
    val coinBonus: Int,
    val gemBonus: Int,
    val ratingDelta: Int,
    val tournamentId: String? = null,
    val goldUid: String? = null,
    val silverUid: String? = null,
    val winnerUid: String? = null
)

data class LionoraUiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val preferences: UserPreferences = UserPreferences(),
    val strings: LionoraStrings = LanguageManager.stringsFor(AppLanguage.ENGLISH),
    val equippedTheme: RoyalShopTheme = RoyalShopTheme.CLASSIC_NAVY,
    val gameMode: GameMode = GameMode.LOCAL_TWO_PLAYER,
    val timeControl: TimeControlOption = TimeControlOption.RAPID_10_5,
    val aiDifficulty: AiDifficulty = AiDifficulty.TACTICIAN,
    val humanArmy: ArmyColor = ArmyColor.ROYAL_GOLD,
    val isAiThinking: Boolean = false,
    val board: Map<Square, ChessPiece> = emptyMap(),
    val turn: ArmyColor = ArmyColor.ROYAL_GOLD,
    val status: GameStatus = GameStatus.ONGOING,
    val selectedSquare: Square? = null,
    val legalTargets: Set<Square> = emptySet(),
    val lastMove: ChessMove? = null,
    val inCheckKingSquare: Square? = null,
    val moveHistory: List<ChessMove> = emptyList(),
    val capturedByGold: List<ChessPiece> = emptyList(),
    val capturedBySilver: List<ChessPiece> = emptyList(),
    val canUndo: Boolean = false,
    val flipped: Boolean = false,
    val cameraResetTrigger: Int = 0,
    val goldRemainingMillis: Long = 0L,
    val silverRemainingMillis: Long = 0L,
    val goldPlayerLabel: String? = null,
    val silverPlayerLabel: String? = null,
    val cloudMatchId: String? = null,
    val cloudTournamentId: String? = null,
    val cloudGoldUid: String? = null,
    val cloudSilverUid: String? = null,
    val cloudLocalUid: String? = null,
    val pendingPromotion: PendingPromotion? = null,
    val showRestartConfirm: Boolean = false,
    val showResignConfirm: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showRosterDialog: Boolean = false,
    val showMoveHistorySheet: Boolean = false,
    val activeHubFeature: FeatureHubKey? = null,
    val hasSavedMatch: Boolean = false,
    val pendingCloudMove: CloudMoveSubmission? = null,
    val pendingCloudFinish: CloudFinishEvent? = null,
    val pendingMatchReward: MatchRewardEvent? = null,
    val lastEarnedBannerCoins: Int? = null,
    val turnHint: String? = null
) {
    val isCloudMultiplayer: Boolean
        get() = gameMode == GameMode.ONLINE || gameMode == GameMode.FRIENDS || gameMode == GameMode.TOURNAMENT
}

class GameController(application: Application) : AndroidViewModel(application) {

    private val repository = LocalPreferencesRepository(application)
    private val soundManager = SoundManager()
    private val engine = ChessEngine()
    private var clockJob: Job? = null
    private var aiJob: Job? = null
    private var aiSeq = 0L
    private var turnHintJob: Job? = null
    private var eventSeq = 0L
    private var rewardDispatchedForMatch = false

    private fun cancelAiTurn() {
        aiSeq++
        aiJob?.cancel()
        aiJob = null
    }

    private val _uiState = MutableStateFlow(LionoraUiState())
    val uiState: StateFlow<LionoraUiState> = _uiState.asStateFlow()

    init {
        val prefs = repository.loadPreferences()
        soundManager.isEnabled = prefs.soundEnabled
        val savedMatch = repository.loadSavedMatch()
        _uiState.update {
            it.copy(
                preferences = prefs,
                strings = LanguageManager.stringsFor(prefs.language),
                equippedTheme = RoyalShopTheme.fromId(prefs.equippedThemeId),
                timeControl = prefs.timeControl,
                hasSavedMatch = savedMatch != null
            )
        }
        syncBoardState()
    }

    fun startNewMatch(mode: GameMode) {
        cancelAiTurn()
        clockJob?.cancel()
        rewardDispatchedForMatch = false

        val prefs = _uiState.value.preferences
        val tc = if (mode == GameMode.PRACTICE) TimeControlOption.UNLIMITED else prefs.timeControl
        val initialMs = tc.minutes * 60_000L
        engine.reset()

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_ARENA,
                gameMode = mode,
                timeControl = tc,
                humanArmy = ArmyColor.ROYAL_GOLD,
                isAiThinking = false,
                selectedSquare = null,
                legalTargets = emptySet(),
                flipped = false,
                pendingPromotion = null,
                showRestartConfirm = false,
                showResignConfirm = false,
                activeHubFeature = null,
                cloudMatchId = null,
                cloudTournamentId = null,
                cloudGoldUid = null,
                cloudSilverUid = null,
                cloudLocalUid = null,
                goldPlayerLabel = null,
                silverPlayerLabel = null,
                goldRemainingMillis = initialMs,
                silverRemainingMillis = initialMs,
                lastEarnedBannerCoins = null,
                turnHint = null,
                cameraResetTrigger = it.cameraResetTrigger + 1
            )
        }
        syncBoardState()
        persistCurrentMatch()
        startClockLoopIfNeeded()
    }

    fun startAiMatch(
        difficulty: AiDifficulty,
        playerArmy: ArmyColor,
        timeControl: TimeControlOption
    ) {
        cancelAiTurn()
        clockJob?.cancel()
        rewardDispatchedForMatch = false
        val initialMs = timeControl.minutes * 60_000L
        engine.reset()

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_ARENA,
                gameMode = GameMode.PLAY_VS_AI,
                timeControl = timeControl,
                aiDifficulty = difficulty,
                humanArmy = playerArmy,
                isAiThinking = false,
                selectedSquare = null,
                legalTargets = emptySet(),
                flipped = playerArmy == ArmyColor.ROYAL_SILVER,
                pendingPromotion = null,
                showRestartConfirm = false,
                showResignConfirm = false,
                activeHubFeature = null,
                cloudMatchId = null,
                cloudTournamentId = null,
                cloudGoldUid = null,
                cloudSilverUid = null,
                cloudLocalUid = null,
                goldPlayerLabel = if (playerArmy == ArmyColor.ROYAL_GOLD) null else "AI (${it.strings.aiDifficultyName(difficulty)})",
                silverPlayerLabel = if (playerArmy == ArmyColor.ROYAL_SILVER) null else "AI (${it.strings.aiDifficultyName(difficulty)})",
                goldRemainingMillis = initialMs,
                silverRemainingMillis = initialMs,
                lastEarnedBannerCoins = null,
                turnHint = null,
                cameraResetTrigger = it.cameraResetTrigger + 1
            )
        }
        syncBoardState()
        startClockLoopIfNeeded()
        triggerAiMoveIfNeeded()
    }

    fun startCloudMatch(match: CloudChessMatch, localUid: String) {
        cancelAiTurn()
        clockJob?.cancel()
        rewardDispatchedForMatch = false

        val mode = when (match.mode) {
            "friends" -> GameMode.FRIENDS
            "tournament" -> GameMode.TOURNAMENT
            else -> GameMode.ONLINE
        }
        val tc = TimeControlOption.entries.firstOrNull { it.name == match.timeControl }
            ?: TimeControlOption.RAPID_10_5
        val myArmy = if (match.goldUid == localUid) ArmyColor.ROYAL_GOLD else ArmyColor.ROYAL_SILVER

        rebuildEngineFromCloud(match)

        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_ARENA,
                gameMode = mode,
                timeControl = tc,
                humanArmy = myArmy,
                isAiThinking = false,
                selectedSquare = null,
                legalTargets = emptySet(),
                flipped = myArmy == ArmyColor.ROYAL_SILVER,
                pendingPromotion = null,
                showRestartConfirm = false,
                showResignConfirm = false,
                activeHubFeature = null,
                cloudMatchId = match.id,
                cloudTournamentId = match.tournamentId,
                cloudGoldUid = match.goldUid,
                cloudSilverUid = match.silverUid,
                cloudLocalUid = localUid,
                goldPlayerLabel = match.goldName.ifBlank { null },
                silverPlayerLabel = match.silverName.ifBlank { null },
                goldRemainingMillis = match.goldRemainingMillis,
                silverRemainingMillis = match.silverRemainingMillis,
                lastEarnedBannerCoins = null,
                cameraResetTrigger = it.cameraResetTrigger + 1
            )
        }
        syncBoardState()
        startClockLoopIfNeeded()
    }

    fun syncFromCloudMatch(match: CloudChessMatch) {
        val state = _uiState.value
        if (!state.isCloudMultiplayer || state.cloudMatchId != match.id) return

        val currentMoveCount = engine.moveHistory.size
        if (match.movesAlg.size > currentMoveCount) {
            rebuildEngineFromCloud(match)
            val lastMv = engine.moveHistory.lastOrNull()
            when {
                engine.status.isGameOver -> soundManager.play(SoundCue.GAME_OVER)
                engine.status == GameStatus.CHECK -> soundManager.play(SoundCue.CHECK)
                lastMv?.capturedPiece != null -> soundManager.play(SoundCue.CAPTURE)
                else -> soundManager.play(SoundCue.MOVE)
            }
            _uiState.update {
                it.copy(
                    selectedSquare = null,
                    legalTargets = emptySet(),
                    goldRemainingMillis = match.goldRemainingMillis,
                    silverRemainingMillis = match.silverRemainingMillis,
                    silverPlayerLabel = match.silverName.ifBlank { it.silverPlayerLabel },
                    cloudSilverUid = match.silverUid
                )
            }
            syncBoardState()
        } else {
            _uiState.update {
                it.copy(
                    silverPlayerLabel = match.silverName.ifBlank { it.silverPlayerLabel },
                    cloudSilverUid = match.silverUid
                )
            }
        }

        if (match.status == "finished" && !engine.status.isGameOver) {
            when (match.outcome) {
                "resign_gold", "timeout_gold" -> engine.markTimeout(ArmyColor.ROYAL_GOLD)
                "resign_silver", "timeout_silver" -> engine.markTimeout(ArmyColor.ROYAL_SILVER)
                else -> engine.markTimeout(
                    if (match.winnerUid == match.goldUid) ArmyColor.ROYAL_SILVER else ArmyColor.ROYAL_GOLD
                )
            }
            _uiState.update {
                it.copy(
                    pendingPromotion = null,
                    selectedSquare = null,
                    legalTargets = emptySet()
                )
            }
            soundManager.play(SoundCue.GAME_OVER)
            syncBoardState()
            clockJob?.cancel()
        }

        if (match.status == "finished" || engine.status.isGameOver) {
            _uiState.update { it.copy(pendingPromotion = null) }
            dispatchRewardIfEligible(match.winnerUid)
        }
    }

    private fun rebuildEngineFromCloud(match: CloudChessMatch) {
        engine.reset()
        var validReplay = true
        for (alg in match.movesAlg) {
            if (alg.length < 4) {
                validReplay = false
                break
            }
            val from = Square.fromAlgebraic(alg.substring(0, 2))
            val to = Square.fromAlgebraic(alg.substring(2, 4))
            val promo = alg.getOrNull(4)?.let { ch ->
                PieceType.entries.firstOrNull { it.symbol == ch.uppercaseChar() }
            }
            if (from == null || to == null || engine.makeMove(from, to, promo) == null) {
                validReplay = false
                break
            }
        }
        if (!validReplay && match.fen.isNotBlank()) {
            engine.loadFen(match.fen)
        }
    }

    fun resumeSavedMatch() {
        val saved = repository.loadSavedMatch() ?: run {
            startNewMatch(GameMode.LOCAL_TWO_PLAYER)
            return
        }
        cancelAiTurn()
        clockJob?.cancel()
        rewardDispatchedForMatch = false
        engine.reset()
        saved.moves.forEach { mv ->
            val from = Square.fromAlgebraic(mv.fromAlg)
            val to = Square.fromAlgebraic(mv.toAlg)
            val promo = mv.promoSymbol?.let { sym ->
                PieceType.entries.firstOrNull { it.symbol.toString() == sym }
            }
            if (from != null && to != null) {
                engine.makeMove(from, to, promo)
            }
        }
        _uiState.update {
            val isAi = saved.mode == GameMode.PLAY_VS_AI
            it.copy(
                screen = AppScreen.GAME_ARENA,
                gameMode = saved.mode,
                timeControl = saved.timeControl,
                aiDifficulty = saved.aiDifficulty,
                humanArmy = saved.humanArmy,
                isAiThinking = false,
                selectedSquare = null,
                legalTargets = emptySet(),
                flipped = saved.humanArmy == ArmyColor.ROYAL_SILVER,
                pendingPromotion = null,
                showRestartConfirm = false,
                showResignConfirm = false,
                activeHubFeature = null,
                cloudMatchId = null,
                cloudTournamentId = null,
                cloudGoldUid = null,
                cloudSilverUid = null,
                cloudLocalUid = null,
                goldPlayerLabel = if (isAi && saved.humanArmy != ArmyColor.ROYAL_GOLD) "AI (${it.strings.aiDifficultyName(saved.aiDifficulty)})" else null,
                silverPlayerLabel = if (isAi && saved.humanArmy != ArmyColor.ROYAL_SILVER) "AI (${it.strings.aiDifficultyName(saved.aiDifficulty)})" else null,
                goldRemainingMillis = saved.goldRemainingMillis,
                silverRemainingMillis = saved.silverRemainingMillis,
                lastEarnedBannerCoins = null,
                cameraResetTrigger = it.cameraResetTrigger + 1
            )
        }
        syncBoardState()
        startClockLoopIfNeeded()
        triggerAiMoveIfNeeded()
    }

    fun returnToMainMenu() {
        cancelAiTurn()
        clockJob?.cancel()
        val state = _uiState.value
        if (state.gameMode == GameMode.LOCAL_TWO_PLAYER ||
            state.gameMode == GameMode.PRACTICE ||
            state.gameMode == GameMode.PLAY_VS_AI
        ) {
            persistCurrentMatch()
        }
        _uiState.update {
            it.copy(
                screen = AppScreen.MAIN_MENU,
                isAiThinking = false,
                selectedSquare = null,
                legalTargets = emptySet(),
                pendingPromotion = null,
                showRestartConfirm = false,
                showResignConfirm = false,
                cloudMatchId = null,
                hasSavedMatch = repository.loadSavedMatch() != null
            )
        }
    }

    fun onSquareTapped(square: Square) {
        val state = _uiState.value
        if (state.status.isGameOver || state.pendingPromotion != null) return

        if (state.isAiThinking) {
            showTurnHint(state.strings.aiThinking)
            return
        }

        val pieceAtTap = engine.pieceAt(square)

        // Restrict turn control in AI & Multiplayer matches
        if ((state.gameMode == GameMode.PLAY_VS_AI || state.isCloudMultiplayer) && engine.turn != state.humanArmy) {
            if (pieceAtTap != null) {
                val hint = if (engine.moveHistory.isEmpty() && engine.turn == ArmyColor.ROYAL_GOLD) {
                    state.strings.goldMovesFirstHint
                } else {
                    String.format(state.strings.turnWaitHintFormat, state.strings.armyName(engine.turn))
                }
                showTurnHint(hint)
            }
            return
        }

        val selected = state.selectedSquare

        if (selected != null && square in state.legalTargets) {
            if (engine.isRequiresPromotion(selected, square)) {
                _uiState.update {
                    it.copy(pendingPromotion = PendingPromotion(selected, square, engine.turn), turnHint = null)
                }
                return
            }
            executeMove(selected, square, null)
            return
        }

        if (pieceAtTap != null && pieceAtTap.army == engine.turn) {
            turnHintJob?.cancel()
            if (selected == square) {
                _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet(), turnHint = null) }
            } else {
                val targets = engine.getLegalMovesFrom(square).map { it.to }.toSet()
                soundManager.play(SoundCue.SELECT)
                _uiState.update { it.copy(selectedSquare = square, legalTargets = targets, turnHint = null) }
            }
        } else {
            if (pieceAtTap != null && pieceAtTap.army != engine.turn) {
                val hint = if (engine.moveHistory.isEmpty() && engine.turn == ArmyColor.ROYAL_GOLD) {
                    state.strings.goldMovesFirstHint
                } else {
                    String.format(state.strings.turnWaitHintFormat, state.strings.armyName(engine.turn))
                }
                showTurnHint(hint)
            }
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet()) }
        }
    }

    private fun showTurnHint(message: String) {
        turnHintJob?.cancel()
        _uiState.update { it.copy(turnHint = message) }
        turnHintJob = viewModelScope.launch {
            delay(2200L)
            _uiState.update { current ->
                if (current.turnHint == message) current.copy(turnHint = null) else current
            }
        }
    }

    fun confirmPromotion(pieceType: PieceType) {
        val pending = _uiState.value.pendingPromotion ?: return
        _uiState.update { it.copy(pendingPromotion = null) }
        executeMove(pending.from, pending.to, pieceType)
    }

    fun cancelPromotion() {
        _uiState.update { it.copy(pendingPromotion = null, selectedSquare = null, legalTargets = emptySet()) }
    }

    private fun executeMove(from: Square, to: Square, promotion: PieceType?) {
        val mover = engine.turn
        val move = engine.makeMove(from, to, promotion) ?: return

        val tc = _uiState.value.timeControl
        if (tc.minutes > 0 && tc.incrementSeconds > 0 && _uiState.value.gameMode != GameMode.PRACTICE) {
            val incMs = tc.incrementSeconds * 1000L
            _uiState.update {
                if (mover == ArmyColor.ROYAL_GOLD) it.copy(goldRemainingMillis = it.goldRemainingMillis + incMs)
                else it.copy(silverRemainingMillis = it.silverRemainingMillis + incMs)
            }
        }

        when {
            engine.status.isGameOver -> soundManager.play(SoundCue.GAME_OVER)
            engine.status == GameStatus.CHECK -> soundManager.play(SoundCue.CHECK)
            move.isCastlingKingSide || move.isCastlingQueenSide -> soundManager.play(SoundCue.CASTLE)
            move.capturedPiece != null -> soundManager.play(SoundCue.CAPTURE)
            else -> soundManager.play(SoundCue.MOVE)
        }

        val stateBeforeSync = _uiState.value
        val shouldAutoFlip = stateBeforeSync.gameMode == GameMode.LOCAL_TWO_PLAYER &&
            stateBeforeSync.preferences.autoFlipTwoPlayer &&
            !engine.status.isGameOver

        _uiState.update {
            it.copy(
                selectedSquare = null,
                legalTargets = emptySet(),
                flipped = if (shouldAutoFlip) engine.turn == ArmyColor.ROYAL_SILVER else it.flipped
            )
        }
        syncBoardState()

        val updated = _uiState.value
        if (updated.isCloudMultiplayer && updated.cloudMatchId != null) {
            val algMove = "${from.toAlgebraic()}${to.toAlgebraic()}${promotion?.symbol ?: ""}"
            val movesAlgList = engine.moveHistory.map { mv ->
                "${mv.from.toAlgebraic()}${mv.to.toAlgebraic()}${mv.promotion?.symbol ?: ""}"
            }
            val (cloudStatus, outcome, winnerUid) = mapStatusToCloud(engine.status, updated)
            _uiState.update {
                it.copy(
                    pendingCloudMove = CloudMoveSubmission(
                        eventId = ++eventSeq,
                        matchId = updated.cloudMatchId,
                        fen = engine.toFen(),
                        lastMoveAlg = algMove,
                        movesAlg = movesAlgList,
                        nextTurn = engine.turn,
                        status = cloudStatus,
                        outcome = outcome,
                        winnerUid = winnerUid,
                        goldRemainingMillis = updated.goldRemainingMillis,
                        silverRemainingMillis = updated.silverRemainingMillis
                    )
                )
            }
            if (engine.status.isGameOver) {
                clockJob?.cancel()
                dispatchRewardIfEligible(winnerUid)
            }
        } else {
            persistCurrentMatch()
            if (engine.status.isGameOver) {
                clockJob?.cancel()
                if (updated.gameMode == GameMode.PLAY_VS_AI) {
                    dispatchAiMatchReward(engine.status, updated.humanArmy, updated.aiDifficulty)
                }
            } else {
                triggerAiMoveIfNeeded()
            }
        }
    }

    private fun triggerAiMoveIfNeeded() {
        val state = _uiState.value
        if (state.gameMode != GameMode.PLAY_VS_AI) return
        if (engine.status.isGameOver || engine.turn == state.humanArmy) return

        val snap = engine.snapshot()
        val difficulty = state.aiDifficulty
        aiJob?.cancel()
        val seq = ++aiSeq
        aiJob = viewModelScope.launch {
            _uiState.update { it.copy(isAiThinking = true) }
            val chosenMove = try {
                withTimeoutOrNull(2200L) {
                    withContext(Dispatchers.Default) {
                        delay(120L)
                        ChessAiEngine.chooseBestMove(snap, difficulty)
                    }
                } ?: withContext(Dispatchers.Default) {
                    ChessAiEngine.chooseBestMove(snap, AiDifficulty.APPRENTICE)
                }
            } finally {
                if (aiSeq == seq) {
                    _uiState.update { it.copy(isAiThinking = false) }
                }
            }
            if (aiSeq == seq &&
                chosenMove != null &&
                _uiState.value.gameMode == GameMode.PLAY_VS_AI &&
                !engine.status.isGameOver &&
                engine.turn != _uiState.value.humanArmy
            ) {
                executeMove(chosenMove.from, chosenMove.to, chosenMove.promotion)
            }
        }
    }

    private fun mapStatusToCloud(status: GameStatus, state: LionoraUiState): Triple<String, String, String?> {
        return when (status) {
            GameStatus.ONGOING, GameStatus.CHECK -> Triple("active", "none", null)
            GameStatus.CHECKMATE_GOLD_WINS -> Triple("finished", "checkmate_gold", state.cloudGoldUid)
            GameStatus.CHECKMATE_SILVER_WINS -> Triple("finished", "checkmate_silver", state.cloudSilverUid)
            GameStatus.TIMEOUT_GOLD_WINS -> Triple("finished", "timeout_gold", state.cloudGoldUid)
            GameStatus.TIMEOUT_SILVER_WINS -> Triple("finished", "timeout_silver", state.cloudSilverUid)
            GameStatus.STALEMATE -> Triple("finished", "stalemate", null)
            GameStatus.DRAW_INSUFFICIENT_MATERIAL,
            GameStatus.DRAW_FIFTY_MOVE_RULE,
            GameStatus.DRAW_THREEFOLD_REPETITION -> Triple("finished", "draw", null)
        }
    }

    private fun dispatchAiMatchReward(status: GameStatus, humanArmy: ArmyColor, diff: AiDifficulty) {
        if (rewardDispatchedForMatch) return
        rewardDispatchedForMatch = true
        val won = (humanArmy == ArmyColor.ROYAL_GOLD &&
            (status == GameStatus.CHECKMATE_GOLD_WINS || status == GameStatus.TIMEOUT_GOLD_WINS)) ||
            (humanArmy == ArmyColor.ROYAL_SILVER &&
                (status == GameStatus.CHECKMATE_SILVER_WINS || status == GameStatus.TIMEOUT_SILVER_WINS))
        val draw = status == GameStatus.STALEMATE ||
            status == GameStatus.DRAW_INSUFFICIENT_MATERIAL ||
            status == GameStatus.DRAW_FIFTY_MOVE_RULE ||
            status == GameStatus.DRAW_THREEFOLD_REPETITION

        val coins = when {
            won -> diff.coinWinReward
            draw -> diff.coinDrawReward
            else -> 10
        }
        val gems = if (won && diff == AiDifficulty.GRANDMASTER) 3 else if (won) 1 else 0
        val ratingDelta = if (won) 14 else if (draw) 2 else -8

        _uiState.update {
            it.copy(
                lastEarnedBannerCoins = coins,
                pendingMatchReward = MatchRewardEvent(
                    eventId = ++eventSeq,
                    won = won,
                    draw = draw,
                    coinBonus = coins,
                    gemBonus = gems,
                    ratingDelta = ratingDelta
                )
            )
        }
    }

    private fun dispatchRewardIfEligible(winnerUid: String?) {
        if (rewardDispatchedForMatch) return
        val state = _uiState.value
        val localUid = state.cloudLocalUid ?: return
        rewardDispatchedForMatch = true

        val won = winnerUid != null && winnerUid == localUid
        val draw = winnerUid == null
        val coins = when {
            won && state.gameMode == GameMode.TOURNAMENT -> 160
            won -> 110
            draw -> 40
            else -> 15
        }
        val gems = if (won && state.gameMode == GameMode.TOURNAMENT) 5 else if (won) 2 else 0
        val ratingDelta = if (won) 20 else if (draw) 3 else -14

        _uiState.update {
            it.copy(
                lastEarnedBannerCoins = coins,
                pendingMatchReward = MatchRewardEvent(
                    eventId = ++eventSeq,
                    won = won,
                    draw = draw,
                    coinBonus = coins,
                    gemBonus = gems,
                    ratingDelta = ratingDelta,
                    tournamentId = state.cloudTournamentId,
                    goldUid = state.cloudGoldUid,
                    silverUid = state.cloudSilverUid,
                    winnerUid = winnerUid
                )
            )
        }
    }

    fun consumePendingCloudMove() {
        _uiState.update { it.copy(pendingCloudMove = null) }
    }

    fun consumePendingCloudFinish() {
        _uiState.update { it.copy(pendingCloudFinish = null) }
    }

    fun consumePendingMatchReward() {
        _uiState.update { it.copy(pendingMatchReward = null) }
    }

    fun undoMove() {
        if (_uiState.value.gameMode != GameMode.PRACTICE) return
        if (engine.undo()) {
            soundManager.play(SoundCue.SELECT)
            _uiState.update { it.copy(selectedSquare = null, legalTargets = emptySet(), pendingPromotion = null) }
            syncBoardState()
            persistCurrentMatch()
        }
    }

    fun toggleBoardFlip() {
        _uiState.update { it.copy(flipped = !it.flipped) }
    }

    fun reset3DCamera() {
        _uiState.update { it.copy(cameraResetTrigger = it.cameraResetTrigger + 1) }
    }

    fun toggleViewMode() {
        val current = _uiState.value.preferences.viewMode
        val next = if (current == BoardViewMode.VIEW_3D) BoardViewMode.VIEW_2D else BoardViewMode.VIEW_3D
        updatePreferences(_uiState.value.preferences.copy(viewMode = next))
    }

    fun setViewMode(mode: BoardViewMode) {
        updatePreferences(_uiState.value.preferences.copy(viewMode = mode))
    }

    fun applyEquippedTheme(theme: RoyalShopTheme) {
        val nextPrefs = _uiState.value.preferences.copy(equippedThemeId = theme.id)
        repository.savePreferences(nextPrefs)
        _uiState.update {
            it.copy(
                preferences = nextPrefs,
                equippedTheme = theme
            )
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.preferences.soundEnabled
        soundManager.isEnabled = next
        updatePreferences(_uiState.value.preferences.copy(soundEnabled = next))
    }

    fun setLanguage(language: AppLanguage) {
        val nextPrefs = _uiState.value.preferences.copy(language = language)
        repository.savePreferences(nextPrefs)
        _uiState.update {
            it.copy(
                preferences = nextPrefs,
                strings = LanguageManager.stringsFor(language)
            )
        }
    }

    fun setAutoFlipTwoPlayer(enabled: Boolean) {
        updatePreferences(_uiState.value.preferences.copy(autoFlipTwoPlayer = enabled))
    }

    fun setReducedEffects(enabled: Boolean) {
        updatePreferences(_uiState.value.preferences.copy(reducedEffects = enabled))
    }

    fun setTimeControl(option: TimeControlOption) {
        updatePreferences(_uiState.value.preferences.copy(timeControl = option))
    }

    private fun updatePreferences(newPrefs: UserPreferences) {
        repository.savePreferences(newPrefs)
        _uiState.update { it.copy(preferences = newPrefs) }
    }

    fun requestRestartConfirmation() {
        if (_uiState.value.isCloudMultiplayer) {
            _uiState.update { it.copy(showResignConfirm = true) }
        } else {
            _uiState.update { it.copy(showRestartConfirm = true) }
        }
    }

    fun dismissRestartConfirmation() {
        _uiState.update { it.copy(showRestartConfirm = false, showResignConfirm = false) }
    }

    fun confirmRestart() {
        val state = _uiState.value
        if (state.gameMode == GameMode.PLAY_VS_AI) {
            startAiMatch(state.aiDifficulty, state.humanArmy, state.timeControl)
        } else if (!state.isCloudMultiplayer) {
            startNewMatch(state.gameMode)
        }
    }

    fun confirmResign() {
        val state = _uiState.value
        _uiState.update { it.copy(showResignConfirm = false) }
        if (!state.isCloudMultiplayer || state.cloudMatchId == null) {
            returnToMainMenu()
            return
        }
        if (engine.status.isGameOver) return

        val loserArmy = state.humanArmy
        engine.markTimeout(loserArmy)
        soundManager.play(SoundCue.GAME_OVER)
        syncBoardState()
        clockJob?.cancel()

        val outcome = if (loserArmy == ArmyColor.ROYAL_GOLD) "resign_gold" else "resign_silver"
        val winnerUid = if (loserArmy == ArmyColor.ROYAL_GOLD) state.cloudSilverUid else state.cloudGoldUid
        _uiState.update {
            it.copy(
                pendingCloudFinish = CloudFinishEvent(
                    eventId = ++eventSeq,
                    matchId = state.cloudMatchId,
                    outcome = outcome,
                    winnerUid = winnerUid,
                    goldRemainingMillis = state.goldRemainingMillis,
                    silverRemainingMillis = state.silverRemainingMillis
                )
            )
        }
        dispatchRewardIfEligible(winnerUid)
    }

    fun openSettings() = _uiState.update { it.copy(showSettingsDialog = true) }
    fun closeSettings() = _uiState.update { it.copy(showSettingsDialog = false) }

    fun openRoster() = _uiState.update { it.copy(showRosterDialog = true) }
    fun closeRoster() = _uiState.update { it.copy(showRosterDialog = false) }

    fun openMoveHistory() = _uiState.update { it.copy(showMoveHistorySheet = true) }
    fun closeMoveHistory() = _uiState.update { it.copy(showMoveHistorySheet = false) }

    fun openFeatureHub(feature: FeatureHubKey) = _uiState.update { it.copy(activeHubFeature = feature) }
    fun closeFeatureHub() = _uiState.update { it.copy(activeHubFeature = null) }

    private fun syncBoardState() {
        val checkSquare = if (engine.status == GameStatus.CHECK ||
            engine.status == GameStatus.CHECKMATE_GOLD_WINS ||
            engine.status == GameStatus.CHECKMATE_SILVER_WINS
        ) {
            engine.findKingSquare(engine.turn)
        } else null

        _uiState.update {
            it.copy(
                board = engine.getBoard(),
                turn = engine.turn,
                status = engine.status,
                lastMove = engine.moveHistory.lastOrNull(),
                inCheckKingSquare = checkSquare,
                moveHistory = engine.moveHistory,
                capturedByGold = engine.capturedByGold,
                capturedBySilver = engine.capturedBySilver,
                canUndo = engine.canUndo
            )
        }
    }

    private fun persistCurrentMatch() {
        val state = _uiState.value
        if (state.isCloudMultiplayer) return
        if (state.status.isGameOver || engine.moveHistory.isEmpty()) {
            if (state.status.isGameOver) {
                repository.saveMatch(null)
                _uiState.update { it.copy(hasSavedMatch = false) }
            }
            return
        }
        val savedMoves = engine.moveHistory.map { mv ->
            SavedMove(
                fromAlg = mv.from.toAlgebraic(),
                toAlg = mv.to.toAlgebraic(),
                promoSymbol = mv.promotion?.symbol?.toString()
            )
        }
        repository.saveMatch(
            SavedMatchData(
                mode = state.gameMode,
                timeControl = state.timeControl,
                moves = savedMoves,
                goldRemainingMillis = state.goldRemainingMillis,
                silverRemainingMillis = state.silverRemainingMillis,
                humanArmy = state.humanArmy,
                aiDifficulty = state.aiDifficulty
            )
        )
        _uiState.update { it.copy(hasSavedMatch = true) }
    }

    private fun startClockLoopIfNeeded() {
        clockJob?.cancel()
        val state = _uiState.value
        if (state.timeControl == TimeControlOption.UNLIMITED || state.gameMode == GameMode.PRACTICE) return

        clockJob = viewModelScope.launch {
            var lastTick = System.currentTimeMillis()
            while (true) {
                delay(200L)
                val now = System.currentTimeMillis()
                val elapsed = now - lastTick
                lastTick = now

                val current = _uiState.value
                if (current.screen != AppScreen.GAME_ARENA ||
                    current.status.isGameOver ||
                    current.showSettingsDialog ||
                    current.showRestartConfirm ||
                    current.showResignConfirm ||
                    current.pendingPromotion != null
                ) {
                    continue
                }

                if (current.moveHistory.isEmpty()) continue

                if (current.turn == ArmyColor.ROYAL_GOLD) {
                    val nextMs = (current.goldRemainingMillis - elapsed).coerceAtLeast(0L)
                    if (nextMs == 0L) {
                        engine.markTimeout(ArmyColor.ROYAL_GOLD)
                        soundManager.play(SoundCue.GAME_OVER)
                        _uiState.update { it.copy(goldRemainingMillis = 0L) }
                        syncBoardState()
                        if (current.isCloudMultiplayer && current.cloudMatchId != null) {
                            _uiState.update {
                                it.copy(
                                    pendingCloudFinish = CloudFinishEvent(
                                        eventId = ++eventSeq,
                                        matchId = current.cloudMatchId,
                                        outcome = "timeout_gold",
                                        winnerUid = current.cloudSilverUid,
                                        goldRemainingMillis = 0L,
                                        silverRemainingMillis = current.silverRemainingMillis
                                    )
                                )
                            }
                            dispatchRewardIfEligible(current.cloudSilverUid)
                        } else {
                            persistCurrentMatch()
                            if (current.gameMode == GameMode.PLAY_VS_AI) {
                                dispatchAiMatchReward(engine.status, current.humanArmy, current.aiDifficulty)
                            }
                        }
                        break
                    } else {
                        _uiState.update { it.copy(goldRemainingMillis = nextMs) }
                    }
                } else {
                    val nextMs = (current.silverRemainingMillis - elapsed).coerceAtLeast(0L)
                    if (nextMs == 0L) {
                        engine.markTimeout(ArmyColor.ROYAL_SILVER)
                        soundManager.play(SoundCue.GAME_OVER)
                        _uiState.update { it.copy(silverRemainingMillis = 0L) }
                        syncBoardState()
                        if (current.isCloudMultiplayer && current.cloudMatchId != null) {
                            _uiState.update {
                                it.copy(
                                    pendingCloudFinish = CloudFinishEvent(
                                        eventId = ++eventSeq,
                                        matchId = current.cloudMatchId,
                                        outcome = "timeout_silver",
                                        winnerUid = current.cloudGoldUid,
                                        goldRemainingMillis = current.goldRemainingMillis,
                                        silverRemainingMillis = 0L
                                    )
                                )
                            }
                            dispatchRewardIfEligible(current.cloudGoldUid)
                        } else {
                            persistCurrentMatch()
                            if (current.gameMode == GameMode.PLAY_VS_AI) {
                                dispatchAiMatchReward(engine.status, current.humanArmy, current.aiDifficulty)
                            }
                        }
                        break
                    } else {
                        _uiState.update { it.copy(silverRemainingMillis = nextMs) }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiJob?.cancel()
        clockJob?.cancel()
        turnHintJob?.cancel()
    }
}
