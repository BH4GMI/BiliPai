package com.android.purebilibili

import com.android.purebilibili.core.store.SettingsStorage
import org.junit.jupiter.api.extension.BeforeAllCallback
import org.junit.jupiter.api.extension.ExtensionContext
import java.nio.file.Files

// Jupiter and Robolectric each use one temporary root per settings class loader.
private val settingsTestRoot by lazy {
    Files.createTempDirectory("bilipai-settings-datastore").toFile().apply { deleteOnExit() }
}

internal fun installSettingsStorageForTest() {
    SettingsStorage.process.install(settingsTestRoot)
}

class SettingsStorageTestInstaller : BeforeAllCallback {
    override fun beforeAll(context: ExtensionContext) {
        installSettingsStorageForTest()
    }
}
