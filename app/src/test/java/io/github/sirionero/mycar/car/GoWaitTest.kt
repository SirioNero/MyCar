package io.github.sirionero.mycar.car

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoWaitTest {

    private val preview = "RoutePreviewNavigationTemplate"
    private val guiding = "NavigationTemplate"
    private val places = "PlaceListNavigationTemplate"
    private val map = "MapWithContentTemplate"

    @Test
    fun `nothing waits until a place is handed over`() {
        val wait = GoWait()
        wait.screen(preview, starts = true)
        assertFalse(wait.waiting)
        assertFalse(wait.offered)
    }

    @Test
    fun `the route to the phone's place waits on its start screen for as long as it shows`() {
        // Vela, started with the place: its first screen is the route preview.
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        assertTrue(wait.offered)
        // The app sends the same screen again, as it does while it works out the routes.
        repeat(5) { wait.screen(preview, starts = true) }
        assertTrue(wait.waiting)
    }

    @Test
    fun `the wait ends when the driver starts the route`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        wait.screen(guiding, starts = false)
        assertFalse(wait.waiting)
    }

    @Test
    fun `it ends too when the driver goes back from the route, and the next one starts as ever`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        wait.screen(places, starts = false)
        assertFalse(wait.waiting)
        // A route asked for in the car afterwards isn't held.
        wait.screen(preview, starts = true)
        assertFalse(wait.waiting)
    }

    @Test
    fun `screens before the start screen don't end the wait`() {
        // An app that opens on its map, looks the place up, then proposes the route.
        val wait = GoWait()
        wait.hold()
        wait.screen(places, starts = false)
        wait.screen("MessageTemplate", starts = false)
        assertTrue(wait.waiting)
        assertFalse(wait.offered)
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        assertTrue(wait.offered)
    }

    @Test
    fun `a start screen that loses its button for a moment is still the same screen`() {
        // The same kind of screen with the routes loading again, or the pane not filled in yet.
        val wait = GoWait()
        wait.hold()
        wait.screen(map, starts = true)
        wait.screen(map, starts = false)
        assertTrue(wait.waiting)
        wait.screen(map, starts = true)
        assertTrue(wait.waiting)
    }

    @Test
    fun `a map screen with nothing to start isn't the start screen`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(map, starts = false)
        assertFalse(wait.offered)
        // The route proposed on another kind of screen after it is the one that waits.
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        wait.screen(guiding, starts = false)
        assertFalse(wait.waiting)
    }

    @Test
    fun `the map app gone or the drive over ends the wait at once`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        wait.release()
        assertFalse(wait.waiting)
        assertFalse(wait.offered)
        wait.screen(preview, starts = true)
        assertFalse(wait.waiting)
    }

    @Test
    fun `a start screen that gives way to another start screen still waits`() {
        // An app that shows the place's card with one button, then its routes: whether or not a tap
        // came in between, the route to the phone's place doesn't count itself down.
        val wait = GoWait()
        wait.hold()
        wait.screen(map, starts = true)
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        // And back to the card from the routes.
        wait.screen(map, starts = true)
        assertTrue(wait.waiting)
        // The route started: the wait is over.
        wait.screen(preview, starts = true)
        wait.screen(guiding, starts = false)
        assertFalse(wait.waiting)
    }

    @Test
    fun `asked for something else in the car, the wait lasts until the app's next screen`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        // "Navigate to the station": the route to the phone's place is still on the screen.
        wait.releaseAtNextScreen()
        assertTrue(wait.waiting)
        // The app answers, here with the routes to the station on the same kind of screen: free to start.
        wait.screen(preview, starts = true)
        assertFalse(wait.waiting)
        assertFalse(wait.offered)
    }

    @Test
    fun `asked for something else before any start screen, the next screen ends the wait too`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(places, starts = false)
        wait.releaseAtNextScreen()
        assertTrue(wait.waiting)
        wait.screen("SearchTemplate", starts = false)
        assertFalse(wait.waiting)
    }

    @Test
    fun `a place handed over after such an ask waits in full again`() {
        val wait = GoWait()
        wait.hold()
        wait.releaseAtNextScreen()
        // Another place chosen on the phone before the app showed anything.
        wait.hold()
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        assertTrue(wait.offered)
        // With nothing waiting, an ask in the car changes nothing.
        wait.release()
        wait.releaseAtNextScreen()
        wait.hold()
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
    }

    @Test
    fun `a second place from the phone waits afresh`() {
        val wait = GoWait()
        wait.hold()
        wait.screen(preview, starts = true)
        wait.screen(guiding, starts = false)
        assertFalse(wait.waiting)
        // Chosen on the phone while the first route is driven: the app goes from guiding to its preview.
        wait.hold()
        wait.screen(guiding, starts = false)
        assertTrue(wait.waiting)
        wait.screen(preview, starts = true)
        assertTrue(wait.waiting)
        wait.screen(guiding, starts = false)
        assertFalse(wait.waiting)
    }
}
