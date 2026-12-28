package com.aiscreen.assistant.data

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

@Entity(tableName = "answer_history")
data class AnswerHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val question: String,
    val optionsJson: String,
    val suggestedAnswer: String,
    val answerText: String,
    val confidence: Double,
    val explanation: String,
    val isUncertain: Boolean,
    val provider: String,
    val model: String,
    val latencyMs: Long,
    val fromCache: Boolean,
    val verified: Boolean? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface AnswerHistoryDao {
    @Query("SELECT * FROM answer_history ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<AnswerHistoryEntity>>

    @Query("SELECT * FROM answer_history WHERE fingerprint = :fp AND isUncertain = 0 AND createdAt >= :minTime ORDER BY createdAt DESC LIMIT 1")
    suspend fun findCached(fp: String, minTime: Long): AnswerHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AnswerHistoryEntity)

    @Query("UPDATE answer_history SET verified = :verified WHERE id = :id")
    suspend fun setVerified(id: Long, verified: Boolean?)

    @Query("DELETE FROM answer_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM answer_history WHERE id NOT IN (SELECT id FROM answer_history ORDER BY createdAt DESC LIMIT :keep)")
    suspend fun trimToLimit(keep: Int)

    @Query("DELETE FROM answer_history")
    suspend fun clearAll()
}

@Database(entities = [AnswerHistoryEntity::class], version = 1, exportSchema = false)
abstract class AssistantDatabase : RoomDatabase() {
    abstract fun historyDao(): AnswerHistoryDao

    companion object {
        fun create(context: Context): AssistantDatabase =
            Room.databaseBuilder(context, AssistantDatabase::class.java, "assistant.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}