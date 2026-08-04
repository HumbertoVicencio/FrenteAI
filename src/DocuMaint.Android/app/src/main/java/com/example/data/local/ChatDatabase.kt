package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        ChatSessionEntity::class,
        ChatMessageEntity::class,
        UserProfileEntity::class,
        DownloadedDocumentEntity::class,
        RecentlyViewedDocumentEntity::class
    ],
    // v8: agrega faenaId a chat_sessions/recently_viewed_documents (ver ChatEntities.kt) para
    // que "Conversaciones recientes" y "Últimos manuales abiertos" del Dashboard no mezclen
    // datos de distintas faenas de un mismo usuario.
    // v9: chat_messages.timestamp pasa de String ("HH:mm") a Long (epoch millis) — el ORDER BY
    // alfabético rompía el orden cronológico real apenas una respuesta llegaba después de
    // medianoche (ver ChatEntities.kt).
    // Sin migración explícita (igual que todos los bumps anteriores de este archivo):
    // fallbackToDestructiveMigration() recrea las 5 tablas locales en el primer arranque tras
    // la actualización — se pierde el historial de chat/vistos/descargas en caché, pero se
    // puede volver a generar navegando la app.
    version = 9,
    exportSchema = false
)
@TypeConverters(DocumentConverter::class)
abstract class ChatDatabase : RoomDatabase() {
    abstract fun chatSessionDao(): ChatSessionDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun downloadedDocumentDao(): DownloadedDocumentDao
    abstract fun recentlyViewedDocumentDao(): RecentlyViewedDocumentDao
}

object DatabaseProvider {
    private var db: ChatDatabase? = null
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        if (db == null) {
            db = Room.databaseBuilder(
                context.applicationContext,
                ChatDatabase::class.java,
                // Renombrada de "frenteai_chat_database" al renombrar la app a Pulso — mismo
                // efecto que un bump de versión: el dispositivo abre un archivo nuevo y vacío,
                // perdiendo el caché/historial local existente una vez (sin usuarios reales
                // todavía, así que no hay pérdida real hoy).
                "pulso_chat_database"
            )
            .fallbackToDestructiveMigration()
            .build()
        }
    }

    fun getDatabase(): ChatDatabase {
        return db ?: throw IllegalStateException("DatabaseProvider must be initialized in MainActivity onCreate!")
    }

    fun getContext(): Context {
        return appContext ?: throw IllegalStateException("DatabaseProvider must be initialized in MainActivity onCreate!")
    }
}
