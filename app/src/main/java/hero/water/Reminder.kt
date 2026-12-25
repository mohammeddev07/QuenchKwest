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
import android.media.AudioAttributes
import androidx.core.content.edit
import androidx.core.net.toUri
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.LocalTime
import kotlin.random.Random

class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val store = Store(c)
        if (!store.onboarded) return
        when (i.action) {
            DRINK -> {
                store.addNow(Drink.Water, i.getIntExtra("ml", store.profile().units.usual), store.goalOn(LocalDate.now()))
                val pending = goAsync()
                Health.after { pending.finish() }
            }
            SNOOZE -> {
                c.getSharedPreferences("reminder", Context.MODE_PRIVATE).edit {
                    putLong("snooze_until", System.currentTimeMillis() + 3_600_000L)
                }
                c.getSystemService(NotificationManager::class.java).cancel(ID)
                refresh(c)
            }
            null -> refresh(c, deliver = true)
            else -> refresh(c)
        }
    }

    companion object {
        private const val DRINK = "hero.water.DRINK"
        private const val SNOOZE = "hero.water.SNOOZE"
        private const val CHANNEL = "hydration_chime"
        private const val ID = 1

        fun channel(c: Context): String {
            val nm = c.getSystemService(NotificationManager::class.java)
            val old = nm.getNotificationChannel("nudge")
            if (old != null && (old.hasUserSetSound() || old.hasUserSetImportance() ||
                    old.importance < NotificationManager.IMPORTANCE_DEFAULT || old.sound == null)) return old.id
            if (nm.getNotificationChannel(CHANNEL) == null) {
                val name = c.resources.getResourceEntryName(R.raw.quench_chime)
                val sound = "android.resource://${c.packageName}/raw/$name".toUri()
                val audio = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Smart drink reminders",
                    NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "A three-note water chime for hydration check-ins"
                    setSound(sound, audio)
                })
            }
            return CHANNEL
        }

        fun enabled(c: Context): Boolean {
            val manager = c.getSystemService(NotificationManager::class.java)
            return manager.areNotificationsEnabled() &&
                manager.getNotificationChannel(channel(c))?.importance != NotificationManager.IMPORTANCE_NONE
        }

        fun refresh(c: Context, deliver: Boolean = false) {
            val manager = c.getSystemService(NotificationManager::class.java)
            val alarms = c.getSystemService(AlarmManager::class.java)
            val alarm = PendingIntent.getBroadcast(c, 0, Intent(c, Reminder::class.java), PendingIntent.FLAG_IMMUTABLE)
            alarms.cancel(alarm)
            if (!deliver) manager.cancel(ID)
            val store = Store(c)
            val p = store.profile()
            if (!store.onboarded || !p.reminders) return
            val now = ZonedDateTime.now()
            val today = store.day(now.toLocalDate())
            val yesterday = store.day(now.toLocalDate().minusDays(1))
            val prefs = c.getSharedPreferences("reminder", Context.MODE_PRIVATE)
            val last = prefs.getLong("sent", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
            val snoozeUntil = prefs.getLong("snooze_until", 0L).takeIf { it > 0 }?.let(Instant::ofEpochMilli)
            val usual = usualTimes(store.recentDays(now.toLocalDate()))
            fun next(sent: Instant?) = nextReminder(p, now, today, yesterday, sent, usual, snoozeUntil)
            var due = next(last) ?: return
            val allowed = enabled(c)
            if (deliver && due <= now && allowed) {
                post(c)
                prefs.edit { putLong("sent", now.toInstant().toEpochMilli()) }
                due = next(now.toInstant()) ?: return
            }
            val earliest = if (allowed) now.plusMinutes(5) else now.plusHours(2)
            alarms.set(if (allowed) AlarmManager.RTC_WAKEUP else AlarmManager.RTC, maxOf(due, earliest).toInstant().toEpochMilli(), alarm)
        }

        fun post(c: Context) {
            val store = Store(c)
            val p = store.profile().copy(goalMl = store.goalOn(LocalDate.now()))
            val today = store.today()
            val (title, text) = nudge(p, today.sumOf { it.effectiveMl }, currentStreak(store.logs().keys))
            val manager = c.getSystemService(NotificationManager::class.java)
            val notification = Notification.Builder(c, channel(c))
                .setSmallIcon(R.drawable.ic_notif_droplet).setColor(p.buddy.accent.toArgb())
                .setContentIntent(PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true).setContentTitle(title).setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
            val ml = nudgeAmount(p, today)
            val log = PendingIntent.getBroadcast(c, 1, Intent(c, Reminder::class.java).setAction(DRINK).putExtra("ml", ml),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT)
            notification.addAction(Notification.Action.Builder(null, "+ ${p.units.format(ml)} water", log).build())
            val snooze = PendingIntent.getBroadcast(c, 2, Intent(c, Reminder::class.java).setAction(SNOOZE),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT)
            notification.addAction(Notification.Action.Builder(null, "Snooze 1h", snooze).build())
            val now = ZonedDateTime.now()
            val bed = now.toLocalDate().atTime(p.sleep).atZone(now.zone).let { if (it <= now) it.plusDays(1) else it }
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            notification.setTimeoutAfter(java.time.Duration.between(now, minOf(bed, midnight, now.plusHours(1))).toMillis())
            if (manager.areNotificationsEnabled()) manager.notify(ID, notification.build())
        }
    }
}

fun nudgeAmount(p: Profile, today: List<Entry>) = today.lastOrNull { it.drink == Drink.Water }?.ml ?: p.units.usual

fun nudge(p: Profile, drank: Int, streak: Int, now: LocalTime = LocalTime.now(), rnd: Random = Random.Default): Pair<String, String> {
    val cat = p.buddy.cat
    val cup = if (p.buddy.vessel == Vessel.Round) "glass" else p.buddy.vessel.name.lowercase()
    fun ml(n: Int) = p.units.format(n)
    val left = (p.goalMl - drank).coerceAtLeast(0)
    val window = Math.floorMod(p.sleep.toSecondOfDay() - p.wake.toSecondOfDay(), 86400).takeIf { it > 0 } ?: 86400
    val sinceWake = Math.floorMod(now.toSecondOfDay() - p.wake.toSecondOfDay(), 86400).coerceAtMost(window)
    val toBed = window - sinceWake
    val behind = paceMl(p, now) - drank
    return when {
        left == 0 -> listOf(
            "Goal reached 🏆" to "$cat is purring. You’ve logged ${ml(drank)} today.",
            "You already won today 🎉" to "${ml(drank)} and counting. $cat is impressed.",
        )
        drank == 0 && streak > 0 && toBed < 4 * 3600 -> listOf(
            "Your $streak-day streak" to "Had a drink today? Add it to your log.",
            "$cat is guarding your $streak-day streak" to "Remember to log any drinks you’ve had today.",
        )
        drank == 0 && sinceWake < 3 * 3600 -> listOf(
            "Rise and sip ☀️" to "$cat is staring at an empty $cup. First drink of the day?",
            "A hello from $cat 🐾" to "Ready to log your first drink?",
        )
        drank == 0 -> listOf(
            "$cat's $cup is bone dry 🏜️" to "Nothing logged yet today. Even a few gulps count.",
            "Psst. It's been a while 👀" to "$cat hasn't seen you drink anything today. Had a sip?",
        )
        left <= p.goalMl / 4 -> listOf(
            "So close! ${ml(left)} to go 🎯" to "$cat is already warming up the confetti.",
            "Only ${ml(left)} to go!" to "Log your next drink when you’re ready.",
        )
        toBed < 2 * 3600 -> listOf(
            "Last call 🌙" to "${ml(left)} left before bed. A small glass now, then sweet dreams.",
            "$cat is getting sleepy 😴" to "One more drink before bed? ${ml(left)} to go.",
        )
        behind >= 500 -> listOf(
            "$cat is checking in 🐾" to "You’re ${ml(behind)} behind pace. Any drinks to log?",
            "Hydration check 💧" to "${ml(behind)} behind today’s pace. ${ml(drank)} logged so far.",
        )
        else -> listOf(
            "A moment for water 💧" to "${ml(drank)} down, ${ml(left)} to go. Any drinks to add?",
            "$cat says: sip o'clock ⏰" to "${ml(drank)} of ${ml(p.goalMl)} logged today.",
        )
    }.random(rnd)
}
