package net.mx1d.bedwars.game

import io.papermc.paper.math.BlockPosition
import io.papermc.paper.math.Position
import org.bukkit.block.Block

class PlacedBlocks {
    private val positions = hashSetOf<BlockPosition>()

    fun add(block: Block) = positions.add(position(block))

    fun remove(block: Block) = positions.remove(position(block))

    operator fun contains(block: Block) = position(block) in positions

    private fun position(block: Block) = Position.block(block.x, block.y, block.z)
}
