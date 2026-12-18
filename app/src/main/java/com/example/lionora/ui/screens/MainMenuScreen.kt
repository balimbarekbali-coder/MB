package com.example.lionora.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.lionora.controller.FeatureHubKey
import com.example.lionora.controller.LionoraUiState
import com.example.lionora.data.UserProfile
import com.example.lionora.engine.GameMode
import com.example.ui.theme.Ivory
import com.example.ui.theme.JewelAmberBottom
import com.example.ui.theme.JewelAmberTop
import com.example.ui.theme.JewelAmethystBottom
import com.example.ui.theme.JewelAmethystTop
import com.example.ui.theme.JewelCrimsonBottom
import com.example.ui.theme.JewelCrimsonTop
import com.example.ui.theme.JewelEmeraldBottom
import com.example.ui.theme.JewelEmeraldTop
import com.example.ui.theme.JewelSapphireBottom
import com.example.ui.theme.JewelSapphireTop
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDark
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.Silver

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainMenuScreen(
    state: LionoraUiState,
    onStartMode: (GameMode) -> Unit,
    onResumeSavedMatch: () -> Unit,
    onOpenFeatureHub: (FeatureHubKey) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRoster: () -> Unit,
    onToggleSound: () -> Unit,
    onCycleLanguage: () -> Unit,
    signedInProfile: UserProfile? = null,
    signedInName: String? = null
) {
    val strings = state.strings

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoyalNavyDeep)
    ) {
        // Lush sunlit Lionora Kingdom artwork backdrop (Capture2)
        Image(
            painter = painterResource(id = R.drawable.img_capture2_kingdom),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            alpha = 0.72f
        )

        // Balanced vignette scrim so gold-rimmed jewel buttons pop cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            RoyalNavyDeep.copy(alpha = 0.58f),
                            RoyalNavy.copy(alpha = 0.42f),
                            RoyalNavyDeep.copy(alpha = 0.90f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val isLandscapeOrTablet = maxWidth >= 700.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Ornate HUD Bar (Capture1 inspired)
                TopRoyalHudBar(
                    state = state,
                    signedInProfile = signedInProfile,
                    signedInName = signedInName,
                    onOpenAccount = { onOpenFeatureHub(FeatureHubKey.ACCOUNT) },
                    onOpenShop = { onOpenFeatureHub(FeatureHubKey.SHOP) },
                    onCycleLanguage = onCycleLanguage,
                    onToggleSound = onToggleSound,
                    onOpenSettings = onOpenSettings
                )

                if (isLandscapeOrTablet) {
                    // Wide / Landscape Capture1-style Layout: Kingdom Showcase left, Jewel Buttons right
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            KingdomHeroShowcase(
                                appName = strings.appName,
                                tagline = strings.tagline,
                                onOpenGallery = onOpenRoster,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                        ) {
                            MenuActionStack(
                                state = state,
                                signedInProfile = signedInProfile,
                                onStartMode = onStartMode,
                                onResumeSavedMatch = onResumeSavedMatch,
                                onOpenRoster = onOpenRoster,
                                onOpenFeatureHub = onOpenFeatureHub
                            )
                        }
                    }
                } else {
                    // Mobile Portrait Layout
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 560.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KingdomHeroShowcase(
                                appName = strings.appName,
                                tagline = strings.tagline,
                                onOpenGallery = onOpenRoster,
                                modifier = Modifier.fillMaxWidth()
                            )

                            MenuActionStack(
                                state = state,
                                signedInProfile = signedInProfile,
                                onStartMode = onStartMode,
                                onResumeSavedMatch = onResumeSavedMatch,
                                onOpenRoster = onOpenRoster,
                                onOpenFeatureHub = onOpenFeatureHub
                            )
                        }
                    }
                }

                // Bottom Ornate Dock (Capture1 inspired: Motto Plaque + Quick Controls)
                BottomRoyalDock(
                    motto = strings.motto,
                    rosterLabel = strings.kingdomRoster,
                    settingsLabel = strings.settings,
                    onOpenRoster = onOpenRoster,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun TopRoyalHudBar(
    state: LionoraUiState,
    signedInProfile: UserProfile?,
    signedInName: String?,
    onOpenAccount: () -> Unit,
    onOpenShop: () -> Unit,
    onCycleLanguage: () -> Unit,
    onToggleSound: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = state.strings
    val displayTitle = signedInProfile?.displayName?.ifBlank { null }
        ?: signedInName?.ifBlank { null }
        ?: strings.appName
    val displaySub = if (signedInProfile != null) {
        "Elo ${signedInProfile.rating} • ${signedInProfile.coins} 🪙"
    } else if (signedInName != null) {
        "Elo 1200"
    } else {
        strings.guestModeLabel
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Royal Crest Medallion / Player Profile Pill (tapping opens Account/Sign-In)
        Surface(
            onClick = onOpenAccount,
            color = RoyalNavyDeep.copy(alpha = 0.88f),
            shape = RoundedCornerShape(30.dp),
            modifier = Modifier
                .border(1.5.dp, RoyalGold, RoundedCornerShape(30.dp))
                .weight(1f, fill = false)
                .testTag("menu_account_pill")
        ) {
            Row(
                modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_capture3_royals),
                    contentDescription = displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, RoyalGoldLight, CircleShape)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = RoyalGoldLight,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displaySub,
                        style = MaterialTheme.typography.labelSmall,
                        color = Ivory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (signedInProfile != null) {
                Surface(
                    onClick = onOpenShop,
                    color = RoyalNavyDeep.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .border(1.5.dp, RoyalGold.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                        .testTag("menu_wallet_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Diamond,
                            contentDescription = strings.gemsLabel,
                            tint = Color(0xFFB48BFF),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${signedInProfile.gems}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Ivory,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                onClick = onCycleLanguage,
                color = RoyalNavyDeep.copy(alpha = 0.88f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .border(1.5.dp, RoyalGold.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                    .testTag("menu_language_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = strings.language,
                        tint = RoyalGoldLight,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = state.preferences.language.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = Ivory
                    )
                }
            }

            IconButton(
                onClick = onToggleSound,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyDeep.copy(alpha = 0.88f))
                    .border(1.5.dp, RoyalGold.copy(alpha = 0.85f), CircleShape)
                    .testTag("menu_sound_button")
            ) {
                Icon(
                    imageVector = if (state.preferences.soundEnabled) {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    },
                    contentDescription = strings.soundEffects,
                    tint = if (state.preferences.soundEnabled) RoyalGoldLight else Silver
                )
            }

            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyDeep.copy(alpha = 0.88f))
                    .border(1.5.dp, RoyalGold.copy(alpha = 0.85f), CircleShape)
                    .testTag("menu_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = strings.settings,
                    tint = RoyalGoldLight
                )
            }
        }
    }
}

@Composable
private fun KingdomHeroShowcase(
    appName: String,
    tagline: String,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .shadow(14.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .border(2.dp, RoyalGold, RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenGallery)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_capture2_kingdom),
            contentDescription = "$appName — $tagline",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Transparent,
                            RoyalNavyDeep.copy(alpha = 0.82f)
                        )
                    )
                )
        )
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = appName,
                    style = MaterialTheme.typography.headlineLarge,
                    color = RoyalGoldLight
                )
                Text(
                    text = tagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Ivory
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(RoyalNavyDeep.copy(alpha = 0.8f))
                    .border(1.dp, RoyalGold, CircleShape)
                    .padding(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Collections,
                    contentDescription = null,
                    tint = RoyalGoldLight,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuActionStack(
    state: LionoraUiState,
    signedInProfile: UserProfile?,
    onStartMode: (GameMode) -> Unit,
    onResumeSavedMatch: () -> Unit,
    onOpenRoster: () -> Unit,
    onOpenFeatureHub: (FeatureHubKey) -> Unit
) {
    val strings = state.strings

    if (state.hasSavedMatch) {
        GlossyRoyalButton(
            title = strings.resumeMatch,
            subtitle = strings.playGame,
            icon = Icons.Rounded.PlayArrow,
            topColor = JewelEmeraldTop,
            bottomColor = JewelEmeraldBottom,
            testTag = "resume_match_button",
            onClick = onResumeSavedMatch
        )
    }

    GlossyRoyalButton(
        title = strings.localTwoPlayer,
        subtitle = strings.localTwoPlayerDesc,
        icon = Icons.Rounded.Groups,
        topColor = JewelCrimsonTop,
        bottomColor = JewelCrimsonBottom,
        testTag = "play_local_2p_button",
        onClick = { onStartMode(GameMode.LOCAL_TWO_PLAYER) }
    )

    GlossyRoyalButton(
        title = strings.practiceMode,
        subtitle = strings.practiceModeDesc,
        icon = Icons.Rounded.School,
        topColor = JewelSapphireTop,
        bottomColor = JewelSapphireBottom,
        testTag = "play_practice_button",
        onClick = { onStartMode(GameMode.PRACTICE) }
    )

    GlossyRoyalButton(
        title = strings.royalGallery,
        subtitle = "${strings.royalGoldArmy} vs ${strings.royalSilverArmy} • 32",
        icon = Icons.Rounded.Pets,
        topColor = JewelAmberTop,
        bottomColor = JewelAmberBottom,
        textColor = RoyalNavyDeep,
        subtitleColor = RoyalNavyDeep.copy(alpha = 0.85f),
        iconBgColor = RoyalNavyDeep.copy(alpha = 0.16f),
        testTag = "army_roster_button",
        onClick = onOpenRoster
    )

    Spacer(modifier = Modifier.height(2.dp))

    // 5 Live Kingdom Jewel Hubs matching Capture1's right-column jewel panel
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        maxItemsInEachRow = 2
    ) {
        data class HubTileSpec(
            val key: FeatureHubKey,
            val title: String,
            val subtitle: String,
            val badge: String,
            val icon: ImageVector,
            val top: Color,
            val bottom: Color
        )
        val coinText = "${signedInProfile?.coins ?: 500} ${strings.coinsLabel}"
        val tiles = listOf(
            HubTileSpec(FeatureHubKey.PLAY_ONLINE, strings.playOnline, strings.playOnlineDesc, strings.liveBadge, Icons.Rounded.Public, JewelCrimsonTop, JewelCrimsonBottom),
            HubTileSpec(FeatureHubKey.PLAY_VS_AI, strings.playVsAi, strings.playVsAiDesc, strings.liveBadge, Icons.Rounded.SmartToy, JewelSapphireTop, JewelSapphireBottom),
            HubTileSpec(FeatureHubKey.FRIENDS, strings.friends, strings.friendsDesc, strings.liveBadge, Icons.Rounded.Group, JewelEmeraldTop, JewelEmeraldBottom),
            HubTileSpec(FeatureHubKey.TOURNAMENTS, strings.tournaments, strings.tournamentsDesc, strings.liveBadge, Icons.Rounded.EmojiEvents, JewelAmethystTop, JewelAmethystBottom),
            HubTileSpec(FeatureHubKey.SHOP, strings.shop, strings.shopDesc, coinText, Icons.Rounded.Storefront, JewelAmberTop, JewelAmberBottom)
        )
        tiles.forEach { spec ->
            LiveFeatureJewelTile(
                title = spec.title,
                subtitle = spec.subtitle,
                badge = spec.badge,
                icon = spec.icon,
                topColor = spec.top,
                bottomColor = spec.bottom,
                isAmber = spec.key == FeatureHubKey.SHOP,
                testTag = "hub_${spec.key.name.lowercase()}",
                modifier = Modifier.weight(1f),
                onClick = { onOpenFeatureHub(spec.key) }
            )
        }
    }
}

@Composable
private fun GlossyRoyalButton(
    title: String,
    subtitle: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    testTag: String,
    textColor: Color = Ivory,
    subtitleColor: Color = Ivory.copy(alpha = 0.85f),
    iconBgColor: Color = Color.Black.copy(alpha = 0.25f),
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(2.dp, Brush.verticalGradient(listOf(RoyalGoldLight, RoyalGoldDark)), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBgColor)
                    .border(1.dp, RoyalGoldLight.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (textColor == RoyalNavyDeep) RoyalNavyDeep else RoyalGoldLight,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = textColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun LiveFeatureJewelTile(
    title: String,
    subtitle: String,
    badge: String,
    icon: ImageVector,
    topColor: Color,
    bottomColor: Color,
    isAmber: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val contentTint = if (isAmber) RoyalNavyDeep else Ivory
    val subTint = if (isAmber) RoyalNavyDeep.copy(alpha = 0.8f) else Ivory.copy(alpha = 0.82f)
    Column(
        modifier = modifier
            .widthIn(min = 135.dp)
            .shadow(6.dp, RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(1.5.dp, RoyalGoldLight, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = if (isAmber) RoyalGoldLight else RoyalNavyDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isAmber) RoyalNavyDeep else RoyalGoldLight)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = contentTint,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = subTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BottomRoyalDock(
    motto: String,
    rosterLabel: String,
    settingsLabel: String,
    onOpenRoster: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onOpenRoster,
            modifier = Modifier
                .clip(CircleShape)
                .background(RoyalNavyDeep.copy(alpha = 0.9f))
                .border(1.5.dp, RoyalGold, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = rosterLabel,
                tint = RoyalGoldLight
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(RoyalNavyDeep, RoyalNavyCard, RoyalNavyDeep)
                    )
                )
                .border(1.5.dp, RoyalGold, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = motto,
                style = MaterialTheme.typography.labelLarge,
                color = RoyalGoldLight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .clip(CircleShape)
                .background(RoyalNavyDeep.copy(alpha = 0.9f))
                .border(1.5.dp, RoyalGold, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = settingsLabel,
                tint = RoyalGoldLight
            )
        }
    }
}
