package net.mx1d.bedwars.arena

import kotlin.math.floor

class BuildArea(arena: Arena, margin: Int, height: Int, depth: Int, private val protectRadius: Double) {
    private val minX = floor(arena.landmarks.minOf { it.x }).toInt() - margin
    private val maxX = floor(arena.landmarks.maxOf { it.x }).toInt() + margin
    private val minZ = floor(arena.landmarks.minOf { it.z }).toInt() - margin
    private val maxZ = floor(arena.landmarks.maxOf { it.z }).toInt() + margin
    private val maxY = floor(arena.bases.values.maxOf { it.spawn.y }).toInt() + height

    // falling below this kills the player
    val voidY = floor(arena.landmarks.minOf { it.y }).toInt() - depth

    val centerX = (minX + maxX + 1) / 2.0
    val centerZ = (minZ + maxZ + 1) / 2.0
    val width = maxOf(maxX - minX, maxZ - minZ) + 1.0

    private val guarded = arena.bases.values.flatMap { listOf(it.spawn, it.forge, it.shop, it.upgrades) } + arena.diamonds + arena.emeralds

    fun contains(x: Int, y: Int, z: Int) = x in minX..maxX && z in minZ..maxZ && y in voidY..maxY

    fun isGuarded(x: Int, y: Int, z: Int) =
        guarded.any { it.distanceSquared(x + 0.5, y.toDouble(), z + 0.5) < protectRadius * protectRadius }
}
