package hero.water

import java.time.LocalTime
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    @Test fun drinkControlsRespectUnitsAndBounds() {
        for (units in Units.entries) {
            val low = units.snap(0f)
            val high = units.snap(1000f)
            assertEquals(low, units.stepDrink(low, -1))
            assertEquals(high, units.stepDrink(high, 1))
            for (preset in units.guide) {
                assertEquals(preset, units.stepDrink(units.stepDrink(preset, 1), -1))
            }
        }
        assertEquals(275, Units.Ml.stepDrink(250, 1))
        assertEquals(Units.FlOz.toMl(9), Units.FlOz.stepDrink(Units.FlOz.usual, 1))
    }

    @Test fun monthNavigationKeepsADateInViewAndNeverSelectsTomorrow() {
        val today = LocalDate.of(2024, 3, 5)
        val january = LocalDate.of(2024, 1, 31)
        val february = dateInMonth(january, YearMonth.of(2024, 2), today)
        assertEquals(LocalDate.of(2024, 2, 29), february)
        assertEquals(today, dateInMonth(february, YearMonth.from(today), today))
        assertEquals(january.minusMonths(1), dateInMonth(january, YearMonth.of(2023, 12), today))
    }

    @Test fun goal() {
        assertEquals(2150, suggestedGoal(Gender.Other, 65, Activity.Chill, Climate.Cold))
        assertEquals(1200, suggestedGoal(Gender.Female, 30, Activity.Chill, Climate.Cold))
        assertEquals(5000, suggestedGoal(Gender.Male, 200, Activity.Athlete, Climate.Hot))
    }

    @Test fun logRoundTrip() {
        val e = listOf(Entry(LocalTime.of(9, 5, 3), Drink.Coffee, 250), Entry(LocalTime.of(13, 0), Drink.Water, 500))
        val back = decode(encode(e))
        assertEquals(e.map { Triple(it.at, it.drink, it.ml) }, back.map { Triple(it.at, it.drink, it.ml) })
        assertEquals(200, back[0].effectiveMl)
        assertEquals(emptyList<Entry>(), decode(""))
        assertEquals(1, decode("garbage;3600,Water,250;1,Nope,1").size)
    }

    @Test fun streaks() {
        val t = java.time.LocalDate.of(2026, 12, 7)
        val days = setOf(t.minusDays(1), t.minusDays(2), t.minusDays(3), t.minusDays(6), t.minusDays(7))
        assertEquals(3, currentStreak(days, t))
        assertEquals(4, currentStreak(days + t, t))
        assertEquals(0, currentStreak(setOf(t.minusDays(2)), t))
        assertEquals(3, streakOf(days, t).best)
        assertEquals(0, streakOf(emptySet(), t).best)
    }

    @Test fun export() {
        val t = java.time.LocalDate.of(2026, 12, 7)
        val logs = mapOf(
            t to listOf(Entry(LocalTime.of(8, 0), Drink.Coffee, 250), Entry(LocalTime.of(7, 0), Drink.Water, 500)),
            t.minusDays(1) to listOf(Entry(LocalTime.of(9, 0), Drink.Water, 2000)),
        )
        val j = exportJson(Profile(goalMl = 2000), logs, { 2000 }, t, java.time.LocalDateTime.of(2026, 12, 7, 12, 0))
        val days = j.getJSONArray("days")
        assertEquals("2026-12-06", days.getJSONObject(0).getString("date"))
        val today = days.getJSONObject(1)
        assertEquals(750, today.getInt("total_ml"))
        assertEquals(700, today.getInt("effective_ml"))
        assertEquals("07:00", today.getJSONArray("drinks").getJSONObject(0).getString("time"))
        assertTrue(days.getJSONObject(0).getBoolean("goal_met"))
        assertEquals(2, j.getJSONObject("summary").getInt("current_streak_days"))
    }

    @Test fun layers() {
        val e = listOf(Entry(LocalTime.of(8, 0), Drink.Water, 500), Entry(LocalTime.of(9, 0), Drink.Water, 500), Entry(LocalTime.of(10, 0), Drink.Milk, 1000))
        val l = layersOf(e, 2000)
        assertEquals(listOf(Drink.Water, Drink.Milk), l.map { it.first })
        assertEquals(.5f, l[0].second, 1e-4f); assertEquals(.45f, l[1].second, 1e-4f)
    }

    @Test fun awakeAcrossMidnight() {
        val owl = Profile(wake = LocalTime.of(10, 0), sleep = LocalTime.of(2, 0))
        assertTrue(awake(owl, LocalTime.of(1, 0)))
        assertFalse(awake(owl, LocalTime.of(5, 0)))
        assertTrue(awake(Profile(), LocalTime.of(12, 0)))
        assertFalse(awake(Profile(), LocalTime.of(23, 30)))
    }

    @Test fun awakeWindow() {
        assertEquals(16, awakeHours(Profile()))
        assertEquals(3, awakeHours(Profile(wake = LocalTime.of(9, 0), sleep = LocalTime.NOON)))
        assertEquals(17, awakeHours(Profile(wake = LocalTime.of(10, 0), sleep = LocalTime.of(3, 0))))
    }

    @Test fun nudges() {
        val p = Profile(goalMl = 2000)
        fun say(drank: Int, streak: Int, at: Int) = (0..20).map { nudge(p, drank, streak, LocalTime.of(at, 0), kotlin.random.Random(it)) }
        assertTrue(say(0, 5, 21).all { "5-day streak" in it.first })
        assertTrue(say(0, 0, 21).none { "streak" in it.first })
        assertTrue(say(1600, 0, 12).all { "400 ml to go" in it.first })
        assertTrue(say(200, 0, 15).all { "800 ml behind" in it.second })
        assertTrue(say(900, 0, 22).all { "1,100 ml" in it.second })
        assertTrue(say(2400, 0, 12).none { "to go" in it.first })
        assertEquals(2, say(800, 0, 13).toSet().size)
    }

    @Test fun syncMerge() {
        val a = "28800,Water,250"; val b = "32400,Tea,200"
        val phone = diffMarks("", a, 100); val tablet = diffMarks("", b, 200)
        assertEquals("$a;$b", logOf(mergeMarks(tablet, phone)))
        val deleted = mergeMarks(phone, diffMarks(a, "", 300))
        assertEquals("", logOf(mergeMarks(deleted, phone)))
        assertEquals("", logOf(mergeMarks(deleted, marksOf(a))))
        assertEquals(a, logOf(mergeMarks(deleted, diffMarks("", a, 400))))
        assertEquals(phone, newer(phone, tablet))
        assertEquals(emptyMap<String, Long>(), newer(phone, deleted))
        assertEquals(deleted, decodeMarks(encodeMarks(deleted)))
        assertEquals(mapOf(a to -101L), diffMarks(a, "", 50, phone))
        assertEquals(a, logOf(decodeMarks("junk|1,Nope,1=5|$a=5|x=y")))
    }

    @Test fun editing() {
        val noon = Entry(LocalTime.NOON, Drink.Water, 250)
        var l = replaceEntry(emptyList(), null, noon)
        l = replaceEntry(l, null, Entry(LocalTime.NOON, Drink.Water, 250))
        assertEquals(listOf(LocalTime.NOON, LocalTime.NOON.plusSeconds(1)), l.map { it.at })
        l = replaceEntry(l, l[1], l[1].copy(at = LocalTime.of(8, 0)))
        assertEquals(listOf(8, 12), l.map { it.at.hour })
        l = replaceEntry(l, l[0], l[0].copy(at = LocalTime.NOON))
        assertEquals(2, l.map { it.at }.toSet().size)
        assertEquals(1, replaceEntry(l, l[0], null).size)
        val late = Entry(LocalTime.of(23, 59, 59), Drink.Water, 250)
        assertEquals(listOf(LocalTime.of(23, 59, 58), LocalTime.of(23, 59, 59)), replaceEntry(listOf(late), null, late.copy(id = 1)).map { it.at })
    }

    @Test fun units() {
        assertEquals("1,500 ml", Units.Ml.format(1500))
        assertEquals("8 fl oz", Units.FlOz.format(237))
        for (n in 1..200) assertEquals("$n", Units.FlOz.amount(Units.FlOz.toMl(n)))
        assertEquals(275, Units.Ml.snap(263f)); assertEquals(237, Units.FlOz.snap(250f))
        assertEquals(2250, Units.Ml.stepGoal(2200, 1)); assertEquals(2425, Units.FlOz.stepGoal(2366, 1))
        val p = Profile(goalMl = 2000, units = Units.FlOz)
        assertTrue("14 fl oz to go" in nudge(p, 1600, 0, LocalTime.NOON).first)
    }

    @Test fun widget() = assertEquals(WidgetState(62, "1,360 of 2,200 ml", "+ 250 ml water"),
        widgetState(Profile(goalMl = 2200), 1360, Drink.Water, 250))

    @Test fun percentStaysBelowOneHundredUntilTheGoalIsMet() {
        assertEquals(0, percentOf(0, 2200))
        assertEquals(62, percentOf(1360, 2200))
        assertEquals(99, percentOf(2195, 2200))
        assertEquals(100, percentOf(2200, 2200))
        assertEquals(150, percentOf(3300, 2200))
        assertEquals(99, widgetState(Profile(goalMl = 2200), 2195, Drink.Water, 250).percent)
    }

    @Test fun switchingUnits() {
        assertEquals(237, Units.FlOz.adopt(250)); assertEquals(250, Units.Ml.adopt(237))
        assertEquals(414, Units.FlOz.adopt(400)); assertEquals(250, Units.Ml.adopt(250))
        assertEquals("143 lb", Units.FlOz.weight(65)); assertEquals("65 kg", Units.Ml.weight(65))
    }

    @Test fun weightUnitIsIndependentOfVolumeUnit() {
        assertEquals("143 lb", Profile(units = Units.Ml, lb = true).weightUnit.weight(65))
        assertEquals("65 kg", Profile(units = Units.FlOz, lb = false).weightUnit.weight(65))
    }

    @Test fun healthDeleteAnswersWithNull() {
        Health.await<Void> { run, done ->
            run.execute { @Suppress("UNCHECKED_CAST") (done as android.os.OutcomeReceiver<Any?, android.health.connect.HealthConnectException>).onResult(null) }
        }
    }

    @Test fun impossibleNumbersAreSkipped() {
        assertEquals(1, decode("90000,Water,250;-1,Water,250;3600,Water,-5;3600,Water,0;3600,Water,250").size)
        assertEquals("28800,Water,250", logOf(mapOf("90000,Water,250" to 5L, "-1,Water,250" to 5L, "28800,Water,250" to 5L)))
    }

    @Test fun twinsFromOneSecondBothSurvive() {
        val twice = "3600,Water,250;3600,Water,250"
        assertEquals("3600,Water,250;3601,Water,250", encode(decode(twice)))
        assertEquals("3600,Water,250;3601,Water,250", logOf(marksOf(twice)))
    }

    @Test fun tiedMarksAreSentByTheSideThatWins() {
        val k = "3600,Water,250"
        assertEquals(mapOf(k to -5L), newer(mapOf(k to -5L), mapOf(k to 5L)))
        assertEquals(emptyMap<String, Long>(), newer(mapOf(k to 5L), mapOf(k to -5L)))
        assertEquals(emptyMap<String, Long>(), newer(mapOf(k to 5L), mapOf(k to 5L)))
    }

    @Test fun reminderButtonSize() {
        assertEquals(237, nudgeAmount(Profile(units = Units.FlOz), emptyList()))
        assertEquals(250, nudgeAmount(Profile(), emptyList()))
        assertEquals(500, nudgeAmount(Profile(), listOf(Entry(LocalTime.of(8, 0), Drink.Water, 500), Entry(LocalTime.NOON, Drink.Tea, 200))))
    }

    @Test fun weightRulerMarks() {
        assertEquals(listOf(30, 31, 32, 33), Units.Ml.rulerMarks(28f, 33.4f, 30..200).map { it.second })
        val lb = Units.FlOz.rulerMarks(63f, 68f, 30..200)
        assertEquals(listOf(140, 142, 144, 146, 148), lb.map { it.second })
        assertEquals(63.50f, lb.first().first, .01f)
    }

    @Test fun midnightBedtimeSaysWhichNight() {
        assertEquals("Midnight", timeLabel(LocalTime.MIDNIGHT)); assertEquals("noon", timeLabel(LocalTime.NOON, midSentence = true))
        assertEquals("11:00 PM", timeLabel(LocalTime.of(23, 0)))
        fun note(sleep: Int) = bedtimeNote(Profile(wake = LocalTime.of(9, 0), sleep = LocalTime.of(sleep, 0)))
        assertEquals("End of the day", note(0))
        assertEquals("Next morning", note(1))
        assertEquals(null, note(23))
    }

    @Test fun everyBuddyHasItsOwnVessel() = assertEquals(Buddy.entries.size, Buddy.entries.map { it.vessel }.toSet().size)

    @Test fun oneMouthfulCanBeLogged() {
        assertEquals(25, Units.Ml.snap(0f)); assertEquals(25, Units.Ml.presets.first())
        assertEquals(30, Units.FlOz.snap(0f)); assertEquals("1", Units.FlOz.amount(Units.FlOz.presets.first()))
        assertEquals(30, Units.FlOz.adopt(25)); assertEquals(25, Units.Ml.adopt(30))
    }

    @Test fun addingTheSmallButtonKeepsTheUsualAmount() {
        assertEquals(250, Units.Ml.usual); assertEquals("8", Units.FlOz.amount(Units.FlOz.usual))
    }

    @Test fun mouthfulGuideFollowsTheUnit() {
        fun guide(u: Units) = u.guide.map { "${u.format(it)} = ${mouthfuls(it)}" }
        assertEquals(listOf("150 ml = 6", "250 ml = 10", "500 ml = 20"), guide(Units.Ml))
        assertEquals(listOf("5 fl oz = 6", "8 fl oz = 9", "16 fl oz = 19"), guide(Units.FlOz))
        assertEquals("About" to "25 ml", Units.Ml.mouthful); assertEquals("Just under" to "1 fl oz", Units.FlOz.mouthful)
    }

    @Test fun inkSpreadCoversFarthestCornerAndWobblesMidTransition() {
        assertFalse(Profile().dark)
        val size = androidx.compose.ui.geometry.Size(1000f, 2000f)
        val origin = androidx.compose.ui.geometry.Offset(900f, 100f)
        val maxR = inkMaxRadius(origin, size)
        assertEquals(kotlin.math.hypot(900f, 1900f), maxR, 1e-2f)
        assertEquals(0f, inkRadiusAt(0f, 0f, 0f, 0.7f), 1e-4f)
        val samples = (0 until 36).map { inkRadiusAt(it * 0.1745f, 500f, 0.5f, 0.7f) }
        assertTrue(samples.min() < 495f && samples.max() > 505f)
        assertTrue(samples.all { it > 0f })
        assertEquals(maxR, inkRadiusAt(1.23f, maxR, 1f, 0.7f), 1e-2f)
    }

    @Test fun microInteractionPhysicsHelpers() {
        val center = magneticOffset(androidx.compose.ui.geometry.Offset(100f, 50f), androidx.compose.ui.unit.IntSize(200, 100), 10f)
        assertEquals(0f, center.x, 1e-4f)
        assertEquals(0f, center.y, 1e-4f)
        val rightEdge = magneticOffset(androidx.compose.ui.geometry.Offset(200f, 100f), androidx.compose.ui.unit.IntSize(200, 100), 10f)
        assertEquals(10f, rightEdge.x, 1e-4f)
        assertEquals(6.5f, rightEdge.y, 1e-4f)

        assertTrue(velocitySpinDegrees(1000f) > velocitySpinDegrees(200f))
        assertEquals(-42f, velocitySpinDegrees(-10_000f), 1e-4f)
        assertEquals(42f, velocitySpinDegrees(10_000f), 1e-4f)
    }

    @Test fun motionCraftHelpers() {
        val scrambled = decodeFrame("Good morning", 0.25f, 3)
        assertEquals("Good morning".length, scrambled.length)
        assertTrue(scrambled.startsWith("Goo"))
        assertEquals("Good morning", decodeFrame("Good morning", 1f, 3))

        val (cStart, tStart) = checkmarkPhases(0.275f)
        assertEquals(0.5f, cStart, 1e-3f)
        assertEquals(0f, tStart, 1e-3f)
        val (cEnd, tEnd) = checkmarkPhases(1f)
        assertEquals(1f, cEnd, 1e-3f)
        assertEquals(1f, tEnd, 1e-3f)

        val stack = ToastStackState()
        val id1 = stack.show("First")
        val id2 = stack.show("Second")
        assertEquals(listOf(id2, id1), stack.items.map { it.id })
        stack.dismiss(id2)
        assertEquals(listOf(id1), stack.items.map { it.id })
    }

    @Test fun hiddenDrinksEncodingNeverHidesWater() {
        val encoded = encodeHiddenDrinks(setOf(Drink.Water, Drink.Soda, Drink.Coffee))
        assertEquals("Coffee,Soda", encoded)
        assertEquals(setOf(Drink.Coffee, Drink.Soda), decodeHiddenDrinks(encoded))
        assertEquals(setOf(Drink.Coffee, Drink.Soda), decodeHiddenDrinks("Water,Coffee,Nope,Soda"))
        assertEquals(emptySet<Drink>(), decodeHiddenDrinks(""))
        assertEquals(emptySet<Drink>(), decodeHiddenDrinks("Water"))
    }

    @Test fun hydrationOverridesRoundTripAndClamp() {
        val overrides = mapOf(Drink.Soda to 0.75f, Drink.Coffee to 0.6f)
        val encoded = encodeHydrationOverrides(overrides)
        assertEquals("Coffee:60,Soda:75", encoded)
        assertEquals(overrides, decodeHydrationOverrides(encoded))

        val clamped = decodeHydrationOverrides("Coffee:10,Tea:150,Water:100,Nope:80,Milk:abc,Broken")
        assertEquals(mapOf(Drink.Coffee to 0.5f, Drink.Tea to 1.0f, Drink.Water to 1.0f), clamped)
        assertEquals(emptyMap<Drink, Float>(), decodeHydrationOverrides(""))
    }

    @Test fun profileDrinkCustomizationHelpers() {
        val p = Profile(
            hiddenDrinks = setOf(Drink.Water, Drink.Coffee, Drink.Soda),
            hydrationOverrides = mapOf(Drink.Coffee to 0.6f, Drink.Tea to 0.95f),
        )
        val visible = p.visibleDrinks()
        assertTrue(Drink.Water in visible)
        assertFalse(Drink.Coffee in visible)
        assertFalse(Drink.Soda in visible)
        assertEquals(Drink.entries.size - 2, visible.size)

        assertEquals(0.6f, p.hydrationOf(Drink.Coffee), 1e-4f)
        assertEquals(0.95f, p.hydrationOf(Drink.Tea), 1e-4f)
        assertEquals(Drink.Milk.hydration, p.hydrationOf(Drink.Milk), 1e-4f)

        assertEquals(150, p.effectiveMl(Entry(LocalTime.NOON, Drink.Coffee, 250)))
        assertEquals(190, p.effectiveMl(Entry(LocalTime.NOON, Drink.Tea, 200)))
        assertEquals(500, p.effectiveMl(Entry(LocalTime.NOON, Drink.Water, 500)))
    }

    @Test fun exportCsvFormatsChronologicallyWithCustomHydration() {
        val t = LocalDate.of(2026, 12, 7)
        val p = Profile(goalMl = 2200, hydrationOverrides = mapOf(Drink.Coffee to 0.65f))
        val logs = mapOf(
            t to listOf(
                Entry(LocalTime.of(14, 30), Drink.Coffee, 200),
                Entry(LocalTime.of(8, 5), Drink.Water, 500),
            ),
            t.minusDays(1) to listOf(
                Entry(LocalTime.of(9, 0), Drink.Tea, 300),
            ),
        )
        val csv = exportCsv(p, logs, { d -> if (d == t) 2200 else 2000 })
        val lines = csv.lines()
        assertEquals(4, lines.size)
        assertEquals("date,weekday,time,drink,ml,hydration_factor,effective_ml,daily_goal_ml", lines[0])
        assertEquals("2026-12-06,Sunday,09:00,Tea,300,0.90,270,2000", lines[1])
        assertEquals("2026-12-07,Monday,08:05,Water,500,1.00,500,2200", lines[2])
        assertEquals("2026-12-07,Monday,14:30,Coffee,200,0.65,130,2200", lines[3])
    }
}
