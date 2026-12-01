package com.example.auralingo.ui.speech

/**
 * Stato immutabile dell'interfaccia utente per il motore di trascrizione vocale in tempo reale.
 *
 * @property isListening Indica se il riconoscimento vocale è attualmente attivo.
 * @property partialText Testo parziale riconosciuto in tempo reale durante l'acquisizione corrente.
 * @property accumulatedText Testo finale accumulato durante l'intera sessione di trascrizione.
 * @property segments Elenco dei segmenti trascritti timbrati con la relativa lingua di origine.
 * @property selectedLanguageTag Codice lingua BCP-47 selezionato per la trascrizione (es. "es-ES", "en-US", "it-IT").
 * @property error Eventuale messaggio di errore da mostrare all'utente (null se nessun errore).
 * @property hasAudioPermission Indica se il permesso di registrazione audio (RECORD_AUDIO) è stato concesso.
 */
data class SpeechUiState(
    val isListening: Boolean = false,
    val partialText: String = "",
    val accumulatedText: String = "",
    val segments: List<TranscriptSegment> = emptyList(),
    val selectedLanguageTag: String = "es-ES",
    val error: String? = null,
    val hasAudioPermission: Boolean = false,
) {
    /**
     * Calcola la trascrizione completa unendo i segmenti accumulati e il testo parziale corrente.
     */
    val fullText: String
        get() {
            val accumulated = if (segments.isNotEmpty()) {
                segments.joinToString("\n\n") { it.text }
            } else {
                accumulatedText
            }
            return when {
                accumulated.isEmpty() -> partialText
                partialText.isEmpty() -> accumulated
                else -> "$accumulated\n\n$partialText"
            }.trim()
        }
}
