package runee.`fun`.autosync.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class MirrorAutoSyncTest {
    @Test
    fun jobKeyCombinesEmailParentAndFolder() {
        assertEquals("a@b.com|root|Foto", MirrorAutoSync.mirrorJobKey("a@b.com", "root", "Foto"))
    }

    @Test
    fun weeklyIntervalIsSevenDays() {
        assertEquals(7 * 24, MirrorAutoSync.WEEKLY_INTERVAL_HOURS)
    }

    @Test
    fun progressPercent() {
        assertEquals(0, MirrorProgress(0, 4).percent)
        assertEquals(50, MirrorProgress(2, 4).percent)
        assertEquals(100, MirrorProgress(4, 4).percent)
        assertEquals(100, MirrorProgress(0, 0).percent)
    }

    @Test
    fun unchangedFileSkippedChangedOrMissingUploaded() {
        assertEquals(MirrorFileAction.SKIP_UNCHANGED, mirrorFileAction(listOf("ABC"), "abc"))
        assertEquals(MirrorFileAction.UPLOAD_REPLACE, mirrorFileAction(listOf("abc"), "def"))
        assertEquals(MirrorFileAction.UPLOAD_REPLACE, mirrorFileAction(emptyList(), "abc"))
        assertEquals(MirrorFileAction.UPLOAD_REPLACE, mirrorFileAction(listOf(null), "abc"))
        assertEquals(MirrorFileAction.UPLOAD_REPLACE, mirrorFileAction(listOf("abc", "abc"), "abc"))
    }

    @Test
    fun driveExtrasMissingLocallyGoToTrash() {
        val remote = listOf("tetap.txt", "hilang.txt", "folder-lama")
        assertEquals(
            listOf("hilang.txt", "folder-lama"),
            mirrorExtrasToTrash(setOf("tetap.txt"), remote) { it }
        )
        assertEquals(emptyList<String>(), mirrorExtrasToTrash(setOf("a"), listOf("a")) { it })
    }

    @Test
    fun deletedDeviceFolderTrashesDriveFolderInsteadOfStopping() {
        // Folder di /storage/emulated/0/documents dihapus, induk documents masih ada.
        assertEquals(
            MirrorLocalState.DELETED_TRASH_REMOTE,
            mirrorLocalState(isDeviceFile = true, localIsDirectory = false, parentIsDirectory = true)
        )
        assertEquals(
            MirrorLocalState.PRESENT,
            mirrorLocalState(isDeviceFile = true, localIsDirectory = true, parentIsDirectory = true)
        )
        // Induk documents ikut tidak ada: jangan hapus Drive, job berhenti.
        assertEquals(
            MirrorLocalState.STOPPED,
            mirrorLocalState(isDeviceFile = true, localIsDirectory = false, parentIsDirectory = false)
        )
        // Folder SAF yang hilang tidak bisa dibedakan dari izin dicabut: job berhenti.
        assertEquals(
            MirrorLocalState.STOPPED,
            mirrorLocalState(isDeviceFile = false, localIsDirectory = false, parentIsDirectory = true)
        )
    }
}
