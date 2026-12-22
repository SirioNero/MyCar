package io.github.sirionero.mycar

/**
 * The phone's ServiceDiscoveryRequest (aasdk's: small_icon 1, medium_icon 2, large_icon 3,
 * label_text 4, device_name 5, phone_info 6 = PhoneInfo { instance_id 1 }).
 *
 * myCar sends the label and the phone's model only, as it always has: the cars that work with it
 * were tried that way (protocol 1.3 and 4.1 among them). A car on protocol 1.0 or 1.1 (Hyundai
 * 2017-2018) never answered that and waited until the cable dropped; with the phone's icon at three
 * sizes and an id new at each connection, as a phone with Android Auto sends them, it went on
 * (Gearslip 0.3.40, issue #47). So those two versions get them, and no other.
 *
 * A head unit that doesn't answer one request gets the other the next time, whatever its version
 * ([afterNoAnswer]): one that stays silent (a Kia Telluride 2021, issue #37), and one that hangs up
 * or starts over when the request reaches it (a Dynavin N7 Pro on 1.1, issue #53; a 2019 Fiat 500 on
 * Gearslip, its issue #91).
 */
internal object DiscoveryRequest {

    /**
     * The most the three PNGs weigh together, so that the request goes out in one frame, as a phone
     * with Android Auto's does. A frame carries 16122 bytes of request: this leaves over a thousand
     * for the fields' own bytes, the label, the model and the id ([oneFrame]), and nothing in the
     * protocol asks for less. myCar's icon at full colour came to 26 KB, the request went out in two
     * frames, and a head unit reset when it came (issue #53). The first open-source head unit receiver,
     * which many are made from, reads the first part of a split message on the video channel only: on
     * the control channel it takes the length for ciphertext and stops.
     */
    const val ICONS_MAX_BYTES = 15_000

    /**
     * How many connections in a row must end on the same request, the head unit hanging up or starting
     * over without an answer, before the other one is tried. One alone may be the cable or the car's
     * Wi-Fi: a car that answers this request would be sent the other one for a loose plug. Ten seconds
     * of silence aren't chance, and count the first time.
     */
    const val HANG_UPS = 2

    /** Whether a car whose VersionRequest says [major].[minor] gets the icons and the id: 1.0 and 1.1. */
    fun wantsIcons(major: Int, minor: Int): Boolean = major == 1 && minor <= 1

    /**
     * Whether this connection's request carries the icons and the id: what this head unit answered or
     * didn't answer before ([learned]: true the icons, false the plain request), or else what the
     * car's version asks for.
     */
    fun withIcons(major: Int, minor: Int, learned: Boolean?): Boolean = learned ?: wantsIcons(major, minor)

    /**
     * The request for this head unit's next connection when it hasn't answered this one (it stayed
     * silent, or hung up or started over often enough, [enoughHangUps]): the other one. Neither
     * answered, the two take turns.
     */
    fun afterNoAnswer(sentIcons: Boolean): Boolean = !sentIcons

    /** Whether [inARow] connections ended on the same request are enough to try the other one. */
    fun enoughHangUps(inARow: Int): Boolean = inARow >= HANG_UPS

    /**
     * The request to keep for this head unit once it has answered, when its answer settles something
     * ([noted]: it hadn't answered earlier in this connection; [learned]: it was sent this request for
     * what it did before): the one it answered. Null when there's nothing to write.
     */
    fun afterAnswer(sentIcons: Boolean, learned: Boolean?, noted: Boolean): Boolean? =
        if (learned != null || noted) sentIcons else null

    /**
     * What to remember for a head unit that is to get [icons] or not: nothing (null) when the car's
     * version gives that by itself, so a head unit that goes back to it is like one never seen.
     */
    fun toLearn(major: Int, minor: Int, icons: Boolean): Boolean? = icons.takeUnless { it == wantsIcons(major, minor) }

    /**
     * The request's body: [icons] (PNGs, smallest first, at most three) and [sessionId] only when
     * given; without them it's the very request myCar has always sent.
     */
    fun body(label: String, model: String, icons: List<ByteArray> = emptyList(), sessionId: String? = null): ByteArray {
        var body = ByteArray(0)
        icons.take(3).forEachIndexed { i, png -> body += Protobuf.bytesField(i + 1, png) }
        body += Protobuf.stringField(4, label) + Protobuf.stringField(5, model)
        if (sessionId != null) body += Protobuf.bytesField(6, Protobuf.stringField(1, sessionId))
        return body
    }

    /** Whether a request with this [body] goes out in one frame, its two-byte message id included. */
    fun oneFrame(body: ByteArray): Boolean = body.size + 2 <= Frames.MAX_FRAME_PAYLOAD

    /**
     * The [icons] that leave the request in one frame: all of them when they keep to [ICONS_MAX_BYTES],
     * as [PhoneIcons] makes them; otherwise the largest are left out until it fits.
     */
    fun fitting(label: String, model: String, icons: List<ByteArray>, sessionId: String?): List<ByteArray> {
        var kept = icons.take(3)
        while (kept.isNotEmpty() && !oneFrame(body(label, model, kept, sessionId))) kept = kept.dropLast(1)
        return kept
    }
}
