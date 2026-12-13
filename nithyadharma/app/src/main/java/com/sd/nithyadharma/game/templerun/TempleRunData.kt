
package com.sd.nithyadharma.game.templerun

import com.sd.nithyadharma.game.templerun.TempleRunData.distance

data class GamePoint(
    val x: Float,
    val y: Float
)

data class Temple(
    val id: Int,
    val name: String,
    val position: GamePoint,
    val weight: Int
)

enum class GameDirection {
    UP, DOWN, LEFT, RIGHT, STOP
}

enum class GameStatus {
    READY, PLAYING, WON, LOST
}

data class TempleRunState(
    val player: GamePoint = GamePoint(0.50f, 0.82f),
    val ghost: GamePoint = GamePoint(0.50f, 0.98f),
    val points: Int = 100,
    val collectedTemples: Set<Int> = emptySet(),
    val runSeconds: Float = 0f,
    val status: GameStatus = GameStatus.READY
) {
    val remainingTemples: Int
        get() = TempleRunData.temples.size - collectedTemples.size

    val isSafe: Boolean
        get() = TempleRunData.temples.any {
            distance(player, it.position) < TempleRunData.safeRadius
        }
}

object TempleRunData {

    const val safeRadius = 0.075f

    val temples = listOf(
        Temple(
            id = 1,
            name = "Shiva Temple",
            position = GamePoint(0.18f, 0.22f),
            weight = 2
        ),
        Temple(
            id = 2,
            name = "Vishnu Temple",
            position = GamePoint(0.82f, 0.22f),
            weight = 3
        ),
        Temple(
            id = 3,
            name = "Devi Temple",
            position = GamePoint(0.18f, 0.65f),
            weight = 2
        ),
        Temple(
            id = 4,
            name = "Murugan Temple",
            position = GamePoint(0.82f, 0.65f),
            weight = 5
        )
    )

    fun distance(a: GamePoint, b: GamePoint): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}
