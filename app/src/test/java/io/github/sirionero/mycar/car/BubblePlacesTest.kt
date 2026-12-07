package io.github.sirionero.mycar.car

import io.github.sirionero.mycar.car.BubblePlaces.Box
import io.github.sirionero.mycar.car.BubblePlaces.Bubble
import io.github.sirionero.mycar.car.BubblePlaces.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BubblePlacesTest {

    private val clock = Bubble("clock", 88f, 64f)
    private fun square(id: String) = Bubble(id, 64f, 64f)
    private val top = listOf(clock, square("map"), square("media"))
    private val foot = listOf(square("grid"), square("mic"), square("jolly"))

    @Test fun keptAndReadBack() {
        val spots = mapOf("map" to Spot(0.5f, 0.25f), "mycar:web" to Spot(1f, 0f))
        assertEquals(spots, BubblePlaces.parse(BubblePlaces.saved(spots)))
    }

    @Test fun nonsenseIsLeftOut() =
        assertEquals(mapOf("map" to Spot(1f, 0f)), BubblePlaces.parse("map=2,-1;x;=0.1,0.1;media=a,b;grid=0.1"))

    @Test fun aSpotHoldsAtAnotherSize() {
        val box = BubblePlaces.boxOf(Spot(0.5f, 0.5f), square("map"), 1000f, 500f)
        assertEquals(Box(468f, 218f, 64f, 64f), box)
        assertEquals(Spot(0.5f, 0.5f), BubblePlaces.spotOf(box, 1000f, 500f))
    }

    /** Never moved: where the dock had them, down the left, the foot from the bottom up. */
    @Test fun theyStartAsTheDock() {
        val boxes = BubblePlaces.arrange(top, foot, emptyMap(), 1280f, 480f)
        assertEquals(Box(12f, 12f, 88f, 64f), boxes["clock"])
        assertEquals(Box(24f, 84f, 64f, 64f), boxes["map"])
        assertEquals(Box(24f, 156f, 64f, 64f), boxes["media"])
        assertEquals(Box(24f, 404f, 64f, 64f), boxes["grid"])
        assertEquals(Box(24f, 332f, 64f, 64f), boxes["mic"])
        assertEquals(Box(24f, 260f, 64f, 64f), boxes["jolly"])
    }

    @Test fun aFullColumnGoesOnBesideIt() {
        val apps = (1..5).map { square("app$it") }
        val boxes = BubblePlaces.arrange(top + apps, foot, emptyMap(), 1280f, 480f)
        // The first column holds the clock, the map and the song above the Jolly key; the apps go beside.
        assertEquals(Box(120f, 12f, 64f, 64f), boxes["app1"])
        assertEquals(Box(120f, 84f, 64f, 64f), boxes["app2"])
        assertNoOverlap(boxes.values)
    }

    @Test fun oneMovedStaysWhereItWasLeft() {
        val saved = mapOf("map" to Spot(0.5f, 0f))
        val boxes = BubblePlaces.arrange(top, foot, saved, 1280f, 480f)
        assertEquals(Box(608f, 12f, 64f, 64f), boxes["map"])
        // The song takes the map's old place, as the dock would close up.
        assertEquals(Box(24f, 84f, 64f, 64f), boxes["media"])
    }

    @Test fun startingOnesMakeWayForOnesMoved() {
        // The grid left where the song would start.
        val saved = mapOf("grid" to BubblePlaces.spotOf(Box(24f, 156f, 64f, 64f), 1280f, 480f))
        val boxes = BubblePlaces.arrange(top, foot, saved, 1280f, 480f)
        assertNoOverlap(boxes.values)
        assertEquals(156f, boxes.getValue("grid").y, 0.5f)
    }

    @Test fun letGoOverAnotherItMovesAside() {
        val map = Box(24f, 84f, 64f, 64f)
        val dropped = BubblePlaces.clear(Box(40f, 100f, 64f, 64f), listOf(map), 1280f, 480f)
        assertFalse(dropped.overlaps(map))
        // The nearest free place, not a far one.
        assertTrue(dropped.x - 40f + (dropped.y - 100f) < 100f)
    }

    @Test fun aClearPlaceIsKept() {
        val want = Box(500f, 200f, 64f, 64f)
        assertEquals(want, BubblePlaces.clear(want, listOf(Box(24f, 84f, 64f, 64f)), 1280f, 480f))
    }

    @Test fun neverOffTheScreen() =
        assertEquals(Box(1204f, 404f, 64f, 64f), BubblePlaces.inside(Box(1300f, 900f, 64f, 64f), 1280f, 480f))

    /** Down the left as the dock: the screens beside the map keep clear of them, as of the dock. */
    @Test fun theColumnTakesTheLeft() {
        val boxes = BubblePlaces.arrange(top, foot, emptyMap(), 1280f, 480f)
        assertEquals(BubblePlaces.Room(start = 100f), BubblePlaces.room(boxes.values, 1280f, 480f))
    }

    @Test fun oneOutInTheScreenTakesNothing() =
        assertEquals(BubblePlaces.Room(), BubblePlaces.room(listOf(Box(600f, 200f, 64f, 64f)), 1280f, 480f))

    @Test fun eachAlongItsNearestEdge() {
        val room = BubblePlaces.room(
            listOf(Box(600f, 12f, 64f, 64f), Box(1204f, 300f, 64f, 64f), Box(400f, 404f, 64f, 64f)),
            1280f, 480f,
        )
        assertEquals(BubblePlaces.Room(top = 76f, end = 76f, bottom = 76f), room)
    }

    private fun assertNoOverlap(boxes: Collection<Box>) {
        val list = boxes.toList()
        for (i in list.indices) for (j in i + 1 until list.size) {
            assertFalse("${list[i]} and ${list[j]}", list[i].overlaps(list[j]))
        }
    }
}
