package com.example.auralingo.ui.live

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auralingo.ui.components.LanguageDropdownSelector
import com.example.auralingo.ui.speech.SpeechViewModel
import com.example.auralingo.ui.speech.TranscriptSegment
import com.example.auralingo.ui.theme.CardBorder
import com.example.auralingo.ui.theme.CardElevated
import com.example.auralingo.ui.theme.GlowCyan
import com.example.auralingo.ui.theme.NeonIndigo
import com.example.auralingo.ui.theme.NeonPink
import com.example.auralingo.ui.theme.NeonViolet
import com.example.auralingo.ui.theme.ObsidianDark
import com.example.auralingo.ui.theme.SlateVioletSurface
import com.example.auralingo.ui.theme.TextMuted
import com.example.auralingo.ui.theme.TextPrimary
import com.example.auralingo.ui.theme.TextSecondary

/**
 * Modello dati per le opzioni della lingua di trascrizione.
 */
data class LanguageOption(
    val tag: String,
    val name: String,
    val flag: String,
)

/**
 * Lingue di trascrizione supportate: Spagnolo (default), Inglese, Italiano, Francese, Tedesco.
 */
val SupportedLanguages = listOf(
    LanguageOption("es-ES", "Español", "🇪🇸"),
    LanguageOption("en-US", "English", "🇺🇸"),
    LanguageOption("it-IT", "Italiano", "🇮🇹"),
    LanguageOption("fr-FR", "Français", "🇫🇷"),
    LanguageOption("de-DE", "Deutsch", "🇩🇪"),
)

/**
 * Schermata principale di trascrizione vocale in tempo reale per AuraLingo.
 */
@Composable
fun TranscriptionScreen(
    viewModel: SpeechViewModel = viewModel(),
    onWordClick: (word: String, contextSentence: String, languageCode: String) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    val selectedLanguage = SupportedLanguages.find { it.tag.equals(uiState.selectedLanguageTag, ignoreCase = true) }
        ?: SupportedLanguages.first()

    var showClearDialog by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        viewModel.onPermissionResult(isGranted)
        if (isGranted) {
            viewModel.startListening(selectedLanguage.tag)
        }
    }

    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.onPermissionResult(hasPermission)
    }

    LaunchedEffect(uiState.accumulatedText, uiState.partialText, uiState.segments) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    if (showClearDialog) {
        ClearConfirmationDialog(
            onConfirm = {
                viewModel.clearTranscript()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LanguageSelectorBar(
                selectedLanguage = selectedLanguage,
                onLanguageSelected = { lang ->
                    viewModel.setLanguage(lang.tag)
                },
                isListening = uiState.isListening,
            )

            Spacer(modifier = Modifier.height(14.dp))

            PulsingStatusIndicatorCard(
                isListening = uiState.isListening,
                selectedLanguage = selectedLanguage,
            )
        }

        TranscriptContainer(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 12.dp),
            accumulatedText = uiState.accumulatedText,
            partialText = uiState.partialText,
            segments = uiState.segments,
            fallbackLanguageCode = selectedLanguage.tag,
            scrollState = scrollState,
            onClearClick = { showClearDialog = true },
            onWordClick = { word, sentence, langCode ->
                onWordClick(word, sentence, langCode)
            },
        )

        uiState.error?.let { errorMessage ->
            ErrorBanner(
                errorMessage = errorMessage,
                onDismiss = { viewModel.dismissError() },
            )
        }

        RecordingControlBar(
            isListening = uiState.isListening,
            onStartRecording = {
                if (uiState.hasAudioPermission) {
                    viewModel.startListening(selectedLanguage.tag)
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onStopRecording = { viewModel.stopListening() },
        )
    }
}

@Composable
fun LanguageSelectorBar(
    selectedLanguage: LanguageOption,
    onLanguageSelected: (LanguageOption) -> Unit,
    isListening: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(NeonViolet, NeonIndigo))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = "AuraLingo",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = 0.5.sp,
                    ),
                )
                Text(
                    text = "Neural Lecture Engine",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        if (!isListening) {
            LanguageDropdownSelector(
                selectedLanguageCode = selectedLanguage.tag.substringBefore("-").lowercase(),
                onLanguageSelected = { code ->
                    SupportedLanguages.find { it.tag.equals(code, ignoreCase = true) || it.tag.substringBefore("-").equals(code, ignoreCase = true) }
                        ?.let { onLanguageSelected(it) }
                },
                modifier = Modifier.width(170.dp),
                label = "Language",
            )
        } else {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .border(width = 1.dp, color = CardBorder, shape = RoundedCornerShape(12.dp)),
                color = SlateVioletSurface,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "${selectedLanguage.flag} ${selectedLanguage.tag}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            color = TextMuted,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
fun PulsingStatusIndicatorCard(
    isListening: Boolean,
    selectedLanguage: LanguageOption,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(86.dp)
            .border(
                width = 1.dp,
                color = if (isListening) NeonViolet else CardBorder,
                shape = RoundedCornerShape(16.dp),
            ),
        colors = CardDefaults.cardColors(containerColor = SlateVioletSurface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(600, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "pulseAlpha",
                    )

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) NeonPink.copy(alpha = pulseAlpha) else TextMuted,
                            ),
                    )

                    Text(
                        text = if (isListening) "NEURAL STREAM ACTIVE" else "READY TO LISTEN",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isListening) NeonViolet else TextMuted,
                            letterSpacing = 0.8.sp,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (isListening) {
                        "Transcribing live in ${selectedLanguage.name} (${selectedLanguage.tag})"
                    } else {
                        "Select language and tap Start Recording"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "waveBars")
                repeat(5) { index ->
                    val height by infiniteTransition.animateFloat(
                        initialValue = 10f,
                        targetValue = if (isListening) (18f + (index * 7f)) else 10f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(350 + (index * 90), easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "waveBar_$index",
                    )
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(height.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (isListening) GlowCyan else TextMuted),
                    )
                }
            }
        }
    }
}

/**
 * Contenitore scorrevole della trascrizione.
 * Renderizza i segmenti trascritti e consente il tocco su ogni singola parola conservando la lingua di origine timbrata sul segmento.
 */
@Composable
fun TranscriptContainer(
    modifier: Modifier = Modifier,
    accumulatedText: String,
    partialText: String,
    segments: List<TranscriptSegment> = emptyList(),
    fallbackLanguageCode: String = "es",
    scrollState: androidx.compose.foundation.ScrollState,
    onClearClick: () -> Unit,
    onWordClick: (word: String, contextSentence: String, languageCode: String) -> Unit = { _, _, _ -> },
) {
    val isHasContent = segments.isNotEmpty() || accumulatedText.isNotEmpty() || partialText.isNotEmpty()

    Card(
        modifier = modifier
            .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
            .shadow(8.dp, RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = CardElevated),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lecture Transcript (Tap any word for lookup)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = TextSecondary,
                    ),
                )

                IconButton(
                    onClick = onClearClick,
                    enabled = isHasContent,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Clear Transcript",
                        tint = if (isHasContent) NeonPink else TextMuted.copy(alpha = 0.4f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
            ) {
                if (!isHasContent) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = null,
                            tint = TextMuted.copy(alpha = 0.4f),
                            modifier = Modifier.size(48.dp),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Real-time lecture transcription will appear here as soon as you start recording...",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (segments.isNotEmpty()) {
                            // Renderizza ciascun segmento conservando il codice lingua timbrato al momento dell'acquisizione
                            segments.forEach { segment ->
                                val paragraphAnnotatedString = buildAnnotatedString {
                                    val words = segment.text.split(Regex("\\s+"))
                                    words.forEachIndexed { wIndex, word ->
                                        if (word.isNotBlank()) {
                                            pushStringAnnotation(tag = "WORD_TAG", annotation = word)
                                            withStyle(
                                                style = SpanStyle(
                                                    color = TextPrimary,
                                                    fontSize = 17.sp,
                                                ),
                                            ) {
                                                append(word)
                                            }
                                            pop()
                                            if (wIndex < words.size - 1) {
                                                append(" ")
                                            }
                                        }
                                    }
                                }

                                ClickableText(
                                    text = paragraphAnnotatedString,
                                    style = TextStyle(
                                        color = TextPrimary,
                                        fontSize = 17.sp,
                                        lineHeight = 28.sp,
                                    ),
                                    onClick = { offset ->
                                        paragraphAnnotatedString.getStringAnnotations(tag = "WORD_TAG", start = offset, end = offset)
                                            .firstOrNull()?.let { annotation ->
                                                val cleanedWord = annotation.item.trim { it.isLetterOrDigit().not() }
                                                if (cleanedWord.isNotEmpty()) {
                                                    val contextSentence = extractSurroundingSentence(segment.text, cleanedWord)
                                                    onWordClick(cleanedWord, contextSentence, segment.languageCode)
                                                }
                                            }
                                    },
                                )
                            }
                        } else if (accumulatedText.isNotEmpty()) {
                            // Modalità fallback per testo accumulato senza segmenti
                            val paragraphs = accumulatedText.split(Regex("\n+"))
                            val annotatedString = buildAnnotatedString {
                                paragraphs.forEachIndexed { pIndex, paragraph ->
                                    val words = paragraph.split(Regex("\\s+"))
                                    words.forEachIndexed { wIndex, word ->
                                        if (word.isNotBlank()) {
                                            pushStringAnnotation(tag = "WORD_TAG", annotation = word)
                                            withStyle(
                                                style = SpanStyle(
                                                    color = TextPrimary,
                                                    fontSize = 17.sp,
                                                ),
                                            ) {
                                                append(word)
                                            }
                                            pop()
                                            if (wIndex < words.size - 1) {
                                                append(" ")
                                            }
                                        }
                                    }
                                    if (pIndex < paragraphs.size - 1) {
                                        append("\n\n")
                                    }
                                }
                            }

                            ClickableText(
                                text = annotatedString,
                                style = TextStyle(
                                    color = TextPrimary,
                                    fontSize = 17.sp,
                                    lineHeight = 28.sp,
                                ),
                                onClick = { offset ->
                                    annotatedString.getStringAnnotations(tag = "WORD_TAG", start = offset, end = offset)
                                        .firstOrNull()?.let { annotation ->
                                            val cleanedWord = annotation.item.trim { it.isLetterOrDigit().not() }
                                            if (cleanedWord.isNotEmpty()) {
                                                val contextSentence = extractSurroundingSentence(accumulatedText, cleanedWord)
                                                onWordClick(cleanedWord, contextSentence, fallbackLanguageCode)
                                            }
                                        }
                                },
                            )
                        }

                        if (partialText.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = partialText,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        color = GlowCyan,
                                        fontStyle = FontStyle.Italic,
                                        lineHeight = 28.sp,
                                        fontSize = 17.sp,
                                    ),
                                )
                                Text(
                                    text = "▌",
                                    color = NeonViolet,
                                    fontSize = 16.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun extractSurroundingSentence(text: String, targetWord: String): String {
    val sentences = text.split(Regex("(?<=[.!?])\\s+"))
    return sentences.firstOrNull { it.contains(targetWord, ignoreCase = true) } ?: text
}

@Composable
fun RecordingControlBar(
    isListening: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
) {
    Button(
        onClick = {
            if (isListening) onStopRecording() else onStartRecording()
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .shadow(16.dp, RoundedCornerShape(16.dp), spotColor = if (isListening) NeonPink else NeonViolet),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isListening) NeonPink else NeonViolet,
            contentColor = TextPrimary,
        ),
    ) {
        Icon(
            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (isListening) "Stop Recording" else "Start Recording",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            ),
        )
    }
}

@Composable
fun ErrorBanner(
    errorMessage: String,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .border(1.dp, NeonPink, RoundedCornerShape(12.dp)),
            color = CardElevated,
            shape = RoundedCornerShape(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = errorMessage,
                    color = NeonPink,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss error",
                        tint = NeonPink,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun ClearConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Clear Transcript?",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Text(
                text = "This action will remove the entire transcribed text for this session.",
                color = TextSecondary,
            )
        },
        containerColor = SlateVioletSurface,
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = "Clear All", color = NeonPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel", color = TextSecondary)
            }
        },
    )
}
