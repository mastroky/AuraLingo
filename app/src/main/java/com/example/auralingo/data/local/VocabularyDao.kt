package com.example.auralingo.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) per la gestione delle operazioni di lettura, inserimento, modifica e cancellazione nel vocabolario utente.
 */
@Dao
interface VocabularyDao {

    /**
     * Inserisce una nuova parola nel vocabolario dell'utente.
     */
    @Insert
    suspend fun insert(word: VocabularyWord)

    /**
     * Aggiorna una parola esistente nel vocabolario dell'utente.
     */
    @Update
    suspend fun update(word: VocabularyWord)

    /**
     * Elimina una parola dal vocabolario dell'utente.
     */
    @Delete
    suspend fun delete(word: VocabularyWord)

    /**
     * Restituisce tutte le parole salvate ordinate per timestamp decrescente (dalla più recente).
     */
    @Query("SELECT * FROM vocabulary_words ORDER BY timestamp DESC")
    fun getAll(): Flow<List<VocabularyWord>>

    /**
     * Filtra dinamicamente le parole per codice lingua e/o categoria grammaticale.
     */
    @Query(
        "SELECT * FROM vocabulary_words WHERE (:languageCode IS NULL OR language_code = :languageCode) AND (:partOfSpeech IS NULL OR part_of_speech = :partOfSpeech) ORDER BY timestamp DESC",
    )
    fun getFilteredWords(languageCode: String?, partOfSpeech: String?): Flow<List<VocabularyWord>>

    /**
     * Restituisce l'elenco distinto delle lingue memorizzate nel vocabolario.
     */
    @Query("SELECT DISTINCT language_code FROM vocabulary_words ORDER BY language_code ASC")
    fun getDistinctLanguages(): Flow<List<String>>

    /**
     * Restituisce l'elenco distinto delle categorie grammaticali memorizzate nel vocabolario.
     */
    @Query("SELECT DISTINCT part_of_speech FROM vocabulary_words ORDER BY part_of_speech ASC")
    fun getDistinctPartsOfSpeech(): Flow<List<String>>
}
