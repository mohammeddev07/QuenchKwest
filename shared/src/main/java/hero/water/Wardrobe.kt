package hero.water

import hero.water.shared.R
import java.time.DateTimeException
import java.time.LocalDate
import java.time.Month
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

enum class CatHat(val art: Int) {
    Santa(R.drawable.cat_hat), Party(R.drawable.cat_party), Pumpkin(R.drawable.cat_pumpkin),
    Kufi(R.drawable.cat_kufi), Hearts(R.drawable.cat_hearts),
}

data class CatOutfit(val hat: CatHat? = null, val lantern: Boolean = false)

private const val RAMADAN = 9
private const val SHAWWAL = 10
private const val EID_DAYS = 3

fun catOutfit(day: LocalDate): CatOutfit {
    val (hijriMonth, hijriDay) = try {
        HijrahDate.from(day).let { it.get(ChronoField.MONTH_OF_YEAR) to it.get(ChronoField.DAY_OF_MONTH) }
    } catch (_: DateTimeException) {
        0 to 0
    }
    val ramadan = hijriMonth == RAMADAN
    val eid = hijriMonth == SHAWWAL && hijriDay <= EID_DAYS
    val hat = when {
        day.dayOfYear == 1 || day.plusDays(1).dayOfYear == 1 -> CatHat.Party
        eid -> CatHat.Kufi
        day.month == Month.FEBRUARY && day.dayOfMonth == 14 -> CatHat.Hearts
        ramadan -> CatHat.Kufi
        day.month == Month.OCTOBER && day.dayOfMonth >= 25 -> CatHat.Pumpkin
        day.month == Month.DECEMBER -> CatHat.Santa
        else -> null
    }
    return CatOutfit(hat, ramadan)
}

internal class HatSpot(val x: Float, val y: Float, val tilt: Float, val size: Float)

internal val hatSpots = mapOf(
    R.drawable.cat_e0 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_i0 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_i1 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_i2 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_i3 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_t0 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_t1 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_z7 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_z8 to HatSpot(235.87f, 55.95f, -3f, 3.09f),
    R.drawable.cat_g0 to HatSpot(229.69f, 55.95f, -5f, 3.09f),
    R.drawable.cat_g1 to HatSpot(242.06f, 55.95f, -1f, 3.09f),
    R.drawable.cat_j0 to HatSpot(238.02f, 124.93f, -3f, 3.1f),
    R.drawable.cat_j1 to HatSpot(331.33f, 250.52f, 2f, 1.9f),
    R.drawable.cat_r2 to HatSpot(331.33f, 250.52f, 2f, 1.9f),
    R.drawable.cat_j2 to HatSpot(319.24f, 129.61f, -14f, 1.91f),
    R.drawable.cat_j3 to HatSpot(309.46f, 198.77f, 2f, 1.91f),
    R.drawable.cat_r4 to HatSpot(309.46f, 198.77f, 2f, 1.91f),
    R.drawable.cat_j4 to HatSpot(330.9f, 169.52f, 12f, 1.9f),
    R.drawable.cat_j5 to HatSpot(321.59f, 267.37f, 2f, 1.91f),
    R.drawable.cat_j6 to HatSpot(236.39f, 85.42f, -3f, 3.1f),
    R.drawable.cat_r0 to HatSpot(347.23f, 219.54f, 2f, 1.91f),
    R.drawable.cat_r1 to HatSpot(339.57f, 231.76f, 2f, 1.9f),
    R.drawable.cat_r3 to HatSpot(316.32f, 222.58f, 2f, 1.9f),
    R.drawable.cat_r5 to HatSpot(325.44f, 218.43f, 4f, 1.9f),
    R.drawable.cat_r6 to HatSpot(327.97f, 239.16f, 2f, 1.91f),
    R.drawable.cat_r7 to HatSpot(327.62f, 230.62f, 2f, 1.9f),
    R.drawable.cat_z0 to HatSpot(235.87f, 75.71f, -3f, 3.09f),
    R.drawable.cat_z11 to HatSpot(235.87f, 75.71f, -3f, 3.09f),
    R.drawable.cat_z1 to HatSpot(235.87f, 71.32f, -3f, 3.09f),
    R.drawable.cat_z3 to HatSpot(235.87f, 71.32f, -3f, 3.09f),
    R.drawable.cat_z2 to HatSpot(235.87f, 66.93f, -3f, 3.09f),
    R.drawable.cat_z4 to HatSpot(235.87f, 73.51f, -3f, 3.09f),
    R.drawable.cat_z5 to HatSpot(235.87f, 64.73f, -3f, 3.09f),
    R.drawable.cat_z6 to HatSpot(235.87f, 60.34f, -3f, 3.09f),
    R.drawable.cat_z9 to HatSpot(235.87f, 62.53f, -3f, 3.09f),
    R.drawable.cat_z10 to HatSpot(235.87f, 69.12f, -3f, 3.09f),
)
