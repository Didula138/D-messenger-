package com.example.data.local

import androidx.room.*
import com.example.data.models.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE uid != :currentUserId")
    fun getAllOtherUsers(currentUserId: String): Flow<List<User>>

    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    suspend fun getUserById(uid: String): User?

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) OR LOWER(name) = LOWER(:username) LIMIT 1")
    suspend fun searchUserByHandle(username: String): User?

    @Query("SELECT * FROM users WHERE LOWER(username) = LOWER(:username) OR LOWER(name) LIKE '%' || LOWER(:username) || '%'")
    suspend fun searchAllUsersByHandle(username: String): List<User>

    @Query("SELECT * FROM users WHERE uid = :uid")
    fun getUserFlow(uid: String): Flow<User?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsers(users: List<User>)

    @Query("DELETE FROM users WHERE uid LIKE 'bot_%'")
    suspend fun deleteBots()
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chats ORDER BY lastMessageTime DESC")
    fun getAllChats(): Flow<List<Chat>>

    @Query("SELECT * FROM chats WHERE chatId = :chatId LIMIT 1")
    suspend fun getChatById(chatId: String): Chat?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChat(chat: Chat)

    @Query("UPDATE chats SET lastMessage = :lastMessage, lastMessageTime = :timestamp WHERE chatId = :chatId")
    suspend fun updateLastMessage(chatId: String, lastMessage: String, timestamp: Long)

    @Query("UPDATE chats SET disappearingDurationHours = :durationHours WHERE chatId = :chatId")
    suspend fun updateDisappearingDuration(chatId: String, durationHours: Long)

    @Query("UPDATE chats SET unreadCount = 0 WHERE chatId = :chatId")
    suspend fun resetUnreadCount(chatId: String)

    @Query("UPDATE chats SET pinnedMessageId = :pinnedMessageId, pinnedMessageText = :pinnedMessageText, pinnedMessageSender = :pinnedMessageSender WHERE chatId = :chatId")
    suspend fun updatePinnedMessage(chatId: String, pinnedMessageId: String, pinnedMessageText: String, pinnedMessageSender: String)

    @Query("DELETE FROM chats WHERE chatId = :chatId")
    suspend fun deleteChatById(chatId: String)

    @Query("SELECT contactId FROM chats WHERE isGroup = 0")
    suspend fun getPrivateContactIds(): List<String>

    @Query("DELETE FROM chats WHERE chatId LIKE 'bot_%' OR chatId LIKE 'group_%'")
    suspend fun deleteBotChats()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    fun getMessagesForChat(chatId: String): Flow<List<Message>>

    @Query("SELECT * FROM messages WHERE chatId = :chatId ORDER BY timestamp ASC")
    suspend fun getRawMessagesForChat(chatId: String): List<Message>

    @Query("SELECT * FROM messages WHERE messageId = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): Message?

    @Query("SELECT * FROM messages WHERE chatId = :chatId AND (LOWER(text) LIKE '%' || LOWER(:query) || '%' OR LOWER(fileName) LIKE '%' || LOWER(:query) || '%') ORDER BY timestamp ASC")
    suspend fun searchMessagesInChat(chatId: String, query: String): List<Message>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: Message)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<Message>)

    @Query("UPDATE messages SET text = :newText, isEdited = 1, editedAt = :editedAt WHERE messageId = :messageId")
    suspend fun updateMessageEdited(messageId: String, newText: String, editedAt: Long)

    @Query("UPDATE messages SET isStarred = :starred WHERE messageId = :messageId")
    suspend fun setMessageStarred(messageId: String, starred: Boolean)

    @Query("UPDATE messages SET pollVotes = :votes WHERE messageId = :messageId")
    suspend fun updatePollVotes(messageId: String, votes: Map<String, String>)

    @Query("DELETE FROM messages WHERE expiresAt > 0 AND expiresAt <= :currentTime")
    suspend fun deleteExpiredMessages(currentTime: Long): Int

    @Query("DELETE FROM messages WHERE messageId = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM messages WHERE chatId = :chatId")
    suspend fun clearMessagesForChat(chatId: String)

    @Query("DELETE FROM messages WHERE chatId LIKE 'bot_%' OR chatId LIKE 'group_%'")
    suspend fun deleteBotMessages()
}

@Dao
interface StarredMessageDao {
    @Query("SELECT * FROM starred_messages ORDER BY starredAt DESC")
    fun getAllStarredMessages(): Flow<List<StarredMessageEntry>>

    @Query("SELECT messageId FROM starred_messages")
    suspend fun getStarredMessageIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStarredMessage(entry: StarredMessageEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStarredMessages(entries: List<StarredMessageEntry>)

    @Query("DELETE FROM starred_messages WHERE messageId = :messageId")
    suspend fun deleteStarredMessageById(messageId: String)

    @Query("DELETE FROM starred_messages")
    suspend fun clearAll()
}

@Dao
interface CommunityDao {
    @Query("SELECT * FROM communities ORDER BY createdAt DESC")
    fun getAllCommunities(): Flow<List<Community>>

    @Query("SELECT * FROM communities WHERE communityId = :communityId LIMIT 1")
    suspend fun getCommunityById(communityId: String): Community?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommunity(community: Community)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommunities(communities: List<Community>)

    @Query("DELETE FROM communities WHERE communityId = :communityId")
    suspend fun deleteCommunityById(communityId: String)

    @Query("DELETE FROM communities")
    suspend fun clearAll()
}

@Dao
interface StatusDao {
    @Query("SELECT * FROM statuses ORDER BY timestamp DESC")
    fun getAllStatuses(): Flow<List<Status>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatus(status: Status)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStatuses(statuses: List<Status>)

    @Query("DELETE FROM statuses WHERE statusId = :statusId")
    suspend fun deleteStatusById(statusId: String)

    @Query("DELETE FROM statuses WHERE userId LIKE 'bot_%'")
    suspend fun deleteBotStatuses()
}

@Dao
interface CallLogDao {
    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun getAllCallLogs(): Flow<List<CallLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(callLog: CallLog)

    @Query("DELETE FROM call_logs WHERE contactName IN ('Elon Musk', 'Sundar Pichai', 'Taylor Swift')")
    suspend fun deleteBotCalls()
}

class Converters {
    @TypeConverter
    fun fromMessageStatus(status: MessageStatus): String {
        return status.name
    }

    @TypeConverter
    fun toMessageStatus(value: String): MessageStatus {
        return try {
            MessageStatus.valueOf(value)
        } catch (e: Exception) {
            MessageStatus.SENT
        }
    }

    @TypeConverter
    fun fromStringMap(map: Map<String, String>?): String {
        if (map.isNullOrEmpty()) return "{}"
        return try {
            val json = org.json.JSONObject()
            map.forEach { (k, v) -> json.put(k, v) }
            json.toString()
        } catch (e: Exception) {
            "{}"
        }
    }

    @TypeConverter
    fun toStringMap(value: String?): Map<String, String> {
        if (value.isNullOrEmpty()) return emptyMap()
        return try {
            val json = org.json.JSONObject(value)
            val map = mutableMapOf<String, String>()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = json.getString(key)
            }
            map
        } catch (e: Exception) {
            emptyMap()
        }
    }
}

@Database(
    entities = [
        User::class,
        Chat::class,
        Message::class,
        Status::class,
        CallLog::class,
        StarredMessageEntry::class,
        Community::class
    ],
    version = 10,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun chatDao(): ChatDao
    abstract fun messageDao(): MessageDao
    abstract fun statusDao(): StatusDao
    abstract fun callLogDao(): CallLogDao
    abstract fun starredMessageDao(): StarredMessageDao
    abstract fun communityDao(): CommunityDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN communityId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chats ADD COLUMN isAnnouncementChannel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isEdited INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN editedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN forwardedFrom TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN mediaType TEXT NOT NULL DEFAULT 'text'")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN isStarred INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS starred_messages (
                        messageId TEXT NOT NULL PRIMARY KEY,
                        chatId TEXT NOT NULL,
                        chatName TEXT NOT NULL,
                        senderId TEXT NOT NULL,
                        senderName TEXT NOT NULL,
                        text TEXT NOT NULL,
                        mediaUrl TEXT,
                        mediaType TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        starredAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_starred_messages_starredAt ON starred_messages(starredAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_starred_messages_chatId ON starred_messages(chatId)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS communities (
                        communityId TEXT NOT NULL PRIMARY KEY,
                        name TEXT NOT NULL,
                        description TEXT NOT NULL,
                        photoUrl TEXT NOT NULL,
                        creatorId TEXT NOT NULL,
                        adminUidsJson TEXT NOT NULL,
                        memberUidsJson TEXT NOT NULL,
                        announcementChatId TEXT NOT NULL,
                        linkedChatIdsJson TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_communities_createdAt ON communities(createdAt)")
            }
        }

        private val MIGRATION_9_10 = object : androidx.room.migration.Migration(9, 10) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE chats ADD COLUMN pinnedMessageId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chats ADD COLUMN pinnedMessageText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE chats ADD COLUMN pinnedMessageSender TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN pollQuestion TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN pollOptionsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE messages ADD COLUMN pollAllowMultiple INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN pollVotes TEXT NOT NULL DEFAULT '{}'")
            }
        }

        fun getDatabase(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "messenger_database"
                )
                    .addMigrations(MIGRATION_8_9, MIGRATION_9_10)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
