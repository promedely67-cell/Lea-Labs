package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val modeId: String,
    val previewText: String,
    val isPinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val isUser: Boolean,
    val text: String,
    val imagePath: String? = null,
    val isError: Boolean = false,
    val modelLabel: String? = null,
    val createdAt: Long
)

@Entity(tableName = "saved_prompts")
data class SavedPromptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val prompt: String,
    val modeId: String,
    val createdAt: Long
)

@Entity(tableName = "built_apps")
data class BuiltAppEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val summary: String,
    val isGame: Boolean = false,
    val languagesSummary: String = "HTML · CSS · JS",
    val iconSeed: Int = 0,
    val htmlPath: String,
    val byteSize: Long = 0L,
    val sourceMessageId: Long = 0L,
    val createdAt: Long,
    val updatedAt: Long
)

@Dao
interface VelaDao {
    @Query("SELECT * FROM chat_sessions ORDER BY isPinned DESC, updatedAt DESC")
    fun observeSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: Long): ChatSessionEntity?

    @Insert
    suspend fun insertSession(session: ChatSessionEntity): Long

    @Query("UPDATE chat_sessions SET title = :title, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionTitle(sessionId: Long, title: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET isPinned = :isPinned WHERE id = :sessionId")
    suspend fun updateSessionPinned(sessionId: Long, isPinned: Boolean)

    @Query("UPDATE chat_sessions SET modeId = :modeId, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionMode(sessionId: Long, modeId: String, updatedAt: Long)

    @Query("UPDATE chat_sessions SET previewText = :previewText, updatedAt = :updatedAt WHERE id = :sessionId")
    suspend fun updateSessionPreview(sessionId: Long, previewText: String, updatedAt: Long)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllSessions()

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY createdAt ASC, id ASC")
    suspend fun getMessagesForSession(sessionId: Long): List<ChatMessageEntity>

    @Query("SELECT imagePath FROM chat_messages WHERE sessionId = :sessionId AND imagePath IS NOT NULL")
    suspend fun getImagePathsForSession(sessionId: Long): List<String>

    @Query("SELECT imagePath FROM chat_messages WHERE imagePath IS NOT NULL")
    suspend fun getAllImagePaths(): List<String>

    @Insert
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET text = :text, isError = :isError, modelLabel = :modelLabel WHERE id = :messageId")
    suspend fun updateMessage(messageId: Long, text: String, isError: Boolean, modelLabel: String?)

    @Query("UPDATE chat_messages SET text = :text WHERE id = :messageId")
    suspend fun updateMessageText(messageId: Long, text: String)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: Long)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId AND (createdAt > :afterCreatedAt OR (createdAt = :afterCreatedAt AND id > :afterId))")
    suspend fun deleteMessagesAfter(sessionId: Long, afterCreatedAt: Long, afterId: Long)

    // Saved custom prompt library
    @Query("SELECT * FROM saved_prompts ORDER BY createdAt DESC")
    fun observeSavedPrompts(): Flow<List<SavedPromptEntity>>

    @Insert
    suspend fun insertSavedPrompt(prompt: SavedPromptEntity): Long

    @Query("DELETE FROM saved_prompts WHERE id = :promptId")
    suspend fun deleteSavedPrompt(promptId: Long)

    // Built downloadable apps & games library ("My Apps")
    @Query("SELECT * FROM built_apps ORDER BY updatedAt DESC")
    fun observeBuiltApps(): Flow<List<BuiltAppEntity>>

    @Query("SELECT * FROM built_apps WHERE id = :appId LIMIT 1")
    suspend fun getBuiltAppById(appId: Long): BuiltAppEntity?

    @Query("SELECT * FROM built_apps WHERE sourceMessageId = :messageId LIMIT 1")
    suspend fun getBuiltAppByMessageId(messageId: Long): BuiltAppEntity?

    @Insert
    suspend fun insertBuiltApp(app: BuiltAppEntity): Long

    @Query("UPDATE built_apps SET name = :name, updatedAt = :updatedAt WHERE id = :appId")
    suspend fun renameBuiltApp(appId: Long, name: String, updatedAt: Long)

    @Query("DELETE FROM built_apps WHERE id = :appId")
    suspend fun deleteBuiltApp(appId: Long)
}

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        SavedPromptEntity::class,
        BuiltAppEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class VelaDatabase : RoomDatabase() {
    abstract fun velaDao(): VelaDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chat_sessions ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS saved_prompts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        prompt TEXT NOT NULL,
                        modeId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS built_apps (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        name TEXT NOT NULL,
                        summary TEXT NOT NULL,
                        isGame INTEGER NOT NULL DEFAULT 0,
                        languagesSummary TEXT NOT NULL DEFAULT 'HTML · CSS · JS',
                        iconSeed INTEGER NOT NULL DEFAULT 0,
                        htmlPath TEXT NOT NULL,
                        byteSize INTEGER NOT NULL DEFAULT 0,
                        sourceMessageId INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: VelaDatabase? = null

        fun getInstance(context: Context): VelaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VelaDatabase::class.java,
                    "vela_conversations.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { instance = it }
            }
    }
}
