package com.example.auralingo.ui.vocabulary

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.data.repository.VocabularyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Stato immutabile dell'interfaccia utente per il vocabolario personale e i dialoghi di modifica/eliminazione.
 */
data class VocabularyUiState(
    val savedWords: List<VocabularyWord> = emptyList(),
    val selectedLanguage: String? = null,
    val selectedPartOfSpeech: String? = null,
    val editingWord: VocabularyWord? = null,
    val deletingWord: VocabularyWord? = null,
    val successMessage: String? = null,
    val isLoading: Boolean = false,
)

/**
 * ViewModel che gestisce la banca dati del vocabolario, i filtri dinamici e le operazioni di modifica ed eliminazione.
 */
class VocabularyViewModel(
    application: Application,
    private val repository: VocabularyRepository,
) : AndroidViewModel(application) {

    /**
     * Costruttore secondario per la compatibilità con AndroidViewModelFactory predefinito.
     */
    constructor(application: Application) : this(
        application = application,
        repository = VocabularyRepository(application),
    )

    private val _selectedLanguage = MutableStateFlow<String?>(null)
    val selectedLanguage: StateFlow<String?> = _selectedLanguage.asStateFlow()

    private val _selectedPartOfSpeech = MutableStateFlow<String?>(null)
    val selectedPartOfSpeech: StateFlow<String?> = _selectedPartOfSpeech.asStateFlow()

    private val _editingWord = MutableStateFlow<VocabularyWord?>(null)
    val editingWord: StateFlow<VocabularyWord?> = _editingWord.asStateFlow()

    private val _deletingWord = MutableStateFlow<VocabularyWord?>(null)
    val deletingWord: StateFlow<VocabularyWord?> = _deletingWord.asStateFlow()

    private val _successMessage = MutableStateFlow<String?>(null)
    val successMessage: StateFlow<String?> = _successMessage.asStateFlow()

    private var lastDeletedWord: VocabularyWord? = null

    /**
     * Flusso reattivo in tempo reale delle parole salvate nel vocabolario, filtrate per lingua e categoria grammaticale.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val savedWords: StateFlow<List<VocabularyWord>> = combine(
        _selectedLanguage,
        _selectedPartOfSpeech,
    ) { lang, pos -> Pair(lang, pos) }
        .flatMapLatest { (lang, pos) ->
            repository.getFilteredWords(lang, pos)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private data class FilterAndDialogState(
        val lang: String?,
        val pos: String?,
        val editWord: VocabularyWord?,
        val delWord: VocabularyWord?,
        val msg: String?,
    )

    private val filterAndDialogState = combine(
        _selectedLanguage,
        _selectedPartOfSpeech,
        _editingWord,
        _deletingWord,
        _successMessage,
    ) { lang, pos, editWord, delWord, msg ->
        FilterAndDialogState(lang, pos, editWord, delWord, msg)
    }

    /**
     * Stato UI unificato che combina parole filtrate, filtri attivi, parole in fase di modifica o eliminazione e notifiche.
     */
    val uiState: StateFlow<VocabularyUiState> = combine(
        savedWords,
        filterAndDialogState,
    ) { words, fState ->
        VocabularyUiState(
            savedWords = words,
            selectedLanguage = fState.lang,
            selectedPartOfSpeech = fState.pos,
            editingWord = fState.editWord,
            deletingWord = fState.delWord,
            successMessage = fState.msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VocabularyUiState(),
    )

    fun onLanguageFilterSelected(languageCode: String?) {
        val normalized = languageCode?.ifBlank { null }?.substringBefore("-")?.lowercase()
        _selectedLanguage.value = normalized
    }

    fun onPartOfSpeechFilterSelected(partOfSpeech: String?) {
        _selectedPartOfSpeech.value = partOfSpeech?.ifBlank { null }
    }

    fun clearFilters() {
        _selectedLanguage.value = null
        _selectedPartOfSpeech.value = null
    }

    fun setLanguageFilter(languageCode: String?) {
        onLanguageFilterSelected(languageCode)
    }

    fun setPartOfSpeechFilter(partOfSpeech: String?) {
        onPartOfSpeechFilterSelected(partOfSpeech)
    }

    fun clearSuccessMessage() {
        _successMessage.value = null
    }

    fun onStartEditingWord(word: VocabularyWord) {
        _editingWord.value = word
    }

    fun onDismissEditDialog() {
        _editingWord.value = null
    }

    fun onStartDeletingWord(word: VocabularyWord) {
        _deletingWord.value = word
    }

    fun onDismissDeleteDialog() {
        _deletingWord.value = null
    }

    /**
     * Salva una nuova parola aggiunta manualmente nel vocabolario utente in Room.
     */
    fun saveManualWord(
        originalWord: String,
        translatedWord: String,
        contextSentence: String,
        languageCode: String,
        partOfSpeech: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedLang = languageCode.substringBefore("-").lowercase()
            val categoryTag = "$normalizedLang • $partOfSpeech"
            val word = VocabularyWord(
                originalWord = originalWord.trim(),
                translatedWord = translatedWord.trim(),
                contextSentence = contextSentence.trim(),
                categoryTag = categoryTag,
                languageCode = normalizedLang,
                partOfSpeech = partOfSpeech,
                timestamp = System.currentTimeMillis(),
            )
            repository.insertWord(word)
            _successMessage.value = "Successfully added '${word.originalWord}' to vocabulary!"
            onSuccess()
        }
    }

    /**
     * Aggiorna una parola del vocabolario esistente nel database Room dell'utente.
     */
    fun updateWord(word: VocabularyWord, onSuccess: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateWord(word)
            _editingWord.value = null
            _successMessage.value = "Successfully updated '${word.originalWord}'!"
            onSuccess()
        }
    }

    /**
     * Elimina una parola dal vocabolario dell'utente in Room.
     */
    fun deleteWord(word: VocabularyWord) {
        lastDeletedWord = word
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteWord(word)
            _deletingWord.value = null
            _successMessage.value = "msg_word_deleted"
        }
    }

    /**
     * Ripristina l'ultima parola eliminata nel vocabolario (Undo).
     */
    fun undoDelete() {
        val word = lastDeletedWord ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.insertWord(word)
            lastDeletedWord = null
            _successMessage.value = "msg_word_restored"
        }
    }
}
