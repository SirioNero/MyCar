package io.github.sirionero.mycar.setup

import io.github.sirionero.mycar.setup.MapAsset.Asset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which file of a Vela Maps release goes on which phone, and whose file counts as Vela's. */
class MapAssetTest {

    private fun asset(name: String) = Asset(name, "https://github.com/PimpinPumpkin/Vela/releases/download/v1/$name", 1_000, null)

    /** Vela 0.5.3476, as GitHub lists it. */
    private val release = listOf(
        "vela-maps-all.apk", "vela-maps-arm64.apk", "vela-maps-armv7.apk", "vela-maps-x86.apk", "vela-maps-x86_64.apk",
    ).map(::asset)

    private fun pick(vararg abis: String, from: List<Asset> = release) = MapAsset.pick(from, abis.toList())?.name

    @Test
    fun `a phone gets the file made for its processor`() {
        assertEquals("vela-maps-arm64.apk", pick("arm64-v8a", "armeabi-v7a", "armeabi"))
        assertEquals("vela-maps-arm64.apk", pick("arm64-v8a"))
        assertEquals("vela-maps-armv7.apk", pick("armeabi-v7a", "armeabi"))
        assertEquals("vela-maps-x86_64.apk", pick("x86_64", "arm64-v8a"))
        assertEquals("vela-maps-x86.apk", pick("x86", "armeabi-v7a"))
    }

    @Test
    fun `x86 is not taken for x86_64, nor the other way round`() {
        assertEquals("vela-maps-x86.apk", pick("x86", from = listOf(asset("vela-maps-x86_64.apk"), asset("vela-maps-x86.apk"))))
        assertEquals("vela-maps-x86_64.apk", pick("x86_64", from = listOf(asset("vela-maps-x86.apk"), asset("vela-maps-x86_64.apk"))))
        assertNull(pick("x86", from = listOf(asset("vela-maps-x86_64.apk"))))
    }

    @Test
    fun `the phone's second kind of processor before the file for all`() {
        val noArm64 = release.filterNot { it.name == "vela-maps-arm64.apk" }
        assertEquals("vela-maps-armv7.apk", pick("arm64-v8a", "armeabi-v7a", from = noArm64))
        // A phone that runs 64-bit apps alone has no second kind.
        assertEquals("vela-maps-all.apk", pick("arm64-v8a", from = noArm64))
    }

    @Test
    fun `a processor Vela has no file for gets the one for all`() {
        assertEquals("vela-maps-all.apk", pick("riscv64"))
        assertEquals("vela-maps-all.apk", pick())
    }

    @Test
    fun `an older release with a single file gives that one`() {
        val old = listOf(asset("vela-maps-v0.4.2100.apk"), asset("notes.txt"))
        assertEquals("vela-maps-v0.4.2100.apk", pick("arm64-v8a", from = old))
        assertEquals("vela-maps-v0.4.2100.apk", pick("riscv64", from = old))
    }

    @Test
    fun `no file for the phone gives none`() {
        assertNull(pick("arm64-v8a", from = emptyList()))
        assertNull(pick("arm64-v8a", from = listOf(asset("vela-maps-x86.apk"), asset("Source code (zip)"))))
        // A debug build is nobody's to install.
        assertNull(pick("arm64-v8a", from = listOf(asset("vela-maps-debug-arm64.apk"))))
    }

    @Test
    fun `the file by its name, for when GitHub's list can't be read`() {
        assertEquals("vela-maps-arm64.apk", MapAsset.nameFor(listOf("arm64-v8a", "armeabi-v7a")))
        assertEquals("vela-maps-x86_64.apk", MapAsset.nameFor(listOf("x86_64", "arm64-v8a")))
        assertEquals("vela-maps-armv7.apk", MapAsset.nameFor(listOf("mips", "armeabi-v7a")))
        assertEquals("vela-maps-all.apk", MapAsset.nameFor(listOf("riscv64")))
        assertEquals("vela-maps-all.apk", MapAsset.nameFor(emptyList()))
        // The same file the list would give.
        for (abis in listOf(listOf("arm64-v8a"), listOf("armeabi-v7a"), listOf("x86"), listOf("x86_64", "x86"), listOf("riscv64"))) {
            assertEquals(MapAsset.pick(release, abis)?.name, MapAsset.nameFor(abis))
        }
    }

    private val pinned = "29:93:8B:48:58:06:3E:42:E6:77:FF:95:C9:01:CD:48:24:8A:7F:03:2A:3A:E8:5F:9B:9E:56:17:56:8B:0D:36"
    private val velas = "29938b4858063e42e677ff95c901cd48248a7f032a3ae85f9b9e5617568b0d36"
    private val someoneElses = "e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31"

    @Test
    fun `a file signed with the certificate Vela publishes is Vela's`() {
        assertTrue(MapAsset.signedBy(listOf(velas), pinned))
        assertTrue(MapAsset.signedBy(listOf(velas.uppercase()), pinned))
        // A key changed with proof: the published one is in the file's history of signers.
        assertTrue(MapAsset.signedBy(listOf(someoneElses, velas), pinned))
    }

    @Test
    fun `a file signed by anyone else is not`() {
        assertFalse(MapAsset.signedBy(listOf(someoneElses), pinned))
        assertFalse(MapAsset.signedBy(emptyList(), pinned))
        // One character off.
        assertFalse(MapAsset.signedBy(listOf(velas.dropLast(1) + "7"), pinned))
        assertFalse(MapAsset.signedBy(listOf(velas.dropLast(2)), pinned))
        // Nothing to compare with is never a match.
        assertFalse(MapAsset.signedBy(listOf(""), ""))
        assertFalse(MapAsset.signedBy(listOf(velas), ""))
    }
}
