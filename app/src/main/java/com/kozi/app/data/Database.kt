package com.kozi.app.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class Conversation(
    @PrimaryKey val id: String, // Unique hash representing the connection
    val contactName: String,
    val isDormant: Boolean = true,
    val sharedSecret: String, // Encryption key
    val myInboxQueue: String,
    val theirInboxQueue: String,
    val lastMatchingPrefix: String? = null,
    val isNearby: Boolean = false // Triggered by Plus Code prefix match
)

@Entity(tableName = "messages")
data class Message(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val conversationId: String,
    val sender: String, // "me" or "them"
    val content: String, // Encrypted in transport, decrypted locally
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface KoziDao {
    @Query("SELECT * FROM conversations")
    fun getAllConversations(): Flow<List<Conversation>>

    @Query("SELECT * FROM conversations WHERE id = :id")
    suspend fun getConversationById(id: String): Conversation?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: Conversation)

    @Update
    suspend fun updateConversation(conversation: Conversation)

    @Query("UPDATE conversations SET isNearby = :isNearby WHERE id = :id")
    suspend fun updateProximity(id: String, isNearby: Boolean)

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY timestamp ASC")
    fun getMessagesForConversation(conversationId: String): Flow<List<Message>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)
}

@Database(entities = [Conversation::class, Message::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun koziDao(): KoziDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kozi_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
