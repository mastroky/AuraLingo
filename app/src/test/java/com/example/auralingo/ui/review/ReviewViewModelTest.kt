package com.example.auralingo.ui.review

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
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Test di unità per ReviewViewModel che verificano il ripasso e il reset della sessione flashcard quando cambia la lingua madre dell'utente.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class ReviewViewModelTest {

    private lateinit var application: Application
    private lateinit var authDatabase: AuthDatabase
    private lateinit var authRepository: AuthRepository
    private lateinit var sessionManager: SessionManager
    private lateinit var repository: VocabularyRepository
    private lateinit var viewModel: ReviewViewModel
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
            val regRes = authRepository.registerUser("ReviewUser", "review_${System.currentTimeMillis()}@example.com", "password123", "en")
            activeUserId = regRes.getOrNull()!!.id
        }

        repository = VocabularyRepository(context = application, ownerUserId = activeUserId)
        viewModel = ReviewViewModel(application, repository, authRepository)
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
    fun testReviewSessionResetsWhenNativeLanguageChanges() = runBlocking {
        // Salva card 1 per target = "en" e card 2 per target = "it"
        repository.insertWord(
            VocabularyWord(
                originalWord = "Perro",
                translatedWord = "Dog",
                contextSentence = "El perro corre",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
                targetLanguageCode = "en",
            ),
        )
        repository.insertWord(
            VocabularyWord(
                originalWord = "Perro",
                translatedWord = "Cane",
                contextSentence = "El perro corre",
                categoryTag = "es • noun",
                languageCode = "es",
                partOfSpeech = "noun",
                targetLanguageCode = "it",
            ),
        )
        drainLooper()

        var currentCard = viewModel.uiState.value.currentCard
        var retries = 0
        while (currentCard == null && retries < 50) {
            delay(50)
            drainLooper()
            currentCard = viewModel.uiState.value.currentCard
            retries++
        }

        assertNotNull(currentCard)
        assertEquals("Dog", currentCard!!.translatedWord)

        // Cambia la lingua madre dell'utente in "it"
        authRepository.updateProfile(
            userId = activeUserId,
            nickname = "ReviewUser",
            nativeLanguageCode = "it",
            avatarUri = null,
        )

        retries = 0
        while (viewModel.uiState.value.currentCard?.translatedWord != "Cane" && retries < 50) {
            delay(50)
            drainLooper()
            retries++
        }

        // Verifica che il mazzo di flashcard si sia azzerato e ricostruito con le carte per target "it"
        val updatedCard = viewModel.uiState.value.currentCard
        assertNotNull(updatedCard)
        assertEquals("Cane", updatedCard!!.translatedWord)
    }
}
