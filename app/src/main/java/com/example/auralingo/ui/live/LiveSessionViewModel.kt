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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stato dell'interfaccia utente per il bottom sheet di ricerca parola e traduzione contestuale in tempo reale.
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
 * ViewModel che gestisce la traduzione singola parola + contesto di frase in parallelo via ML Kit,
 * l'esclusione della lingua madre dalle opzioni di trascrizione e il salvataggio in Room.
 */
class LiveSessionViewModel(
    application: Application,
    private val vocabularyRepository: VocabularyRepository,
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager,
    private val translationRepository: TranslationRepository,
) : AndroidViewModel(application) {

    /**
     * Costruttore legato a uno specifico ID utente proprietario.
     */
    constructor(application: Application, userId: Long) : this(
        application = application,
        vocabularyRepository = VocabularyRepository(context = application, ownerUserId = userId),
        authRepository = AuthRepository.getInstance(application),
        sessionManager = SessionManager.getInstance(application),
        translationRepository = TranslationRepository.getInstance(),
    )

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
    val userNativeLanguage: StateFlow<String> = _userNativeLanguage.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("es-ES")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    /**
     * Elenco delle lingue di trascrizione disponibili escludendo la lingua madre dell'utente attivo.
     */
    val availableTranscriptionLanguages: StateFlow<List<LanguageOption>> = _userNativeLanguage
        .map { nativeCode ->
            val cleanNative = ContextExtractor.normalizeLanguageCode(nativeCode)
            SupportedLanguages.filter { option ->
                val optionCode = ContextExtractor.normalizeLanguageCode(option.tag)
                optionCode != cleanNative
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = SupportedLanguages,
        )

    private var wordTranslationJob: Job? = null
    private var contextTranslationJob: Job? = null

    init {
        // Osserva il profilo dell'utente attivo per impostare la lingua madre e filtrare le opzioni di trascrizione
        viewModelScope.launch {
            authRepository.getCurrentUserFlow().collect { profile ->
                val nativeLang = profile?.nativeLanguageCode?.ifBlank { "en" } ?: "en"
                val cleanNative = ContextExtractor.normalizeLanguageCode(nativeLang)
                _userNativeLanguage.value = cleanNative

                // Garantisce che la lingua selezionata non coincida mai con la lingua madre dell'utente
                val currentSelectedCode = ContextExtractor.normalizeLanguageCode(_selectedLanguage.value)
                if (currentSelectedCode == cleanNative) {
                    val available = SupportedLanguages.filter { ContextExtractor.normalizeLanguageCode(it.tag) != cleanNative }
                    val fallback = available.find { ContextExtractor.normalizeLanguageCode(it.tag) == "es" }
                        ?: available.find { ContextExtractor.normalizeLanguageCode(it.tag) == "en" }
                        ?: available.firstOrNull()
                        ?: SupportedLanguages.first()
                    _selectedLanguage.value = fallback.tag
                }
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
     * Aggiorna la lingua di trascrizione selezionata se non coincide con la lingua madre.
     */
    fun onLanguageSelected(tag: String) {
        val selectedCode = ContextExtractor.normalizeLanguageCode(tag)
        val cleanNative = ContextExtractor.normalizeLanguageCode(_userNativeLanguage.value)
        if (selectedCode != cleanNative) {
            _selectedLanguage.value = tag
        }
    }

    /**
     * Gestisce la selezione di una parola, avviando la traduzione in parallelo per la parola e la frase di contesto delimitata.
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
        val normalizedSrc = ContextExtractor.normalizeLanguageCode(languageCode)
        val normalizedTgt = ContextExtractor.normalizeLanguageCode(_userNativeLanguage.value)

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

        // 1. Job di traduzione per la singola parola
        wordTranslationJob = viewModelScope.launch {
            translationRepository.translate(cleanWord, normalizedSrc, normalizedTgt).collect { state ->
                _lookupState.update { current ->
                    val cleanText = if (state is TranslationState.Success) {
                        ContextExtractor.cleanTranslationText(state.translatedText)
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

        // 2. Job di traduzione per la frase di contesto (in parallelo)
        if (boundedContext.equals(cleanWord, ignoreCase = true) || boundedContext.isBlank()) {
            _lookupState.update { it.copy(isContextTranslating = false) }
        } else {
            contextTranslationJob = viewModelScope.launch {
                translationRepository.translate(boundedContext, normalizedSrc, normalizedTgt).collect { state ->
                    when (state) {
                        is TranslationState.Success -> {
                            val cleanCtxTranslation = ContextExtractor.cleanTranslationText(state.translatedText)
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
                            // In caricamento / download modello
                        }
                    }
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
     * Salva la parola con la traduzione pulita, la lingua madre target e la frase di contesto delimitata nel database Room dell'utente.
     */
    fun saveWordToVocabulary(categoryTag: String = "Lecture") {
        val currentState = _lookupState.value
        val word = currentState.selectedWord ?: return
        val rawTranslation = currentState.editableTranslation.ifBlank { currentState.translatedWord.ifBlank { word } }
        val cleanTranslation = ContextExtractor.cleanTranslationText(rawTranslation)
        val sentence = currentState.contextSentence
        val langCode = ContextExtractor.normalizeLanguageCode(currentState.sourceLanguageCode)
        val targetLangCode = ContextExtractor.normalizeLanguageCode(currentState.targetLanguageCode.ifBlank { _userNativeLanguage.value })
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
                    targetLanguageCode = targetLangCode,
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
