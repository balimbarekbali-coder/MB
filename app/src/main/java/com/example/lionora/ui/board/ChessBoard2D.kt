package com.example.lionora.ui.board

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.engine.ChessMove
import com.example.lionora.engine.ChessPiece
import com.example.lionora.engine.GameStatus
import com.example.lionora.engine.Square
import com.example.lionora.ui.pieces.drawAnimalPiece
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalRedBright

@Composable
fun ChessBoard2D(
    board: Map<Square, ChessPiece>,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    lastMove: ChessMove?,
    inCheckKingSquare: Square?,
    gameStatus: GameStatus,
    flipped: Boolean,
    reducedEffects: Boolean,
    onSquareTapped: (Square) -> Unit,
    modifier: Modifier = Modifier,
    boardTheme: RoyalShopTheme = RoyalShopTheme.CLASSIC_NAVY
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(boardTheme.frameColor)
            .border(2.5.dp, boardTheme.borderAccent, RoundedCornerShape(14.dp))
            .padding(10.dp)
            .testTag("chessboard_2d"),
        contentAlignment = Alignment.Center
    ) {
        val boardPx = constraints.maxWidth.toFloat()
        val sqSize = boardPx / 8f

        val latestFlipped by androidx.compose.runtime.rememberUpdatedState(flipped)
        val latestOnSquareTapped by androidx.compose.runtime.rememberUpdatedState(onSquareTapped)

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val cell = size.width / 8f
                        val col = (offset.x / cell).toInt().coerceIn(0, 7)
                        val row = (offset.y / cell).toInt().coerceIn(0, 7)
                        val isFlipped = latestFlipped
                        val file = if (isFlipped) 7 - col else col
                        val rank = if (isFlipped) row else 7 - row
                        latestOnSquareTapped(Square(rank, file))
                    }
                }
        ) {
            val cell = size.width / 8f

            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (flipped) 7 - col else col
                    val rank = if (flipped) row else 7 - row
                    val sq = Square(rank, file)

                    val topLeft = Offset(col * cell, row * cell)
                    val baseColor = if (sq.isLightSquare) boardTheme.lightSquare else boardTheme.darkSquare
                    drawRect(color = baseColor, topLeft = topLeft, size = Size(cell, cell))

                    if (lastMove != null && (lastMove.from == sq || lastMove.to == sq)) {
                        drawRect(color = RoyalGold.copy(alpha = 0.36f), topLeft = topLeft, size = Size(cell, cell))
                    }

                    if (selectedSquare == sq) {
                        drawRect(color = RoyalGoldLight.copy(alpha = 0.48f), topLeft = topLeft, size = Size(cell, cell))
                        drawRect(
                            color = RoyalGoldLight,
                            topLeft = topLeft,
                            size = Size(cell, cell),
                            style = Stroke(width = 4f)
                        )
                    }

                    if (inCheckKingSquare == sq) {
                        drawRect(
                            color = RoyalRedBright.copy(alpha = 0.65f),
                            topLeft = topLeft,
                            size = Size(cell, cell)
                        )
                    }

                    if (sq in legalTargets) {
                        val center = Offset(topLeft.x + cell / 2f, topLeft.y + cell / 2f)
                        if (board[sq] != null) {
                            drawCircle(
                                color = RoyalRedBright.copy(alpha = 0.85f),
                                radius = cell * 0.42f,
                                center = center,
                                style = Stroke(width = cell * 0.08f)
                            )
                        } else {
                            drawCircle(
                                color = EmeraldGlow.copy(alpha = 0.88f),
                                radius = cell * 0.16f,
                                center = center
                            )
                        }
                    }
                }
            }

            // Coordinate labels on bottom & left edge squares
            val labelPaint = android.graphics.Paint().apply {
                isAntiAlias = true
                textSize = maxOf(14f, cell * 0.22f)
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            }
            drawIntoCanvas { canvas ->
                for (i in 0..7) {
                    val file = if (flipped) 7 - i else i
                    val rank = if (flipped) i else 7 - i
                    val sqBottom = Square(if (flipped) 7 else 0, file)
                    labelPaint.color = if (sqBottom.isLightSquare) boardTheme.darkSquare.toArgb() else boardTheme.lightSquare.toArgb()
                    labelPaint.textAlign = android.graphics.Paint.Align.RIGHT
                    canvas.nativeCanvas.drawText(
                        ('a' + file).toString(),
                        (i + 1) * cell - cell * 0.08f,
                        size.height - cell * 0.08f,
                        labelPaint
                    )

                    val sqLeft = Square(rank, if (flipped) 7 else 0)
                    labelPaint.color = if (sqLeft.isLightSquare) boardTheme.darkSquare.toArgb() else boardTheme.lightSquare.toArgb()
                    labelPaint.textAlign = android.graphics.Paint.Align.LEFT
                    canvas.nativeCanvas.drawText(
                        ('1' + rank).toString(),
                        cell * 0.08f,
                        i * cell + labelPaint.textSize * 1.05f,
                        labelPaint
                    )
                }
            }

            // Draw pieces
            for (row in 0..7) {
                for (col in 0..7) {
                    val file = if (flipped) 7 - col else col
                    val rank = if (flipped) row else 7 - row
                    val sq = Square(rank, file)
                    val piece = board[sq] ?: continue
                    val baseCenter = Offset(col * cell + cell * 0.5f, row * cell + cell * 0.85f)
                    drawAnimalPiece(
                        army = piece.army,
                        type = piece.type,
                        baseCenter = baseCenter,
                        unitSize = cell * 0.82f,
                        isSelected = selectedSquare == sq,
                        is3DStyle = false,
                        reducedEffects = reducedEffects
                    )
                }
            }
        }
    }
}
