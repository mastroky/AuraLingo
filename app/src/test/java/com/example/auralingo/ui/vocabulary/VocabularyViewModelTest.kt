package com.example.auralingo.ui.vocabulary

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auralingo.data.auth.AuthDatabase
import com.example.auralingo.data.auth.AuthRepository
import com.example.auralingo.data.auth.SessionManager
import com.example.auralingo.data.local.UserDatabaseManager
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.data.repository.VocabularyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Test di unità per VocabularyViewModel che verificano la modifica, l'eliminazione e l'isolamento del vocabolario tra utenti.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class VocabularyViewModelTest {

    private lateinit var application: Application
    private lateinit var authDatabase: AuthDatabase
    private lateinit var authRepository: AuthRepository
    private lateinit var sessionManager: SessionManager
    private lateinit var repository: VocabularyRepository
    private lateinit var viewModel: VocabularyViewModel
    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        application = ApplicationProvider.getApplicationContext()
        sessionManager = SessionManager.getInstance(application)

        authDatabase = Room.inMemoryDatabaseBuilder(application, AuthDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        authRepository = AuthRepository(
            userDao = authDatabase.userDao(),
            sessionManager = sessionManager,
            userDatabaseManager = UserDatabaseManager.getInstance(),
        )

        repository = VocabularyRepository(application, sessionManager)

        runBlocking {
            sessionManager.clearSession()
            UserDatabaseManager.getInstance().closeAll()
            // Connette l'Utente 1
            authRepository.registerUser("UserOne", "user1_${System.currentTimeMillis()}@example.com", "password123", "en")
        }

        viewModel = VocabularyViewModel(application, repository)
    }

    @After
    fun tearDown() {
        authDatabase.close()
        Dispatchers.resetMain()
        runBlocking {
            sessionManager.clearSession()
            UserDatabaseManager.getInstance().closeAll()
        }
    }

    private fun drainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
        testDispatcher.scheduler.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun testEditingSavedVocabularyWord() = runBlocking {
        // 1. Inserisce una parola iniziale
        repository.insertWord(
            VocabularyWord(
                originalWord = "Perro",
                translatedWord = "Dog",
                contextSentence = "El perro corre",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
            ),
        )
        drainLooper()

        val savedList = repository.allWords.first()
        assertTrue(savedList.isNotEmpty())
        val initialWord = savedList.first()

        // 2. Modifica la parola includendo il prefisso "Translation: Golden Dog"
        val updated = initialWord.copy(
            originalWord = "Perro Dorado",
            translatedWord = "Translation: Golden Dog",
            contextSentence = "El perro dorado corre rapido",
            partOfSpeech = "noun",
        )

        viewModel.updateWord(updated)

        var retries = 0
        while (repository.allWords.first().firstOrNull()?.originalWord != "Perro Dorado" && retries < 50) {
            delay(50)
            drainLooper()
            retries++
        }

        val updatedList = repository.allWords.first()
        val editedWord = updatedList.find { it.id == initialWord.id }
        assertNotNull(editedWord)
        assertEquals("Perro Dorado", editedWord!!.originalWord)
        // Verifica che il prefisso "Translation: " sia stato rimosso
        assertEquals("Golden Dog", editedWord.translatedWord)
        assertEquals("El perro dorado corre rapido", editedWord.contextSentence)
    }

    @Test
    fun testDeletingWordIsolatedToActiveUserDatabase() = runBlocking {
        // 1. L'Utente 1 aggiunge "Gato"
        repository.insertWord(
            VocabularyWord(
                originalWord = "Gato",
                translatedWord = "Cat",
                contextSentence = "El gato duerme",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
            ),
        )
        drainLooper()

        val user1Words = repository.allWords.first()
        val gatoWord = user1Words.find { it.originalWord == "Gato" }
        assertNotNull(gatoWord)

        // 2. Registra e passa all'Utente 2
        val user2Email = "user2_${System.currentTimeMillis()}@example.com"
        val user2Res = authRepository.registerUser("UserTwo", user2Email, "password123", "es")
        assertTrue(user2Res.isSuccess)
        val user2Id = user2Res.getOrNull()!!.id
        drainLooper()

        // L'Utente 2 aggiunge "Hund"
        repository.insertWord(
            VocabularyWord(
                originalWord = "Hund",
                translatedWord = "Dog",
                contextSentence = "Der Hund bellt",
                categoryTag = "de • noun",
                languageCode = "de",
                partOfSpeech = "noun",
            ),
        )
        drainLooper()

        val user2WordsBeforeDelete = repository.allWords.first()
        val hundWord = user2WordsBeforeDelete.find { it.originalWord == "Hund" }
        assertNotNull(hundWord)

        // 3. L'Utente 2 elimina "Hund"
        viewModel.deleteWord(hundWord!!)

        var retries = 0
        while (repository.allWords.first().isNotEmpty() && retries < 50) {
            delay(50)
            drainLooper()
            retries++
        }

        val user2WordsAfterDelete = repository.allWords.first()
        assertTrue(user2WordsAfterDelete.isEmpty())

        // 4. Riconnette l'Utente 1 e verifica che "Gato" dell'Utente 1 sia rimasto intatto
        sessionManager.setCurrentUserId(1L)
        drainLooper()

        val user1WordsAfterUser2Delete = repository.allWords.first()
        val user1Gato = user1WordsAfterUser2Delete.find { it.originalWord == "Gato" }
        assertNotNull(user1Gato)
        assertEquals("Gato", user1Gato!!.originalWord)
    }
}
