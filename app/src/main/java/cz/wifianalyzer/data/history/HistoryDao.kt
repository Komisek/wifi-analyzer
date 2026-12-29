package cz.wifianalyzer.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM measurement_sessions ORDER BY timestampMs DESC")
    fun observeSessions(): Flow<List<MeasurementSessionEntity>>

    @Query("SELECT * FROM measurement_sessions WHERE id = :id")
    suspend fun getSession(id: Long): MeasurementSessionEntity?

    @Query("SELECT * FROM measurement_sessions ORDER BY timestampMs DESC")
    suspend fun getAll(): List<MeasurementSessionEntity>

    @Insert
    suspend fun insert(session: MeasurementSessionEntity): Long

    @Update
    suspend fun update(session: MeasurementSessionEntity)

    @Query("DELETE FROM measurement_sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM measurement_sessions WHERE timestampMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long): Int
}
