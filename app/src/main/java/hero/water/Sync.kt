package hero.water

import android.app.Activity
import android.content.Context
import android.util.Log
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
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Optional Google sign-in that keeps the profile and every day's log in Firestore under users/{uid}.
 * Local SharedPreferences stay the source of truth for the UI. Days merge drink by drink (see [Marks]); the profile and a
 * day's goal carry an "at" stamp and the newer side wins, except that the account's profile wins a device's first sync.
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

        // Merge writes: only the marks sent here change in the cloud, so an offline device can't wipe drinks it never saw.
        fun pushDay(d: LocalDate, marks: Marks) {
            if (store.dayStamp(d) == 0L) store.putDay(d, store.rawDay(d).first, store.rawDay(d).second, push = false) // stamp legacy days
            val (log, goal) = store.rawDay(d)
            val data = mutableMapOf<String, Any>("log" to log, "goal" to goal, "at" to store.dayStamp(d)) // "log" is for older app versions
            if (marks.isNotEmpty()) data["marks"] = marks // merging an empty map would replace the whole field
            days.document(d.toString()).set(data, SetOptions.merge())
        }
        fun pushProfile() {
            val p = store.profile()
            userDoc.set(mapOf(
                "buddy" to p.buddy.name, "gender" to p.gender.name, "weight" to p.weightKg, "activity" to p.activity.name,
                "climate" to p.climate.name, "wake" to p.wake.toSecondOfDay(), "sleep" to p.sleep.toSecondOfDay(),
                "goal" to p.goalMl, "reminders" to p.reminders, "units" to p.units.name, "lb" to p.lb, "at" to maxOf(store.profileStamp(), 1L),
            ))
        }
        // Days wait for the first merge: pushing before it would overwrite the cloud's "log" with drinks this device
        // hasn't received yet. Whatever changes meanwhile is picked up by that merge.
        var first = true
        Store.changed = { d, marks -> if (d == null) pushProfile() else if (!first) pushDay(d, marks) }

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

        listeners += days.addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (snap == null || (first && snap.metadata.isFromCache)) return@addSnapshotListener
            var changed = false
            // First server answer: every day. After that only what changed.
            // ponytail: the first pass walks all days; fine for years of history, page it if it ever gets huge
            val docs = if (first) snap.documents else snap.getDocumentChanges(MetadataChanges.INCLUDE).map { it.document }
            for (doc in docs) {
                if (doc.metadata.hasPendingWrites()) continue // our own write echoing back; other docs in this batch still count
                val d = runCatching { LocalDate.parse(doc.id) }.getOrNull() ?: continue
                try {
                    val remote = mergeMarks(marksOf(doc.getString("log") ?: ""), marksIn(doc))
                    val local = store.marks(d)
                    val merged = mergeMarks(local, remote)
                    val at = doc.getLong("at") ?: 0
                    val before = store.rawDay(d)
                    val cloudGoal = doc.getLong("goal")?.toInt()
                    val goal = if (at > store.dayStamp(d)) cloudGoal ?: before.second else before.second // newer side's goal
                    if (merged != local || goal != before.second) {
                        store.applyDay(d, merged, goal, maxOf(at, store.dayStamp(d)))
                        if (store.rawDay(d) != before) changed = true
                    }
                    val missing = newer(merged, remote)
                    // Strictly newer only: equal stamps with different goals must not ping-pong.
                    val goalStale = store.dayStamp(d) > at && store.rawDay(d).first.isNotEmpty() && goal != cloudGoal
                    if (missing.isNotEmpty() || goalStale) pushDay(d, missing)
                } catch (e: RuntimeException) { // a field of the wrong type: skip that day, keep syncing the rest
                    Log.w("QuenchKwest", "Unreadable cloud day $d", e)
                }
            }
            if (first) { // days this device has that the cloud doesn't yet (logged while signed out, or never synced)
                val remote = snap.documents.map { it.id }.toSet()
                store.knownDays().filter { it.toString() !in remote }.forEach { pushDay(it, store.marks(it)) }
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

    private fun marksIn(doc: DocumentSnapshot): Marks = (doc.get("marks") as? Map<*, *>).orEmpty().entries
        .mapNotNull { (k, v) -> if (k is String && v is Long) k to v else null }.toMap()

    private fun profileOf(s: DocumentSnapshot) = runCatching {
        val units = Units.entries.firstOrNull { it.name == s.getString("units") } ?: Units.Ml
        Profile(
            buddy = Buddy.valueOf(s.getString("buddy")!!), gender = Gender.valueOf(s.getString("gender")!!),
            weightKg = s.getLong("weight")!!.toInt(), activity = hero.water.Activity.valueOf(s.getString("activity")!!),
            climate = Climate.valueOf(s.getString("climate")!!),
            wake = LocalTime.ofSecondOfDay(s.getLong("wake")!!), sleep = LocalTime.ofSecondOfDay(s.getLong("sleep")!!),
            goalMl = s.getLong("goal")!!.toInt(), reminders = s.getBoolean("reminders") ?: false,
            units = units, lb = s.getBoolean("lb") ?: (units == Units.FlOz),
        )
    }.getOrNull() // a malformed cloud profile is ignored rather than crashing the app

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { k ->
        addOnSuccessListener { k.resume(it) }
        addOnFailureListener { k.resumeWithException(it) }
    }
}
