package io.github.sirionero.mycar.door

/** One answer: a song, or a video. Its cover is still where the service keeps it ([art]): the door hands out its own. */
data class DoorRow(val title: String, val by: String, val durationMs: Long, val art: String?, val open: String)

/** What the reader (assets/door/read.js) said of a page: how it is, and the rows that hold. */
class DoorRead(val state: String, val rows: List<DoorRow>)

/**
 * What the page's reader answers, taken apart, and only what holds kept: a row with a title and an
 * address the service may open on; a cover only from where the service keeps its covers. A page
 * can say anything: nothing of it reaches myGlass unchecked.
 */
object DoorRows {
    const val ROWS = "rows"
    const val WALL = "wall"
    const val HUMAN = "human"
    const val NONE = "none"

    private const val END = '\u001e'
    private const val SEP = '\u001f'

    fun read(answer: String?, page: DoorPage, limit: Int): DoorRead {
        val records = answer.orEmpty().split(END)
        val state = records.first().takeIf { it == WALL || it == HUMAN || it == ROWS } ?: NONE
        val rows = mutableListOf<DoorRow>()
        for (record in records.drop(1)) {
            if (rows.size >= limit) break
            val f = record.split(SEP)
            if (f.size < 5) continue
            val title = text(f[0])
            val open = page.result(f[4])
            if (title.isEmpty() || open.length > MAX_ADDRESS || !page.mayOpen(open) || rows.any { it.open == open }) continue
            rows += DoorRow(title, text(f[1]), duration(f[2]), f[3].takeIf { it.length <= MAX_ADDRESS && page.mayShow(it) }?.let(page::cover), open)
        }
        return DoorRead(if (rows.isEmpty() && state == ROWS) NONE else state, rows)
    }

    /** "5:54" or "1:02:03" in milliseconds; 0 for anything else. */
    fun duration(text: String): Long {
        val parts = text.trim().split(':')
        if (parts.size !in 2..3 || parts.any { it.isEmpty() || it.length > 2 || !it.all(Char::isDigit) }) return 0
        return parts.fold(0L) { total, part -> total * 60 + part.toLong() } * 1000
    }

    private fun text(raw: String): String =
        raw.filter { it >= ' ' && it != '\u007f' }.trim().take(DoorPact.MAX_TEXT)

    private const val MAX_ADDRESS = 600
}
