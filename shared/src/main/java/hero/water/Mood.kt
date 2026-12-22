package hero.water

import java.time.LocalTime

enum class CatMood(val label: String) {
    Asleep("asleep"), Dozy("dozing"), Content("content"), Thrilled("thrilled")
}

fun paceMl(p: Profile, now: LocalTime): Int {
    val time = now.toSecondOfDay()
    val wake = p.wake.toSecondOfDay()
    val sleep = p.sleep.toSecondOfDay()
    val awakeFor = Math.floorMod(sleep - wake, 86400).takeIf { it > 0 } ?: 86400
    val elapsed = if (sleep > wake) (time - wake).coerceIn(0, awakeFor)
        else minOf(time, sleep) + (time - wake).coerceAtLeast(0)
    return (p.goalMl.toLong() * elapsed / awakeFor).toInt()
}

fun moodOf(p: Profile, drank: Int, now: LocalTime) = when {
    !awake(p, now) -> CatMood.Asleep
    drank >= p.goalMl -> CatMood.Thrilled
    paceMl(p, now) - drank >= p.goalMl / 4 -> CatMood.Dozy
    else -> CatMood.Content
}
