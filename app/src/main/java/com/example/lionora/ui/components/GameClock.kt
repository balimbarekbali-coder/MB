package com.example.lionora.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.ChessPiece
import com.example.lionora.engine.PieceType
import com.example.lionora.engine.TimeControlOption
import com.example.lionora.ui.pieces.drawAnimalPiece
import com.example.ui.theme.Ivory
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalRedBright
import com.example.ui.theme.Silver
import java.util.Locale

@Composable
fun GameClockBanner(
    army: ArmyColor,
    armyTitle: String,
    isActiveTurn: Boolean,
    remainingMillis: Long,
    timeControl: TimeControlOption,
    capturedPieces: List<ChessPiece>,
    materialAdvantage: Int,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        isActiveTurn && army == ArmyColor.ROYAL_GOLD -> RoyalGold
        isActiveTurn && army == ArmyColor.ROYAL_SILVER -> Silver
        else -> RoyalNavyCard
    }
    val badgeColor = if (army == ArmyColor.ROYAL_GOLD) RoyalGold else Silver
    val isLowTime = timeControl != TimeControlOption.UNLIMITED && remainingMillis in 1L..20_000L

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActiveTurn) RoyalNavyCard else RoyalNavyDeep.copy(alpha = 0.85f))
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // Mini sculpted King emblem
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (army == ArmyColor.ROYAL_GOLD) RoyalNavyDeep else RoyalBlue.copy(alpha = 0.35f))
                    .border(1.dp, badgeColor.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(26.dp)) {
                    drawAnimalPiece(
                        army = army,
                        type = PieceType.KING,
                        baseCenter = Offset(size.width / 2f, size.height * 0.88f),
                        unitSize = size.minDimension * 0.82f,
                        is3DStyle = false,
                        reducedEffects = true
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = armyTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isActiveTurn) Ivory else Silver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActiveTurn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                    }
                }

                // Captured enemy pieces & material lead
                if (capturedPieces.isNotEmpty() || materialAdvantage > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        capturedPieces.take(8).forEach { cap ->
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawAnimalPiece(
                                    army = cap.army,
                                    type = cap.type,
                                    baseCenter = Offset(size.width / 2f, size.height * 0.88f),
                                    unitSize = size.minDimension * 0.78f,
                                    is3DStyle = false,
                                    reducedEffects = true
                                )
                            }
                        }
                        if (capturedPieces.size > 8) {
                            Text(
                                text = "+${capturedPieces.size - 8}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Silver
                            )
                        }
                        if (materialAdvantage > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "+$materialAdvantage",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Digital Royal Clock pill
        val clockText = if (timeControl == TimeControlOption.UNLIMITED) {
            "∞"
        } else {
            formatClockMillis(remainingMillis)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(
                    when {
                        isLowTime -> RoyalRedBright.copy(alpha = 0.25f)
                        isActiveTurn -> RoyalNavyDeep
                        else -> RoyalNavyDeep.copy(alpha = 0.55f)
                    }
                )
                .border(
                    1.dp,
                    if (isLowTime) RoyalRedBright else borderColor.copy(alpha = 0.5f),
                    RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = clockText,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = when {
                    isLowTime -> RoyalRedBright
                    isActiveTurn -> Ivory
                    else -> Silver
                }
            )
        }
    }
}

fun formatClockMillis(millis: Long): String {
    val totalSeconds = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
