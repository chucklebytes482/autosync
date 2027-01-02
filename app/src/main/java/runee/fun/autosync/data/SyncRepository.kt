package runee.`fun`.autosync.data

import runee.`fun`.autosync.data.db.DriveAccountEntity
import runee.`fun`.autosync.data.db.MirrorJobEntity
import runee.`fun`.autosync.data.db.SyncDatabase
import runee.`fun`.autosync.data.secure.SecureTokenStore
import kotlinx.coroutines.flow.Flow

class SyncRepository(
    private val db: SyncDatabase,
    private val secureStore: SecureTokenStore
) {
    val driveAccounts: Flow<List<DriveAccountEntity>> = db.driveAccountDao().observeAll()
    val mirrorJobs: Flow<List<MirrorJobEntity>> = db.mirrorJobDao().observeAll()

    suspend fun getMirrorJob(jobKey: String): MirrorJobEntity? = db.mirrorJobDao().getByKey(jobKey)
    suspend fun saveMirrorJob(job: MirrorJobEntity) = db.mirrorJobDao().upsert(job)

    /** Menonaktifkan job setelah putaran dihentikan. Membaca ulang dulu supaya perubahan lain dari UI tidak tertimpa. */
    suspend fun disableMirrorJob(jobKey: String) {
        val job = db.mirrorJobDao().getByKey(jobKey) ?: return
        db.mirrorJobDao().upsert(job.copy(enabled = false))
    }

    suspend fun getDriveAccounts(): List<DriveAccountEntity> = db.driveAccountDao().getAll()

    suspend fun addOrUpdateDriveAccount(email: String, displayName: String, accessToken: String) {
        db.driveAccountDao().upsert(DriveAccountEntity(email = email, displayName = displayName))
        secureStore.saveDriveToken(email, accessToken)
    }

    suspend fun saveDriveToken(email: String, accessToken: String) = secureStore.saveDriveToken(email, accessToken)
    suspend fun getDriveToken(email: String): String? = secureStore.getDriveToken(email)

    suspend fun removeDriveAccount(email: String) {
        secureStore.deleteDriveToken(email)
        db.driveAccountDao().deleteByEmail(email)
    }

    suspend fun clearLegacyDriveKeys() = secureStore.clearLegacyDriveKeys()
}
