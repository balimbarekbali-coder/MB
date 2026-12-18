package com.example.lionora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.lionora.data.UserPreferences
import com.example.lionora.engine.BoardViewMode
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.i18n.AppLanguage
import com.example.lionora.i18n.LionoraStrings
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavySurface
import com.example.ui.theme.Silver

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    preferences: UserPreferences,
    strings: LionoraStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onSoundToggle: () -> Unit,
    onViewModeChange: (BoardViewMode) -> Unit,
    onTimeControlChange: (TimeControlOption) -> Unit,
    onAutoFlipChange: (Boolean) -> Unit,
    onReducedEffectsChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(RoyalNavySurface)
                .border(1.5.dp, RoyalGold, RoundedCornerShape(22.dp))
                .padding(20.dp)
                .verticalScroll(rememberScrollState())
                .testTag("settings_dialog")
        ) {
            Text(
                text = strings.settings,
                style = MaterialTheme.typography.headlineMedium,
                color = RoyalGold
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Language selection
            Text(strings.language, style = MaterialTheme.typography.titleMedium, color = Ivory)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = preferences.language == lang
                    SelectableChip(
                        label = lang.displayName,
                        selected = selected,
                        testTag = "lang_${lang.code}",
                        onClick = { onLanguageChange(lang) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Board View Mode
            Text(strings.viewMode, style = MaterialTheme.typography.titleMedium, color = Ivory)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectableChip(
                    label = strings.view3D,
                    selected = preferences.viewMode == BoardViewMode.VIEW_3D,
                    testTag = "pref_view_3d",
                    onClick = { onViewModeChange(BoardViewMode.VIEW_3D) }
                )
                SelectableChip(
                    label = strings.view2D,
                    selected = preferences.viewMode == BoardViewMode.VIEW_2D,
                    testTag = "pref_view_2d",
                    onClick = { onViewModeChange(BoardViewMode.VIEW_2D) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Time Control
            Text(strings.timeControl, style = MaterialTheme.typography.titleMedium, color = Ivory)
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TimeControlOption.UNLIMITED to strings.unlimited,
                    TimeControlOption.BLITZ_5_0 to strings.blitz5,
                    TimeControlOption.RAPID_10_5 to strings.rapid10,
                    TimeControlOption.CLASSICAL_15_10 to strings.classical15
                ).forEach { (opt, label) ->
                    SelectableChip(
                        label = label,
                        selected = preferences.timeControl == opt,
                        testTag = "tc_${opt.name.lowercase()}",
                        onClick = { onTimeControlChange(opt) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Toggles
            SettingsToggleRow(
                label = strings.soundEffects,
                checked = preferences.soundEnabled,
                onCheckedChange = { onSoundToggle() }
            )
            SettingsToggleRow(
                label = strings.autoFlip2P,
                checked = preferences.autoFlipTwoPlayer,
                onCheckedChange = onAutoFlipChange
            )
            SettingsToggleRow(
                label = strings.reducedEffects,
                checked = preferences.reducedEffects,
                onCheckedChange = onReducedEffectsChange
            )

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().testTag("close_settings_button"),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
            ) {
                Text(strings.close)
            }
        }
    }
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) RoyalNavyDeep else Ivory,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) RoyalGold else RoyalNavyCard)
            .border(1.dp, if (selected) RoyalGold else RoyalNavyBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag)
    )
}

@Composable
private fun SettingsToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = Ivory,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RoyalNavyDeep,
                checkedTrackColor = RoyalGold,
                uncheckedThumbColor = Silver,
                uncheckedTrackColor = RoyalNavyCard
            )
        )
    }
}
