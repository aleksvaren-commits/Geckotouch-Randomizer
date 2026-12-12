package ru.geckotouch.randomizer.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "generated_numbers")
data class GeneratedNumber(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val value: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface HistoryDao {
    @Insert suspend fun add(item: GeneratedNumber)
    @Query("SELECT * FROM generated_numbers ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<GeneratedNumber>>
    @Query("DELETE FROM generated_numbers")
    suspend fun clear()
}

@Database(entities = [GeneratedNumber::class], version = 1, exportSchema = false)
abstract class RandomizerDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao

    companion object {
        @Volatile private var INSTANCE: RandomizerDatabase? = null
        fun get(context: Context): RandomizerDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                RandomizerDatabase::class.java,
                "geckotouch_randomizer.db"
            ).build().also { INSTANCE = it }
        }
    }
}
