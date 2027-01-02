package runee.`fun`.autosync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Autosync hanya mirror folder perangkat; tidak ada penjelajah Google Drive. */
class NoDriveExplorerTest {
    @Test
    fun driveExplorerIsNotPresentMirrorStays() {
        val main = listOf(File("src/main/java"), File("app/src/main/java"))
            .first { it.isDirectory }
        val sources = main.walkTopDown().filter { it.extension == "kt" }
            .associate { it.name to it.readText() }
        val all = sources.values.joinToString("\n")
        for (gone in listOf(
            "BrowserScreen", "openSource", "FolderUploadDialog",
            "CompactSearchBar", "uploadSelected", "beginFolderUpload"
        )) {
            assertFalse("penjelajah Drive masih ada: $gone", gone in all)
        }
        val home = sources.getValue("HomeScreen.kt")
        assertTrue("folder_sync_now" in home)
        assertTrue("folder_weekly_schedule" in home)
        assertTrue("autoMirror" in sources.getValue("RemoteFiles.kt"))
    }
}
