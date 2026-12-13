
package com.sd.nithyadharma.game.templerun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive

private val ArenaColor = Color(0xFF172D27)
private val TempleColor = Color(0xFFE6C27A)
private val PlayerColor = Color(0xFF70D69A)
private val GhostColor = Color(0xFFE77979)

@Composable
fun TempleRunScreen(
    modifier: Modifier = Modifier
) {
    var gameState by remember {
        mutableStateOf(TempleRunEngine.restart())
    }

    var direction by remember {
        mutableStateOf(GameDirection.STOP)
    }

    // Game loop
    LaunchedEffect(gameState.status, direction) {
        if (gameState.status == GameStatus.PLAYING) {
            var currentState = gameState
            var previousFrame = 0L

            while (isActive) {
                withFrameNanos { frameTime ->

                    if (previousFrame != 0L) {
                        val deltaTime = (
                                (frameTime - previousFrame) / 1_000_000_000f
                                ).coerceAtMost(0.05f)

                        currentState = TempleRunEngine.step(
                            currentState,
                            direction,
                            deltaTime
                        )

                        gameState = currentState
                    }

                    previousFrame = frameTime
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(ArenaColor)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "TEMPLE QUEST",
                color = TempleColor,
                fontSize = 18.sp
            )

            Text(
                "Points: ${gameState.points}",
                color = PlayerColor,
                fontSize = 15.sp
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "Temples: ${gameState.collectedTemples.size}/${TempleRunData.temples.size}",
                color = Color.White,
                fontSize = 12.sp
            )

            Text(
                if (gameState.isSafe) "SAFE ZONE" else "OUTSIDE",
                color = if (gameState.isSafe) PlayerColor else GhostColor,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        // Game arena
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF29483B))
        ) {
            val w = size.width
            val h = size.height
            val unit = size.minDimension

            fun position(point: GamePoint) =
                Offset(point.x * w, point.y * h)

            // Arena paths
            val pathColor = Color(0xFF718B70)

            drawLine(
                pathColor,
                position(GamePoint(0.18f, 0.22f)),
                position(GamePoint(0.82f, 0.22f)),
                strokeWidth = 5.dp.toPx()
            )

            drawLine(
                pathColor,
                position(GamePoint(0.18f, 0.22f)),
                position(GamePoint(0.18f, 0.65f)),
                strokeWidth = 5.dp.toPx()
            )

            drawLine(
                pathColor,
                position(GamePoint(0.82f, 0.22f)),
                position(GamePoint(0.82f, 0.65f)),
                strokeWidth = 5.dp.toPx()
            )

            drawLine(
                pathColor,
                position(GamePoint(0.18f, 0.65f)),
                position(GamePoint(0.82f, 0.65f)),
                strokeWidth = 5.dp.toPx()
            )

            // Temples
            TempleRunData.temples.forEach { temple ->

                val center = position(temple.position)
                val collected = temple.id in gameState.collectedTemples

                drawCircle(
                    color = if (collected)
                        PlayerColor.copy(alpha = 0.18f)
                    else
                        TempleColor.copy(alpha = 0.20f),
                    radius = unit * TempleRunData.safeRadius,
                    center = center
                )

                drawCircle(
                    color = if (collected) PlayerColor else TempleColor,
                    radius = unit * 0.027f,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )

                drawCircle(
                    color = if (collected) PlayerColor else TempleColor,
                    radius = unit * 0.012f,
                    center = center
                )

                // Temple number
                val paint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 11.sp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }

                drawContext.canvas.nativeCanvas.drawText(
                    temple.id.toString(),
                    center.x,
                    center.y + unit * 0.065f,
                    paint
                )
            }

            // Ghost
            drawCircle(
                color = GhostColor.copy(alpha = 0.25f),
                radius = unit * 0.035f,
                center = position(gameState.ghost)
            )

            drawCircle(
                color = GhostColor,
                radius = unit * 0.020f,
                center = position(gameState.ghost)
            )

            // Player
            drawCircle(
                color = PlayerColor.copy(alpha = 0.25f),
                radius = unit * 0.035f,
                center = position(gameState.player)
            )

            drawCircle(
                color = PlayerColor,
                radius = unit * 0.020f,
                center = position(gameState.player)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Temple legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TempleRunData.temples.forEach { temple ->
                val collected = temple.id in gameState.collectedTemples

                Text(
                    text = "${temple.id}. ${temple.name.substringBefore(" Temple")}",
                    color = if (collected) PlayerColor else TempleColor,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        // Game status
        when (gameState.status) {
            GameStatus.READY -> Text(
                "Collect all temples. Escape the ghost!",
                color = Color.White,
                fontSize = 12.sp
            )

            GameStatus.WON -> Text(
                "You conquered all temples!",
                color = PlayerColor,
                fontSize = 14.sp
            )

            GameStatus.LOST -> Text(
                "The ghost caught you! Try again.",
                color = GhostColor,
                fontSize = 14.sp
            )

            GameStatus.PLAYING -> Text(
                if (gameState.isSafe) "You are safe inside a temple"
                else "Keep moving!",
                color = Color.White,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(8.dp))

        // Direction controls
        DirectionControls(
            enabled = gameState.status == GameStatus.PLAYING,
            onDirection = { direction = it }
        )

        Spacer(Modifier.height(8.dp))

        // Start / restart
        Button(
            onClick = {
                direction = GameDirection.STOP
                gameState = TempleRunEngine.restart()
                gameState = TempleRunEngine.start(gameState)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = TempleColor,
                contentColor = ArenaColor
            )
        ) {
            Text(
                when (gameState.status) {
                    GameStatus.READY -> "Start Game"
                    GameStatus.PLAYING -> "Restart"
                    else -> "Play Again"
                }
            )
        }
    }
}

@Composable
private fun DirectionControls(
    enabled: Boolean,
    onDirection: (GameDirection) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DirectionButton("▲", GameDirection.UP, enabled, onDirection)

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DirectionButton("◀", GameDirection.LEFT, enabled, onDirection)
            DirectionButton("■", GameDirection.STOP, enabled, onDirection)
            DirectionButton("▶", GameDirection.RIGHT, enabled, onDirection)
        }

        DirectionButton("▼", GameDirection.DOWN, enabled, onDirection)
    }
}

@Composable
private fun DirectionButton(
    label: String,
    direction: GameDirection,
    enabled: Boolean,
    onDirection: (GameDirection) -> Unit
) {
    Button(
        onClick = { onDirection(direction) },
        enabled = enabled,
        modifier = Modifier.size(48.dp),
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF496B59)
        )
    ) {
        Text(label, fontSize = 18.sp)
    }
}
