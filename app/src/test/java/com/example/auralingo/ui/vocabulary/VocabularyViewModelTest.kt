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
 * Test di unità per VocabularyViewModel che verificano il filtro basato sulla lingua madre dell'utente, la modifica e l'eliminazione.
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
    private var activeUserId: Long = 1L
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

        runBlocking {
            sessionManager.clearSession()
            UserDatabaseManager.getInstance().closeAll()
            // Connette l'Utente 1 con lingua madre "fr" (Francese)
            val regRes = authRepository.registerUser("UserOne", "user1_${System.currentTimeMillis()}@example.com", "password123", "fr")
            activeUserId = regRes.getOrNull()!!.id
        }

        repository = VocabularyRepository(context = application, ownerUserId = activeUserId)
        viewModel = VocabularyViewModel(application, repository, authRepository)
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
    fun testTargetNativeLanguageStrictFilteringAndSwitching() = runBlocking {
        // 1. Inserisce parole con vari targetLanguageCode
        repository.insertWord(
            VocabularyWord(
                originalWord = "Chien",
                translatedWord = "Dog",
                contextSentence = "Le chien court",
                categoryTag = "fr • noun",
                languageCode = "fr", // source fr == native fr (DEVE essere escluso)
                partOfSpeech = "noun",
                targetLanguageCode = "fr",
            ),
        )
        repository.insertWord(
            VocabularyWord(
                originalWord = "Perro",
                translatedWord = "Chien",
                contextSentence = "El perro corre",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
                targetLanguageCode = "fr-FR", // target fr-FR == native fr (DEVE essere incluso)
            ),
        )
        repository.insertWord(
            VocabularyWord(
                originalWord = "Sembra",
                translatedWord = "Aussehen",
                contextSentence = "Sembra bello",
                categoryTag = "it • verb",
                languageCode = "it",
                partOfSpeech = "verb",
                targetLanguageCode = "de", // target de != native fr (DEVE essere escluso)
            ),
        )
        drainLooper()

        // Con lingua madre = "fr", mostra SOLO "Chien" (source = es, target = fr)
        var currentWords = viewModel.savedWords.value
        var retries = 0
        while (currentWords.isEmpty() && retries < 50) {
            delay(50)
            drainLooper()
            currentWords = viewModel.savedWords.value
            retries++
        }

        assertEquals(1, currentWords.size)
        assertEquals("Chien", currentWords.first().translatedWord)
        assertEquals("es", currentWords.first().languageCode)

        // 2. Modifica la lingua madre dell'utente in Tedesco ("de")
        authRepository.updateProfile(
            userId = activeUserId,
            nickname = "UserOne",
            nativeLanguageCode = "de",
            avatarUri = null,
        )

        retries = 0
        while (viewModel.savedWords.value.firstOrNull()?.translatedWord != "Aussehen" && retries < 50) {
            delay(50)
            drainLooper()
            retries++
        }

        // Ora mostra solo la traduzione in tedesco ("Aussehen")
        currentWords = viewModel.savedWords.value
        assertEquals(1, currentWords.size)
        assertEquals("Aussehen", currentWords.first().translatedWord)
        assertEquals("it", currentWords.first().languageCode)
    }

    @Test
    fun testEditingSavedVocabularyWord() = runBlocking {
        repository.insertWord(
            VocabularyWord(
                originalWord = "Perro",
                translatedWord = "Chien",
                contextSentence = "El perro corre",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
                targetLanguageCode = "fr",
            ),
        )
        drainLooper()

        val savedList = repository.allWords.first()
        assertTrue(savedList.isNotEmpty())
        val initialWord = savedList.first()

        val updated = initialWord.copy(
            originalWord = "Perro Dorado",
            translatedWord = "Translation: Chien Doré",
            contextSentence = "El perro dorado corre rapido",
            partOfSpeech = "noun",
            targetLanguageCode = "fr",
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
        assertEquals("Chien Doré", editedWord.translatedWord)
        assertEquals("El perro dorado corre rapido", editedWord.contextSentence)
    }

    @Test
    fun testDeletingWordIsolatedToActiveUserDatabase() = runBlocking {
        repository.insertWord(
            VocabularyWord(
                originalWord = "Gato",
                translatedWord = "Chat",
                contextSentence = "El gato duerme",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
                targetLanguageCode = "fr",
            ),
        )
        drainLooper()

        val user1Words = repository.allWords.first()
        val gatoWord = user1Words.find { it.originalWord == "Gato" }
        assertNotNull(gatoWord)

        val user2Email = "user2_${System.currentTimeMillis()}@example.com"
        val user2Res = authRepository.registerUser("UserTwo", user2Email, "password123", "es")
        assertTrue(user2Res.isSuccess)
        val user2Id = user2Res.getOrNull()!!.id
        drainLooper()

        val user2Repo = VocabularyRepository(context = application, ownerUserId = user2Id)
        val user2ViewModel = VocabularyViewModel(application, user2Repo, authRepository)

        user2Repo.insertWord(
            VocabularyWord(
                originalWord = "Hund",
                translatedWord = "Perro",
                contextSentence = "Der Hund bellt",
                categoryTag = "de • noun",
                languageCode = "de",
                partOfSpeech = "noun",
                targetLanguageCode = "es",
            ),
        )
        drainLooper()

        val user2WordsBeforeDelete = user2Repo.allWords.first()
        val hundWord = user2WordsBeforeDelete.find { it.originalWord == "Hund" }
        assertNotNull(hundWord)

        user2ViewModel.deleteWord(hundWord!!)

        var retries = 0
        while (user2Repo.allWords.first().isNotEmpty() && retries < 50) {
            delay(50)
            drainLooper()
            retries++
        }

        val user2WordsAfterDelete = user2Repo.allWords.first()
        assertTrue(user2WordsAfterDelete.isEmpty())

        val user1WordsAfterUser2Delete = repository.allWords.first()
        val user1Gato = user1WordsAfterUser2Delete.find { it.originalWord == "Gato" }
        assertNotNull(user1Gato)
        assertEquals("Gato", user1Gato!!.originalWord)
    }
}
