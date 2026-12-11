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

@Entity(tableName = "signals")
data class SignalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pairCode: String,
    val timeframeCode: String,
    val setupTypeCode: String,
    val directionCode: String,
    val entryPrice: Double,
    val stopLoss: Double,
    val takeProfit: Double,
    val riskReward: Double,
    val outcomeCode: String,
    val reasonSummary: String,
    val candleTimestampSec: Long,
    val createdAtMillis: Long,
    val resolvedAtMillis: Long? = null
)

@Dao
interface SignalDao {
    @Query("SELECT * FROM signals ORDER BY createdAtMillis DESC")
    fun observeAllSignals(): Flow<List<SignalEntity>>

    @Query("SELECT * FROM signals WHERE outcomeCode = 'WAIT' AND directionCode != 'NEUTRAL'")
    suspend fun getPendingWaitSignals(): List<SignalEntity>

    @Query(
        "SELECT * FROM signals WHERE pairCode = :pairCode AND timeframeCode = :timeframeCode " +
            "AND candleTimestampSec = :candleTs AND directionCode = :directionCode LIMIT 1"
    )
    suspend fun findDuplicateSignal(
        pairCode: String,
        timeframeCode: String,
        candleTs: Long,
        directionCode: String
    ): SignalEntity?

    @Query("DELETE FROM signals WHERE directionCode = 'NEUTRAL' OR setupTypeCode = 'WAIT'")
    suspend fun deleteNeutralWaitLogs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSignal(signal: SignalEntity): Long

    @Query("UPDATE signals SET outcomeCode = :outcomeCode, resolvedAtMillis = :resolvedAt WHERE id = :id")
    suspend fun updateOutcome(id: Long, outcomeCode: String, resolvedAt: Long?)

    @Query("DELETE FROM signals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM signals")
    suspend fun clearAll()
}

@Database(entities = [SignalEntity::class], version = 1, exportSchema = false)
abstract class BbmaDatabase : RoomDatabase() {
    abstract fun signalDao(): SignalDao

    companion object {
        @Volatile
        private var INSTANCE: BbmaDatabase? = null

        fun getInstance(context: Context): BbmaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BbmaDatabase::class.java,
                    "bbma_pro_database"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
