package net.mx1d.bedwars.game

enum class GameState {
    WAITING, STARTING, PLAYING, ENDING, CLOSED;

    val isLobby get() = this == WAITING || this == STARTING

    fun canBecome(next: GameState) = when (this) {
        WAITING -> next == STARTING || next == CLOSED
        STARTING -> next == WAITING || next == PLAYING || next == CLOSED
        PLAYING -> next == ENDING || next == CLOSED
        ENDING -> next == CLOSED
        CLOSED -> false
    }
}
