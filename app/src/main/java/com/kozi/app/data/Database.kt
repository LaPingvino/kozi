package com.kozi.app.data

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

@Entity(tableName = "buddies")
data class Buddy(
    @PrimaryKey val id: String,
    val name: String,
    val sharedSecret: String,
    val simplexContactLink: String? = null,
    val lastSeenGrid: String? = null,
    val lastSeenAt: Long? = null,
)

@Dao
interface KoziDao {
    @Query("SELECT * FROM buddies ORDER BY name")
    fun getAllBuddies(): Flow<List<Buddy>>

    @Query("SELECT * FROM buddies WHERE id = :id")
    suspend fun getBuddy(id: String): Buddy?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBuddy(buddy: Buddy)

    @Query("UPDATE buddies SET lastSeenGrid = :grid, lastSeenAt = :at WHERE id = :id")
    suspend fun updateLastSeen(id: String, grid: String, at: Long)

    @Query("DELETE FROM buddies WHERE id = :id")
    suspend fun deleteBuddy(id: String)
}

@Database(entities = [Buddy::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun koziDao(): KoziDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kozi.db",
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
    }
}
