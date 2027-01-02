package runee.`fun`.autosync.remote

import android.net.Uri
import android.os.Build
import android.os.Environment
import runee.`fun`.autosync.SyncBebasApp
import runee.`fun`.autosync.data.db.MirrorJobEntity
import runee.`fun`.autosync.drive.DriveMimeTypes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

/** Nama folder induk di root Google Drive untuk hasil auto sync. */
internal const val DRIVE_ROOT_NAME = "documents"

/** Nama folder perangkat default: /storage/emulated/0/documents. */
internal const val DEVICE_FOLDER_NAME = "documents"

/** Folder perangkat default untuk dijelajahi dan dijadwalkan untuk auto sync. */
internal fun deviceRoot(): File = File(Environment.getExternalStorageDirectory(), DEVICE_FOLDER_NAME)

/** Kemajuan mirror lokal ke Drive: berkas lokal yang sudah diproses dari total berkas lokal. */
internal data class MirrorProgress(val processedFiles: Int, val totalFiles: Int) {
    val percent: Int get() = if (totalFiles <= 0) 100 else (processedFiles * 100 / totalFiles).coerceIn(0, 100)
}

internal enum class MirrorFileAction { SKIP_UNCHANGED, UPLOAD_REPLACE }

/** Hemat: berkas Drive tunggal dengan MD5 sama dilewati; selain itu lokal menimpa (yang lama ke Sampah). */
internal fun mirrorFileAction(remoteMd5s: List<String?>, localMd5: String): MirrorFileAction =
    if (remoteMd5s.singleOrNull()?.equals(localMd5, ignoreCase = true) == true) MirrorFileAction.SKIP_UNCHANGED
    else MirrorFileAction.UPLOAD_REPLACE

/** Mirror 100%: item Drive yang tidak ada di lokal dipindah ke Sampah. */
internal fun <T> mirrorExtrasToTrash(localNames: Set<String>, remote: List<T>, nameOf: (T) -> String): List<T> =
    remote.filter { nameOf(it) !in localNames }

internal enum class MirrorLocalState { PRESENT, DELETED_TRASH_REMOTE, STOPPED }

/**
 * Folder perangkat yang sudah dihapus dari /storage/emulated/0/documents tetap mirror:
 * folder Drive-nya dipindah ke Sampah, bukan job berhenti diam-diam.
 * Hanya bila folder induk documents masih ada, supaya penyimpanan yang tidak terpasang
 * atau izin yang hilang tidak ikut menghapus isi Drive.
 */
internal fun mirrorLocalState(isDeviceFile: Boolean, localIsDirectory: Boolean, parentIsDirectory: Boolean): MirrorLocalState = when {
    localIsDirectory -> MirrorLocalState.PRESENT
    isDeviceFile && parentIsDirectory -> MirrorLocalState.DELETED_TRASH_REMOTE
    else -> MirrorLocalState.STOPPED
}

/** Auto sync berhenti karena folder perangkat tidak bisa dipakai lagi. Job dinonaktifkan. */
internal class MirrorStoppedException(message: String) : Exception(message)

internal class RemoteFiles(private val app: SyncBebasApp) {
    private val drive = app.driveApiClient
    private val picker = UploadPicker(app.contentResolver)

    /**
     * Job mirror satu folder perangkat untuk sinkron manual.
     * Jadwal mingguan yang sudah aktif tidak dimatikan oleh sinkron manual.
     */
    suspend fun ensureDeviceJob(email: String, folder: File): MirrorJobEntity {
        val key = MirrorAutoSync.mirrorJobKey(email, "root", Uri.fromFile(folder).toString())
        app.repository.getMirrorJob(key)?.let { return it }
        ensureDriveRootFolder(app.resolveDriveToken(email))
        val job = MirrorJobEntity(
            jobKey = key,
            email = email,
            parentRef = "root",
            parentTitle = DRIVE_ROOT_NAME,
            folderName = folder.name,
            treeUri = Uri.fromFile(folder).toString(),
            intervalHours = MirrorAutoSync.WEEKLY_INTERVAL_HOURS,
            enabled = false
        )
        app.repository.saveMirrorJob(job)
        return job
    }

    /**
     * Nyalakan/matikan penjadwalan mingguan satu folder perangkat.
     * Menyalakan menjalankan satu putaran sekarang, lalu periodik tiap 7 hari lewat WorkManager
     * (tetap jalan walau aplikasi tidak dibuka; bisa tertunda oleh penghemat baterai).
     */
    suspend fun setDeviceWeekly(email: String, folder: File, enabled: Boolean) {
        val base = ensureDeviceJob(email, folder)
        val job = base.copy(
            folderName = folder.name,
            intervalHours = MirrorAutoSync.WEEKLY_INTERVAL_HOURS,
            enabled = enabled
        )
        app.repository.saveMirrorJob(job)
        if (enabled) MirrorAutoSync.schedule(app, job) else MirrorAutoSync.cancel(app, job.jobKey)
    }

    /** Folder Drive satu job dipindah ke Sampah karena folder perangkatnya sudah tidak ada. */
    private suspend fun trashDriveFolderForDeletedLocal(job: MirrorJobEntity): Int {
        val token = app.resolveDriveToken(job.email)
        val driveRootId = ensureDriveRootFolder(token)
        val extras = drive.listChildren(token, driveRootId)
            .filter { it.name == job.folderName && RemoteNames.visible(it.name) }
        extras.forEach { drive.trashFile(token, it.id) }
        return extras.size
    }

    /**
     * Sapu job folder perangkat lain di documents yang folder lokalnya sudah dihapus:
     * folder Drive-nya dipindah ke Sampah pada putaran folder mana pun yang masih ada,
     * jadi penghapusan terdeteksi walau folder yang dihapus tidak bisa diketuk lagi.
     */
    private suspend fun trashDeletedSiblingFolders(job: MirrorJobEntity): Int {
        if (!allFilesGranted() || !deviceRoot().isDirectory) return 0
        val rootPath = deviceRoot().canonicalPath
        var trashed = 0
        for (other in app.repository.mirrorJobs.first()) {
            if (other.jobKey == job.jobKey || other.email != job.email) continue
            val uri = Uri.parse(other.treeUri)
            if (!uri.isDeviceFile()) continue
            val local = File(uri.path.orEmpty())
            if (local.parentFile?.canonicalPath != rootPath) continue
            if (mirrorLocalState(true, local.isDirectory, deviceRoot().isDirectory) ==
                MirrorLocalState.DELETED_TRASH_REMOTE
            ) {
                trashed += trashDriveFolderForDeletedLocal(other)
            }
        }
        return trashed
    }

    /** Dipanggil worker. Melempar MirrorStoppedException jika folder perangkat tidak bisa dipakai lagi. */
    suspend fun autoMirror(job: MirrorJobEntity, onProgress: (MirrorProgress) -> Unit = {}): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(job.treeUri)
        if (uri.isDeviceFile()) {
            if (!allFilesGranted()) throw MirrorStoppedException("izin Akses semua file sudah dicabut.")
            val local = File(uri.path.orEmpty())
            val parent = local.parentFile
            val state = mirrorLocalState(
                isDeviceFile = true,
                localIsDirectory = local.isDirectory,
                parentIsDirectory = parent?.isDirectory == true &&
                    parent.canonicalPath == deviceRoot().canonicalPath
            )
            if (state == MirrorLocalState.DELETED_TRASH_REMOTE) {
                // Folder lokal dihapus: folder Drive dipindah ke Sampah. Job tidak dinonaktifkan,
                // supaya folder yang dibuat lagi dengan nama sama ikut tersinkron pada putaran berikut.
                val trashed = trashDriveFolderForDeletedLocal(job) + trashDeletedSiblingFolders(job)
                onProgress(MirrorProgress(0, 0))
                return@withContext "Mirror selesai: folder ${job.folderName} tidak ada lagi di perangkat, " +
                    "$trashed item Drive dipindah ke Sampah."
            }
            if (state == MirrorLocalState.STOPPED) {
                throw MirrorStoppedException("folder perangkat tidak bisa dibaca (${local.path}).")
            }
        } else if (uri !in persistedTrees()) {
            throw MirrorStoppedException("izin akses folder perangkat sudah dicabut.")
        }
        val folder = try {
            picker.folder(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw MirrorStoppedException("folder perangkat tidak bisa dibaca (${e.message ?: "tidak diketahui"}).")
        }
        if (folder.name != job.folderName) {
            throw MirrorStoppedException("nama folder perangkat berubah dari ${job.folderName} menjadi ${folder.name}.")
        }
        val driveRootId = ensureDriveRootFolder(app.resolveDriveToken(job.email))
        val roots = listOf(UploadDocument(folder.name, picker.rootUri(uri), isFolder = true))
        val summary = mirrorUpload(job.email, driveRootId, scanUploadTrees(roots, picker::children), onProgress)
        val swept = trashDeletedSiblingFolders(job)
        if (swept == 0) summary
        else summary + " $swept folder Drive dari folder perangkat yang sudah dihapus dipindah ke Sampah."
    }

    /** Daftar folder perangkat. Butuh izin Akses semua file. */
    suspend fun listDevice(dir: File): List<File> = withContext(Dispatchers.IO) {
        check(allFilesGranted()) { "Izin Akses semua file belum aktif." }
        if (dir == deviceRoot()) dir.mkdirs()
        check(dir.isDirectory) { "Folder ${dir.path} tidak bisa dibaca." }
        (dir.listFiles() ?: emptyArray())
            .filter { RemoteNames.visible(it.name) }
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
    }

    private suspend fun ensureDriveRootFolder(token: String): String {
        val existing = drive.listChildren(token, "root").firstOrNull { it.name == DRIVE_ROOT_NAME && it.mimeType == DriveMimeTypes.FOLDER }
        return existing?.id ?: drive.createFolder(token, "root", DRIVE_ROOT_NAME).id
    }

    private fun persistedTrees(): Set<Uri> =
        app.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri }.toSet()

    /** Mirror satu pohon folder perangkat ke folder documents di Drive. */
    private suspend fun mirrorUpload(email: String, driveRootId: String, tree: UploadTree<Uri>, onProgress: (MirrorProgress) -> Unit): String {
        check(tree.items.isNotEmpty())
        val scratch = mutableListOf<File>()
        try {
            val staged = tree.items.mapUploadFiles { item ->
                coroutineContext.ensureActive()
                val (name, uri) = item
                val temp = File.createTempFile("autosync-upload-", ".tmp", app.cacheDir).also { scratch += it }
                checkNotNull(app.contentResolver.openInputStream(uri)) { "File $name tidak bisa dibaca." }.use { input ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            coroutineContext.ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            out.write(buffer, 0, n)
                        }
                    }
                }
                temp
            }
            val summary = mirrorToDrive(email, driveRootId, staged, onProgress)
            return summary + if (tree.skipped > 0) " ${tree.skipped} item tersembunyi dilewati." else ""
        } finally {
            scratch.forEach { it.delete() }
        }
    }

    private class MirrorStats(val totalFiles: Int, val onProgress: (MirrorProgress) -> Unit) {
        var uploaded = 0
        var unchanged = 0
        var trashed = 0
        var foldersCreated = 0
        fun fileProcessed() = onProgress(MirrorProgress(uploaded + unchanged, totalFiles))
    }

    private suspend fun mirrorToDrive(email: String, driveRootId: String, roots: List<UploadItem<File>>, onProgress: (MirrorProgress) -> Unit = {}): String {
        val token = app.resolveDriveToken(email)
        val stats = MirrorStats(roots.fileCount(), onProgress)
        onProgress(MirrorProgress(0, stats.totalFiles))
        for (root in roots) {
            coroutineContext.ensureActive()
            val folder = root as? UploadItem.Folder ?: error("Mirror hanya menerima folder.")
            val same = drive.listChildren(token, driveRootId).filter { it.name == folder.name }
            val existing = same.firstOrNull { it.mimeType == DriveMimeTypes.FOLDER }
            val id = existing?.id ?: drive.createFolder(token, driveRootId, folder.name).id.also { stats.foldersCreated++ }
            same.filter { it.id != id }.forEach { drive.trashFile(token, it.id); stats.trashed++ }
            mirrorChildren(token, id, folder.children, stats)
        }
        onProgress(MirrorProgress(stats.totalFiles, stats.totalFiles))
        return "Mirror selesai: ${stats.uploaded} file diunggah, ${stats.unchanged} tidak berubah, " +
            "${stats.trashed} item dipindah ke Sampah, ${stats.foldersCreated} folder dibuat."
    }

    private suspend fun mirrorChildren(token: String, parent: String, local: List<UploadItem<File>>, stats: MirrorStats) {
        val remote = drive.listChildren(token, parent).filter { RemoteNames.visible(it.name) }
        for (item in local) {
            coroutineContext.ensureActive()
            val same = remote.filter { it.name == item.name }
            when (item) {
                is UploadItem.File -> {
                    val action = mirrorFileAction(
                        same.filter { it.mimeType != DriveMimeTypes.FOLDER }.map { it.md5Checksum },
                        md5Hex(item.content)
                    )
                    if (action == MirrorFileAction.SKIP_UNCHANGED && same.size == 1) {
                        stats.unchanged++
                    } else {
                        same.forEach { drive.trashFile(token, it.id); stats.trashed++ }
                        drive.uploadFile(token, parent, item.name, item.content)
                        stats.uploaded++
                    }
                    stats.fileProcessed()
                }
                is UploadItem.Folder -> {
                    val existing = same.firstOrNull { it.mimeType == DriveMimeTypes.FOLDER }
                    val id = existing?.id ?: drive.createFolder(token, parent, item.name).id.also { stats.foldersCreated++ }
                    same.filter { it.id != id }.forEach { drive.trashFile(token, it.id); stats.trashed++ }
                    mirrorChildren(token, id, item.children, stats)
                }
            }
        }
        val localNames = local.map { it.name }.toSet()
        for (extra in mirrorExtrasToTrash(localNames, remote) { it.name }) {
            coroutineContext.ensureActive()
            drive.trashFile(token, extra.id)
            stats.trashed++
        }
    }

    private fun md5Hex(file: File): String {
        val digest = java.security.MessageDigest.getInstance("MD5")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

}

/** Akses semua berkas hanya ada di API 30+. Di bawah itu dianggap tidak ada. */
internal fun allFilesGranted(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
