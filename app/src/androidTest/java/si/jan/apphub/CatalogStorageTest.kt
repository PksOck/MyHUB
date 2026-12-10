package si.jan.apphub

import android.content.ContextWrapper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import si.jan.apphub.data.HubRepository
import java.io.File

@RunWith(AndroidJUnit4::class)
class CatalogStorageTest {
    @Test fun previewCancelMergeAndRestoreUseRealFiles() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = java.nio.file.Files.createTempDirectory(base.cacheDir.toPath(), "catalog-test").toFile()
        val context = object : ContextWrapper(base) { override fun getFilesDir(): File = directory }
        try {
            val storage = HubRepository(context)
            val old = storage.loadConfig()
            val file = File(directory, "myhub-config.json")
            val original = file.readBytes()
            val plan = HubRepository.prepare("""[{"id":"test","name":"Test","url":"https://example.test"}]""", old)
            assertArrayEquals(original, file.readBytes())
            storage.applyImport(old, plan.result(old))
            val merged = storage.loadConfig()
            assertEquals(old.apps.size + 1, merged.apps.size)
            assertEquals(old, storage.previous())
            storage.applyImport(merged, storage.previous())
            assertEquals(old, storage.loadConfig())
            assertEquals(merged, storage.previous())
        } finally { directory.deleteRecursively() }
    }
}
