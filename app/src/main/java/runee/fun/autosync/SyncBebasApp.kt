package runee.`fun`.autosync

import android.app.Application
import runee.`fun`.autosync.data.SyncRepository
import runee.`fun`.autosync.data.db.SyncDatabase
import runee.`fun`.autosync.data.secure.SecureTokenStore
import runee.`fun`.autosync.drive.DriveApiClient
import runee.`fun`.autosync.drive.GoogleAuthManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SyncBebasApp : Application() {

    lateinit var database: SyncDatabase
        private set

    lateinit var secureTokenStore: SecureTokenStore
        private set

    lateinit var repository: SyncRepository
        private set

    lateinit var driveApiClient: DriveApiClient
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = SyncDatabase.getInstance(this)
        secureTokenStore = SecureTokenStore(this)
        repository = SyncRepository(database, secureTokenStore)
        driveApiClient = DriveApiClient()
        // Hapus sisa format akun Drive lama (satu akun global) sekali saat aplikasi diperbarui.
        appScope.launch {
            repository.clearLegacyDriveKeys()
        }
    }

    /** Token silent dulu; kalau gagal, pakai token tersimpan. */
    suspend fun resolveDriveToken(email: String): String {
        val fresh = GoogleAuthManager.tryGetSilentAccessToken(this, email)
        if (fresh != null) {
            repository.saveDriveToken(email, fresh)
            return fresh
        }
        return repository.getDriveToken(email)
            ?: throw IllegalStateException("Token Drive untuk $email tidak ada. Hubungkan ulang akun.")
    }
}
