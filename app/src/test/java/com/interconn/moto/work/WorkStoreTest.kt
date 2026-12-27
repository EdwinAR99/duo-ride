package com.interconn.moto.work

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkStoreTest {
    private val prefs = FakePrefs()
    private val store = WorkStore(prefs)
    private fun reloaded() = WorkStore(prefs).config.value

    @Test
    fun remembersEverything() {
        val key = WorkKey.generate()
        store.setRole(WorkRole.BIKE)
        store.setKey(key)
        store.setActive(true)
        assertEquals(WorkConfig(WorkRole.BIKE, key, true), reloaded())
    }

    @Test
    fun newQrReplacesTheKey() {
        val second = WorkKey.generate()
        store.setRole(WorkRole.WORK)
        store.setKey(WorkKey.generate())
        store.setKey(second)
        assertEquals(second, reloaded().key)
    }

    @Test
    fun changingRoleUnlinksButChoosingTheSameDoesNot() {
        store.setRole(WorkRole.BIKE)
        store.setKey(WorkKey.generate())
        store.setActive(true)
        store.setRole(WorkRole.BIKE)
        assertTrue(reloaded().active)
        store.setRole(WorkRole.WORK)
        assertEquals(WorkConfig(WorkRole.WORK), reloaded())
    }

    @Test
    fun onlyALinkedBikePhoneCanBeActive() {
        store.setActive(true)
        assertFalse(store.config.value.active)
        store.setRole(WorkRole.BIKE)
        store.setActive(true)
        assertFalse(store.config.value.active)
        store.setRole(WorkRole.WORK)
        store.setKey(WorkKey.generate())
        store.setActive(true)
        assertFalse(store.config.value.active)
    }

    @Test
    fun damagedDataMeansNotLinked() {
        prefs.values["role"] = "OTRO"
        prefs.values["key"] = "corta"
        assertNull(reloaded().role)
        assertFalse(reloaded().linked)
    }

    /** Solo escribe sus propias claves: el resto de datos queda como estaba. */
    @Test
    fun leavesOtherDataAlone() {
        prefs.values["last_payload"] = "intercom"
        store.setRole(WorkRole.BIKE)
        store.setRole(WorkRole.WORK)
        assertEquals("intercom", prefs.values["last_payload"])
    }
}

private class FakePrefs : SharedPreferences {
    val values = mutableMapOf<String, Any?>()

    override fun getAll() = values
    override fun getString(key: String, def: String?) = values[key] as String? ?: def
    override fun getBoolean(key: String, def: Boolean) = values[key] as Boolean? ?: def
    override fun contains(key: String) = key in values
    override fun getStringSet(key: String, def: MutableSet<String>?) = throw UnsupportedOperationException()
    override fun getInt(key: String, def: Int) = throw UnsupportedOperationException()
    override fun getLong(key: String, def: Long) = throw UnsupportedOperationException()
    override fun getFloat(key: String, def: Float) = throw UnsupportedOperationException()
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
        override fun putStringSet(key: String, value: MutableSet<String>?) = throw UnsupportedOperationException()
        override fun putInt(key: String, value: Int) = throw UnsupportedOperationException()
        override fun putLong(key: String, value: Long) = throw UnsupportedOperationException()
        override fun putFloat(key: String, value: Float) = throw UnsupportedOperationException()
        override fun remove(key: String) = apply { values.remove(key) }
        override fun clear() = apply { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}
