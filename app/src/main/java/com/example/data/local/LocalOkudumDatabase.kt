package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_personal_trackers")
data class LocalPersonalTrackerEntity(
    @PrimaryKey val id: String,
    val targetAmount: Long,
    val itemName: String,
    val active: Boolean,
    val enabled: Boolean,
    val startDateIso: String,
    val createdAtMillis: Long
)

@Entity(
    tableName = "local_personal_completions",
    primaryKeys = ["trackerId", "dateIso"]
)
data class LocalPersonalCompletionEntity(
    val trackerId: String,
    val dateIso: String,
    val createdAtMillis: Long
)

@Entity(tableName = "local_group_trackers")
data class LocalGroupTrackerEntity(
    @PrimaryKey val id: String,
    val title: String = "",
    val unitName: String = "",
    val itemName: String,
    val totalParts: Long,
    val participantCount: Long,
    val dailyQuota: Long,
    val isFlexibleMode: Boolean = false,
    val targetDays: Long = 1L,
    val userPosition: Long,
    val startDateIso: String,
    val active: Boolean,
    val enabled: Boolean,
    val createdAtMillis: Long
)

@Entity(
    tableName = "local_group_logs",
    primaryKeys = ["groupId", "dateIso"]
)
data class LocalGroupLogEntity(
    val groupId: String,
    val dateIso: String,
    val rangeText: String,
    val createdAtMillis: Long
)

@Dao
interface LocalOkudumDao {
    // Personal Trackers
    @Query("SELECT * FROM local_personal_trackers ORDER BY createdAtMillis ASC")
    fun observePersonalTrackers(): Flow<List<LocalPersonalTrackerEntity>>

    @Query("SELECT COUNT(*) FROM local_personal_trackers")
    suspend fun countPersonalTrackers(): Int

    @Query("SELECT * FROM local_personal_trackers ORDER BY createdAtMillis ASC")
    suspend fun getAllPersonalTrackersOnce(): List<LocalPersonalTrackerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalTracker(entity: LocalPersonalTrackerEntity)

    @Query("UPDATE local_personal_trackers SET active = (id = :trackerId)")
    suspend fun setActivePersonalTracker(trackerId: String)

    @Query("UPDATE local_personal_trackers SET targetAmount = :targetAmount, itemName = :itemName WHERE id = :trackerId")
    suspend fun updatePersonalTracker(trackerId: String, targetAmount: Long, itemName: String)

    @Query("UPDATE local_personal_trackers SET startDateIso = :startDateIso WHERE id = :trackerId")
    suspend fun updatePersonalTrackerStartDate(trackerId: String, startDateIso: String)

    @Query("UPDATE local_personal_trackers SET enabled = :enabled WHERE id = :trackerId")
    suspend fun setPersonalTrackerEnabledOnly(trackerId: String, enabled: Boolean)

    @Query("UPDATE local_personal_trackers SET enabled = 1, startDateIso = :startDateIso WHERE id = :trackerId")
    suspend fun enablePersonalTrackerWithStartDate(trackerId: String, startDateIso: String)

    @Query("DELETE FROM local_personal_trackers WHERE id = :trackerId")
    suspend fun deletePersonalTracker(trackerId: String)

    // Personal Completions
    @Query("SELECT * FROM local_personal_completions")
    fun observePersonalCompletions(): Flow<List<LocalPersonalCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPersonalCompletion(entity: LocalPersonalCompletionEntity)

    @Query("DELETE FROM local_personal_completions WHERE trackerId = :trackerId AND dateIso = :dateIso")
    suspend fun deletePersonalCompletion(trackerId: String, dateIso: String)

    @Query("DELETE FROM local_personal_completions WHERE trackerId = :trackerId")
    suspend fun deleteCompletionsForPersonalTracker(trackerId: String)

    // Local Group Trackers
    @Query("SELECT * FROM local_group_trackers ORDER BY createdAtMillis ASC")
    fun observeGroupTrackers(): Flow<List<LocalGroupTrackerEntity>>

    @Query("SELECT * FROM local_group_trackers ORDER BY createdAtMillis ASC")
    suspend fun getAllGroupTrackersOnce(): List<LocalGroupTrackerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupTracker(entity: LocalGroupTrackerEntity)

    @Query("UPDATE local_group_trackers SET active = (id = :groupId)")
    suspend fun setActiveGroupTracker(groupId: String)

    @Query(
        "UPDATE local_group_trackers SET title = :title, unitName = :unitName, itemName = :itemName, " +
            "totalParts = :totalParts, participantCount = :participantCount, dailyQuota = :dailyQuota, " +
            "isFlexibleMode = :isFlexibleMode, targetDays = :targetDays, userPosition = :userPosition " +
            "WHERE id = :groupId"
    )
    suspend fun updateGroupTracker(
        groupId: String,
        title: String,
        unitName: String,
        itemName: String,
        totalParts: Long,
        participantCount: Long,
        dailyQuota: Long,
        isFlexibleMode: Boolean,
        targetDays: Long,
        userPosition: Long
    )

    @Query("UPDATE local_group_trackers SET userPosition = :userPosition WHERE id = :groupId")
    suspend fun updateGroupUserPosition(groupId: String, userPosition: Long)

    @Query("UPDATE local_group_trackers SET enabled = :enabled WHERE id = :groupId")
    suspend fun setGroupTrackerEnabled(groupId: String, enabled: Boolean)

    @Query("DELETE FROM local_group_trackers WHERE id = :groupId")
    suspend fun deleteGroupTracker(groupId: String)

    // Local Group Logs
    @Query("SELECT * FROM local_group_logs")
    fun observeGroupLogs(): Flow<List<LocalGroupLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroupLog(entity: LocalGroupLogEntity)

    @Query("DELETE FROM local_group_logs WHERE groupId = :groupId AND dateIso = :dateIso")
    suspend fun deleteGroupLog(groupId: String, dateIso: String)

    @Query("DELETE FROM local_group_logs WHERE groupId = :groupId")
    suspend fun deleteLogsForGroup(groupId: String)
}

@Database(
    entities = [
        LocalPersonalTrackerEntity::class,
        LocalPersonalCompletionEntity::class,
        LocalGroupTrackerEntity::class,
        LocalGroupLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class LocalOkudumDatabase : RoomDatabase() {
    abstract fun okudumDao(): LocalOkudumDao

    companion object {
        @Volatile
        private var INSTANCE: LocalOkudumDatabase? = null

        fun getInstance(context: Context): LocalOkudumDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalOkudumDatabase::class.java,
                    "okudum_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
