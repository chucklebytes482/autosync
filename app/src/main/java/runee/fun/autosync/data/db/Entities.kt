package runee.`fun`.autosync.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Satu akun Google Drive. Token disimpan terpisah per email di SecureTokenStore. */
@Entity(tableName = "drive_accounts")
data class DriveAccountEntity(
    @PrimaryKey val email: String,
    val displayName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

/** Auto sync untuk folder perangkat yang diunggah dengan mode Mirror ke Google Drive. */
@Entity(tableName = "mirror_jobs")
data class MirrorJobEntity(
    @PrimaryKey val jobKey: String,
    val email: String,
    val parentRef: String,
    val parentTitle: String,
    val folderName: String,
    val treeUri: String,
    val intervalHours: Int,
    val enabled: Boolean
)
