package runee.`fun`.autosync.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveAccountDao {
    @Query("SELECT * FROM drive_accounts ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<DriveAccountEntity>>

    @Query("SELECT * FROM drive_accounts ORDER BY createdAt ASC")
    suspend fun getAll(): List<DriveAccountEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: DriveAccountEntity)

    @Query("DELETE FROM drive_accounts WHERE email = :email")
    suspend fun deleteByEmail(email: String)
}

@Dao
interface MirrorJobDao {
    @Query("SELECT * FROM mirror_jobs ORDER BY parentTitle ASC, folderName ASC")
    fun observeAll(): Flow<List<MirrorJobEntity>>

    @Query("SELECT * FROM mirror_jobs WHERE jobKey = :jobKey")
    suspend fun getByKey(jobKey: String): MirrorJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(job: MirrorJobEntity)

    @Query("DELETE FROM mirror_jobs WHERE jobKey = :jobKey")
    suspend fun delete(jobKey: String)
}
