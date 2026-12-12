package com.android.purebilibili

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.android.purebilibili.core.store.SettingsStorage
import com.android.purebilibili.core.store.settingsDataStore
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsStorageBindingTest {
    @Test fun processBindingIsStableAcrossFirstRead(@TempDir other: File) = runTest {
        val binding = SettingsStorage.process
        val directory = binding.requireDirectory()
        binding.install(requireNotNull(directory.parentFile))
        assertEquals(directory, binding.requireDirectory())
        val store = mockk<Context>().settingsDataStore
        val before = store.data.first()
        binding.install(other)
        assertEquals(directory, binding.requireDirectory())
        assertEquals(before, store.data.first())
    }

    @Test fun repeatedInstallationCannotRedirectAnOpenStore(@TempDir root: File) = runTest {
        val binding = SettingsStorage()
        val other = File(root, "other")
        binding.install(root)
        binding.install(other)
        val directory = File(root, "datastore")
        assertEquals(directory, binding.requireDirectory())
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(job + Dispatchers.IO),
            produceFile = binding::preferencesFile,
        )
        val key = stringPreferencesKey("test_storage_binding_sentinel")
        try {
            store.edit { it[key] = "bound" }
            binding.install(other)
            assertEquals(directory, binding.requireDirectory())
            assertEquals("bound", store.data.first()[key])
            assertTrue(File(directory, "settings_prefs.preferences_pb").isFile)
            assertFalse(File(other, "datastore/settings_prefs.preferences_pb").exists())
        } finally {
            job.cancelAndJoin()
        }
    }
}
