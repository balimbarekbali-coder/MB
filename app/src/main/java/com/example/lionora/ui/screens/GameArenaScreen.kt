package com.example.lionora.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.lionora.controller.LionoraUiState
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.BoardViewMode
import com.example.lionora.engine.GameMode
import com.example.lionora.engine.GameStatus
import com.example.lionora.engine.Square
import com.example.lionora.ui.board.ChessBoard2D
import com.example.lionora.ui.board.ChessBoard3D
import com.example.lionora.ui.components.GameClockBanner
import com.example.lionora.ui.components.MoveHistoryInlineStrip
import com.example.lionora.ui.components.MoveHistoryPanel
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalRedBright
import com.example.ui.theme.Silver

@Composable
fun GameArenaScreen(
    state: LionoraUiState,
    onBackToMenu: () -> Unit,
    onSquareTapped: (Square) -> Unit,
    onUndo: () -> Unit,
    onRestartClick: () -> Unit,
    onPlayAgain: () -> Unit,
    onFlipBoard: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMoveHistory: () -> Unit
) {
    BackHandler(onBack = onBackToMenu)

    val strings = state.strings
    val goldMaterial = state.capturedByGold.sumOf { it.type.materialValue }
    val silverMaterial = state.capturedBySilver.sumOf { it.type.materialValue }
    val goldAdv = (goldMaterial - silverMaterial).coerceAtLeast(0)
    val silverAdv = (silverMaterial - goldMaterial).coerceAtLeast(0)

    val topArmy = if (state.flipped) ArmyColor.ROYAL_GOLD else ArmyColor.ROYAL_SILVER
    val bottomArmy = topArmy.opposite()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RoyalNavyDeep, RoyalNavy, RoyalNavyDeep)
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (!state.preferences.reducedEffects) {
            Image(
                painter = painterResource(id = R.drawable.img_capture2_kingdom),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.14f,
                modifier = Modifier.fillMaxSize()
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val isWideLayout = maxWidth >= 720.dp
            val isCompactHeight = maxHeight < 640.dp

            if (isWideLayout) {
                // Canonical Tablet / Landscape Split Layout
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1.3f).fillMaxHeight(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        ArenaTopBar(
                            state = state,
                            onBackToMenu = onBackToMenu,
                            onToggleViewMode = onToggleViewMode,
                            onToggleSound = onToggleSound,
                            onOpenSettings = onOpenSettings
                        )
                        GameClockBanner(
                            army = topArmy,
                            armyTitle = playerBannerTitle(state, topArmy),
                            isActiveTurn = !state.status.isGameOver && state.turn == topArmy,
                            remainingMillis = if (topArmy == ArmyColor.ROYAL_GOLD) state.goldRemainingMillis else state.silverRemainingMillis,
                            timeControl = state.timeControl,
                            capturedPieces = if (topArmy == ArmyColor.ROYAL_GOLD) state.capturedByGold else state.capturedBySilver,
                            materialAdvantage = if (topArmy == ArmyColor.ROYAL_GOLD) goldAdv else silverAdv
                        )
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            BoardStage(state = state, onSquareTapped = onSquareTapped)
                        }
                        GameClockBanner(
                            army = bottomArmy,
                            armyTitle = playerBannerTitle(state, bottomArmy),
                            isActiveTurn = !state.status.isGameOver && state.turn == bottomArmy,
                            remainingMillis = if (bottomArmy == ArmyColor.ROYAL_GOLD) state.goldRemainingMillis else state.silverRemainingMillis,
                            timeControl = state.timeControl,
                            capturedPieces = if (bottomArmy == ArmyColor.ROYAL_GOLD) state.capturedByGold else state.capturedBySilver,
                            materialAdvantage = if (bottomArmy == ArmyColor.ROYAL_GOLD) goldAdv else silverAdv
                        )
                    }

                    // Supporting Side Pane: Status, Controls, Move Chronicle
                    Column(
                        modifier = Modifier.weight(0.75f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatusBanner(state = state, onPlayAgain = onPlayAgain)
                        ActionControlsBar(
                            state = state,
                            showHistoryButton = false,
                            onUndo = onUndo,
                            onFlipBoard = onFlipBoard,
                            onResetCamera = onResetCamera,
                            onRestartClick = onRestartClick,
                            onOpenMoveHistory = onOpenMoveHistory
                        )
                        MoveHistoryPanel(
                            moves = state.moveHistory,
                            strings = strings,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                    }
                }
            } else {
                // Mobile Portrait Layout
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 4.dp else 8.dp)
                ) {
                    ArenaTopBar(
                        state = state,
                        onBackToMenu = onBackToMenu,
                        onToggleViewMode = onToggleViewMode,
                        onToggleSound = onToggleSound,
                        onOpenSettings = onOpenSettings
                    )

                    if (!isCompactHeight || state.status != GameStatus.ONGOING) {
                        StatusBanner(state = state, onPlayAgain = onPlayAgain)
                    }

                    GameClockBanner(
                        army = topArmy,
                        armyTitle = playerBannerTitle(state, topArmy),
                        isActiveTurn = !state.status.isGameOver && state.turn == topArmy,
                        remainingMillis = if (topArmy == ArmyColor.ROYAL_GOLD) state.goldRemainingMillis else state.silverRemainingMillis,
                        timeControl = state.timeControl,
                        capturedPieces = if (topArmy == ArmyColor.ROYAL_GOLD) state.capturedByGold else state.capturedBySilver,
                        materialAdvantage = if (topArmy == ArmyColor.ROYAL_GOLD) goldAdv else silverAdv
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        BoardStage(state = state, onSquareTapped = onSquareTapped)
                    }

                    if (!isCompactHeight && state.preferences.viewMode == BoardViewMode.VIEW_3D) {
                        Text(
                            text = strings.boardControlsHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = Silver.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                    }

                    GameClockBanner(
                        army = bottomArmy,
                        armyTitle = playerBannerTitle(state, bottomArmy),
                        isActiveTurn = !state.status.isGameOver && state.turn == bottomArmy,
                        remainingMillis = if (bottomArmy == ArmyColor.ROYAL_GOLD) state.goldRemainingMillis else state.silverRemainingMillis,
                        timeControl = state.timeControl,
                        capturedPieces = if (bottomArmy == ArmyColor.ROYAL_GOLD) state.capturedByGold else state.capturedBySilver,
                        materialAdvantage = if (bottomArmy == ArmyColor.ROYAL_GOLD) goldAdv else silverAdv
                    )

                    if (!isCompactHeight) {
                        MoveHistoryInlineStrip(
                            moves = state.moveHistory,
                            emptyText = strings.noMovesYet
                        )
                    }

                    ActionControlsBar(
                        state = state,
                        showHistoryButton = true,
                        onUndo = onUndo,
                        onFlipBoard = onFlipBoard,
                        onResetCamera = onResetCamera,
                        onRestartClick = onRestartClick,
                        onOpenMoveHistory = onOpenMoveHistory
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardStage(
    state: LionoraUiState,
    onSquareTapped: (Square) -> Unit
) {
    if (state.preferences.viewMode == BoardViewMode.VIEW_3D) {
        ChessBoard3D(
            board = state.board,
            selectedSquare = state.selectedSquare,
            legalTargets = state.legalTargets,
            lastMove = state.lastMove,
            inCheckKingSquare = state.inCheckKingSquare,
            gameStatus = state.status,
            flipped = state.flipped,
            cameraResetTrigger = state.cameraResetTrigger,
            reducedEffects = state.preferences.reducedEffects,
            onSquareTapped = onSquareTapped,
            boardTheme = state.equippedTheme
        )
    } else {
        ChessBoard2D(
            board = state.board,
            selectedSquare = state.selectedSquare,
            legalTargets = state.legalTargets,
            lastMove = state.lastMove,
            inCheckKingSquare = state.inCheckKingSquare,
            gameStatus = state.status,
            flipped = state.flipped,
            reducedEffects = state.preferences.reducedEffects,
            onSquareTapped = onSquareTapped,
            boardTheme = state.equippedTheme
        )
    }
}

private fun playerBannerTitle(state: LionoraUiState, army: ArmyColor): String {
    val armyBase = state.strings.armyName(army)
    val customName = if (army == ArmyColor.ROYAL_GOLD) state.goldPlayerLabel else state.silverPlayerLabel
    return if (customName.isNullOrBlank()) armyBase else "$armyBase • $customName"
}

@Composable
private fun ArenaTopBar(
    state: LionoraUiState,
    onBackToMenu: () -> Unit,
    onToggleViewMode: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = state.strings
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            IconButton(
                onClick = onBackToMenu,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyCard)
                    .border(1.dp, RoyalNavyBorder, CircleShape)
                    .testTag("arena_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.backToMenu,
                    tint = Ivory
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = strings.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = RoyalGold,
                    maxLines = 1
                )
                Text(
                    text = strings.modeLabel(state.gameMode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Silver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onToggleViewMode,
                color = RoyalNavyCard,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .border(1.dp, RoyalGold.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .testTag("toggle_2d_3d_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewInAr,
                        contentDescription = strings.viewMode,
                        tint = RoyalGold,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (state.preferences.viewMode == BoardViewMode.VIEW_3D) "3D" else "2D",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ivory,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyCard)
                    .border(1.dp, RoyalNavyBorder, CircleShape)
            ) {
                Icon(
                    imageVector = if (state.preferences.soundEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = strings.soundEffects,
                    tint = if (state.preferences.soundEnabled) RoyalGold else Silver
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyCard)
                    .border(1.dp, RoyalNavyBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.settings,
                    tint = Ivory
                )
            }
        }
    }
}

@Composable
private fun StatusBanner(
    state: LionoraUiState,
    onPlayAgain: () -> Unit
) {
    val strings = state.strings
    val isAlert = state.status == GameStatus.CHECK ||
        state.status == GameStatus.CHECKMATE_GOLD_WINS ||
        state.status == GameStatus.CHECKMATE_SILVER_WINS ||
        state.status == GameStatus.TIMEOUT_GOLD_WINS ||
        state.status == GameStatus.TIMEOUT_SILVER_WINS

    val hasTurnHint = !state.status.isGameOver && !state.turnHint.isNullOrBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                when {
                    isAlert -> RoyalRedBright.copy(alpha = 0.22f)
                    hasTurnHint -> RoyalGold.copy(alpha = 0.18f)
                    else -> RoyalNavyCard.copy(alpha = 0.85f)
                }
            )
            .border(
                1.dp,
                when {
                    isAlert -> RoyalRedBright
                    hasTurnHint -> RoyalGold
                    else -> RoyalNavyBorder
                },
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("game_status_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val statusHeadline = when {
            state.isAiThinking -> strings.aiThinking
            !state.status.isGameOver && !state.turnHint.isNullOrBlank() -> state.turnHint
            state.status.isGameOver && state.lastEarnedBannerCoins != null -> {
                val base = strings.statusLabel(state.status, state.turn)
                "$base (+${state.lastEarnedBannerCoins} ${strings.coinsLabel})"
            }
            else -> strings.statusLabel(state.status, state.turn)
        }
        Text(
            text = statusHeadline,
            style = MaterialTheme.typography.titleMedium,
            color = if (isAlert) Ivory else RoyalGoldLight,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (state.status.isGameOver && !state.isCloudMultiplayer) {
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                modifier = Modifier.testTag("play_again_button")
            ) {
                Text(strings.playAgain, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ActionControlsBar(
    state: LionoraUiState,
    showHistoryButton: Boolean,
    onUndo: () -> Unit,
    onFlipBoard: () -> Unit,
    onResetCamera: () -> Unit,
    onRestartClick: () -> Unit,
    onOpenMoveHistory: () -> Unit
) {
    val strings = state.strings
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.gameMode == GameMode.PRACTICE) {
            ArenaActionButton(
                icon = Icons.AutoMirrored.Rounded.Undo,
                label = strings.undo,
                enabled = state.canUndo,
                testTag = "undo_button",
                modifier = Modifier.weight(1f),
                onClick = onUndo
            )
        }
        ArenaActionButton(
            icon = Icons.Rounded.FlipCameraAndroid,
            label = strings.flipBoard,
            enabled = true,
            testTag = "flip_board_button",
            modifier = Modifier.weight(1f),
            onClick = onFlipBoard
        )
        if (state.preferences.viewMode == BoardViewMode.VIEW_3D) {
            ArenaActionButton(
                icon = Icons.Rounded.CenterFocusStrong,
                label = strings.resetCamera,
                enabled = true,
                testTag = "reset_camera_button",
                modifier = Modifier.weight(1f),
                onClick = onResetCamera
            )
        }
        if (showHistoryButton) {
            ArenaActionButton(
                icon = Icons.Rounded.History,
                label = strings.moveHistory.substringBefore(' '),
                enabled = true,
                testTag = "history_button",
                modifier = Modifier.weight(1f),
                onClick = onOpenMoveHistory
            )
        }
        ArenaActionButton(
            icon = Icons.Rounded.RestartAlt,
            label = if (state.isCloudMultiplayer) strings.resign else strings.restart,
            enabled = !(state.isCloudMultiplayer && state.status.isGameOver),
            testTag = "restart_button",
            modifier = Modifier.weight(1f),
            onClick = onRestartClick
        )
    }
}

@Composable
private fun ArenaActionButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) RoyalNavyCard else RoyalNavyDeep.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .border(
                1.dp,
                if (enabled) RoyalNavyBorder else RoyalNavyBorder.copy(alpha = 0.35f),
                RoundedCornerShape(12.dp)
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) RoyalGold else Silver.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) Ivory else Silver.copy(alpha = 0.4f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
