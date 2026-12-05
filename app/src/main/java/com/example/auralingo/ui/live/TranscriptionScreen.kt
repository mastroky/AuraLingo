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
import androidx.compose.foundation.Image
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auralingo.R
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
    liveSessionViewModel: LiveSessionViewModel = viewModel(),
    onWordClick: (word: String, fullText: String, languageCode: String, wordIndexHint: Int) -> Unit = { _, _, _, _ -> },
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedLangTag by liveSessionViewModel.selectedLanguage.collectAsStateWithLifecycle()
    val availableLangs by liveSessionViewModel.availableTranscriptionLanguages.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    // Interrompe il microfono quando l'app va in background o cambia scheda
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.stopListening()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopListening()
        }
    }

    val selectedLanguage = availableLangs.find { it.tag.equals(selectedLangTag, ignoreCase = true) }
        ?: SupportedLanguages.find { it.tag.equals(selectedLangTag, ignoreCase = true) }
        ?: availableLangs.firstOrNull()
        ?: SupportedLanguages.first()

    // Sincronizza la lingua del motore di trascrizione
    LaunchedEffect(selectedLangTag) {
        viewModel.setLanguage(selectedLangTag)
    }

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
                availableLanguages = availableLangs,
                onLanguageSelected = { lang ->
                    liveSessionViewModel.onLanguageSelected(lang.tag)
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
            onWordClick = { word, fullText, langCode, wordIndexHint ->
                onWordClick(word, fullText, langCode, wordIndexHint)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSelectorBar(
    selectedLanguage: LanguageOption,
    availableLanguages: List<LanguageOption> = SupportedLanguages,
    onLanguageSelected: (LanguageOption) -> Unit,
    isListening: Boolean,
) {
    var expanded by remember { mutableStateOf(false) }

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
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateVioletSurface)
                    .border(1.dp, NeonViolet, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.aura_icon_trasparente),
                    contentDescription = stringResource(R.string.logo_content_desc),
                    modifier = Modifier.size(38.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        letterSpacing = 0.5.sp,
                    ),
                )
                Text(
                    text = stringResource(R.string.neural_lecture_engine),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        if (!isListening) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.width(170.dp),
            ) {
                OutlinedTextField(
                    value = "${selectedLanguage.flag} ${selectedLanguage.name}",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Language", color = TextSecondary, fontSize = 11.sp) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonViolet,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = SlateVioletSurface,
                        unfocusedContainerColor = SlateVioletSurface,
                    ),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    modifier = Modifier
                        .background(SlateVioletSurface)
                        .border(1.dp, CardBorder, RoundedCornerShape(8.dp)),
                ) {
                    availableLanguages.forEach { language ->
                        val isSelected = language.tag.equals(selectedLanguage.tag, ignoreCase = true)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${language.flag}  ${language.name}",
                                    color = if (isSelected) NeonViolet else TextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = {
                                onLanguageSelected(language)
                                expanded = false
                            },
                        )
                    }
                }
            }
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
                        text = if (isListening) stringResource(R.string.neural_stream_active) else stringResource(R.string.ready_to_listen),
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
                        stringResource(R.string.transcribing_live, selectedLanguage.name, selectedLanguage.tag)
                    } else {
                        stringResource(R.string.select_language_and_start)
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
 */
@Composable
fun TranscriptContainer(
    modifier: Modifier = Modifier,
    accumulatedText: String,
    partialText: String,
    segments: List<TranscriptSegment>,
    fallbackLanguageCode: String,
    scrollState: androidx.compose.foundation.ScrollState,
    onClearClick: () -> Unit,
    onWordClick: (word: String, fullText: String, languageCode: String, wordIndexHint: Int) -> Unit,
) {
    val fullCombinedText = remember(accumulatedText, partialText, segments) {
        val accumulated = if (segments.isNotEmpty()) {
            segments.joinToString("\n\n") { it.text }
        } else {
            accumulatedText
        }
        when {
            accumulated.isEmpty() -> partialText
            partialText.isEmpty() -> accumulated
            else -> "$accumulated\n\n$partialText"
        }.trim()
    }

    Card(
        modifier = modifier
            .border(width = 1.dp, color = CardBorder, shape = RoundedCornerShape(16.dp)),
        colors = CardDefaults.cardColors(containerColor = SlateVioletSurface),
        shape = RoundedCornerShape(16.dp),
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
                    text = "LIVE TRANSCRIPT",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    ),
                    color = NeonViolet,
                )

                if (fullCombinedText.isNotBlank()) {
                    IconButton(
                        onClick = onClearClick,
                        modifier = Modifier.size(28.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Clear Transcript",
                            tint = TextMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .verticalScroll(scrollState),
            ) {
                if (fullCombinedText.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.tap_to_begin_recording),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontStyle = FontStyle.Italic,
                                color = TextMuted,
                            ),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                } else {
                    // Aggiunge il testo parziale live come segmento finale a trailing
                    val activeSegments = if (segments.isNotEmpty()) {
                        if (partialText.isNotBlank()) {
                            segments + TranscriptSegment(text = partialText, languageCode = fallbackLanguageCode)
                        } else {
                            segments
                        }
                    } else {
                        listOf(TranscriptSegment(text = fullCombinedText, languageCode = fallbackLanguageCode))
                    }

                    val annotatedString = buildAnnotatedString {
                        activeSegments.forEachIndexed { segIndex, seg ->
                            val segLang = seg.languageCode.ifBlank { fallbackLanguageCode }
                            val words = seg.text.split(Regex("\\s+"))
                            words.forEachIndexed { wordIndex, word ->
                                val cleanWord = word.trim()
                                if (cleanWord.isNotEmpty()) {
                                    pushStringAnnotation(tag = "WORD_TAG", annotation = "$segIndex:$wordIndex:$segLang:$cleanWord")
                                    withStyle(
                                        style = SpanStyle(
                                            color = TextPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Normal,
                                        ),
                                    ) {
                                        append(cleanWord)
                                    }
                                    pop()
                                    append(" ")
                                }
                            }
                            if (segIndex < activeSegments.size - 1) {
                                append("\n\n")
                            }
                        }
                    }

                    // Passa il testo dello specifico segmento toccato (clickedSegment.text) invece dell'intero fullCombinedText
                    ClickableText(
                        text = annotatedString,
                        style = TextStyle(
                            color = TextPrimary,
                            fontSize = 16.sp,
                            lineHeight = 26.sp,
                        ),
                        onClick = { offset ->
                            annotatedString.getStringAnnotations(tag = "WORD_TAG", start = offset, end = offset)
                                .firstOrNull()?.let { annotation ->
                                    val parts = annotation.item.split(":", limit = 4)
                                    val segIndex = parts.getOrNull(0)?.toIntOrNull() ?: 0
                                    val indexHint = parts.getOrNull(1)?.toIntOrNull() ?: 0
                                    val segLang = parts.getOrNull(2) ?: fallbackLanguageCode
                                    val rawWord = parts.getOrNull(3) ?: ""

                                    val clickedSegment = activeSegments.getOrNull(segIndex)
                                    val segmentText = clickedSegment?.text ?: fullCombinedText
                                    val actualLang = clickedSegment?.languageCode ?: segLang

                                    onWordClick(rawWord, segmentText, actualLang, indexHint)
                                }
                        },
                    )
                }
            }
        }
    }
}

/**
 * Banner di errore.
 */
@Composable
fun ErrorBanner(
    errorMessage: String,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .shadow(8.dp, RoundedCornerShape(12.dp))
            .border(1.dp, NeonPink, RoundedCornerShape(12.dp)),
        color = CardElevated,
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                ),
                modifier = Modifier.weight(1f),
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss Error",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Barra di controllo della registrazione (Avvia / Interrompi).
 */
@Composable
fun RecordingControlBar(
    isListening: Boolean,
    onLanguageSelected: (LanguageOption) -> Unit = {},
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isListening) {
            Button(
                onClick = onStartRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = stringResource(R.string.start_recording),
                    tint = TextPrimary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.start_recording),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    ),
                )
            }
        } else {
            Button(
                onClick = onStopRecording,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonPink),
            ) {
                Icon(
                    imageVector = Icons.Default.Stop,
                    contentDescription = stringResource(R.string.stop_recording),
                    tint = TextPrimary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.stop_recording),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    ),
                )
            }
        }
    }
}

/**
 * Dialog di conferma per la pulizia del testo trascritto.
 */
@Composable
fun ClearConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.clear_transcript_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                ),
            )
        },
        text = {
            Text(
                text = stringResource(R.string.clear_transcript_message),
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = TextSecondary,
                ),
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.delete), color = NeonPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel), color = TextMuted)
            }
        },
        containerColor = SlateVioletSurface,
        shape = RoundedCornerShape(20.dp),
    )
}
