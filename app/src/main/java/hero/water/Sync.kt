package hero.water

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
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

enum class SyncState { Idle, Syncing, Synced, Offline }

object Sync {
    val version = mutableIntStateOf(0)
    val state = mutableStateOf(SyncState.Idle)
    val lastSyncedAt = mutableLongStateOf(0L)
    val user: FirebaseUser? get() = Firebase.auth.currentUser
    private val listeners = mutableListOf<ListenerRegistration>()

    suspend fun signInAndRestore(activity: Activity): Boolean {
        val google = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val cred = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(google).build()).credential
        check(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential ${cred.type}" }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val uid = user?.uid ?: return false
        val snap = Firebase.firestore.document("users/$uid").get().await()
        val restored = profileOf(snap)
        val store = Store(activity)
        if (restored != null) {
            store.save(restored, at = snap.getLong("at") ?: System.currentTimeMillis(), push = false)
            start(activity)
            version.intValue++
            return true
        }
        start(activity)
        return false
    }

    suspend fun signIn(activity: Activity) {
        val google = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val cred = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(google).build()).credential
        check(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential ${cred.type}" }
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        start(activity)
    }

    suspend fun signOut(c: Context) {
        stop()
        Firebase.auth.signOut()
        CredentialManager.create(c).clearCredentialState(ClearCredentialStateRequest())
    }

    fun start(c: Context) {
        val uid = user?.uid ?: return
        stop()
        state.value = SyncState.Syncing
        val app = c.applicationContext
        val store = Store(app)
        val db = Firebase.firestore
        val userDoc = db.document("users/$uid")
        val days = userDoc.collection("days")
        try {
            if (store.useAccount(uid)) version.intValue++
        } catch (e: IllegalStateException) {
            Log.w("QuenchKwest", "Sync paused: account switch failed", e)
            return
        }
        val merging = store.syncedUid != uid

        fun pushDay(d: LocalDate, marks: Marks) {
            if (store.dayStamp(d) == 0L) store.putDay(d, store.rawDay(d).first, store.rawDay(d).second, push = false)
            val (log, goal) = store.rawDay(d)
            val data = mutableMapOf<String, Any>("log" to log, "goal" to goal, "at" to store.dayStamp(d))
            if (marks.isNotEmpty()) data["marks"] = marks
            days.document(d.toString()).set(data, SetOptions.merge())
        }
        fun pushProfile() {
            val p = store.profile()
            userDoc.set(mapOf(
                "buddy" to p.buddy.name, "gender" to p.gender.name, "weight" to p.weightKg, "activity" to p.activity.name,
                "climate" to p.climate.name, "wake" to p.wake.toSecondOfDay(), "sleep" to p.sleep.toSecondOfDay(),
                "goal" to p.goalMl, "reminders" to p.reminders, "units" to p.units.name, "lb" to p.lb, "dark" to p.dark,
                "presets" to encodePresets(p.presets),
                "hidden_drinks" to encodeHiddenDrinks(p.hiddenDrinks),
                "hydration_overrides" to encodeHydrationOverrides(p.hydrationOverrides),
                "at" to maxOf(store.profileStamp(), 1L),
            ))
        }
        var first = true
        Store.changed = { d, marks -> if (d == null) pushProfile() else if (!first) pushDay(d, marks) }

        var profileFirst = true
        listeners += userDoc.addSnapshotListener(MetadataChanges.INCLUDE) { snap, _ ->
            if (snap == null || snap.metadata.hasPendingWrites() || (profileFirst && snap.metadata.isFromCache)) return@addSnapshotListener
            val mergeNow = merging && profileFirst
            profileFirst = false
            val remoteAt = snap.getLong("at")
            when {
                remoteAt == null -> pushProfile()
                mergeNow || remoteAt > store.profileStamp() -> {
                    val p = profileOf(snap) ?: return@addSnapshotListener
                    store.save(p, at = remoteAt, push = false)
                    version.intValue++
                }
                remoteAt < store.profileStamp() -> pushProfile()
            }
        }

        listeners += days.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) { state.value = SyncState.Offline; return@addSnapshotListener }
            if (snap == null) return@addSnapshotListener
            if (snap.metadata.isFromCache && first) { state.value = SyncState.Offline; return@addSnapshotListener }
            if (snap.metadata.isFromCache) state.value = SyncState.Offline
            else if (!snap.metadata.hasPendingWrites()) {
                state.value = SyncState.Synced
                lastSyncedAt.longValue = System.currentTimeMillis()
            } else state.value = SyncState.Syncing
            var changed = false
            val docs = if (first) snap.documents else snap.getDocumentChanges(MetadataChanges.INCLUDE).map { it.document }
            for (doc in docs) {
                if (doc.metadata.hasPendingWrites()) continue
                val d = runCatching { LocalDate.parse(doc.id) }.getOrNull() ?: continue
                try {
                    val remote = mergeMarks(marksOf(doc.getString("log") ?: ""), marksIn(doc))
                    val local = store.marks(d)
                    val merged = mergeMarks(local, remote)
                    val at = doc.getLong("at") ?: 0
                    val before = store.rawDay(d)
                    val cloudGoal = doc.getLong("goal")?.toInt()
                    val goal = if (at > store.dayStamp(d)) cloudGoal ?: before.second else before.second
                    if (merged != local || goal != before.second) {
                        store.applyDay(d, merged, goal, maxOf(at, store.dayStamp(d)))
                        if (store.rawDay(d) != before) changed = true
                    }
                    val missing = newer(merged, remote)
                    val goalStale = store.dayStamp(d) > at && store.rawDay(d).first.isNotEmpty() && goal != cloudGoal
                    if (missing.isNotEmpty() || goalStale) pushDay(d, missing)
                } catch (e: RuntimeException) {
                    Log.w("QuenchKwest", "Unreadable cloud day $d", e)
                }
            }
            if (first) {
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
        state.value = SyncState.Idle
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
            units = units, lb = s.getBoolean("lb") ?: (units == Units.FlOz), dark = s.getBoolean("dark") ?: false,
            presets = decodePresets(s.getString("presets") ?: ""),
            hiddenDrinks = decodeHiddenDrinks(s.getString("hidden_drinks") ?: ""),
            hydrationOverrides = decodeHydrationOverrides(s.getString("hydration_overrides") ?: ""),
        )
    }.getOrNull()

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { k ->
        addOnSuccessListener { k.resume(it) }
        addOnFailureListener { k.resumeWithException(it) }
    }
}
