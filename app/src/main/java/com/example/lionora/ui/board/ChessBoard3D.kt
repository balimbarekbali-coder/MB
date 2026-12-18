package com.example.lionora.ui.board

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import com.example.lionora.data.RoyalShopTheme
import com.example.lionora.engine.ArmyColor
import com.example.lionora.engine.ChessMove
import com.example.lionora.engine.ChessPiece
import com.example.lionora.engine.GameStatus
import com.example.lionora.engine.Square
import com.example.lionora.ui.pieces.drawAnimalPiece
import com.example.ui.theme.EmeraldGlow
import com.example.ui.theme.Ivory
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDark
import com.example.ui.theme.RoyalGoldLight
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyBorder
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalRedBright
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Camera3DState(
    val yawDegrees: Float = 0f,
    val pitchDegrees: Float = 44f,
    val zoom: Float = 1.0f
)

private data class ProjectedPoint(val x: Float, val y: Float, val depth: Float)

/**
 * Interactive 3D perspective chessboard rendered with hardware-accelerated Canvas.
 * Supports smooth orbit rotation, pinch zoom, analytical raycast + 3D piece hitbox picking,
 * depth-sorted animal pieces, animated parabolic piece leaps, and check/last-move/legal highlights.
 */
@Composable
fun ChessBoard3D(
    board: Map<Square, ChessPiece>,
    selectedSquare: Square?,
    legalTargets: Set<Square>,
    lastMove: ChessMove?,
    inCheckKingSquare: Square?,
    gameStatus: GameStatus,
    flipped: Boolean,
    cameraResetTrigger: Int,
    reducedEffects: Boolean,
    onSquareTapped: (Square) -> Unit,
    modifier: Modifier = Modifier,
    boardTheme: RoyalShopTheme = RoyalShopTheme.CLASSIC_NAVY
) {
    var targetYaw by remember { mutableFloatStateOf(if (flipped) 180f else 0f) }
    var targetPitch by remember { mutableFloatStateOf(46f) }
    var targetZoom by remember { mutableFloatStateOf(1.0f) }

    LaunchedEffect(flipped) {
        targetYaw = if (flipped) 180f else 0f
    }

    LaunchedEffect(cameraResetTrigger) {
        if (cameraResetTrigger > 0) {
            targetYaw = if (flipped) 180f else 0f
            targetPitch = 46f
            targetZoom = 1.0f
        }
    }

    val animYawState = animateFloatAsState(
        targetValue = targetYaw,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.82f),
        label = "yaw"
    )
    val animPitchState = animateFloatAsState(
        targetValue = targetPitch,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.82f),
        label = "pitch"
    )
    val animZoomState = animateFloatAsState(
        targetValue = targetZoom,
        animationSpec = spring(stiffness = 260f, dampingRatio = 0.85f),
        label = "zoom"
    )

    // Smooth parabolic piece movement animation for latest move
    val moveAnim = remember { Animatable(1f) }
    var animatedMove by remember { mutableStateOf<ChessMove?>(null) }
    LaunchedEffect(lastMove) {
        if (lastMove != null) {
            animatedMove = lastMove
            moveAnim.snapTo(0f)
            moveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            )
            animatedMove = null
        }
    }

    // Only pulse at 60fps while a king is actively in check
    val shouldPulseCheck = inCheckKingSquare != null && !gameStatus.isGameOver
    val checkPulseState = if (shouldPulseCheck) {
        val infiniteTransition = rememberInfiniteTransition(label = "checkPulse")
        infiniteTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(
                animation = tween(750),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
    } else {
        remember { mutableFloatStateOf(0.78f) }
    }

    val latestBoard by rememberUpdatedState(board)
    val latestLegalTargets by rememberUpdatedState(legalTargets)
    val latestOnSquareTapped by rememberUpdatedState(onSquareTapped)

    val tilePath = remember { Path() }
    val coordPaint = remember {
        android.graphics.Paint().apply {
            color = android.graphics.Color.argb(220, 214, 166, 66)
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("chessboard_3d")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val downPos = firstDown.position
                    var lastPos = downPos
                    var maxDistFromDown = 0f
                    var didDrag = false
                    var prevCentroid = downPos
                    var prevSpan = 0f
                    var currentlyMultiTouch = false
                    var hadMultiTouch = false
                    var cancelled = false
                    val tapSlop = maxOf(viewConfiguration.touchSlop, 18f)

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            val lifted = event.changes.firstOrNull { it.id == firstDown.id }
                            if (lifted != null) {
                                lastPos = lifted.position
                                val d = hypot(lastPos.x - downPos.x, lastPos.y - downPos.y)
                                if (d > maxDistFromDown) maxDistFromDown = d
                                if (lifted.isConsumed) cancelled = true
                            }
                            break
                        }

                        if (pressed.size >= 2) {
                            currentlyMultiTouch = true
                            hadMultiTouch = true
                            var sumX = 0f
                            var sumY = 0f
                            for (p in pressed) {
                                sumX += p.position.x
                                sumY += p.position.y
                            }
                            val centroid = Offset(sumX / pressed.size, sumY / pressed.size)
                            val span = hypot(
                                pressed[0].position.x - pressed[1].position.x,
                                pressed[0].position.y - pressed[1].position.y
                            )
                            if (prevSpan > 1f && span > 1f) {
                                targetZoom = (targetZoom * (span / prevSpan)).coerceIn(0.75f, 1.55f)
                            }
                            val pan = centroid - prevCentroid
                            if (hypot(pan.x, pan.y) < 120f) {
                                targetYaw = (targetYaw - pan.x * 0.35f) % 360f
                                targetPitch = (targetPitch + pan.y * 0.25f).coerceIn(24f, 76f)
                            }
                            prevCentroid = centroid
                            prevSpan = span
                            event.changes.forEach { it.consume() }
                        } else {
                            val change = pressed.first()
                            lastPos = change.position
                            val distFromDown = hypot(lastPos.x - downPos.x, lastPos.y - downPos.y)
                            if (distFromDown > maxDistFromDown) maxDistFromDown = distFromDown
                            val delta = change.positionChange()
                            if (currentlyMultiTouch) {
                                prevCentroid = change.position
                                prevSpan = 0f
                                currentlyMultiTouch = false
                            } else if (didDrag || maxDistFromDown > tapSlop) {
                                didDrag = true
                                targetYaw = (targetYaw - delta.x * 0.35f) % 360f
                                targetPitch = (targetPitch + delta.y * 0.25f).coerceIn(24f, 76f)
                                change.consume()
                            }
                        }
                    }

                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    if (!cancelled && !hadMultiTouch && !didDrag && maxDistFromDown <= tapSlop && w > 0f && h > 0f) {
                        val tapped = hitTestBoardSquare(
                            tap = lastPos,
                            width = w,
                            height = h,
                            yawDeg = animYawState.value,
                            pitchDeg = animPitchState.value,
                            zoom = animZoomState.value,
                            board = latestBoard,
                            legalTargets = latestLegalTargets
                        )
                        if (tapped != null) {
                            latestOnSquareTapped(tapped)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val animYaw = animYawState.value
            val animPitch = animPitchState.value
            val animZoom = animZoomState.value
            val checkPulse = checkPulseState.value

            val proj = ProjectionContext(
                width = size.width,
                height = size.height,
                yawDeg = animYaw,
                pitchDeg = animPitch,
                zoom = animZoom
            )

            // 1. Royal atmospheric spotlight beneath board
            if (!reducedEffects) {
                val center = proj.project(0f, 0f, -0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(RoyalGold.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(center.x, center.y),
                        radius = minOf(size.width, size.height) * 0.56f
                    ),
                    radius = minOf(size.width, size.height) * 0.56f,
                    center = Offset(center.x, center.y)
                )
            }

            // 2. Extruded 3D Royal Board Frame
            drawBoardFrame3D(proj, reducedEffects, boardTheme)

            // 3. 64 Individual 3D Squares + Highlights
            for (rank in 0..7) {
                for (file in 0..7) {
                    val sq = Square(rank, file)
                    val x0 = file - 4f
                    val x1 = file - 3f
                    val y0 = rank - 4f
                    val y1 = rank - 3f

                    val p00 = proj.project(x0, y0, 0f)
                    val p10 = proj.project(x1, y0, 0f)
                    val p11 = proj.project(x1, y1, 0f)
                    val p01 = proj.project(x0, y1, 0f)

                    tilePath.reset()
                    tilePath.moveTo(p00.x, p00.y)
                    tilePath.lineTo(p10.x, p10.y)
                    tilePath.lineTo(p11.x, p11.y)
                    tilePath.lineTo(p01.x, p01.y)
                    tilePath.close()

                    val baseColor = if (sq.isLightSquare) boardTheme.lightSquare else boardTheme.darkSquare
                    drawPath(tilePath, color = baseColor)

                    // Last move highlight
                    if (lastMove != null && (lastMove.from == sq || lastMove.to == sq)) {
                        drawPath(tilePath, color = RoyalGold.copy(alpha = 0.36f))
                    }

                    // Selected square highlight
                    if (selectedSquare == sq) {
                        drawPath(tilePath, color = RoyalGoldLight.copy(alpha = 0.48f))
                        drawPath(tilePath, color = RoyalGoldLight, style = Stroke(width = 3f))
                    }

                    // Check / Checkmate pulse
                    if (inCheckKingSquare == sq) {
                        val alpha = if (gameStatus.isGameOver) 0.78f else checkPulse
                        drawPath(tilePath, color = RoyalRedBright.copy(alpha = alpha * 0.7f))
                        drawPath(tilePath, color = RoyalRedBright, style = Stroke(width = 4f))
                    }

                    // Legal target indicator
                    if (sq in legalTargets) {
                        val centerSq = proj.project(file - 3.5f, rank - 3.5f, 0.02f)
                        val isCapture = board[sq] != null
                        val dotRadius = proj.scaleAt(centerSq.depth) * (if (isCapture) 0.36f else 0.16f)
                        if (isCapture) {
                            drawCircle(
                                color = RoyalRedBright.copy(alpha = 0.85f),
                                radius = dotRadius,
                                center = Offset(centerSq.x, centerSq.y),
                                style = Stroke(width = maxOf(3f, dotRadius * 0.22f))
                            )
                        } else {
                            drawCircle(
                                color = EmeraldGlow.copy(alpha = 0.88f),
                                radius = dotRadius,
                                center = Offset(centerSq.x, centerSq.y)
                            )
                        }
                    }

                    drawPath(tilePath, color = RoyalNavyDeep.copy(alpha = 0.25f), style = Stroke(width = 1f))
                }
            }

            // 4. Coordinates along board rim
            drawBoardCoordinates3D(proj, coordPaint)

            // 5. Depth-sorted 3D Animal Pieces
            data class RenderPiece(
                val piece: ChessPiece,
                val wx: Float,
                val wy: Float,
                val wz: Float,
                val depth: Float,
                val isSelected: Boolean
            )

            val renderList = ArrayList<RenderPiece>(board.size)
            val activeAnim = animatedMove
            val animProgress = moveAnim.value

            for ((sq, piece) in board) {
                var wx = sq.file - 3.5f
                var wy = sq.rank - 3.5f
                var wz = 0.02f

                if (activeAnim != null && sq == activeAnim.to && animProgress < 1f) {
                    val fx = activeAnim.from.file - 3.5f
                    val fy = activeAnim.from.rank - 3.5f
                    wx = fx + (wx - fx) * animProgress
                    wy = fy + (wy - fy) * animProgress
                    wz = 0.02f + sin(animProgress * PI).toFloat() * 0.85f
                }

                val p = proj.project(wx, wy, wz)
                renderList.add(
                    RenderPiece(
                        piece = piece,
                        wx = wx,
                        wy = wy,
                        wz = wz,
                        depth = p.depth,
                        isSelected = selectedSquare == sq
                    )
                )
            }

            // Sort back-to-front (largest depth first, smallest depth drawn last on top)
            renderList.sortByDescending { it.depth }

            for (item in renderList) {
                val base = proj.project(item.wx, item.wy, item.wz)
                val unit = proj.scaleAt(base.depth) * 0.94f
                drawAnimalPiece(
                    army = item.piece.army,
                    type = item.piece.type,
                    baseCenter = Offset(base.x, base.y),
                    unitSize = unit,
                    isSelected = item.isSelected,
                    is3DStyle = true,
                    reducedEffects = reducedEffects
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBoardFrame3D(
    proj: ProjectionContext,
    reducedEffects: Boolean,
    boardTheme: RoyalShopTheme
) {
    val outer = 4.48f
    val inner = 4.02f
    val thickness = 0.42f

    // Top rim corners
    val tl = proj.project(-outer, outer, 0f)
    val tr = proj.project(outer, outer, 0f)
    val br = proj.project(outer, -outer, 0f)
    val bl = proj.project(-outer, -outer, 0f)

    // Bottom rim corners
    val tlB = proj.project(-outer, outer, -thickness)
    val trB = proj.project(outer, outer, -thickness)
    val brB = proj.project(outer, -outer, -thickness)
    val blB = proj.project(-outer, -outer, -thickness)

    // Drop shadow slab
    if (!reducedEffects) {
        val shadowPath = Path().apply {
            moveTo(tlB.x, tlB.y + 16f)
            lineTo(trB.x, trB.y + 16f)
            lineTo(brB.x, brB.y + 16f)
            lineTo(blB.x, blB.y + 16f)
            close()
        }
        drawPath(shadowPath, color = Color.Black.copy(alpha = 0.42f))
    }

    // Draw the 4 extruded side walls (sorted by depth)
    data class SideWall(val path: Path, val avgDepth: Float, val shade: Color)
    val wallShadeA = lerp(boardTheme.frameColor, Color.Black, 0.36f)
    val wallShadeB = lerp(boardTheme.frameColor, Color.Black, 0.22f)
    val wallShadeC = lerp(boardTheme.frameColor, Color.Black, 0.28f)
    val walls = listOf(
        SideWall(
            Path().apply { moveTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(brB.x, brB.y); lineTo(blB.x, blB.y); close() },
            (bl.depth + br.depth) / 2f,
            wallShadeA
        ),
        SideWall(
            Path().apply { moveTo(br.x, br.y); lineTo(tr.x, tr.y); lineTo(trB.x, trB.y); lineTo(brB.x, brB.y); close() },
            (br.depth + tr.depth) / 2f,
            wallShadeB
        ),
        SideWall(
            Path().apply { moveTo(tr.x, tr.y); lineTo(tl.x, tl.y); lineTo(tlB.x, tlB.y); lineTo(trB.x, trB.y); close() },
            (tr.depth + tl.depth) / 2f,
            wallShadeA
        ),
        SideWall(
            Path().apply { moveTo(tl.x, tl.y); lineTo(bl.x, bl.y); lineTo(blB.x, blB.y); lineTo(tlB.x, tlB.y); close() },
            (tl.depth + bl.depth) / 2f,
            wallShadeC
        )
    ).sortedByDescending { it.avgDepth }

    walls.forEach { wall ->
        drawPath(wall.path, color = wall.shade)
        drawPath(wall.path, color = boardTheme.borderAccent.copy(alpha = 0.6f), style = Stroke(width = 1.5f))
    }

    // Top ornate border face
    val framePath = Path().apply {
        moveTo(tl.x, tl.y)
        lineTo(tr.x, tr.y)
        lineTo(br.x, br.y)
        lineTo(bl.x, bl.y)
        close()
    }
    drawPath(framePath, color = boardTheme.frameColor)
    drawPath(framePath, color = boardTheme.borderAccent.copy(alpha = 0.85f), style = Stroke(width = 3f))

    // Inner gold inlay line
    val iTl = proj.project(-inner, inner, 0f)
    val iTr = proj.project(inner, inner, 0f)
    val iBr = proj.project(inner, -inner, 0f)
    val iBl = proj.project(-inner, -inner, 0f)
    val inlay = Path().apply {
        moveTo(iTl.x, iTl.y); lineTo(iTr.x, iTr.y); lineTo(iBr.x, iBr.y); lineTo(iBl.x, iBl.y); close()
    }
    drawPath(inlay, color = boardTheme.borderAccent.copy(alpha = 0.72f), style = Stroke(width = 2.5f))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBoardCoordinates3D(
    proj: ProjectionContext,
    paint: android.graphics.Paint
) {
    val textSizePx = maxOf(18f, minOf(size.width, size.height) * 0.028f)
    paint.textSize = textSizePx

    drawIntoCanvas { canvas ->
        for (i in 0..7) {
            val fileLabel = ('A' + i).toString()
            val pBottom = proj.project(i - 3.5f, -4.25f, 0.01f)
            val pTop = proj.project(i - 3.5f, 4.25f, 0.01f)
            canvas.nativeCanvas.drawText(fileLabel, pBottom.x, pBottom.y + textSizePx * 0.35f, paint)
            canvas.nativeCanvas.drawText(fileLabel, pTop.x, pTop.y + textSizePx * 0.35f, paint)

            val rankLabel = ('1' + i).toString()
            val pLeft = proj.project(-4.25f, i - 3.5f, 0.01f)
            val pRight = proj.project(4.25f, i - 3.5f, 0.01f)
            canvas.nativeCanvas.drawText(rankLabel, pLeft.x, pLeft.y + textSizePx * 0.35f, paint)
            canvas.nativeCanvas.drawText(rankLabel, pRight.x, pRight.y + textSizePx * 0.35f, paint)
        }
    }
}

private class ProjectionContext(
    width: Float,
    height: Float,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float
) {
    private val cx = width * 0.5f
    private val cy = height * 0.53f
    private val yaw = Math.toRadians(yawDeg.toDouble())
    private val pitch = Math.toRadians(pitchDeg.toDouble())
    private val cosY = cos(yaw).toFloat()
    private val sinY = sin(yaw).toFloat()
    private val cosP = cos(pitch).toFloat()
    private val sinP = sin(pitch).toFloat()
    private val camDist = 17.5f
    private val focal = minOf(width, height) * 1.32f * zoom

    fun project(wx: Float, wy: Float, wz: Float): ProjectedPoint {
        // Rotate around vertical Z axis (yaw)
        val x1 = wx * cosY - wy * sinY
        val y1 = wx * sinY + wy * cosY
        val z1 = wz

        // Tilt by pitch around X axis
        // Camera looks toward origin from negative Y / positive Z
        val depth = camDist + y1 * cosP - z1 * sinP
        val safeDepth = maxOf(2.5f, depth)
        val screenYOffset = -(y1 * sinP + z1 * cosP)

        val sx = cx + (x1 / safeDepth) * focal
        val sy = cy + (screenYOffset / safeDepth) * focal
        return ProjectedPoint(sx, sy, safeDepth)
    }

    fun unprojectToBoardPlane(sx: Float, sy: Float): Pair<Float, Float>? {
        // Solve exact ray-plane intersection with wz = 0
        val u = (sx - cx) / focal
        val v = (sy - cy) / focal

        // From projection equations at wz = 0:
        // x1 = u * (camDist + y1 * cosP)
        // -y1 * sinP = v * (camDist + y1 * cosP)
        val denom = sinP + v * cosP
        if (kotlin.math.abs(denom) < 0.05f) return null
        val y1 = -(v * camDist) / denom
        val depth = camDist + y1 * cosP
        if (depth <= 2.0f) return null
        val x1 = u * depth

        // Inverse yaw rotation
        val wx = x1 * cosY + y1 * sinY
        val wy = -x1 * sinY + y1 * cosY
        return wx to wy
    }

    fun scaleAt(depth: Float): Float = (focal / maxOf(2.5f, depth))
}

internal fun hitTestBoardSquare(
    tap: Offset,
    width: Float,
    height: Float,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float,
    board: Map<Square, ChessPiece> = emptyMap(),
    legalTargets: Set<Square> = emptySet()
): Square? {
    if (width <= 0f || height <= 0f) return null
    val proj = ProjectionContext(width, height, yawDeg, pitchDeg, zoom)
    val groundSq = proj.unprojectToBoardPlane(tap.x, tap.y)?.let { (wx, wy) ->
        val file = kotlin.math.floor(wx + 4f).toInt()
        val rank = kotlin.math.floor(wy + 4f).toInt()
        if (rank in 0..7 && file in 0..7) Square(rank, file) else null
    }

    var pieceSq: Square? = null
    if (board.isNotEmpty()) {
        val projectedPieces = board.entries.map { (sq, _) ->
            val base = proj.project(sq.file - 3.5f, sq.rank - 3.5f, 0.02f)
            sq to base
        }.sortedBy { it.second.depth }

        for ((sq, base) in projectedPieces) {
            val unit = proj.scaleAt(base.depth) * 0.94f
            val halfW = unit * 0.36f
            val topY = base.y - unit * 0.90f
            val bottomY = base.y + unit * 0.14f
            if (tap.x in (base.x - halfW)..(base.x + halfW) && tap.y in topY..bottomY) {
                pieceSq = sq
                break
            }
        }
    }

    return when {
        pieceSq != null && pieceSq in legalTargets -> pieceSq
        groundSq != null && groundSq in legalTargets -> groundSq
        else -> pieceSq ?: groundSq
    }
}
