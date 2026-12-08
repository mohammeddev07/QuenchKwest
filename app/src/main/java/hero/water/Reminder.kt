package hero.water

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.toArgb
import java.time.LocalTime
import kotlin.random.Random

/** Every ~2 h while awake and under goal, post a nudge. Inexact alarms: no exact-alarm permission needed. */
class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val store = Store(c)
        val p = store.profile()
        when (i.action) {
            // Alarms are wiped on reboot; put ours back.
            Intent.ACTION_BOOT_COMPLETED -> if (store.onboarded) schedule(c, p.reminders)
            DRINK -> {
                logFromNotification(c, store, p, i)
                val pending = goAsync() // keeps the process alive until Health Connect has the drink
                Health.after { pending.finish() }
            }
            else -> if (p.reminders && awake(p) && store.today().sumOf { it.effectiveMl } < p.goalMl) post(c)
        }
    }

    /** The notification's "+ 250 ml" / "+ 8 fl oz" button: log it without opening the app, then say thanks in place of the nudge. */
    private fun logFromNotification(c: Context, store: Store, p: Profile, i: Intent) {
        val ml = i.getIntExtra("ml", 250)
        val today = store.addNow(Drink.Water, ml, p.goalMl)
        val total = today.sumOf { it.effectiveMl }
        val (title, text) = if (total >= p.goalMl) "Goal smashed! 🎉" to "${p.buddy.cat} is purring. ${p.units.format(total)} today."
            else "Logged ${p.units.format(ml)} water 💧" to "${p.units.amount(total)} of ${p.units.format(p.goalMl)}. ${p.buddy.cat} approves."
        notify(c, base(c, p).setContentTitle(title).setContentText(text).setTimeoutAfter(6_000))
    }

    companion object {
        private const val DRINK = "hero.water.DRINK"

        /** The nudge itself, no checks: the alarm calls it after its checks, Settings calls it to preview. */
        fun post(c: Context) {
            val store = Store(c)
            val p = store.profile()
            val today = store.today()
            val (title, text) = nudge(p, today.sumOf { it.effectiveMl }, currentStreak(store.logs().keys))
            // One-tap log: water, sized like today's last glass of it.
            val ml = nudgeAmount(p, today)
            val log = PendingIntent.getBroadcast(c, 1, Intent(c, Reminder::class.java).setAction(DRINK).putExtra("ml", ml),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            notify(c, base(c, p).setContentTitle(title).setContentText(text).setStyle(Notification.BigTextStyle().bigText(text))
                .addAction(Notification.Action.Builder(null, "+ ${p.units.format(ml)} water", log).build()))
        }

        private fun base(c: Context, p: Profile): Notification.Builder = Notification.Builder(c, "nudge")
            .setSmallIcon(R.drawable.ic_notif_droplet).setColor(p.buddy.accent.toArgb()) // accent tints the icon in the shade
            .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true).setOnlyAlertOnce(true) // the "Logged" update replaces the nudge silently

        private fun notify(c: Context, b: Notification.Builder) {
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel("nudge", "Drink reminders", NotificationManager.IMPORTANCE_DEFAULT))
            nm.notify(1, b.build())
        }

        fun schedule(c: Context, on: Boolean) {
            val am = c.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(c, 0, Intent(c, Reminder::class.java), PendingIntent.FLAG_IMMUTABLE)
            am.cancel(pi)
            val every = 2 * AlarmManager.INTERVAL_HOUR
            if (on) am.setInexactRepeating(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + every, every, pi)
        }
    }
}

/** The reminder's one-tap size: today's last glass of water, else the unit's everyday size. */
fun nudgeAmount(p: Profile, today: List<Entry>) = today.lastOrNull { it.drink == Drink.Water }?.ml ?: p.units.presets[1]

/**
 * What the nudge says, picked from where the day stands (streak at risk, nothing yet, nearly done, behind, bedtime),
 * with a couple of variants each so it doesn't read like a robot. Pure, so it's unit-tested.
 */
fun nudge(p: Profile, drank: Int, streak: Int, now: LocalTime = LocalTime.now(), rnd: Random = Random.Default): Pair<String, String> {
    val cat = p.buddy.cat
    val cup = if (p.buddy.vessel == Vessel.Round) "glass" else p.buddy.vessel.name.lowercase()
    fun ml(n: Int) = p.units.format(n)
    val left = (p.goalMl - drank).coerceAtLeast(0)
    val window = Math.floorMod(p.sleep.toSecondOfDay() - p.wake.toSecondOfDay(), 86400).takeIf { it > 0 } ?: 86400
    val elapsed = Math.floorMod(now.toSecondOfDay() - p.wake.toSecondOfDay(), 86400).coerceAtMost(window)
    val toBed = window - elapsed
    val behind = (p.goalMl.toLong() * elapsed / window).toInt() - drank // vs. an even pace through the waking day
    return when {
        left == 0 -> listOf( // only via Settings' test button: real nudges stop at the goal
            "Goal done. Bonus round? 🏆" to "$cat is purring. Extra sips are always welcome.",
            "You already won today 🎉" to "${ml(drank)} and counting. $cat is impressed.",
        )
        drank == 0 && streak > 0 && toBed < 4 * 3600 -> listOf(
            "🔥 $streak-day streak on the line" to "Nothing logged today. One sip before bed keeps it alive.",
            "$cat is guarding your $streak-day streak" to "…but can't drink for you. One glass and it's safe.",
        )
        drank == 0 && elapsed < 3 * 3600 -> listOf(
            "Rise and sip ☀️" to "$cat is staring at an empty $cup. First drink of the day?",
            "Good morning from $cat 🐾" to "A glass of water wakes you up faster than scrolling does.",
        )
        drank == 0 -> listOf(
            "$cat's $cup is bone dry 🏜️" to "Nothing logged yet today. Even a few gulps count.",
            "Psst. It's been a while 👀" to "$cat hasn't seen you drink anything today. Fix that?",
        )
        left <= p.goalMl / 4 -> listOf(
            "So close! ${ml(left)} to go 🎯" to "$cat is already warming up the confetti.",
            "Only ${ml(left)} to go!" to "One more $cup and $cat starts purring.",
        )
        toBed < 2 * 3600 -> listOf(
            "Last call 🌙" to "${ml(left)} left before bed. A small glass now, then sweet dreams.",
            "$cat is getting sleepy 😴" to "One more drink before bed? ${ml(left)} to go.",
        )
        behind >= 500 -> listOf(
            "$cat is side-eyeing you 😼" to "You're ${ml(behind)} behind pace. A big glass catches you up.",
            "Hydration check 💧" to "${ml(behind)} behind where you'd usually be. Nothing a glass can't fix.",
        )
        else -> listOf(
            "Right on pace 💪" to "${ml(drank)} down, ${ml(left)} to go. A glass now keeps it that way.",
            "$cat says: sip o'clock ⏰" to "You're on track for ${ml(p.goalMl)}. Keep it flowing.",
        )
    }.random(rnd)
}
