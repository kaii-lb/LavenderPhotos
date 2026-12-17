package com.kaii.photos

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.kaii.photos.datastore.preferences.SettingsLookAndFeelImpl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShowAppNamePreferenceTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun appNameIsVisibleByDefaultAndCanBeHiddenAndRestored() = runBlocking {
        val job = SupervisorJob()
        val scope = CoroutineScope(Dispatchers.IO + job)
        try {
            val datastore = PreferenceDataStoreFactory.create(scope = scope) {
                folder.root.resolve("look_and_feel.preferences_pb")
            }
            val settings = SettingsLookAndFeelImpl(datastore, scope)

            assertTrue(settings.getShowAppName().first())
            settings.setShowAppName(false).join()
            assertFalse(settings.getShowAppName().first())
            settings.setShowAppName(true).join()
            assertTrue(settings.getShowAppName().first())
        } finally {
            job.cancelAndJoin()
        }
    }
}
