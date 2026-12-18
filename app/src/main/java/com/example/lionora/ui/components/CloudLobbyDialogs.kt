package com.example.lionora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.lionora.controller.CloudActionState
import com.example.lionora.controller.CloudUiState
import com.example.lionora.data.CloudChessMatch
import com.example.lionora.data.GoogleSignInButton
import com.example.lionora.data.KingdomTournament
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.data.UserProfile
import com.example.lionora.engine.AiDifficulty
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.i18n.LionoraStrings
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.Ivory
import com.example.ui.theme.JewelEmeraldTop
import com.example.ui.theme.RoyalBlueLight
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavySurface
import com.example.ui.theme.RoyalRedBright
import com.example.ui.theme.Silver

@Composable
private fun RoyalHubDialogShell(
    title: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(RoyalNavySurface)
                .border(2.dp, RoyalGold, RoundedCornerShape(22.dp))
                .padding(18.dp)
                .testTag(testTag)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = RoyalGoldLight,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoyalGoldLight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("${testTag}_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Silver
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayVsAiSetupDialog(
    strings: LionoraStrings,
    defaultTimeControl: TimeControlOption,
    onStartAiMatch: (AiDifficulty, ArmyColor, TimeControlOption) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedDiff by remember { mutableStateOf(AiDifficulty.TACTICIAN) }
    var selectedArmy by remember { mutableStateOf(ArmyColor.ROYAL_GOLD) }
    var selectedTc by remember { mutableStateOf(defaultTimeControl) }

    RoyalHubDialogShell(
        title = strings.playVsAi,
        icon = Icons.Rounded.SmartToy,
        onDismiss = onDismiss,
        testTag = "ai_setup_dialog"
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(strings.aiDifficultyTitle, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AiDifficulty.entries.forEach { diff ->
                    val selected = diff == selectedDiff
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) RoyalGold.copy(alpha = 0.22f) else RoyalNavyCard)
                            .border(1.5.dp, if (selected) RoyalGold else RoyalNavyBorder, RoundedCornerShape(12.dp))
                            .clickable { selectedDiff = diff }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("ai_diff_${diff.name.lowercase()}"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.aiDifficultyName(diff),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) RoyalGoldLight else Ivory,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "+${diff.coinWinReward} ${strings.coinsLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = RoyalGoldLight
                        )
                    }
                }
            }

            Text(strings.chooseArmy, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(ArmyColor.ROYAL_GOLD, ArmyColor.ROYAL_SILVER).forEach { army ->
                    val selected = army == selectedArmy
                    Surface(
                        onClick = { selectedArmy = army },
                        color = if (selected) RoyalGold else RoyalNavyCard,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, if (selected) RoyalGoldLight else RoyalNavyBorder, RoundedCornerShape(12.dp))
                            .testTag("ai_army_${army.name.lowercase()}")
                    ) {
                        Text(
                            text = strings.armyName(army),
                            color = if (selected) RoyalNavyDeep else Ivory,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)
                        )
                    }
                }
            }

            Text(strings.timeControl, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeControlOption.entries.forEach { tc ->
                    val label = when (tc) {
                        TimeControlOption.UNLIMITED -> strings.unlimited
                        TimeControlOption.BLITZ_5_0 -> strings.blitz5
                        TimeControlOption.RAPID_10_5 -> strings.rapid10
                        TimeControlOption.CLASSICAL_15_10 -> strings.classical15
                    }
                    val selected = tc == selectedTc
                    Surface(
                        onClick = { selectedTc = tc },
                        color = if (selected) RoyalGold else RoyalNavyCard,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, if (selected) RoyalGoldLight else RoyalNavyBorder, RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = label,
                            color = if (selected) RoyalNavyDeep else Ivory,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Button(
                onClick = { onStartAiMatch(selectedDiff, selectedArmy, selectedTc) },
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("ai_start_battle_button")
            ) {
                Text(strings.startBattle, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun AuthGateDialog(
    title: String,
    strings: LionoraStrings,
    signedInName: String?,
    profile: UserProfile?,
    onSignOut: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    var authError by remember { mutableStateOf<String?>(null) }

    RoyalHubDialogShell(
        title = title,
        icon = Icons.Rounded.AccountCircle,
        onDismiss = onDismiss,
        testTag = "auth_gate_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (signedInName == null) {
                Text(
                    text = strings.cloudSignInPrompt,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Ivory
                )
                authError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = RoyalRedBright
                    )
                }
                GoogleSignInButton(
                    label = strings.signInWithGoogle,
                    onAuthSuccess = { authError = null },
                    onAuthError = { msg -> authError = msg }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoyalNavyCard)
                        .border(1.dp, RoyalGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = profile?.displayName ?: signedInName,
                        style = MaterialTheme.typography.titleLarge,
                        color = RoyalGoldLight,
                        fontWeight = FontWeight.Bold
                    )
                    if (profile != null) {
                        Text(
                            text = "Elo ${profile.rating}  •  W ${profile.wins} / D ${profile.draws} / L ${profile.losses}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ivory
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            WalletPill(Icons.Rounded.MonetizationOn, "${profile.coins}", RoyalGoldLight)
                            WalletPill(Icons.Rounded.Diamond, "${profile.gems}", Color(0xFFB48BFF))
                        }
                    }
                }
                if (onSignOut != null) {
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Text(strings.signOut, color = RoyalRedBright, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun WalletPill(icon: ImageVector, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Ivory, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineMatchmakingDialog(
    strings: LionoraStrings,
    currentUid: String,
    actionState: CloudActionState,
    matchesState: CloudUiState<List<CloudChessMatch>>,
    onFindOpponent: (TimeControlOption) -> Unit,
    onCancelSearch: () -> Unit,
    onEnterMatch: (CloudChessMatch) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTc by remember { mutableStateOf(TimeControlOption.RAPID_10_5) }

    RoyalHubDialogShell(
        title = strings.playOnline,
        icon = Icons.Rounded.Public,
        onDismiss = onDismiss,
        testTag = "online_lobby_dialog"
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            actionState.errorMessage?.let { err ->
                Text(err, color = RoyalRedBright, style = MaterialTheme.typography.bodyMedium)
            }

            if (actionState.isSearchingOnline) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoyalNavyCard)
                        .border(1.dp, RoyalGold, RoundedCornerShape(14.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = RoyalGoldLight)
                    Text(
                        text = strings.searchingOpponent,
                        style = MaterialTheme.typography.titleMedium,
                        color = Ivory,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(onClick = onCancelSearch, modifier = Modifier.height(48.dp)) {
                        Text(strings.cancelSearch, color = Silver)
                    }
                }
            } else {
                Text(strings.timeControl, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TimeControlOption.BLITZ_5_0 to strings.blitz5,
                        TimeControlOption.RAPID_10_5 to strings.rapid10,
                        TimeControlOption.CLASSICAL_15_10 to strings.classical15
                    ).forEach { (tc, label) ->
                        val selected = tc == selectedTc
                        Surface(
                            onClick = { selectedTc = tc },
                            color = if (selected) RoyalGold else RoyalNavyCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.border(1.dp, if (selected) RoyalGoldLight else RoyalNavyBorder, RoundedCornerShape(10.dp))
                        ) {
                            Text(
                                text = label,
                                color = if (selected) RoyalNavyDeep else Ivory,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = { onFindOpponent(selectedTc) },
                    enabled = !actionState.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("online_find_button")
                ) {
                    Text(strings.findOpponent, fontWeight = FontWeight.Bold)
                }
            }

            if (matchesState is CloudUiState.Success) {
                val activeMatches = matchesState.data.filter { it.status == "active" }
                if (activeMatches.isNotEmpty()) {
                    Text(strings.activeCloudMatches, style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    activeMatches.take(5).forEach { match ->
                        val opponent = if (match.goldUid == currentUid) match.silverName else match.goldName
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoyalNavyCard)
                                .border(1.dp, RoyalNavyBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opponent.ifBlank { "Challenger" }, color = Ivory, fontWeight = FontWeight.SemiBold)
                                Text("${match.mode.uppercase()} • ${match.movesAlg.size} moves", color = Silver, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = { onEnterMatch(match) },
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Ivory)
                            ) {
                                Text(strings.rejoinMatch)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FriendsRoomDialog(
    strings: LionoraStrings,
    actionState: CloudActionState,
    defaultTimeControl: TimeControlOption,
    onCreateRoom: (TimeControlOption) -> Unit,
    onJoinRoom: (String) -> Unit,
    onEnterPendingRoom: (CloudChessMatch) -> Unit,
    onDismiss: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    val pending = actionState.pendingRoomMatch

    RoyalHubDialogShell(
        title = strings.friends,
        icon = Icons.Rounded.Group,
        onDismiss = onDismiss,
        testTag = "friends_room_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            actionState.errorMessage?.let { err ->
                Text(err, color = RoyalRedBright, style = MaterialTheme.typography.bodyMedium)
            }

            if (pending != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(RoyalNavyCard)
                        .border(1.5.dp, RoyalGold, RoundedCornerShape(14.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(strings.roomCodeLabel, color = Silver, style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = pending.roomCode ?: "------",
                        style = MaterialTheme.typography.headlineLarge,
                        color = RoyalGoldLight,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.waitingForFriend,
                        color = Ivory,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { onEnterPendingRoom(pending) },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(strings.rejoinMatch, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = { onCreateRoom(defaultTimeControl) },
                    enabled = !actionState.isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = JewelEmeraldTop, contentColor = Ivory),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("friends_create_room_button")
                ) {
                    Text(strings.createRoom, fontWeight = FontWeight.Bold)
                }

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { codeInput = it.uppercase().take(6) },
                    label = { Text(strings.enterRoomCodeHint) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ivory,
                        unfocusedTextColor = Ivory,
                        focusedBorderColor = RoyalGold,
                        unfocusedBorderColor = RoyalNavyBorder,
                        focusedLabelColor = RoyalGoldLight,
                        unfocusedLabelColor = Silver
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("friends_code_input")
                )

                Button(
                    onClick = { onJoinRoom(codeInput) },
                    enabled = !actionState.isBusy && codeInput.trim().length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("friends_join_room_button")
                ) {
                    Text(strings.joinRoom, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun TournamentsDialog(
    strings: LionoraStrings,
    currentUid: String,
    actionState: CloudActionState,
    tournamentsState: CloudUiState<List<KingdomTournament>>,
    onCreateTournament: (String, TimeControlOption, Int, Int) -> Unit,
    onJoinTournament: (KingdomTournament) -> Unit,
    onChallengeOpponent: (KingdomTournament, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateForm by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("Royal Crown Cup") }
    var maxPlayers by remember { mutableIntStateOf(4) }

    RoyalHubDialogShell(
        title = strings.tournaments,
        icon = Icons.Rounded.EmojiEvents,
        onDismiss = onDismiss,
        testTag = "tournaments_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            actionState.errorMessage?.let { err ->
                Text(err, color = RoyalRedBright, style = MaterialTheme.typography.bodyMedium)
            }

            if (showCreateForm) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it.take(50) },
                    label = { Text(strings.tournamentTitleHint) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Ivory,
                        unfocusedTextColor = Ivory,
                        focusedBorderColor = RoyalGold,
                        unfocusedBorderColor = RoyalNavyBorder,
                        focusedLabelColor = RoyalGoldLight,
                        unfocusedLabelColor = Silver
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(4, 8).forEach { cap ->
                        val selected = cap == maxPlayers
                        Surface(
                            onClick = { maxPlayers = cap },
                            color = if (selected) RoyalGold else RoyalNavyCard,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "$cap Players",
                                color = if (selected) RoyalNavyDeep else Ivory,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showCreateForm = false },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(strings.cancel, color = Silver)
                    }
                    Button(
                        onClick = {
                            onCreateTournament(titleInput, TimeControlOption.BLITZ_5_0, maxPlayers, 50)
                            showCreateForm = false
                        },
                        enabled = !actionState.isBusy && titleInput.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(strings.createTournament, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Button(
                    onClick = { showCreateForm = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("tournament_create_toggle")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.createTournament, fontWeight = FontWeight.Bold)
                }
            }

            when (tournamentsState) {
                is CloudUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = RoyalGold)
                    }
                }
                is CloudUiState.Error -> {
                    Text(tournamentsState.message, color = RoyalRedBright)
                }
                is CloudUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(tournamentsState.data, key = { it.id }) { cup ->
                            val isMember = currentUid in cup.participantUids
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(RoyalNavyCard)
                                    .border(1.dp, RoyalNavyBorder, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cup.title, color = RoyalGoldLight, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${cup.participantUids.size}/${cup.maxPlayers} • ${strings.prizePoolLabel}: ${cup.prizeCoins} ${strings.coinsLabel}",
                                            color = Silver,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    if (!isMember && cup.status == "open" && cup.participantUids.size < cup.maxPlayers) {
                                        Button(
                                            onClick = { onJoinTournament(cup) },
                                            enabled = !actionState.isBusy,
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldGlow, contentColor = Ivory)
                                        ) {
                                            Text(strings.joinCup)
                                        }
                                    }
                                }
                                // Standings & Challenge opponent
                                cup.participantUids.forEachIndexed { idx, pUid ->
                                    val pName = cup.participantNames.getOrElse(idx) { "Player" }
                                    val pts = cup.participantPoints.getOrElse(idx) { 0L }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${idx + 1}. $pName ($pts pts)", color = Ivory, style = MaterialTheme.typography.bodyMedium)
                                        if (isMember && pUid != currentUid && cup.status != "completed") {
                                            Button(
                                                onClick = { onChallengeOpponent(cup, idx) },
                                                enabled = !actionState.isBusy,
                                                colors = ButtonDefaults.buttonColors(containerColor = RoyalBlueLight, contentColor = Ivory),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    text = strings.challengePlayer,
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoyalShopDialog(
    strings: LionoraStrings,
    profile: UserProfile?,
    equippedTheme: RoyalShopTheme,
    actionState: CloudActionState,
    onEquipTheme: (RoyalShopTheme) -> Unit,
    onPurchaseTheme: (RoyalShopTheme, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val coins = profile?.coins ?: 500L
    val gems = profile?.gems ?: 25L
    val unlocked = profile?.unlockedThemes ?: listOf(RoyalShopTheme.CLASSIC_NAVY.id)

    RoyalHubDialogShell(
        title = strings.shop,
        icon = Icons.Rounded.Storefront,
        onDismiss = onDismiss,
        testTag = "royal_shop_dialog"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(RoyalNavyCard)
                    .border(1.dp, RoyalGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                WalletPill(Icons.Rounded.MonetizationOn, "$coins ${strings.coinsLabel}", RoyalGoldLight)
                WalletPill(Icons.Rounded.Diamond, "$gems ${strings.gemsLabel}", Color(0xFFB48BFF))
            }

            actionState.errorMessage?.let { err ->
                Text(err, color = RoyalRedBright, style = MaterialTheme.typography.bodyMedium)
            }

            LazyColumn(
                modifier = Modifier.heightIn(max = 340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RoyalShopTheme.entries) { theme ->
                    val isUnlocked = theme.id in unlocked || theme == RoyalShopTheme.CLASSIC_NAVY
                    val isEquipped = theme == equippedTheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoyalNavyCard)
                            .border(
                                width = if (isEquipped) 2.dp else 1.dp,
                                color = if (isEquipped) RoyalGold else RoyalNavyBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 2x2 Board swatch preview
                        Column(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, theme.borderAccent, RoundedCornerShape(8.dp))
                        ) {
                            Row(Modifier.weight(1f).fillMaxWidth()) {
                                Box(Modifier.weight(1f).height(22.dp).background(theme.lightSquare))
                                Box(Modifier.weight(1f).height(22.dp).background(theme.darkSquare))
                            }
                            Row(Modifier.weight(1f).fillMaxWidth()) {
                                Box(Modifier.weight(1f).height(22.dp).background(theme.darkSquare))
                                Box(Modifier.weight(1f).height(22.dp).background(theme.lightSquare))
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.themeName(theme),
                                color = Ivory,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!isUnlocked) {
                                Text(
                                    text = buildString {
                                        append("${theme.coinPrice} ${strings.coinsLabel}")
                                        if (theme.gemPrice > 0) append(" / ${theme.gemPrice} ${strings.gemsLabel}")
                                    },
                                    color = RoyalGoldLight,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        when {
                            isEquipped -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldGlow, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.equippedLabel, color = EmeraldGlow, fontWeight = FontWeight.Bold)
                                }
                            }
                            isUnlocked -> {
                                Button(
                                    onClick = { onEquipTheme(theme) },
                                    enabled = !actionState.isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
                                ) {
                                    Text(strings.equipLabel, fontWeight = FontWeight.Bold)
                                }
                            }
                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp), horizontalAlignment = Alignment.End) {
                                    Button(
                                        onClick = { onPurchaseTheme(theme, false) },
                                        enabled = !actionState.isBusy && coins >= theme.coinPrice,
                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
                                    ) {
                                        Text("${theme.coinPrice}", fontWeight = FontWeight.Bold)
                                    }
                                    if (theme.gemPrice > 0) {
                                        OutlinedButton(
                                            onClick = { onPurchaseTheme(theme, true) },
                                            enabled = !actionState.isBusy && gems >= theme.gemPrice
                                        ) {
                                            Text("${theme.gemPrice} 💎", color = Color(0xFFB48BFF), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
