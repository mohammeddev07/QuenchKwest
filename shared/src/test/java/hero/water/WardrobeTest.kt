package hero.water

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class WardrobeTest {
    private fun on(day: String) = catOutfit(LocalDate.parse(day))

    @Test fun seasons() {
        assertEquals(null, on("2026-11-30").hat)
        assertEquals(CatHat.Santa, on("2026-12-01").hat)
        assertEquals(CatHat.Santa, on("2026-12-30").hat)
        assertEquals(CatHat.Party, on("2026-12-31").hat)
        assertEquals(CatHat.Party, on("2027-01-01").hat)
        assertEquals(null, on("2027-01-02").hat)
        assertEquals(CatHat.Pumpkin, on("2027-10-31").hat)
        assertEquals(null, on("2027-11-01").hat)
    }

    @Test fun ramadanAndEid() {
        assertEquals(CatOutfit(), on("2027-02-07"))
        assertEquals(CatOutfit(CatHat.Kufi, lantern = true), on("2027-02-08"))
        assertEquals(CatOutfit(CatHat.Hearts, lantern = true), on("2027-02-14"))
        assertTrue(on("2027-03-08").lantern)
        assertEquals(CatOutfit(CatHat.Kufi), on("2027-03-09"))
        assertEquals(CatHat.Kufi, on("2027-03-11").hat)
        assertFalse(on("2027-03-09").lantern)
        assertEquals(null, on("2027-03-12").hat)
    }

    @Test fun everyFrameHasAPlaceForTheHat() {
        for (anim in CatAnim.entries) for ((id, _) in anim.frames) assertTrue("$anim", id in hatSpots)
    }
}
