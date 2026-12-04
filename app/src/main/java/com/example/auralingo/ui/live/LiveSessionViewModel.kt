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
import com.example.auralingo.ui.util.ContextExtractor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the interactive word lookup bottom sheet with real-time ML Kit translation support.
 */
data class WordLookupUiState(
    val selectedWord: String? = null,
    val translatedWord: String = "",
    val editableTranslation: String = "",
    val contextSentence: String = "",
    val contextTranslation: String = "",
    val isContextTranslating: Boolean = false,
    val sourceLanguageCode: String = "es",
    val targetLanguageCode: String = "en",
    val partOfSpeech: String = "noun",
    val isBottomSheetVisible: Boolean = false,
    val isSaving: Boolean = false,
    val saveSuccessMessage: String? = null,
    val translationState: TranslationState = TranslationState.Loading,
)

/**
 * ViewModel managing real-time ML Kit translation, transcription language selection, native language exclusion,
 * word lookup heuristics, and Room persistence.
 */
class LiveSessionViewModel(
    application: Application,
    private val vocabularyRepository: VocabularyRepository,
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager,
    private val translationRepository: TranslationRepository,
) : AndroidViewModel(application) {

    /**
     * Secondary constructor for default AndroidViewModelFactory compatibility.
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

    private val _selectedLanguage = MutableStateFlow("es-ES")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _availableTranscriptionLanguages = MutableStateFlow(SupportedLanguages)
    val availableTranscriptionLanguages: StateFlow<List<LanguageOption>> = _availableTranscriptionLanguages.asStateFlow()

    private var wordTranslationJob: Job? = null
    private var contextTranslationJob: Job? = null

    init {
        // Observe active user profile to set target translation language and exclude native language from transcription dropdown
        viewModelScope.launch {
            authRepository.getCurrentUserFlow().collect { profile ->
                val nativeLang = profile?.nativeLanguageCode?.ifBlank { "en" } ?: "en"
                val normalizedNative = nativeLang.substringBefore("-").lowercase()
                _userNativeLanguage.value = normalizedNative

                _lookupState.update { current ->
                    current.copy(targetLanguageCode = normalizedNative)
                }

                val filtered = SupportedLanguages.filter { option ->
                    val optionIso = option.tag.substringBefore("-").lowercase()
                    optionIso != normalizedNative
                }
                _availableTranscriptionLanguages.value = if (filtered.isNotEmpty()) filtered else SupportedLanguages

                // Reactive Fallback Guard: if currently selected transcription language matches user's native language, switch to first valid non-native language
                val currentSelectedIso = _selectedLanguage.value.substringBefore("-").lowercase()
                if (currentSelectedIso == normalizedNative) {
                    val fallback = filtered.find { it.tag.startsWith("es", ignoreCase = true) }
                        ?: filtered.find { it.tag.startsWith("en", ignoreCase = true) }
                        ?: filtered.firstOrNull()
                        ?: SupportedLanguages.first()
                    _selectedLanguage.value = fallback.tag
                }
            }
        }

        // Observe session user ID changes to clear lookup state
        viewModelScope.launch {
            sessionManager.currentUserId.collect { _ ->
                dismissBottomSheet()
                clearMessage()
            }
        }
    }

    /**
     * Updates the active transcription language selection reactively.
     */
    fun onLanguageSelected(tag: String) {
        _selectedLanguage.value = tag
    }

    /**
     * Handles word selection from transcript: cancels any in-flight translation job, triggers ML Kit translation flow, and opens bottom sheet.
     */
    fun onWordSelected(
        rawWord: String,
        fullTextOrSentence: String,
        languageCode: String = "es",
        wordIndexHint: Int? = null,
    ) {
        wordTranslationJob?.cancel()
        contextTranslationJob?.cancel()

        val cleanWord = ContextExtractor.sanitizeToken(rawWord)
        val boundedContext = ContextExtractor.extractBoundedContext(
            fullText = fullTextOrSentence,
            targetWord = cleanWord.ifBlank { rawWord },
            wordIndexHint = wordIndexHint,
        )

        val guessedPos = guessPartOfSpeech(cleanWord)
        val normalizedSrc = languageCode.substringBefore("-").lowercase()
        val normalizedTgt = _userNativeLanguage.value.substringBefore("-").lowercase()

        _lookupState.update {
            it.copy(
                selectedWord = cleanWord,
                translatedWord = "",
                editableTranslation = "",
                contextSentence = boundedContext,
                contextTranslation = "",
                isContextTranslating = true,
                sourceLanguageCode = normalizedSrc,
                targetLanguageCode = normalizedTgt,
                partOfSpeech = guessedPos,
                isBottomSheetVisible = true,
                saveSuccessMessage = null,
                translationState = TranslationState.Loading,
            )
        }

        // 1. Word translation job
        wordTranslationJob = viewModelScope.launch {
            translationRepository.translate(cleanWord, normalizedSrc, normalizedTgt).collect { state ->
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

        // 2. Context phrase translation job (in parallel)
        if (boundedContext.equals(cleanWord, ignoreCase = true) || boundedContext.isBlank()) {
            _lookupState.update { it.copy(isContextTranslating = false) }
        } else {
            contextTranslationJob = viewModelScope.launch {
                translationRepository.translate(boundedContext, normalizedSrc, normalizedTgt).collect { state ->
                    when (state) {
                        is TranslationState.Success -> {
                            val cleanCtxTranslation = cleanTranslationString(state.translatedText)
                            _lookupState.update { current ->
                                current.copy(
                                    contextTranslation = cleanCtxTranslation,
                                    isContextTranslating = false,
                                )
                            }
                        }
                        is TranslationState.Error -> {
                            _lookupState.update { it.copy(isContextTranslating = false) }
                        }
                        else -> {
                            // Loading / downloading
                        }
                    }
                }
            }
        }
    }

    /**
     * Updates editable translation text when user makes manual tweaks.
     */
    fun onTranslationChanged(newText: String) {
        _lookupState.update { it.copy(editableTranslation = newText) }
    }

    /**
     * Updates the part of speech category based on user selection in the bottom sheet dropdown.
     */
    fun updatePartOfSpeech(newPos: String) {
        _lookupState.update { it.copy(partOfSpeech = newPos) }
    }

    /**
     * Dismisses the word lookup bottom sheet and cancels any active translation.
     */
    fun dismissBottomSheet() {
        wordTranslationJob?.cancel()
        contextTranslationJob?.cancel()
        _lookupState.update {
            it.copy(
                isBottomSheetVisible = false,
                selectedWord = null,
                translatedWord = "",
                editableTranslation = "",
                contextSentence = "",
                contextTranslation = "",
                isContextTranslating = false,
                partOfSpeech = "noun",
                translationState = TranslationState.Loading,
            )
        }
    }

    /**
     * Persists the selected word, editable translation, context, and part of speech to the Room database.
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

    /**
     * Clears active success messages.
     */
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

    /**
     * Lightweight heuristic guessing mechanism for part of speech categorization.
     */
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
        wordTranslationJob?.cancel()
        contextTranslationJob?.cancel()
        try {
            translationRepository.close()
        } catch (_: Exception) {
        }
    }
}
