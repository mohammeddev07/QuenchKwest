package hero.water

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestore
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Optional Google sign-in that keeps the profile and every day's log in Firestore under users/{uid}.
 * Local SharedPreferences stay the source of truth for the UI; each record carries an "at" stamp and the newer side wins.
 * The first sync of an account on a device merges instead (union of drinks, the account's profile), so nothing is lost.
 * Firestore queues writes while offline and sends them when the connection is back.
 */
object Sync {
    /** Bumped whenever cloud data lands locally; the UI reloads on it. */
    val version = mutableIntStateOf(0)
    val user: FirebaseUser? get() = Firebase.auth.currentUser
    private val listeners = mutableListOf<ListenerRegistration>()

    suspend fun signIn(activity: Activity) {
        val google = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val cred = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(google).build()).credential
        check(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential ${cred.type}" }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        start(activity)
    }

    /** Stops syncing; this device keeps its data. */
    suspend fun signOut(c: Context) {
        stop()
        Firebase.auth.signOut()
        CredentialManager.create(c).clearCredentialState(ClearCredentialStateRequest())
    }

    /** Begin two-way sync for the signed-in account (no-op when signed out). Safe to call repeatedly. */
    fun start(c: Context) {
        val uid = user?.uid ?: return
        stop()
        val app = c.applicationContext
        val store = Store(app)
        val db = Firebase.firestore
        val userDoc = db.document("users/$uid")
        val days = userDoc.collection("days")
        val merging = store.syncedUid != uid

        fun pushDay(d: LocalDate) {
            if (store.dayStamp(d) == 0L) store.putDay(d, store.rawDay(d).first, store.rawDay(d).second, push = false) // stamp legacy days
            val (log, goal) = store.rawDay(d)
            days.document(d.toString()).set(mapOf("log" to log, "goal" to goal, "at" to store.dayStamp(d)))
        }
        fun pushProfile() {
            val p = store.profile()
            userDoc.set(mapOf(
                "buddy" to p.buddy.name, "gender" to p.gender.name, "weight" to p.weightKg, "activity" to p.activity.name,
                "climate" to p.climate.name, "wake" to p.wake.toSecondOfDay(), "sleep" to p.sleep.toSecondOfDay(),
                "goal" to p.goalMl, "reminders" to p.reminders, "at" to maxOf(store.profileStamp(), 1L),
            ))
        }
        Store.changed = { d -> if (d == null) pushProfile() else pushDay(d) }

        // Both listeners include metadata changes and ignore cache-only snapshots until the server has answered once:
        // a fresh device's empty cache must never be mistaken for "the cloud has nothing".
        var profileFirst = true
        listeners += userDoc.addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (snap == null || snap.metadata.hasPendingWrites() || (profileFirst && snap.metadata.isFromCache)) return@addSnapshotListener
            val mergeNow = merging && profileFirst
            profileFirst = false
            val remoteAt = snap.getLong("at")
            when {
                remoteAt == null -> pushProfile()                                // first device on this account
                mergeNow || remoteAt > store.profileStamp() -> {                 // the account's settings win a merge
                    val p = profileOf(snap) ?: return@addSnapshotListener
                    val remindersChanged = p.reminders != store.profile().reminders
                    store.save(p, at = remoteAt, push = false)
                    if (remindersChanged) Reminder.schedule(app, p.reminders)
                    version.intValue++
                }
                remoteAt < store.profileStamp() -> pushProfile()
            }
        }

        var first = true
        listeners += days.addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (snap == null || (first && snap.metadata.isFromCache)) return@addSnapshotListener
            var changed = false
            // First server answer: every day. After that only what changed.
            // ponytail: the first pass walks all days; fine for years of history, page it if it ever gets huge
            val docs = if (first) snap.documents else snap.documentChanges.map { it.document }
            for (doc in docs) {
                if (doc.metadata.hasPendingWrites()) continue // our own write echoing back; other docs in this batch still count
                val d = runCatching { LocalDate.parse(doc.id) }.getOrNull() ?: continue
                val log = doc.getString("log") ?: ""
                val goal = doc.getLong("goal")?.toInt() ?: store.goalOn(d)
                val at = doc.getLong("at") ?: 0
                val (localLog, _) = store.rawDay(d)
                when {
                    first && merging && localLog.isNotEmpty() && localLog != log -> {         // both devices logged this day
                        store.putDay(d, unionLogs(localLog, log), goal); changed = true    // putDay pushes the union back
                    }
                    at > store.dayStamp(d) -> { store.putDay(d, log, goal, at, push = false); changed = true }
                    at < store.dayStamp(d) -> pushDay(d)
                }
            }
            if (first) { // days this device has that the cloud doesn't yet (logged while signed out, or never synced)
                val remote = snap.documents.map { it.id }.toSet()
                store.knownDays().filter { it.toString() !in remote }.forEach(::pushDay)
                store.syncedUid = uid
                first = false
            }
            if (changed) version.intValue++
        }
    }

    fun stop() {
        listeners.forEach { it.remove() }
        listeners.clear()
        Store.changed = null
    }

    private fun profileOf(s: DocumentSnapshot) = runCatching {
        Profile(
            buddy = Buddy.valueOf(s.getString("buddy")!!), gender = Gender.valueOf(s.getString("gender")!!),
            weightKg = s.getLong("weight")!!.toInt(), activity = hero.water.Activity.valueOf(s.getString("activity")!!),
            climate = Climate.valueOf(s.getString("climate")!!),
            wake = LocalTime.ofSecondOfDay(s.getLong("wake")!!), sleep = LocalTime.ofSecondOfDay(s.getLong("sleep")!!),
            goalMl = s.getLong("goal")!!.toInt(), reminders = s.getBoolean("reminders") ?: false,
        )
    }.getOrNull() // a malformed cloud profile is ignored rather than crashing the app

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { k ->
        addOnSuccessListener { k.resume(it) }
        addOnFailureListener { k.resumeWithException(it) }
    }
}
