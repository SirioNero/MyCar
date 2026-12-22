package io.github.sirionero.mycar.car

import android.content.Context
import io.github.sirionero.mycar.AppLanguage
import io.github.sirionero.mycar.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * "Keyboard": the letters of the car keyboard ([CarKeyboard], [KeyboardLayout]). Automatic, the
 * default, takes those of myCar's language; or one chosen by hand. The driver's, not the car's: the same
 * in every car (not in CarProfileRules.PER_CAR).
 */
object KeyboardSetting {

    private const val KEY = "car_keyboard"

    private val choiceFlow = MutableStateFlow(KeyboardLayout.AUTO)

    /** A [KeyboardLayout.id], or [KeyboardLayout.AUTO]. */
    val choice: StateFlow<String> = choiceFlow.asStateFlow()

    @Volatile private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        choiceFlow.value = AppSettings.getString(context, KEY, KeyboardLayout.AUTO)
        loaded = true
    }

    fun set(context: Context, id: String) {
        init(context)
        choiceFlow.value = id
        AppSettings.putString(context, KEY, id)
    }

    /** The letters the keyboard shows now, for [choice] and myCar's language. */
    fun layout(context: Context, choice: String = this.choice.value): KeyboardLayout =
        KeyboardLayout.of(choice, AppLanguage.current(context).tag)
}
