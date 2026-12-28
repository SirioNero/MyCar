package io.github.sirionero.mycar.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceServiceTest {

    @Test
    fun `nothing written is Photon's public server`() {
        assertEquals("https://photon.komoot.io", PlaceService.address(""))
        assertEquals("https://photon.komoot.io", PlaceService.address("   "))
        assertTrue(PlaceService.isPublic(PlaceService.address("https://photon.komoot.io/")!!))
        assertTrue(PlaceService.isPublic(PlaceService.address("HTTPS://Photon.Komoot.io/api/")!!))
    }

    @Test
    fun `an address is kept without the api Photon's examples end with`() {
        assertEquals("https://photon.example.org", PlaceService.address("https://photon.example.org/api"))
        assertEquals("https://photon.example.org", PlaceService.address(" photon.example.org "))
        assertEquals("https://example.org/photon", PlaceService.address("https://example.org/photon/api/"))
        assertFalse(PlaceService.isPublic(PlaceService.address("photon.example.org")!!))
    }

    @Test
    fun `a Photon at home is plain http with its port`() {
        assertEquals("http://192.168.1.10:2322", PlaceService.address("http://192.168.1.10:2322/api"))
        assertEquals("http://umbrel:2322", PlaceService.address("http://umbrel:2322"))
        assertEquals("http://[fd7a:115c:a1e0::1]:2322", PlaceService.address("http://[fd7a:115c:a1e0::1]:2322/"))
    }

    @Test
    fun `what isn't the address of a service is not kept`() {
        assertNull(PlaceService.address("ftp://example.org"))
        assertNull(PlaceService.address("https://"))
        assertNull(PlaceService.address("https://example.org/api?q=x"))
        assertNull(PlaceService.address("https://name:word@example.org"))
        assertNull(PlaceService.address("https://example.org/#top"))
        assertNull(PlaceService.address("two words"))
    }

    @Test
    fun `the host says where the words go`() {
        assertEquals("photon.komoot.io", PlaceService.host(PlaceService.PUBLIC))
        assertEquals("192.168.1.10", PlaceService.host("http://192.168.1.10:2322"))
    }
}
