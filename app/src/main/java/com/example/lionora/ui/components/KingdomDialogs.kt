package com.example.lionora.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.lionora.controller.PendingPromotion
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.ChessMove
import com.example.lionora.engine.PieceType
import com.example.lionora.i18n.LionoraStrings
import com.example.lionora.ui.pieces.drawAnimalPiece
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalNavySurface
import com.example.ui.theme.RoyalRedBright
import com.example.ui.theme.Silver

@Composable
fun PromotionPickerDialog(
    pending: PendingPromotion,
    strings: LionoraStrings,
    onSelect: (PieceType) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(RoyalNavySurface)
                .border(2.dp, RoyalGold, RoundedCornerShape(22.dp))
                .padding(20.dp)
                .testTag("promotion_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = strings.promotePawnTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = RoyalGold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PieceType.PROMOTION_CHOICES.forEach { type ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoyalNavyCard)
                            .border(1.dp, RoyalNavyBorder, RoundedCornerShape(14.dp))
                            .clickable { onSelect(type) }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                            .testTag("promote_${type.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Canvas(modifier = Modifier.size(48.dp)) {
                            drawAnimalPiece(
                                army = pending.army,
                                type = type,
                                baseCenter = Offset(size.width / 2f, size.height * 0.88f),
                                unitSize = size.minDimension * 0.84f,
                                is3DStyle = true,
                                reducedEffects = false
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.pieceName(type).substringBefore(' '),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Ivory,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RestartConfirmationDialog(
    strings: LionoraStrings,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoyalNavySurface,
        titleContentColor = RoyalGold,
        textContentColor = Ivory,
        icon = {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = RoyalGold
            )
        },
        title = { Text(strings.restartConfirmTitle, style = MaterialTheme.typography.headlineMedium) },
        text = { Text(strings.restartConfirmBody, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalRedBright, contentColor = Ivory),
                modifier = Modifier.testTag("confirm_restart_button")
            ) {
                Text(strings.confirm)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancel, color = Silver)
            }
        }
    )
}

@Composable
fun ResignConfirmationDialog(
    strings: LionoraStrings,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RoyalNavySurface,
        titleContentColor = RoyalGold,
        textContentColor = Ivory,
        icon = {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = RoyalRedBright
            )
        },
        title = { Text(strings.resignConfirmTitle, style = MaterialTheme.typography.headlineMedium) },
        text = { Text(strings.resignConfirmBody, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = RoyalRedBright, contentColor = Ivory),
                modifier = Modifier.testTag("confirm_resign_button")
            ) {
                Text(strings.resign)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(strings.cancel, color = Silver)
            }
        }
    )
}

@Composable
fun ForestArmyRosterDialog(
    strings: LionoraStrings,
    onDismiss: () -> Unit
) {
    val galleryItems = listOf(
        Triple(com.example.R.drawable.img_capture4_armies, "${strings.royalGoldArmy} vs ${strings.royalSilverArmy}", strings.kingdomRoster),
        Triple(com.example.R.drawable.img_capture3_royals, "${strings.pieceName(PieceType.KING)} & ${strings.pieceName(PieceType.QUEEN)}", strings.royalGoldArmy),
        Triple(com.example.R.drawable.img_capture2_kingdom, strings.appName, strings.tagline),
        Triple(com.example.R.drawable.img_capture1_menu, strings.motto, strings.royalGallery)
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(RoyalNavySurface)
                .border(2.dp, RoyalGold, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Text(
                text = strings.royalGallery,
                style = MaterialTheme.typography.headlineMedium,
                color = RoyalGold
            )
            Spacer(modifier = Modifier.height(10.dp))

            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(galleryItems) { (resId, title, subtitle) ->
                    Column(
                        modifier = Modifier
                            .width(235.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoyalNavyCard)
                            .border(1.5.dp, RoyalGold.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
                    ) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = resId),
                            contentDescription = title,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        )
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Ivory,
                                maxLines = 1
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalGold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(PieceType.entries) { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(RoyalNavyCard)
                            .border(1.dp, RoyalNavyBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Canvas(modifier = Modifier.size(44.dp)) {
                            drawAnimalPiece(
                                army = ArmyColor.ROYAL_GOLD,
                                type = type,
                                baseCenter = Offset(size.width / 2f, size.height * 0.88f),
                                unitSize = size.minDimension * 0.84f,
                                is3DStyle = true
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Canvas(modifier = Modifier.size(44.dp)) {
                            drawAnimalPiece(
                                army = ArmyColor.ROYAL_SILVER,
                                type = type,
                                baseCenter = Offset(size.width / 2f, size.height * 0.88f),
                                unitSize = size.minDimension * 0.84f,
                                is3DStyle = true
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.pieceName(type),
                                style = MaterialTheme.typography.titleMedium,
                                color = Ivory
                            )
                            Text(
                                text = "${strings.royalGoldArmy} vs ${strings.royalSilverArmy}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Silver
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
            ) {
                Text(strings.close)
            }
        }
    }
}

@Composable
fun MoveHistorySheetDialog(
    moves: List<ChessMove>,
    strings: LionoraStrings,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(RoyalNavySurface)
                .border(1.5.dp, RoyalGold, RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            MoveHistoryPanel(
                moves = moves,
                strings = strings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 220.dp, max = 380.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
            ) {
                Text(strings.close)
            }
        }
    }
}
