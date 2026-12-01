package com.example.auralingo.ui.speech

import java.util.UUID

/**
 * Modello dati che rappresenta un segmento di testo trascritto in tempo reale,
 * timbrato con il codice della lingua attivo al momento dell'acquisizione.
 *
 * @property id Identificatore univoco del segmento.
 * @property text Testo contenuto nel segmento.
 * @property languageCode Codice lingua ISO o BCP-47 (es. "es", "de", "en", "it", "fr") attivo al momento della creazione.
 * @property timestamp Timestamp in millisecondi di creazione del segmento.
 */
data class TranscriptSegment(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val languageCode: String,
    val timestamp: Long = System.currentTimeMillis(),
)
