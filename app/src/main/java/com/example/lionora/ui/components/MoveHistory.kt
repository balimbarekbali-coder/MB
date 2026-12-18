package com.example.lionora.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lionora.engine.ChessMove
import com.example.lionora.i18n.LionoraStrings
import com.example.ui.theme.Ivory
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyCard
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.Silver

@Composable
fun MoveHistoryInlineStrip(
    moves: List<ChessMove>,
    emptyText: String,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(moves.size) {
        if (moves.isNotEmpty()) {
            listState.animateScrollToItem(moves.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(RoyalNavyDeep.copy(alpha = 0.8f))
            .border(1.dp, RoyalNavyBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("move_history_strip")
    ) {
        if (moves.isEmpty()) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodyMedium,
                color = Silver.copy(alpha = 0.78f),
                maxLines = 1
            )
        } else {
            LazyRow(
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                itemsIndexed(moves) { idx, move ->
                    val moveNum = (idx / 2) + 1
                    val isGold = idx % 2 == 0
                    val label = if (isGold) "$moveNum. ${move.san}" else move.san
                    val isLast = idx == moves.lastIndex
                    Text(
                        text = label,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                        color = if (isLast) RoyalGold else Ivory.copy(alpha = 0.88f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isLast) RoyalNavyCard else RoyalNavyDeep)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MoveHistoryPanel(
    moves: List<ChessMove>,
    strings: LionoraStrings,
    modifier: Modifier = Modifier
) {
    val pairs = moves.chunked(2)
    val listState = rememberLazyListState()
    LaunchedEffect(pairs.size) {
        if (pairs.isNotEmpty()) {
            listState.animateScrollToItem(pairs.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RoyalNavyDeep.copy(alpha = 0.9f))
            .border(1.dp, RoyalNavyBorder, RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("move_history_panel")
    ) {
        Text(
            text = strings.moveHistory,
            style = MaterialTheme.typography.titleMedium,
            color = RoyalGold
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (pairs.isEmpty()) {
            Text(
                text = strings.noMovesYet,
                style = MaterialTheme.typography.bodyMedium,
                color = Silver.copy(alpha = 0.78f)
            )
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(pairs) { index, pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (index % 2 == 0) RoyalNavyCard.copy(alpha = 0.45f) else RoyalNavyDeep)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}.",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = RoyalGold,
                            modifier = Modifier.width(34.dp)
                        )
                        Text(
                            text = pair[0].san,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = Ivory,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = pair.getOrNull(1)?.san ?: "",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = Silver,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
