package com.example.auralingo.data.repository

import android.content.Context
import com.example.auralingo.data.auth.SessionManager
import com.example.auralingo.data.local.UserDatabaseManager
import com.example.auralingo.data.local.VocabularyDao
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.ui.util.ContextExtractor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * Repository per la gestione dei dati del vocabolario utente, isolato per ownerUserId o mappato reattivamente sulla sessione attiva.
 */
class VocabularyRepository(
    private val context: Context? = null,
    private val sessionManager: SessionManager? = context?.let { SessionManager.getInstance(it) },
    private val userDatabaseManager: UserDatabaseManager = UserDatabaseManager.getInstance(),
    private val directDao: VocabularyDao? = null,
    private val ownerUserId: Long? = null,
) {

    /**
     * Costruttore secondario per accettare un VocabularyDao diretto nei test di unità o uso legacy.
     */
    constructor(vocabularyDao: VocabularyDao) : this(
        context = null,
        sessionManager = null,
        userDatabaseManager = UserDatabaseManager.getInstance(),
        directDao = vocabularyDao,
    )

    /**
     * Flusso reattivo di tutte le parole del vocabolario ordinate per timestamp decrescente per l'utente legato.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val allWords: Flow<List<VocabularyWord>> = if (directDao != null) {
        directDao.getAll().catch { emit(emptyList()) }
    } else if (context != null && ownerUserId != null) {
        userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().getAll().catch { emit(emptyList()) }
    } else if (context != null && sessionManager != null) {
        sessionManager.currentUserId.flatMapLatest { userId ->
            if (userId != null) {
                userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao().getAll()
            } else {
                flowOf(emptyList())
            }
        }.catch { emit(emptyList()) }
    } else {
        flowOf(emptyList())
    }

    /**
     * Inserisce una parola nel vocabolario dell'utente legato dopo aver igienizzato il testo tradotto.
     */
    suspend fun insertWord(word: VocabularyWord) {
        val cleanTranslation = ContextExtractor.cleanTranslationText(word.translatedWord)

        val normalizedWord = word.copy(
            originalWord = word.originalWord.trim(),
            translatedWord = cleanTranslation,
            contextSentence = word.contextSentence.trim(),
            languageCode = normalizeLanguageCode(word.languageCode),
            partOfSpeech = normalizePartOfSpeech(word.partOfSpeech),
            targetLanguageCode = normalizeLanguageCode(word.targetLanguageCode),
        )

        try {
            if (directDao != null) {
                directDao.insert(normalizedWord)
                return
            }

            if (context != null && ownerUserId != null) {
                userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().insert(normalizedWord)
                return
            }

            if (context != null && sessionManager != null) {
                val userId = sessionManager.currentUserId.firstOrNull() ?: return
                val dao = userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao()
                dao.insert(normalizedWord)
            }
        } catch (_: Exception) {
            // Error handling
        }
    }

    /**
     * Aggiorna una parola esistente nel vocabolario dell'utente legato.
     */
    suspend fun updateWord(word: VocabularyWord) {
        val cleanTranslation = ContextExtractor.cleanTranslationText(word.translatedWord)

        val normalizedWord = word.copy(
            originalWord = word.originalWord.trim(),
            translatedWord = cleanTranslation,
            contextSentence = word.contextSentence.trim(),
            languageCode = normalizeLanguageCode(word.languageCode),
            partOfSpeech = normalizePartOfSpeech(word.partOfSpeech),
            targetLanguageCode = normalizeLanguageCode(word.targetLanguageCode),
        )

        try {
            if (directDao != null) {
                directDao.update(normalizedWord)
                return
            }

            if (context != null && ownerUserId != null) {
                userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().update(normalizedWord)
                return
            }

            if (context != null && sessionManager != null) {
                val userId = sessionManager.currentUserId.firstOrNull() ?: return
                val dao = userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao()
                dao.update(normalizedWord)
            }
        } catch (_: Exception) {
            // Error handling
        }
    }

    /**
     * Elimina una parola dal vocabolario dell'utente legato.
     */
    suspend fun deleteWord(word: VocabularyWord) {
        try {
            if (directDao != null) {
                directDao.delete(word)
                return
            }

            if (context != null && ownerUserId != null) {
                userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().delete(word)
                return
            }

            if (context != null && sessionManager != null) {
                val userId = sessionManager.currentUserId.firstOrNull() ?: return
                val dao = userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao()
                dao.delete(word)
            }
        } catch (_: Exception) {
            // Error handling
        }
    }

    /**
     * Recupera le parole filtrate per codice lingua e/o categoria grammaticale per l'utente legato.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun getFilteredWords(languageCode: String?, partOfSpeech: String?): Flow<List<VocabularyWord>> {
        val normalizedLang = languageCode?.let { normalizeLanguageCode(it) }
        val normalizedPos = partOfSpeech?.let { normalizePartOfSpeech(it) }

        if (directDao != null) {
            return directDao.getFilteredWords(normalizedLang, normalizedPos).catch { emit(emptyList()) }
        }

        if (context != null && ownerUserId != null) {
            return userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao()
                .getFilteredWords(normalizedLang, normalizedPos)
                .catch { emit(emptyList()) }
        }

        if (context == null || sessionManager == null) {
            return flowOf(emptyList())
        }

        return sessionManager.currentUserId.flatMapLatest { userId ->
            if (userId != null) {
                userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao()
                    .getFilteredWords(normalizedLang, normalizedPos)
            } else {
                flowOf(emptyList())
            }
        }.catch { emit(emptyList()) }
    }

    /**
     * Restituisce le lingue distinte memorizzate nel vocabolario dell'utente legato.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun getDistinctLanguages(): Flow<List<String>> {
        if (directDao != null) {
            return directDao.getDistinctLanguages().catch { emit(emptyList()) }
        }

        if (context != null && ownerUserId != null) {
            return userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().getDistinctLanguages().catch { emit(emptyList()) }
        }

        if (context == null || sessionManager == null) {
            return flowOf(emptyList())
        }

        return sessionManager.currentUserId.flatMapLatest { userId ->
            if (userId != null) {
                userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao().getDistinctLanguages()
            } else {
                flowOf(emptyList())
            }
        }.catch { emit(emptyList()) }
    }

    /**
     * Restituisce le categorie grammaticali distinte memorizzate nel vocabolario dell'utente legato.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun getDistinctPartsOfSpeech(): Flow<List<String>> {
        if (directDao != null) {
            return directDao.getDistinctPartsOfSpeech().catch { emit(emptyList()) }
        }

        if (context != null && ownerUserId != null) {
            return userDatabaseManager.getDatabaseForUser(context, ownerUserId).vocabularyDao().getDistinctPartsOfSpeech().catch { emit(emptyList()) }
        }

        if (context == null || sessionManager == null) {
            return flowOf(emptyList())
        }

        return sessionManager.currentUserId.flatMapLatest { userId ->
            if (userId != null) {
                userDatabaseManager.getDatabaseForUser(context, userId).vocabularyDao().getDistinctPartsOfSpeech()
            } else {
                flowOf(emptyList())
            }
        }.catch { emit(emptyList()) }
    }

    private fun normalizeLanguageCode(tag: String): String {
        val cleaned = tag.substringBefore("-").lowercase().trim()
        val validLanguages = setOf("en", "es", "it", "fr", "de")
        return if (cleaned in validLanguages) cleaned else "en"
    }

    private fun normalizePartOfSpeech(pos: String): String {
        val cleaned = pos.lowercase().trim()
        val validParts = setOf("noun", "verb", "adjective", "adverb", "phrase", "other")
        return if (cleaned in validParts) cleaned else "other"
    }
}
