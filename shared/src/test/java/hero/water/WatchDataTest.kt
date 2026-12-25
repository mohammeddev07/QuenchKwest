package hero.water

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchDataTest {
    private val today = LocalDate.of(2026, 12, 21)
    private val noon = LocalDateTime.of(today, LocalTime.NOON)
    private val state = PhoneState(ready = true, date = today, log = "29000,Water,500", goalMl = 2000, wake = LocalTime.of(8, 0),
        sleep = LocalTime.of(22, 0), units = Units.FlOz, streak = 4, drink = Drink.Tea, ml = 237, handled = setOf("a"), undone = setOf("b"))
    private fun drink(id: String, ml: Int = 250, date: LocalDate = today, kind: Drink = Drink.Water) =
        WatchDrink(id, date, Entry(LocalTime.of(11, 0), kind, ml, id = 0))

    @Test fun stateSurvivesTheTrip() {
        assertEquals(state, decodeState(encodeState(state)))
        assertNull(decodeState("not json"))
        assertNull(decodeState("{}"))
    }

    @Test fun drinkSurvivesTheTrip() {
        assertEquals(drink("x"), decodeDrink("x", encodeDrink(drink("x")))?.let { it.copy(entry = it.entry.copy(id = 0)) })
        assertNull(decodeDrink("x", "2026-12-21"))
        assertNull(decodeDrink("x", "someday|1,Water,250"))
        assertNull(decodeDrink("x", "2026-12-21|1,Lava,250"))
    }

    @Test fun eachDrinkIsAddedOnce() {
        val first = sortInbox(listOf(drink("x")), emptyList(), emptySet(), emptySet())
        assertEquals(listOf("x"), first.add.map { it.id })
        assertEquals(emptyList<WatchDrink>(), sortInbox(listOf(drink("x")), emptyList(), first.handled, first.undone).add)
    }

    @Test fun undoTakesBackAnAddedDrinkOnce() {
        val undo = sortInbox(emptyList(), listOf(drink("x")), setOf("x"), emptySet())
        assertEquals(listOf("x"), undo.remove.map { it.id })
        assertEquals(emptyList<WatchDrink>(), sortInbox(emptyList(), listOf(drink("x")), undo.handled, undo.undone).remove)
    }

    @Test fun undoWinsWhenItArrivesFirstOrTogether() {
        val together = sortInbox(listOf(drink("x")), listOf(drink("x")), emptySet(), emptySet())
        assertEquals(0, together.add.size + together.remove.size)
        val first = sortInbox(emptyList(), listOf(drink("x")), emptySet(), emptySet())
        assertEquals(0, first.remove.size)
        assertEquals(0, sortInbox(listOf(drink("x")), emptyList(), first.handled, first.undone).add.size)
    }

    @Test fun onlyRecentIdsAreKept() {
        val many = (1000..1200).map { drink("$it") }
        val kept = sortInbox(many, emptyList(), emptySet(), emptySet()).handled
        assertEquals(100, kept.size)
        assertEquals("1200", kept.max())
    }

    @Test fun waitingDrinksCountUntilThePhoneHasThem() {
        assertEquals(750, watchDay(state, listOf(drink("x")), emptyList(), noon).ml)
        assertEquals(1, watchDay(state, listOf(drink("x")), emptyList(), noon).waiting)
        assertEquals(500, watchDay(state, listOf(drink("a")), emptyList(), noon).ml)
        assertEquals(700, watchDay(state, listOf(drink("x", kind = Drink.Coffee)), emptyList(), noon).ml)
    }

    @Test fun undoShowsAtOnceWhateverThePhoneKnows() {
        assertEquals(500, watchDay(state, listOf(drink("x")), listOf(drink("x")), noon).ml)
        assertEquals(250, watchDay(state, emptyList(), listOf(drink("a")), noon).ml)
        assertEquals(500, watchDay(state.copy(undone = setOf("a")), emptyList(), listOf(drink("a")), noon).ml)
    }

    @Test fun midnightStartsAFreshDay() {
        val next = noon.plusDays(1)
        val day = watchDay(state, listOf(drink("x"), drink("y", 300, today.plusDays(1))), emptyList(), next)
        assertEquals(300, day.ml)
        assertEquals(5, day.streak)
        assertEquals(2, day.waiting)
        assertEquals(4, watchDay(state, emptyList(), emptyList(), next).streak)
        assertEquals(0, watchDay(state, emptyList(), emptyList(), noon.plusDays(2)).streak)
    }

    @Test fun firstDrinkOfTheDayGrowsTheStreak() {
        assertEquals(5, watchDay(state.copy(log = ""), listOf(drink("x")), emptyList(), noon).streak)
        assertEquals(4, watchDay(state, listOf(drink("x")), emptyList(), noon).streak)
    }

    @Test fun moodAndPercentFollowTheWatchTotal() {
        val met = watchDay(state, listOf(drink("x", 1500)), emptyList(), noon)
        assertEquals(CatMood.Thrilled, met.mood)
        assertEquals(100, met.percent)
        assertEquals(CatMood.Asleep, watchDay(state, emptyList(), emptyList(), noon.withHour(23)).mood)
    }

    @Test fun waterButtonRepeatsTheLatestWaterToday() {
        assertEquals(500, watchDay(state, emptyList(), emptyList(), noon).water)
        assertEquals(250, watchDay(state, listOf(drink("x")), emptyList(), noon).water)
        assertEquals(500, watchDay(state, listOf(drink("x", 150, kind = Drink.Coffee)), emptyList(), noon).water)
    }

    @Test fun waterButtonFallsBackToWaterOnly() {
        val fresh = state.copy(log = "")
        assertEquals(Units.FlOz.usual, watchDay(fresh, emptyList(), emptyList(), noon).water)
        assertEquals(330, watchDay(fresh.copy(drink = Drink.Water, ml = 330), emptyList(), emptyList(), noon).water)
        assertEquals(Units.FlOz.usual, watchDay(state, emptyList(), emptyList(), noon.plusDays(1)).water)
    }

    @Test fun undoneWaterIsNotRepeated() {
        assertEquals(500, watchDay(state, listOf(drink("x")), listOf(drink("x")), noon).water)
        val logged = state.copy(log = "29000,Water,500;${11 * 3600},Water,250")
        assertEquals(500, watchDay(logged, emptyList(), listOf(drink("a")), noon).water)
    }

    @Test fun sizesAlwaysIncludeTheUsualWater() {
        val ml = state.copy(log = "", units = Units.Ml, drink = Drink.Water)
        fun sizes(usual: Int) = watchDay(ml.copy(ml = usual), emptyList(), emptyList(), noon).sizes
        assertEquals(listOf(150, 250, 500), sizes(250))
        assertEquals(listOf(150, 330, 500), sizes(330))
        assertEquals(listOf(25, 250, 500), sizes(25))
        assertEquals(listOf(150, 250, 1000), sizes(1000))
    }

    @Test fun hiddenDrinksSyncAndDefaultWhenAbsent() {
        val withHidden = state.copy(hiddenDrinks = setOf(Drink.Soda, Drink.Coffee, Drink.Water))
        val decoded = decodeState(encodeState(withHidden))
        assertEquals(setOf(Drink.Coffee, Drink.Soda), decoded?.hiddenDrinks)

        val legacyJson = JSONObject(encodeState(withHidden)).apply { remove("hidden") }.toString()
        assertEquals(emptySet<Drink>(), decodeState(legacyJson)?.hiddenDrinks)

        val day = watchDay(state.copy(hiddenDrinks = setOf(Drink.Juice, Drink.Sports)), emptyList(), emptyList(), noon)
        assertEquals(setOf(Drink.Juice, Drink.Sports), day.hiddenDrinks)
    }

    @Test fun buddyAndPresetsRoundTripThroughState() {
        val presets = listOf(Preset(Drink.Coffee, 240, "Morning cup"), Preset(Drink.Tea, 300))
        val rich = state.copy(buddy = Buddy.Coffee, presets = presets)
        assertEquals(rich, decodeState(encodeState(rich)))
    }

    @Test fun missingBuddyAndPresetsDefaultGracefully() {
        val legacy = JSONObject(encodeState(state.copy(buddy = Buddy.Cola, presets = listOf(Preset(Drink.Water, 500, "Bottle")))))
            .apply { remove("buddy"); remove("presets") }.toString()
        val decoded = decodeState(legacy)
        assertEquals(Buddy.Water, decoded?.buddy)
        assertEquals(emptyList<Preset>(), decoded?.presets)
    }

    @Test fun watchDayPropagatesBuddyAndPresets() {
        val presets = listOf(Preset(Drink.Milk, 250, "Warm milk"), Preset(Drink.Juice, 200))
        val day = watchDay(state.copy(buddy = Buddy.Milk, presets = presets), emptyList(), emptyList(), noon)
        assertEquals(Buddy.Milk, day.buddy)
        assertEquals(presets, day.presets)
    }
}
