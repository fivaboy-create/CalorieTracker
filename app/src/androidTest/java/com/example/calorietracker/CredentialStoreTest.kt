package com.example.calorietracker

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import com.example.calorietracker.core.security.CredentialStoreReset
import com.example.calorietracker.core.security.SecureCredentialStore
import com.example.calorietracker.data.local.prefs.ApiConfig
import java.security.KeyStore
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class CredentialStoreTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private val sandbox = "test_" + UUID.randomUUID()
    private val config = ApiConfig(true)

    private fun store() = SecureCredentialStore(ctx, sandbox, sandbox)

    private fun keystore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    @After
    fun cleanup() {
        ctx.deleteSharedPreferences(sandbox)
        keystore().deleteEntry(sandbox)
    }

    @Test
    fun corruptedValueCanBeReplaced() {
        val store = store()
        store.save(config, UUID.randomUUID().toString())
        val raw = ctx.getSharedPreferences(sandbox, Context.MODE_PRIVATE)
        val slot = raw.all.keys.single { !it.startsWith("__androidx_security_") }
        val value = checkNotNull(raw.getString(slot, null))
        val i = value.length / 2
        val corrupted = value.replaceRange(i, i + 1, if (value[i] == 'A') "B" else "A")
        assertTrue(raw.edit().putString(slot, corrupted).commit())
        try {
            store.key(config)
            fail("Corrupt ciphertext must be reported")
        } catch (expected: CredentialStoreReset) {
            assertEquals("", store.key(config))
        }
        val replacement = UUID.randomUUID().toString()
        store.save(config, replacement)
        assertEquals(replacement, store().key(config))
        assertEquals("", store.key(config.copy(url = "https://example.org")))
    }

    @Test
    fun lostMasterKeyRecoversOnOpen() {
        store().save(config, UUID.randomUUID().toString())
        keystore().deleteEntry(sandbox)
        val restarted = store()
        try {
            restarted.key(config)
            fail("Missing old key must be reported")
        } catch (expected: CredentialStoreReset) {
            assertEquals("", restarted.key(config))
        }
        val replacement = UUID.randomUUID().toString()
        restarted.save(config, replacement)
        assertEquals(replacement, store().key(config))
    }
}
