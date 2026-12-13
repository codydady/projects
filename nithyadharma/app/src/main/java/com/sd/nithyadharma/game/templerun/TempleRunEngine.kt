
package com.sd.nithyadharma.game.templerun

import kotlin.math.sqrt

object TempleRunEngine {

    private const val playerBaseSpeed = 0.24f
    private const val ghostSpeed = 0.13f
    private const val pointsPerMapUnit = 100f
    private const val catchDistance = 0.025f

    fun start(state: TempleRunState): TempleRunState {
        return state.copy(status = GameStatus.PLAYING)
    }

    fun restart(): TempleRunState {
        return TempleRunState()
    }

    fun step(
        state: TempleRunState,
        direction: GameDirection,
        deltaTime: Float
    ): TempleRunState {

        if (state.status != GameStatus.PLAYING) return state

        var player = state.player
        var ghost = state.ghost
        var points = state.points
        var runSeconds = state.runSeconds
        val collected = state.collectedTemples.toMutableSet()

        // Player movement
        if (direction != GameDirection.STOP && points > 0) {

            runSeconds += deltaTime

            // Running gradually becomes slower.
            val speedFactor = (1f - runSeconds * 0.025f)
                .coerceIn(0.45f, 1f)

            val distance = playerBaseSpeed * speedFactor * deltaTime

            val next = when (direction) {
                GameDirection.UP ->
                    player.copy(y = player.y - distance)

                GameDirection.DOWN ->
                    player.copy(y = player.y + distance)

                GameDirection.LEFT ->
                    player.copy(x = player.x - distance)

                GameDirection.RIGHT ->
                    player.copy(x = player.x + distance)

                GameDirection.STOP -> player
            }

            val bounded = GamePoint(
                x = next.x.coerceIn(0.04f, 0.96f),
                y = next.y.coerceIn(0.04f, 0.96f)
            )

            val travelled = TempleRunData.distance(player, bounded)

            points = (points - (travelled * pointsPerMapUnit).toInt())
                .coerceAtLeast(0)

            player = bounded
        } else {
            runSeconds = 0f
        }

        // Collect temples and receive rewards.
        TempleRunData.temples.forEach { temple ->
            if (
                temple.id !in collected &&
                TempleRunData.distance(player, temple.position) <
                TempleRunData.safeRadius
            ) {
                collected.add(temple.id)
                points += temple.weight * 50
            }
        }

        // Ghost follows the player.
        val dx = player.x - ghost.x
        val dy = player.y - ghost.y
        val distance = sqrt(dx * dx + dy * dy)

        if (distance > 0.001f) {
            val move = ghostSpeed * deltaTime

            ghost = GamePoint(
                x = ghost.x + (dx / distance) * move,
                y = ghost.y + (dy / distance) * move
            )
        }

        val updated = state.copy(
            player = player,
            ghost = ghost,
            points = points,
            collectedTemples = collected,
            runSeconds = runSeconds
        )

        // Victory
        if (collected.size == TempleRunData.temples.size) {
            return updated.copy(status = GameStatus.WON)
        }

        // Ghost catches player outside a safe zone.
        if (
            !updated.isSafe &&
            TempleRunData.distance(player, ghost) < catchDistance
        ) {
            return updated.copy(status = GameStatus.LOST)
        }

        // No points left and not in a temple.
        if (points <= 0 && !updated.isSafe) {
            return updated.copy(status = GameStatus.LOST)
        }

        return updated
    }
}
