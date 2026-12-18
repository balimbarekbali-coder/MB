package com.example.lionora.controller

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.lionora.data.CloudChessMatch
import com.example.lionora.data.FirestoreKingdomRepository
import com.example.lionora.data.KingdomTournament
import com.example.lionora.data.MatchmakingTicket
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.data.UserProfile
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.TimeControlOption
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>
    data class Success<T>(val data: T) : CloudUiState<T>
    data class Error(val message: String) : CloudUiState<Nothing>
}

data class CloudActionState(
    val isBusy: Boolean = false,
    val isSearchingOnline: Boolean = false,
    val pendingRoomMatch: CloudChessMatch? = null,
    val joinedRoomMatch: CloudChessMatch? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class CloudKingdomViewModel(
    private val repository: FirestoreKingdomRepository,
    val currentUserId: String
) : ViewModel() {

    private var activeMatchObserverJob: Job? = null

    val profileState: StateFlow<CloudUiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, CloudUiState<UserProfile?>> { CloudUiState.Success(it) }
        .catch { error -> emit(handleStreamError("observeUserProfile", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val ticketState: StateFlow<CloudUiState<MatchmakingTicket?>> = repository.observeMyTicket(currentUserId)
        .map<MatchmakingTicket?, CloudUiState<MatchmakingTicket?>> { CloudUiState.Success(it) }
        .catch { error -> emit(handleStreamError("observeMyTicket", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val myMatchesState: StateFlow<CloudUiState<List<CloudChessMatch>>> = repository.observeMyMatches(currentUserId)
        .map<List<CloudChessMatch>, CloudUiState<List<CloudChessMatch>>> { CloudUiState.Success(it) }
        .catch { error -> emit(handleStreamError("observeMyMatches", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    val tournamentsState: StateFlow<CloudUiState<List<KingdomTournament>>> = repository.observeActiveTournaments()
        .map<List<KingdomTournament>, CloudUiState<List<KingdomTournament>>> { CloudUiState.Success(it) }
        .catch { error -> emit(handleStreamError("observeTournaments", error)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = CloudUiState.Loading
        )

    private val _observedMatch = MutableStateFlow<CloudChessMatch?>(null)
    val observedMatch: StateFlow<CloudChessMatch?> = _observedMatch.asStateFlow()

    private val _actionState = MutableStateFlow(CloudActionState())
    val actionState: StateFlow<CloudActionState> = _actionState.asStateFlow()

    fun syncSignedInProfile(user: FirebaseUser) {
        viewModelScope.launch {
            repository.ensureUserProfile(user).onFailure { err ->
                _actionState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    fun clearMessages() {
        _actionState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun consumeJoinedRoomMatch() {
        _actionState.update { it.copy(joinedRoomMatch = null) }
    }

    fun findOnlineMatch(timeControl: TimeControlOption) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val name = profile?.displayName ?: "Royal Knight"
        val rating = profile?.rating ?: 1200L

        viewModelScope.launch {
            _actionState.update {
                it.copy(isBusy = true, isSearchingOnline = true, errorMessage = null, infoMessage = null)
            }
            val res = repository.enterMatchmakingQueue(currentUserId, name, rating, timeControl)
            res.onSuccess { immediateMatchId ->
                if (!immediateMatchId.isNullOrBlank()) {
                    _actionState.update {
                        it.copy(isBusy = false, isSearchingOnline = false)
                    }
                    watchMatchAndEnter(immediateMatchId)
                } else {
                    _actionState.update { it.copy(isBusy = false, isSearchingOnline = true) }
                }
            }.onFailure { err ->
                _actionState.update {
                    it.copy(
                        isBusy = false,
                        isSearchingOnline = false,
                        errorMessage = err.localizedMessage ?: "Matchmaking failed"
                    )
                }
            }
        }
    }

    fun cancelOnlineSearch() {
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true) }
            repository.cancelMatchmaking(currentUserId)
            _actionState.update { it.copy(isBusy = false, isSearchingOnline = false) }
        }
    }

    fun createFriendRoom(timeControl: TimeControlOption) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val name = profile?.displayName ?: "Royal Host"

        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createFriendRoom(currentUserId, name, timeControl)
                .onSuccess { room ->
                    _actionState.update {
                        it.copy(isBusy = false, pendingRoomMatch = room)
                    }
                    watchMatch(room.id)
                }
                .onFailure { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Could not create room")
                    }
                }
        }
    }

    fun joinFriendRoom(code: String) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val name = profile?.displayName ?: "Royal Challenger"

        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.joinFriendRoomByCode(currentUserId, name, code)
                .onSuccess { match ->
                    _actionState.update {
                        it.copy(isBusy = false, pendingRoomMatch = null, joinedRoomMatch = match)
                    }
                    watchMatch(match.id)
                }
                .onFailure { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Room not found")
                    }
                }
        }
    }

    fun clearPendingRoom() {
        _actionState.update { it.copy(pendingRoomMatch = null) }
    }

    fun watchMatchAndEnter(matchId: String) {
        watchMatch(matchId)
        viewModelScope.launch {
            try {
                val snapMatch = repository.observeMatch(matchId)
                    .catch { error ->
                        val err = unwrapFirestoreError(error)
                        if (err != null) _actionState.update { it.copy(errorMessage = err.localizedMessage) }
                    }
                    .firstOrNull { it != null }
                if (snapMatch != null) {
                    _observedMatch.value = snapMatch
                    _actionState.update {
                        it.copy(joinedRoomMatch = snapMatch, isSearchingOnline = false, pendingRoomMatch = null)
                    }
                    repository.cancelMatchmaking(currentUserId)
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun watchMatch(matchId: String) {
        activeMatchObserverJob?.cancel()
        activeMatchObserverJob = viewModelScope.launch {
            repository.observeMatch(matchId)
                .catch { error ->
                    val firestoreError = unwrapFirestoreError(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "observeMatch error", root)
                    _actionState.update { it.copy(errorMessage = root.localizedMessage) }
                }
                .collect { match ->
                    _observedMatch.value = match
                }
        }
    }

    fun stopWatchingMatch() {
        activeMatchObserverJob?.cancel()
        activeMatchObserverJob = null
        _observedMatch.value = null
    }

    fun submitCloudMove(
        matchId: String,
        fen: String,
        lastMoveAlg: String,
        movesAlg: List<String>,
        nextTurn: ArmyColor,
        status: String,
        outcome: String,
        winnerUid: String?,
        goldMs: Long,
        silverMs: Long
    ) {
        viewModelScope.launch {
            repository.submitMatchMove(
                matchId = matchId,
                fen = fen,
                lastMoveAlg = lastMoveAlg,
                movesAlg = movesAlg,
                nextTurn = nextTurn,
                status = status,
                outcome = outcome,
                winnerUid = winnerUid,
                goldRemainingMillis = goldMs,
                silverRemainingMillis = silverMs
            ).onFailure { err ->
                _actionState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    fun finishCloudMatch(
        matchId: String,
        outcome: String,
        winnerUid: String?,
        goldMs: Long,
        silverMs: Long
    ) {
        viewModelScope.launch {
            repository.finishMatchByResignOrTimeout(
                matchId = matchId,
                outcome = outcome,
                winnerUid = winnerUid,
                goldRemainingMillis = goldMs,
                silverRemainingMillis = silverMs
            ).onFailure { err ->
                _actionState.update { it.copy(errorMessage = err.localizedMessage) }
            }
        }
    }

    fun createTournament(
        title: String,
        timeControl: TimeControlOption,
        maxPlayers: Int,
        entryFeeCoins: Int
    ) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val name = profile?.displayName ?: "Royal Host"

        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.createTournament(currentUserId, name, title, timeControl, maxPlayers, entryFeeCoins)
                .onSuccess {
                    _actionState.update { it.copy(isBusy = false, infoMessage = title) }
                }
                .onFailure { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Tournament creation failed")
                    }
                }
        }
    }

    fun joinTournament(tournament: KingdomTournament) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val name = profile?.displayName ?: "Royal Knight"

        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.joinTournament(currentUserId, name, tournament)
                .onSuccess {
                    _actionState.update { it.copy(isBusy = false, infoMessage = tournament.title) }
                }
                .onFailure { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Could not join tournament")
                    }
                }
        }
    }

    fun startAndChallengeTournamentOpponent(tournament: KingdomTournament, opponentIndex: Int) {
        val profile = (profileState.value as? CloudUiState.Success)?.data
        val myName = profile?.displayName ?: "Royal Knight"
        val oppUid = tournament.participantUids.getOrNull(opponentIndex) ?: return
        val oppName = tournament.participantNames.getOrElse(opponentIndex) { "Challenger" }

        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            if (tournament.status == "open") {
                repository.startTournamentCup(tournament)
            }
            repository.createTournamentMatch(currentUserId, myName, tournament, oppUid, oppName)
                .onSuccess { match ->
                    _actionState.update { it.copy(isBusy = false, joinedRoomMatch = match) }
                    watchMatch(match.id)
                }
                .onFailure { err ->
                    _actionState.update {
                        it.copy(isBusy = false, errorMessage = err.localizedMessage ?: "Could not launch tournament match")
                    }
                }
        }
    }

    fun recordTournamentMatchOutcome(
        tournamentId: String,
        goldUid: String,
        silverUid: String,
        winnerUid: String?
    ) {
        viewModelScope.launch {
            repository.recordTournamentMatchResult(tournamentId, goldUid, silverUid, winnerUid)
        }
    }

    fun equipTheme(theme: RoyalShopTheme, onApplied: (RoyalShopTheme) -> Unit) {
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.equipTheme(currentUserId, theme)
                .onSuccess {
                    onApplied(theme)
                    _actionState.update { it.copy(isBusy = false) }
                }
                .onFailure { err ->
                    _actionState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage) }
                }
        }
    }

    fun purchaseTheme(theme: RoyalShopTheme, payWithGems: Boolean, onApplied: (RoyalShopTheme) -> Unit) {
        val profile = (profileState.value as? CloudUiState.Success)?.data ?: return
        viewModelScope.launch {
            _actionState.update { it.copy(isBusy = true, errorMessage = null) }
            repository.purchaseAndEquipTheme(currentUserId, theme, profile, payWithGems)
                .onSuccess {
                    onApplied(theme)
                    _actionState.update { it.copy(isBusy = false) }
                }
                .onFailure { err ->
                    _actionState.update { it.copy(isBusy = false, errorMessage = err.localizedMessage) }
                }
        }
    }

    fun awardMatchRewards(
        won: Boolean,
        draw: Boolean,
        coinBonus: Int,
        gemBonus: Int,
        ratingDelta: Int
    ) {
        val profile = (profileState.value as? CloudUiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.recordMatchOutcomeReward(
                uid = currentUserId,
                profile = profile,
                won = won,
                draw = draw,
                coinBonus = coinBonus,
                gemBonus = gemBonus,
                ratingDelta = ratingDelta
            )
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun handleStreamError(source: String, error: Throwable): CloudUiState.Error {
        val firestoreError = unwrapFirestoreError(error)
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error in $source", rootError)
        return CloudUiState.Error(rootError.localizedMessage ?: "Cloud sync unavailable")
    }

    private companion object {
        const val TAG = "CloudKingdomVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
