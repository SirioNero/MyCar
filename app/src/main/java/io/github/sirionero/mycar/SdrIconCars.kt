package io.github.sirionero.mycar

import android.content.Context

/**
 * The head units that get another ServiceDiscoveryRequest than their car's version gives
 * ([DiscoveryRequest.withIcons]), by the fingerprint of their certificate ([PhoneTls.headUnitKey]):
 * the one with myCar's icons and an id, or the plain one. Learned when a head unit doesn't answer the
 * request ([DiscoveryRequest.afterNoAnswer]), kept once it answers ([DiscoveryRequest.afterAnswer]).
 * A head unit not here gets the request as ever.
 */
object SdrIconCars {

    private const val PREFS = "mycar_sdr_icons"

    /** Before the head unit's key, for one that gets the plain request; the key alone is one that gets the icons. */
    private const val PLAIN = "plain:"

    /** True the icons, false the plain request, null nothing learned. */
    fun learned(context: Context, key: String): Boolean? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return when {
            prefs.getBoolean(key, false) -> true
            prefs.getBoolean(PLAIN + key, false) -> false
            else -> null
        }
    }

    /** [icons] as in [learned]; null forgets the head unit. */
    fun remember(context: Context, key: String, icons: Boolean?) {
        if (learned(context, key) == icons) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (icons == true) putBoolean(key, true) else remove(key)
            if (icons == false) putBoolean(PLAIN + key, true) else remove(PLAIN + key)
        }.apply()
    }
}
