package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        """
        SELECT p.*, COUNT(r.id) AS record_count
        FROM projects p
        LEFT JOIN nik_records r ON p.project_id = r.project_id
        GROUP BY p.project_id
        ORDER BY p.created_at DESC
        """
    )
    fun observeAllProjectsWithStats(): Flow<List<ProjectWithStats>>

    @Query("SELECT * FROM projects ORDER BY created_at DESC")
    suspend fun getAllProjectsOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE project_id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun countProjects(): Int

    @Query("SELECT COALESCE(MAX(project_id), 0) FROM projects")
    suspend fun getMaxProjectId(): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET status = :status WHERE project_id = :projectId")
    suspend fun updateProjectStatus(projectId: Long, status: String)

    @Query("UPDATE projects SET duplicate_attempts = duplicate_attempts + :delta WHERE project_id = :projectId")
    suspend fun incrementDuplicateAttempts(projectId: Long, delta: Int = 1)

    @Query("DELETE FROM projects WHERE project_id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    @Query("DELETE FROM projects")
    suspend fun deleteAllProjects()
}

@Dao
interface NikRecordDao {

    @Query("SELECT * FROM nik_records WHERE project_id = :projectId ORDER BY created_at DESC, id DESC")
    fun observeRecordsByProject(projectId: Long): Flow<List<NikRecordEntity>>

    @Query("SELECT * FROM nik_records WHERE project_id = :projectId ORDER BY created_at DESC, id DESC")
    suspend fun getRecordsByProjectOnce(projectId: Long): List<NikRecordEntity>

    @Query("SELECT * FROM nik_records ORDER BY project_id ASC, id ASC")
    suspend fun getAllRecordsOnce(): List<NikRecordEntity>

    @Query("SELECT nik FROM nik_records WHERE project_id = :projectId")
    suspend fun getAllNiksInProject(projectId: Long): List<String>

    @Query("SELECT * FROM nik_records WHERE project_id = :projectId AND nik = :nik LIMIT 1")
    suspend fun findByProjectAndNik(projectId: Long, nik: String): NikRecordEntity?

    @Query("SELECT * FROM nik_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): NikRecordEntity?

    @Query("SELECT COUNT(*) FROM nik_records")
    fun observeTotalRecordsCount(): Flow<Int>

    @Query("SELECT COUNT(DISTINCT nik) FROM nik_records")
    fun observeDistinctNikCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecord(record: NikRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecords(records: List<NikRecordEntity>): List<Long>

    @Update
    suspend fun updateRecord(record: NikRecordEntity)

    @Query("DELETE FROM nik_records WHERE id = :id")
    suspend fun deleteRecordById(id: Long)

    @Query("DELETE FROM nik_records WHERE created_at < :cutoffMillis")
    suspend fun deleteRecordsOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM nik_records")
    suspend fun deleteAllRecords()
}

@Dao
interface ActivityLogDao {

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int = 200): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs WHERE project_id = :projectId ORDER BY timestamp DESC, id DESC")
    fun observeLogsByProject(projectId: Long): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC, id DESC")
    suspend fun getAllLogsOnce(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<ActivityLogEntity>)

    @Query("DELETE FROM activity_logs WHERE project_id = :projectId")
    suspend fun deleteLogsByProject(projectId: Long)

    @Query("DELETE FROM activity_logs WHERE timestamp < :cutoffMillis")
    suspend fun deleteLogsOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM activity_logs")
    suspend fun deleteAllLogs()
}

@Dao
interface SettingsDao {

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun observeSettings(): Flow<SettingsEntity?>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): SettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: SettingsEntity)
}
