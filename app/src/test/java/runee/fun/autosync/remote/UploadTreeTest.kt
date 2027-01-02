package runee.`fun`.autosync.remote

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UploadTreeTest {
    private fun file(name: String, id: String = name) = UploadDocument(name, id, false)
    private fun folder(name: String, id: String = name) = UploadDocument(name, id, true)

    @Test fun `single and bulk files become leaves`() = runBlocking {
        val files = listOf(file("notes.txt"), file("image.png"))
        for (selection in listOf(files.take(1), files)) {
            val result = scanUploadTrees(selection, children = { error("Files are not traversed") })
            assertEquals(selection.map { UploadItem.File(it.name, it.content) }, result.items)
        }
    }

    @Test fun `bulk folders preserve visible nested files and empty folders`() = runBlocking {
        val local = mapOf(
            "photos" to listOf(file("same.jpg", "photo1"), file(".env"), folder(".secrets"), folder("trip")),
            "trip" to listOf(file("same.jpg", "photo2"), folder("empty")),
            "empty" to emptyList(),
            "work" to listOf(file(" .env"))
        )
        val result = scanUploadTrees(listOf(folder("photos"), folder("work")), local::getValue)
        assertEquals(3, result.skipped)
        assertEquals(listOf("photos", "work"), result.items.map { it.name })
        assertEquals(2, result.items.fileCount())
        val mapped = result.items.mapUploadFiles { it.content.uppercase() }
        assertEquals(
            listOf(
                UploadItem.Folder(
                    "photos",
                    listOf(
                        UploadItem.File("same.jpg", "PHOTO1"),
                        UploadItem.Folder(
                            "trip",
                            listOf(
                                UploadItem.File("same.jpg", "PHOTO2"),
                                UploadItem.Folder("empty", emptyList())
                            )
                        )
                    )
                ),
                UploadItem.Folder("work", emptyList())
            ),
            mapped
        )
    }

    @Test fun `hidden selections and invalid child path components are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { scanUploadTrees(listOf(folder(".hidden")), children = { error("Hidden folder was opened") }) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { scanUploadTrees(listOf(folder("visible")), children = { listOf(file("dir/escape")) }) }
        }
    }

    @Test fun `duplicate names within the same folder are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { scanUploadTrees(listOf(folder("parent")), children = { listOf(file("same"), folder("same", "dir")) }) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { scanUploadTrees(listOf(folder("same", "a"), folder("same", "b")), children = { emptyList() }) }
        }
    }

    @Test fun `cyclic document providers are rejected`() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { scanUploadTrees(listOf(folder("parent", "same-id")), children = { listOf(folder("loop", "same-id")) }) }
        }
    }
}
