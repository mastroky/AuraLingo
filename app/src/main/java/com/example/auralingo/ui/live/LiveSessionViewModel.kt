package com.example.auralingo.ui.live

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auralingo.data.auth.AuthRepository
import com.example.auralingo.data.auth.SessionManager
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.data.repository.TranslationRepository
import com.example.auralingo.data.repository.TranslationState
import com.example.auralingo.data.repository.VocabularyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stato dell'interfaccia utente per il bottom sheet di ricerca parola e traduzione in tempo reale.
 */
data class WordLookupUiState(
    val selectedWord: String? = null,
    val translatedWord: String = "",
    val editableTranslation: String = "",
    val contextSentence: String = "",
    val sourceLanguageCode: String = "es",
    val targetLanguageCode: String = "en",
    val partOfSpeech: String = "noun",
    val isBottomSheetVisible: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccessMessage: String? = null,
    val translationState: TranslationState = TranslationState.Loading,
)

/**
 * ViewModel che gestisce la traduzione ML Kit on-device, la ricerca parole, la lingua timbrata sul segmento e il salvataggio in Room.
 */
class LiveSessionViewModel(
    application: Application,
    private val vocabularyRepository: VocabularyRepository,
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager,
    private val translationRepository: TranslationRepository,
) : AndroidViewModel(application) {

    /**
     * Costruttore secondario per la compatibilità con AndroidViewModelFactory predefinito.
     */
    constructor(application: Application) : this(
        application = application,
        vocabularyRepository = VocabularyRepository(application),
        authRepository = AuthRepository.getInstance(application),
        sessionManager = SessionManager.getInstance(application),
        translationRepository = TranslationRepository.getInstance(),
    )

    private val _lookupState = MutableStateFlow(WordLookupUiState())
    val lookupState: StateFlow<WordLookupUiState> = _lookupState.asStateFlow()

    private val _userNativeLanguage = MutableStateFlow("en")

    private var translationJob: Job? = null

    init {
        // Osserva il profilo dell'utente attivo per impostare la lingua madre come target di traduzione
        viewModelScope.launch {
            authRepository.getCurrentUserFlow().collect { profile ->
                val nativeLang = profile?.nativeLanguageCode?.ifBlank { "en" } ?: "en"
                _userNativeLanguage.value = nativeLang.substringBefore("-").lowercase()
            }
        }

        // Osserva i cambi di sessione per resettare lo stato della ricerca
        viewModelScope.launch {
            sessionManager.currentUserId.collect { _ ->
                dismissBottomSheet()
                clearMessage()
            }
        }
    }

    /**
     * Gestisce la selezione di una parola dalla trascrizione live, utilizzando il codice lingua timbrato sul segmento specifico.
     */
    fun onWordSelected(word: String, contextSentence: String, languageCode: String = "es") {
        translationJob?.cancel()
        val guessedPos = guessPartOfSpeech(word)
        val normalizedSrc = languageCode.substringBefore("-").lowercase()
        val normalizedTgt = _userNativeLanguage.value.substringBefore("-").lowercase()

        _lookupState.update {
            it.copy(
                selectedWord = word,
                translatedWord = "",
                editableTranslation = "",
                contextSentence = contextSentence,
                sourceLanguageCode = normalizedSrc,
                targetLanguageCode = normalizedTgt,
                partOfSpeech = guessedPos,
                isBottomSheetVisible = true,
                saveSuccessMessage = null,
                translationState = TranslationState.Loading,
            )
        }

        translationJob = viewModelScope.launch {
            translationRepository.translate(word, normalizedSrc, normalizedTgt).collect { state ->
                _lookupState.update { current ->
                    val cleanText = if (state is TranslationState.Success) {
                        cleanTranslationString(state.translatedText)
                    } else current.translatedWord

                    val newEditable = if (state is TranslationState.Success && current.editableTranslation.isBlank()) {
                        cleanText
                    } else current.editableTranslation

                    current.copy(
                        translationState = state,
                        translatedWord = cleanText,
                        editableTranslation = newEditable,
                    )
                }
            }
        }
    }

    fun onTranslationChanged(newText: String) {
        _lookupState.update { it.copy(editableTranslation = newText) }
    }

    fun updatePartOfSpeech(newPos: String) {
        _lookupState.update { it.copy(partOfSpeech = newPos) }
    }

    fun dismissBottomSheet() {
        translationJob?.cancel()
        _lookupState.update {
            it.copy(
                isBottomSheetVisible = false,
                selectedWord = null,
                translatedWord = "",
                editableTranslation = "",
                contextSentence = "",
                partOfSpeech = "noun",
                translationState = TranslationState.Loading,
            )
        }
    }

    /**
     * Salva la parola con la traduzione pulita (senza prefissi "Translation: ") nel database Room dell'utente.
     */
    fun saveWordToVocabulary(categoryTag: String = "Lecture") {
        val currentState = _lookupState.value
        val word = currentState.selectedWord ?: return
        val rawTranslation = currentState.editableTranslation.ifBlank { currentState.translatedWord.ifBlank { word } }
        val cleanTranslation = cleanTranslationString(rawTranslation)
        val sentence = currentState.contextSentence
        val langCode = currentState.sourceLanguageCode
        val pos = currentState.partOfSpeech
        val resolvedCategoryTag = "$langCode • $pos"

        viewModelScope.launch {
            _lookupState.update { it.copy(isSaving = true) }
            try {
                val vocabularyWord = VocabularyWord(
                    originalWord = word,
                    translatedWord = cleanTranslation,
                    contextSentence = sentence,
                    categoryTag = resolvedCategoryTag,
                    languageCode = langCode,
                    partOfSpeech = pos,
                    timestamp = System.currentTimeMillis(),
                )
                vocabularyRepository.insertWord(vocabularyWord)
                _lookupState.update {
                    it.copy(
                        isSaving = false,
                        isBottomSheetVisible = false,
                        saveSuccessMessage = "Successfully saved '$word' ($langCode) to vocabulary!",
                    )
                }
            } catch (_: Exception) {
                _lookupState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun clearMessage() {
        _lookupState.update { it.copy(saveSuccessMessage = null) }
    }

    private fun cleanTranslationString(text: String): String {
        return text
            .removePrefix("Translation: ")
            .removePrefix("translation: ")
            .removePrefix("(Translation: ")
            .removePrefix("(translation: ")
            .removeSuffix(")")
            .trim()
    }

    private fun guessPartOfSpeech(word: String): String {
        val trimmed = word.trim()
        if (trimmed.contains(" ")) return "phrase"
        val lower = trimmed.lowercase()
        return when {
            lower.endsWith("ar") || lower.endsWith("er") || lower.endsWith("ir") || lower.endsWith("ing") || lower.endsWith("ed") -> "verb"
            lower.endsWith("ly") || lower.endsWith("mente") -> "adverb"
            lower.endsWith("able") || lower.endsWith("ible") || lower.endsWith("al") || lower.endsWith("ous") || lower.endsWith("ivo") || lower.endsWith("ivo/a") -> "adjective"
            else -> "noun"
        }
    }

    override fun onCleared() {
        super.onCleared()
        translationJob?.cancel()
        try {
            translationRepository.close()
        } catch (_: Exception) {
        }
    }
}
