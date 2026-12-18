package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.lionora.controller.AppScreen
import com.example.lionora.controller.CloudActionState
import com.example.lionora.controller.CloudKingdomViewModel
import com.example.lionora.controller.CloudUiState
import com.example.lionora.controller.FeatureHubKey
import com.example.lionora.controller.GameController
import com.example.lionora.data.CloudChessMatch
import com.example.lionora.data.FirestoreKingdomRepository
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.data.UserProfile
import com.example.lionora.data.attemptAutoSignIn
import com.example.lionora.data.authStateFlow
import com.example.lionora.data.signOutFromKingdom
import com.example.lionora.i18n.AppLanguage
import com.example.lionora.ui.components.AuthGateDialog
import com.example.lionora.ui.components.ForestArmyRosterDialog
import com.example.lionora.ui.components.FriendsRoomDialog
import com.example.lionora.ui.components.MoveHistorySheetDialog
import com.example.lionora.ui.components.OnlineMatchmakingDialog
import com.example.lionora.ui.components.PlayVsAiSetupDialog
import com.example.lionora.ui.components.PromotionPickerDialog
import com.example.lionora.ui.components.ResignConfirmationDialog
import com.example.lionora.ui.components.RestartConfirmationDialog
import com.example.lionora.ui.components.RoyalShopDialog
import com.example.lionora.ui.components.SettingsDialog
import com.example.lionora.ui.components.TournamentsDialog
import com.example.lionora.ui.screens.GameArenaScreen
import com.example.lionora.ui.screens.MainMenuScreen
import com.example.ui.theme.LionoraTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.emptyFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LionoraApp()
        }
    }
}

@Composable
fun LionoraApp(controller: GameController = viewModel()) {
    val state by controller.uiState.collectAsStateWithLifecycle()
    val language = state.preferences.language
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firebaseReady = remember(context) {
        FirebaseApp.getApps(context).isNotEmpty() ||
            runCatching { FirebaseApp.initializeApp(context) != null }.getOrDefault(false)
    }

    val currentUser: FirebaseUser? by remember(firebaseReady) {
        if (firebaseReady) {
            Firebase.auth.authStateFlow()
        } else {
            emptyFlow()
        }
    }.collectAsStateWithLifecycle(
        initialValue = if (firebaseReady) Firebase.auth.currentUser else null
    )

    LaunchedEffect(firebaseReady) {
        if (firebaseReady) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    if (currentUser != null) {
        val user = currentUser!!
        key(user.uid) {
            val app = context.applicationContext as Application
            val cloudVm: CloudKingdomViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                        CloudKingdomViewModel(
                            repository = FirestoreKingdomRepository(db),
                            currentUserId = user.uid
                        )
                    }
                }
            )

            LaunchedEffect(user.uid) {
                cloudVm.syncSignedInProfile(user)
            }

            val profileState by cloudVm.profileState.collectAsStateWithLifecycle()
            val ticketState by cloudVm.ticketState.collectAsStateWithLifecycle()
            val myMatchesState by cloudVm.myMatchesState.collectAsStateWithLifecycle()
            val tournamentsState by cloudVm.tournamentsState.collectAsStateWithLifecycle()
            val observedMatch by cloudVm.observedMatch.collectAsStateWithLifecycle()
            val actionState by cloudVm.actionState.collectAsStateWithLifecycle()

            val profile = (profileState as? CloudUiState.Success)?.data
            var handledTicketMatchId by remember(user.uid) { mutableStateOf<String?>(null) }

            LaunchedEffect(profile?.equippedTheme) {
                val themeId = profile?.equippedTheme ?: return@LaunchedEffect
                val targetTheme = RoyalShopTheme.fromId(themeId)
                if (state.equippedTheme != targetTheme) {
                    controller.applyEquippedTheme(targetTheme)
                }
            }

            // Auto-enter online match when matchmaking ticket transitions to matched
            val matchedTicketId = (ticketState as? CloudUiState.Success)?.data
                ?.takeIf { it.status == "matched" && !it.matchedMatchId.isNullOrBlank() }
                ?.matchedMatchId

            LaunchedEffect(matchedTicketId) {
                when {
                    matchedTicketId == null -> handledTicketMatchId = null
                    matchedTicketId != handledTicketMatchId -> {
                        handledTicketMatchId = matchedTicketId
                        cloudVm.watchMatchAndEnter(matchedTicketId)
                    }
                }
            }

            // Enter match once loaded or joined from friend/tournament hub
            LaunchedEffect(actionState.joinedRoomMatch) {
                val match = actionState.joinedRoomMatch ?: return@LaunchedEffect
                controller.startCloudMatch(match, user.uid)
                cloudVm.consumeJoinedRoomMatch()
            }

            // Host waiting in room: enter arena as soon as friend joins and status becomes active
            LaunchedEffect(observedMatch?.id, observedMatch?.status, actionState.pendingRoomMatch?.id) {
                val pending = actionState.pendingRoomMatch
                val obs = observedMatch
                if (pending != null && obs != null && obs.id == pending.id && obs.status == "active") {
                    cloudVm.clearPendingRoom()
                    controller.startCloudMatch(obs, user.uid)
                }
            }

            // Live opponent move sync while inside Game Arena
            LaunchedEffect(observedMatch, state.cloudMatchId) {
                val obs = observedMatch ?: return@LaunchedEffect
                if (obs.id == state.cloudMatchId) {
                    controller.syncFromCloudMatch(obs)
                }
            }

            // Release match snapshot listener upon returning to Main Menu
            LaunchedEffect(state.screen) {
                if (state.screen != AppScreen.GAME_ARENA && actionState.pendingRoomMatch == null) {
                    cloudVm.stopWatchingMatch()
                }
            }

            // Forward local moves in cloud games to Firestore
            LaunchedEffect(state.pendingCloudMove) {
                val move = state.pendingCloudMove ?: return@LaunchedEffect
                cloudVm.submitCloudMove(
                    matchId = move.matchId,
                    fen = move.fen,
                    lastMoveAlg = move.lastMoveAlg,
                    movesAlg = move.movesAlg,
                    nextTurn = move.nextTurn,
                    status = move.status,
                    outcome = move.outcome,
                    winnerUid = move.winnerUid,
                    goldMs = move.goldRemainingMillis,
                    silverMs = move.silverRemainingMillis
                )
                controller.consumePendingCloudMove()
            }

            // Forward resign/timeout finishes to Firestore
            LaunchedEffect(state.pendingCloudFinish) {
                val finish = state.pendingCloudFinish ?: return@LaunchedEffect
                cloudVm.finishCloudMatch(
                    matchId = finish.matchId,
                    outcome = finish.outcome,
                    winnerUid = finish.winnerUid,
                    goldMs = finish.goldRemainingMillis,
                    silverMs = finish.silverRemainingMillis
                )
                controller.consumePendingCloudFinish()
            }

            // Forward earned match rewards & tournament standings updates
            LaunchedEffect(state.pendingMatchReward) {
                val reward = state.pendingMatchReward ?: return@LaunchedEffect
                cloudVm.awardMatchRewards(
                    won = reward.won,
                    draw = reward.draw,
                    coinBonus = reward.coinBonus,
                    gemBonus = reward.gemBonus,
                    ratingDelta = reward.ratingDelta
                )
                if (reward.tournamentId != null && reward.goldUid != null && reward.silverUid != null) {
                    val isDesignatedReporter = (reward.winnerUid != null && reward.winnerUid == user.uid) ||
                        (reward.winnerUid == null && reward.goldUid == user.uid)
                    if (isDesignatedReporter) {
                        cloudVm.recordTournamentMatchOutcome(
                            tournamentId = reward.tournamentId,
                            goldUid = reward.goldUid,
                            silverUid = reward.silverUid,
                            winnerUid = reward.winnerUid
                        )
                    }
                }
                controller.consumePendingMatchReward()
            }

            LionoraAppShell(
                controller = controller,
                state = state,
                language = language,
                signedInUser = user,
                signedInProfile = profile,
                cloudActionState = actionState,
                myMatchesState = myMatchesState,
                tournamentsState = tournamentsState,
                onSignOut = {
                    cloudVm.stopWatchingMatch()
                    signOutFromKingdom(credentialManager, scope) {
                        controller.closeFeatureHub()
                    }
                },
                onFindOpponent = cloudVm::findOnlineMatch,
                onCancelSearch = cloudVm::cancelOnlineSearch,
                onEnterCloudMatch = { match ->
                    cloudVm.watchMatch(match.id)
                    controller.startCloudMatch(match, user.uid)
                },
                onCreateFriendRoom = cloudVm::createFriendRoom,
                onJoinFriendRoom = cloudVm::joinFriendRoom,
                onCreateTournament = cloudVm::createTournament,
                onJoinTournament = cloudVm::joinTournament,
                onChallengeTournamentOpponent = cloudVm::startAndChallengeTournamentOpponent,
                onEquipTheme = { theme ->
                    cloudVm.equipTheme(theme, controller::applyEquippedTheme)
                },
                onPurchaseTheme = { theme, payWithGems ->
                    cloudVm.purchaseTheme(theme, payWithGems, controller::applyEquippedTheme)
                },
                onClearCloudMessages = cloudVm::clearMessages
            )
        }
    } else {
        LionoraAppShell(
            controller = controller,
            state = state,
            language = language,
            signedInUser = null,
            signedInProfile = null,
            cloudActionState = CloudActionState(),
            myMatchesState = CloudUiState.Loading,
            tournamentsState = CloudUiState.Loading,
            onSignOut = {},
            onFindOpponent = {},
            onCancelSearch = {},
            onEnterCloudMatch = {},
            onCreateFriendRoom = {},
            onJoinFriendRoom = {},
            onCreateTournament = { _, _, _, _ -> },
            onJoinTournament = {},
            onChallengeTournamentOpponent = { _, _ -> },
            onEquipTheme = { controller.applyEquippedTheme(it) },
            onPurchaseTheme = { _, _ -> },
            onClearCloudMessages = {}
        )
    }
}

@Composable
private fun LionoraAppShell(
    controller: GameController,
    state: com.example.lionora.controller.LionoraUiState,
    language: AppLanguage,
    signedInUser: FirebaseUser?,
    signedInProfile: UserProfile?,
    cloudActionState: CloudActionState,
    myMatchesState: CloudUiState<List<CloudChessMatch>>,
    tournamentsState: CloudUiState<List<com.example.lionora.data.KingdomTournament>>,
    onSignOut: () -> Unit,
    onFindOpponent: (com.example.lionora.engine.TimeControlOption) -> Unit,
    onCancelSearch: () -> Unit,
    onEnterCloudMatch: (CloudChessMatch) -> Unit,
    onCreateFriendRoom: (com.example.lionora.engine.TimeControlOption) -> Unit,
    onJoinFriendRoom: (String) -> Unit,
    onCreateTournament: (String, com.example.lionora.engine.TimeControlOption, Int, Int) -> Unit,
    onJoinTournament: (com.example.lionora.data.KingdomTournament) -> Unit,
    onChallengeTournamentOpponent: (com.example.lionora.data.KingdomTournament, Int) -> Unit,
    onEquipTheme: (RoyalShopTheme) -> Unit,
    onPurchaseTheme: (RoyalShopTheme, Boolean) -> Unit,
    onClearCloudMessages: () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides language.layoutDirection) {
        LionoraTheme(isArabic = language.isRtl) {
            Crossfade(targetState = state.screen, label = "screenTransition") { screen ->
                when (screen) {
                    AppScreen.MAIN_MENU -> MainMenuScreen(
                        state = state,
                        onStartMode = controller::startNewMatch,
                        onResumeSavedMatch = controller::resumeSavedMatch,
                        onOpenFeatureHub = { hub ->
                            onClearCloudMessages()
                            controller.openFeatureHub(hub)
                        },
                        onOpenSettings = controller::openSettings,
                        onOpenRoster = controller::openRoster,
                        onToggleSound = controller::toggleSound,
                        onCycleLanguage = {
                            val all = AppLanguage.entries
                            val next = all[(all.indexOf(language) + 1) % all.size]
                            controller.setLanguage(next)
                        },
                        signedInProfile = signedInProfile,
                        signedInName = signedInUser?.displayName
                    )

                    AppScreen.GAME_ARENA -> GameArenaScreen(
                        state = state,
                        onBackToMenu = controller::returnToMainMenu,
                        onSquareTapped = controller::onSquareTapped,
                        onUndo = controller::undoMove,
                        onRestartClick = controller::requestRestartConfirmation,
                        onPlayAgain = controller::confirmRestart,
                        onFlipBoard = controller::toggleBoardFlip,
                        onResetCamera = controller::reset3DCamera,
                        onToggleViewMode = controller::toggleViewMode,
                        onToggleSound = controller::toggleSound,
                        onOpenSettings = controller::openSettings,
                        onOpenMoveHistory = controller::openMoveHistory
                    )
                }
            }

            // Global & Modal Dialogs
            state.pendingPromotion?.let { pending ->
                PromotionPickerDialog(
                    pending = pending,
                    strings = state.strings,
                    onSelect = controller::confirmPromotion,
                    onDismiss = controller::cancelPromotion
                )
            }

            if (state.showRestartConfirm) {
                RestartConfirmationDialog(
                    strings = state.strings,
                    onConfirm = controller::confirmRestart,
                    onDismiss = controller::dismissRestartConfirmation
                )
            }

            if (state.showResignConfirm) {
                ResignConfirmationDialog(
                    strings = state.strings,
                    onConfirm = controller::confirmResign,
                    onDismiss = controller::dismissRestartConfirmation
                )
            }

            state.activeHubFeature?.let { feature ->
                when (feature) {
                    FeatureHubKey.PLAY_VS_AI -> {
                        PlayVsAiSetupDialog(
                            strings = state.strings,
                            defaultTimeControl = state.preferences.timeControl,
                            onStartAiMatch = { diff, army, tc ->
                                controller.startAiMatch(diff, army, tc)
                            },
                            onDismiss = controller::closeFeatureHub
                        )
                    }

                    FeatureHubKey.PLAY_ONLINE -> {
                        if (signedInUser == null) {
                            AuthGateDialog(
                                title = state.strings.playOnline,
                                strings = state.strings,
                                signedInName = null,
                                profile = null,
                                onSignOut = null,
                                onDismiss = controller::closeFeatureHub
                            )
                        } else {
                            OnlineMatchmakingDialog(
                                strings = state.strings,
                                currentUid = signedInUser.uid,
                                actionState = cloudActionState,
                                matchesState = myMatchesState,
                                onFindOpponent = onFindOpponent,
                                onCancelSearch = onCancelSearch,
                                onEnterMatch = onEnterCloudMatch,
                                onDismiss = controller::closeFeatureHub
                            )
                        }
                    }

                    FeatureHubKey.FRIENDS -> {
                        if (signedInUser == null) {
                            AuthGateDialog(
                                title = state.strings.friends,
                                strings = state.strings,
                                signedInName = null,
                                profile = null,
                                onSignOut = null,
                                onDismiss = controller::closeFeatureHub
                            )
                        } else {
                            FriendsRoomDialog(
                                strings = state.strings,
                                actionState = cloudActionState,
                                defaultTimeControl = state.preferences.timeControl,
                                onCreateRoom = onCreateFriendRoom,
                                onJoinRoom = onJoinFriendRoom,
                                onEnterPendingRoom = onEnterCloudMatch,
                                onDismiss = controller::closeFeatureHub
                            )
                        }
                    }

                    FeatureHubKey.TOURNAMENTS -> {
                        if (signedInUser == null) {
                            AuthGateDialog(
                                title = state.strings.tournaments,
                                strings = state.strings,
                                signedInName = null,
                                profile = null,
                                onSignOut = null,
                                onDismiss = controller::closeFeatureHub
                            )
                        } else {
                            TournamentsDialog(
                                strings = state.strings,
                                currentUid = signedInUser.uid,
                                actionState = cloudActionState,
                                tournamentsState = tournamentsState,
                                onCreateTournament = onCreateTournament,
                                onJoinTournament = onJoinTournament,
                                onChallengeOpponent = onChallengeTournamentOpponent,
                                onDismiss = controller::closeFeatureHub
                            )
                        }
                    }

                    FeatureHubKey.SHOP -> {
                        if (signedInUser == null) {
                            AuthGateDialog(
                                title = state.strings.shop,
                                strings = state.strings,
                                signedInName = null,
                                profile = null,
                                onSignOut = null,
                                onDismiss = controller::closeFeatureHub
                            )
                        } else {
                            RoyalShopDialog(
                                strings = state.strings,
                                profile = signedInProfile,
                                equippedTheme = state.equippedTheme,
                                actionState = cloudActionState,
                                onEquipTheme = onEquipTheme,
                                onPurchaseTheme = onPurchaseTheme,
                                onDismiss = controller::closeFeatureHub
                            )
                        }
                    }

                    FeatureHubKey.ACCOUNT -> {
                        AuthGateDialog(
                            title = state.strings.appName,
                            strings = state.strings,
                            signedInName = signedInUser?.displayName,
                            profile = signedInProfile,
                            onSignOut = if (signedInUser != null) onSignOut else null,
                            onDismiss = controller::closeFeatureHub
                        )
                    }
                }
            }

            if (state.showSettingsDialog) {
                SettingsDialog(
                    preferences = state.preferences,
                    strings = state.strings,
                    onLanguageChange = controller::setLanguage,
                    onSoundToggle = controller::toggleSound,
                    onViewModeChange = controller::setViewMode,
                    onTimeControlChange = controller::setTimeControl,
                    onAutoFlipChange = controller::setAutoFlipTwoPlayer,
                    onReducedEffectsChange = controller::setReducedEffects,
                    onDismiss = controller::closeSettings
                )
            }

            if (state.showRosterDialog) {
                ForestArmyRosterDialog(
                    strings = state.strings,
                    onDismiss = controller::closeRoster
                )
            }

            if (state.showMoveHistorySheet) {
                MoveHistorySheetDialog(
                    moves = state.moveHistory,
                    strings = state.strings,
                    onDismiss = controller::closeMoveHistory
                )
            }
        }
    }
}
