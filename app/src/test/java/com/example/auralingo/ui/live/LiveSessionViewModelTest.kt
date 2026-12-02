package com.example.auralingo.ui.live

import android.app.Application
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auralingo.data.auth.AuthDatabase
import com.example.auralingo.data.auth.AuthRepository
import com.example.auralingo.data.auth.SessionManager
import com.example.auralingo.data.local.UserDatabaseManager
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.data.repository.TranslationRepository
import com.example.auralingo.data.repository.TranslationState
import com.example.auralingo.data.repository.VocabularyRepository
import com.example.auralingo.ui.speech.SpeechViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
 * Fake TranslationRepository che restituisce immediatamente la traduzione simulata senza chiamare le librerie native ML Kit.
 */
private class FakeTranslationRepository : TranslationRepository() {
    override fun translate(text: String, sourceLangCode: String, targetLangCode: String): Flow<TranslationState> = flow {
        emit(TranslationState.Loading)
        emit(TranslationState.Success("translated_$text"))
    }

    override fun close() {
        // No-op
    }
}

/**
 * Test di unità per LiveSessionViewModel e SpeechViewModel che verificano la sanificazione parola,
 * la traduzione in parallelo del contesto di frase delimitato e il salvataggio pulito.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class LiveSessionViewModelTest {

    private lateinit var application: Application
    private lateinit var authDatabase: AuthDatabase
    private lateinit var authRepository: AuthRepository
    private lateinit var sessionManager: SessionManager
    private lateinit var userDatabaseManager: UserDatabaseManager
    private lateinit var vocabularyRepository: VocabularyRepository
    private lateinit var fakeTranslationRepository: TranslationRepository
    private lateinit var speechViewModel: SpeechViewModel
    private lateinit var liveSessionViewModel: LiveSessionViewModel
    private val testDispatcher: TestDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        application = ApplicationProvider.getApplicationContext()
        sessionManager = SessionManager.getInstance(application)
        userDatabaseManager = UserDatabaseManager.getInstance()

        authDatabase = Room.inMemoryDatabaseBuilder(application, AuthDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        authRepository = AuthRepository(
            userDao = authDatabase.userDao(),
            sessionManager = sessionManager,
            userDatabaseManager = userDatabaseManager,
        )

        vocabularyRepository = VocabularyRepository(application, sessionManager)
        fakeTranslationRepository = FakeTranslationRepository()

        runBlocking {
            sessionManager.clearSession()
            userDatabaseManager.closeAll()
            // Registra e connette un utente per il test
            authRepository.registerUser("TestUser", "user_${System.currentTimeMillis()}@example.com", "password123", "en")
        }

        speechViewModel = SpeechViewModel(application)
        liveSessionViewModel = LiveSessionViewModel(
            application = application,
            vocabularyRepository = vocabularyRepository,
            authRepository = authRepository,
            sessionManager = sessionManager,
            translationRepository = fakeTranslationRepository,
        )
    }

    @After
    fun tearDown() {
        authDatabase.close()
        Dispatchers.resetMain()
        runBlocking {
            sessionManager.clearSession()
            userDatabaseManager.closeAll()
        }
    }

    private fun drainLooper() {
        shadowOf(Looper.getMainLooper()).idle()
        testDispatcher.scheduler.advanceUntilIdle()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private suspend fun getSavedWordsForActiveUser(): List<VocabularyWord> {
        val userId = sessionManager.currentUserId.first() ?: return emptyList()
        return userDatabaseManager.getDatabaseForUser(application, userId).vocabularyDao().getAll().first()
    }

    @Test(timeout = 10_000)
    fun testPerSegmentSourceLanguageTagging() = runBlocking {
        // 1. Imposta lingua in Spagnolo ("es-ES") e simula risultato finale
        speechViewModel.setLanguage("es-ES")
        val listenerField = SpeechViewModel::class.java.getDeclaredField("speechRecognizerManager")
        listenerField.isAccessible = true
        val speechManager = listenerField.get(speechViewModel)
        val listenerProp = speechManager::class.java.getDeclaredField("listener")
        listenerProp.isAccessible = true
        val listener = listenerProp.get(speechManager) as com.example.auralingo.ui.speech.SpeechRecognitionListener

        listener.onFinalResult("Hola amigos, ¿cómo están?")
        drainLooper()

        val stateSpanish = speechViewModel.uiState.value
        assertEquals(1, stateSpanish.segments.size)
        assertEquals("es", stateSpanish.segments[0].languageCode)

        // 2. Cambia lingua del selettore in Tedesco ("de-DE") e simula secondo segmento
        speechViewModel.setLanguage("de-DE")
        listener.onFinalResult("Guten Tag meine Freunde.")
        drainLooper()

        val stateGerman = speechViewModel.uiState.value
        assertEquals(2, stateGerman.segments.size)
        assertEquals("es", stateGerman.segments[0].languageCode)
        assertEquals("de", stateGerman.segments[1].languageCode)

        // 3. Seleziona una parola dal PRIMO segmento (Spagnolo)
        val segment1 = stateGerman.segments[0]
        liveSessionViewModel.onWordSelected("Hola", segment1.text, segment1.languageCode)
        drainLooper()

        // 4. Verifica che la lingua sorgente nella ricerca sia "es" (dal segmento 1, non dal selettore "de")
        val lookupState = liveSessionViewModel.lookupState.value
        assertEquals("Hola", lookupState.selectedWord)
        assertEquals("es", lookupState.sourceLanguageCode)
        assertEquals("en", lookupState.targetLanguageCode)
    }

    @Test(timeout = 10_000)
    fun testSavingWordPersistsCleanTranslationString() = runBlocking {
        // 1. Seleziona parola
        liveSessionViewModel.onWordSelected("casa", "Esta es una casa grande", "es")
        drainLooper()

        // 2. Simula testo traduzione contenente il prefisso "Translation: house"
        liveSessionViewModel.onTranslationChanged("Translation: house")

        // 3. Salva nel vocabolario
        liveSessionViewModel.saveWordToVocabulary("Lecture")

        var retries = 0
        while (liveSessionViewModel.lookupState.value.isSaving && retries < 50) {
            delay(50)
            shadowOf(Looper.getMainLooper()).idle()
            retries++
        }
        drainLooper()

        // 4. Recupera le parole salvate direttamente dal DAO del database dell'utente attivo
        val savedWords = getSavedWordsForActiveUser()
        assertNotNull(savedWords)
        assertTrue(savedWords.isNotEmpty())

        val savedWord = savedWords.find { it.originalWord == "casa" }
        assertNotNull(savedWord)
        // Verifica che la traduzione salvata sia solo la stringa pulita "house" senza prefissi
        assertEquals("house", savedWord!!.translatedWord)
    }

    @Test(timeout = 10_000)
    fun testParallelWordAndContextExtractionAndSaving() = runBlocking {
        val multiSentenceText = "Primera frase de introduccion. Esta es la segunda frase con la palabra perro especial. Tercera frase final de la leccion."

        // Tocco sulla parola "¿perro," nella frase 2
        liveSessionViewModel.onWordSelected(
            rawWord = "¿perro,",
            fullTextOrSentence = multiSentenceText,
            languageCode = "es-ES",
            wordIndexHint = 11,
        )
        drainLooper()

        val lookupState = liveSessionViewModel.lookupState.value

        // 1. Verifica la sanificazione del token: "¿perro," -> "perro"
        assertEquals("perro", lookupState.selectedWord)

        // 2. Verifica che il contesto sia delimitato esclusivamente alla seconda frase
        assertEquals("Esta es la segunda frase con la palabra perro especial.", lookupState.contextSentence)

        // 3. Salva la parola nel vocabolario
        liveSessionViewModel.onTranslationChanged("dog")
        liveSessionViewModel.saveWordToVocabulary("Lecture")

        var retries = 0
        while (liveSessionViewModel.lookupState.value.isSaving && retries < 50) {
            delay(50)
            shadowOf(Looper.getMainLooper()).idle()
            retries++
        }
        drainLooper()

        val savedWords = getSavedWordsForActiveUser()
        assertNotNull(savedWords)
        assertTrue(savedWords.isNotEmpty())

        val savedWord = savedWords.find { it.originalWord == "perro" }
        assertNotNull(savedWord)
        assertEquals("dog", savedWord!!.translatedWord)
        // Verifica che in Room sia stata salvata la singola frase delimitata
        assertEquals("Esta es la segunda frase con la palabra perro especial.", savedWord.contextSentence)
    }
}
