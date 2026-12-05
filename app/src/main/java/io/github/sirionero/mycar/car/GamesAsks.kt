package io.github.sirionero.mycar.car

import io.github.sirionero.mycar.MyCarLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * A game the phone asked to show on the car's screen ("Play on the car" in Settings > Games): the
 * car's screen turns to Games, which opens it. Only while a car's screen is up ([carUp]).
 */
internal object GamesAsks {

    private val flow = MutableStateFlow<String?>(null)

    @Volatile private var screens = 0

    /** The game's id, until Games takes it. */
    val asked: StateFlow<String?> = flow.asStateFlow()

    /** Whether a car's screen is up to show a game. */
    val carUp: Boolean get() = screens > 0

    /** From the phone: false with no car's screen up. */
    fun ask(id: String): Boolean {
        if (!carUp) return false
        flow.value = id
        MyCarLog.i("games: the phone asked the car's screen for $id")
        return true
    }

    fun taken(id: String) {
        flow.compareAndSet(id, null)
    }

    /** On a car's screen, for as long as it's up: turns it to Games for a game the phone sends. */
    suspend fun watch(navigator: CarNavigator) {
        screens++
        try {
            flow.collect { id ->
                if (id == null) return@collect
                val at = navigator.trail.indexOfLast { it.screen == GAMES }
                if (at >= 0) navigator.jumpTo(at) else navigator.open(GAMES.id)
            }
        } finally {
            screens--
        }
    }

    private val GAMES = CarScreen.App("games")
}
