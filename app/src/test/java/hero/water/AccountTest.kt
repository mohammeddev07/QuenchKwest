package hero.water

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class MemoryPrefs(vararg start: Pair<String, Any>) : SharedPreferences {
    val values = mutableMapOf(*start)
    override fun getAll() = values.toMutableMap()
    override fun getString(key: String, default: String?) = values[key] as String? ?: default
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, default: MutableSet<String>?) = values[key] as MutableSet<String>? ?: default
    override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
    override fun getFloat(key: String, default: Float) = values[key] as Float? ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun edit() = object : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private fun set(key: String, value: Any?) = apply { pending[key] = value }
        override fun putString(key: String, value: String?) = set(key, value)
        override fun putStringSet(key: String, value: MutableSet<String>?) = set(key, value)
        override fun putInt(key: String, value: Int) = set(key, value)
        override fun putLong(key: String, value: Long) = set(key, value)
        override fun putFloat(key: String, value: Float) = set(key, value)
        override fun putBoolean(key: String, value: Boolean) = set(key, value)
        override fun remove(key: String) = set(key, null)
        override fun clear() = apply { values.clear() }
        override fun commit() = true.also { for ((k, v) in pending) if (v == null) values.remove(k) else values[k] = v }
        override fun apply() { commit() }
    }
}

class AccountTest {
    private val shelves = mutableMapOf<String, MemoryPrefs>()
    private fun shelf(uid: String) = shelves.getOrPut(uid) { MemoryPrefs() }
    private val day = arrayOf("log_2026-12-20" to "60,Water,250", "goal_2026-12-20" to 2200, "marks_2026-12-20" to "60,Water,250=5", "at_2026-12-20" to 5L)

    @Test fun firstSignInKeepsDrinksLoggedBeforehand() {
        val prefs = MemoryPrefs(*day)
        assertFalse(swapAccount(prefs, ::shelf, "ann"))
        assertEquals("60,Water,250", prefs.getString("log_2026-12-20", null))
    }

    @Test fun anotherAccountDoesNotInheritTheHistory() {
        val prefs = MemoryPrefs(*day, "synced_uid" to "ann", "goal" to 2200)
        assertTrue(swapAccount(prefs, ::shelf, "ben"))
        for ((key, _) in day) assertNull(key, prefs.all[key])
        assertNull(prefs.getString("synced_uid", null))
        assertEquals(2200, prefs.getInt("goal", 0))
    }

    @Test fun eachAccountGetsItsOwnDaysBack() {
        val prefs = MemoryPrefs(*day, "synced_uid" to "ann")
        swapAccount(prefs, ::shelf, "ben")
        prefs.edit().putString("log_2026-12-21", "90,Tea,200").apply()
        assertTrue(swapAccount(prefs, ::shelf, "ann"))
        for ((key, value) in day) assertEquals(key, value, prefs.all[key])
        assertNull(prefs.getString("log_2026-12-21", null))
        swapAccount(prefs, ::shelf, "ben")
        assertEquals("90,Tea,200", prefs.getString("log_2026-12-21", null))
        assertNull(prefs.getString("log_2026-12-20", null))
    }

    @Test fun sameAccountSigningBackInChangesNothing() {
        val prefs = MemoryPrefs(*day, "synced_uid" to "ann")
        assertFalse(swapAccount(prefs, ::shelf, "ann"))
        assertEquals("60,Water,250", prefs.getString("log_2026-12-20", null))
        assertEquals("ann", prefs.getString("synced_uid", null))
    }

    @Test fun dayDeletedAfterReturningStaysDeleted() {
        val prefs = MemoryPrefs(*day, "synced_uid" to "ann")
        swapAccount(prefs, ::shelf, "ben")
        swapAccount(prefs, ::shelf, "ann")
        prefs.edit().remove("log_2026-12-20").remove("goal_2026-12-20").apply()
        swapAccount(prefs, ::shelf, "ben")
        swapAccount(prefs, ::shelf, "ann")
        assertNull(prefs.getString("log_2026-12-20", null))
    }
}
