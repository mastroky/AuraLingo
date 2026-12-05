package com.example.auralingo.data.local

import android.content.Context
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe manager handling per-user isolated Room database instances ("auralingo_vocab_<userId>.db").
 * Maintains open databases concurrently across ViewModels without premature closing.
 */
class UserDatabaseManager private constructor() {

    private val userDatabases = ConcurrentHashMap<Long, AppDatabase>()

    /**
     * Retrieves or initializes the isolated AppDatabase instance for the specified userId.
     */
    fun getDatabaseForUser(context: Context, userId: Long): AppDatabase {
        return userDatabases.getOrPut(userId) {
            AppDatabase.createDatabaseForUser(context.applicationContext, userId)
        }
    }

    /**
     * Safely closes user database instances (e.g. during logout or test cleanup).
     */
    @Synchronized
    fun closeUserDatabase(userId: Long? = null) {
        if (userId != null) {
            userDatabases.remove(userId)?.let { db ->
                if (db.isOpen) {
                    try { db.close() } catch (_: Exception) {}
                }
            }
        } else {
            closeAll()
        }
    }

    /**
     * Closes all open user database instances.
     */
    @Synchronized
    fun closeAll() {
        userDatabases.forEach { (_, db) ->
            if (db.isOpen) {
                try { db.close() } catch (_: Exception) {}
            }
        }
        userDatabases.clear()
    }

    companion object {
        @Volatile
        private var INSTANCE: UserDatabaseManager? = null

        /**
         * Returns singleton instance of UserDatabaseManager.
         */
        fun getInstance(): UserDatabaseManager =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: UserDatabaseManager().also { INSTANCE = it }
            }
    }
}
