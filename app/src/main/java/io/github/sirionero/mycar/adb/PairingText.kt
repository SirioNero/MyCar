package io.github.sirionero.mycar.adb

/**
 * What the driver types in myCar's notification: the six digits of Android's pairing code and, if myCar
 * couldn't find the pairing on its own, the port Android shows under "IP address & Port" (as "123456 37123"
 * or "123456 192.168.1.5:37123"). With nothing of Android: tried on the JVM (PairingTextTest).
 */
internal object PairingText {

    class Typed(val code: String, val port: Int?)

    /** The code and the port, or null when there aren't six digits first. */
    fun parse(text: String): Typed? {
        val numbers = Regex("[0-9]+").findAll(text.trim()).map { it.value }.toList()
        val code = numbers.firstOrNull()?.takeIf { it.length == 6 } ?: return null
        // After the code, an address's four numbers may come first: the port is the last number, if it's one.
        val port = numbers.drop(1).lastOrNull()?.toIntOrNull()?.takeIf { it in 1024..65535 }
        return Typed(code, port)
    }
}
