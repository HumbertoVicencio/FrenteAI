package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatSessionDao {
    @Query("SELECT * FROM chat_sessions WHERE userEmail = :userEmail AND faenaId = :faenaId ORDER BY timestamp DESC")
    fun getAllSessions(userEmail: String, faenaId: String): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): ChatSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity)

    @Query("UPDATE chat_sessions SET equipmentId = :equipmentId, componentId = :componentId WHERE id = :sessionId")
    suspend fun updateSessionFilters(sessionId: String, equipmentId: String?, componentId: String?)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: String)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllSessions()
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getMessagesForSessionSync(sessionId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessages(messages: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: String)
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE email = :email LIMIT 1")
    fun getProfileFlow(email: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE email = :email LIMIT 1")
    suspend fun getProfileSync(email: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: UserProfileEntity)
}

@Dao
interface DownloadedDocumentDao {
    @Query("SELECT * FROM downloaded_documents WHERE userEmail = :userEmail ORDER BY downloadedAt DESC")
    fun getAllDownloadedDocuments(userEmail: String): Flow<List<DownloadedDocumentEntity>>

    @Query("SELECT * FROM downloaded_documents WHERE id = :id AND userEmail = :userEmail LIMIT 1")
    suspend fun getDownloadedDocumentById(id: String, userEmail: String): DownloadedDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDownloadedDocument(document: DownloadedDocumentEntity)

    @Query("DELETE FROM downloaded_documents WHERE id = :id AND userEmail = :userEmail")
    suspend fun deleteDownloadedDocument(id: String, userEmail: String)

    @Query("SELECT EXISTS(SELECT 1 FROM downloaded_documents WHERE id = :id AND userEmail = :userEmail)")
    fun isDocumentDownloadedFlow(id: String, userEmail: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM downloaded_documents WHERE id = :id AND userEmail = :userEmail)")
    suspend fun isDocumentDownloaded(id: String, userEmail: String): Boolean
}

@Dao
interface RecentlyViewedDocumentDao {
    @Query("SELECT * FROM recently_viewed_documents WHERE userEmail = :userEmail AND faenaId = :faenaId ORDER BY viewedAt DESC LIMIT :limit")
    fun getRecentlyViewed(userEmail: String, faenaId: String, limit: Int = 2): Flow<List<RecentlyViewedDocumentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun recordView(entity: RecentlyViewedDocumentEntity)

    // Sin límite (a diferencia de getRecentlyViewed) — para cruzar contra los manuales
    // descargados y saber cuáles de verdad se han abierto alguna vez (Perfil > Almacenamiento
    // offline > "Liberar no usados").
    @Query("SELECT id FROM recently_viewed_documents WHERE userEmail = :userEmail")
    suspend fun getAllViewedIds(userEmail: String): List<String>
}
