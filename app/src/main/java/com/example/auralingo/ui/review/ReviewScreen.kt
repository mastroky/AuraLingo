package com.example.auralingo.ui.review

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auralingo.R
import com.example.auralingo.data.local.VocabularyWord
import com.example.auralingo.ui.components.VocabularyFilterBar
import com.example.auralingo.ui.theme.CardBorder
import com.example.auralingo.ui.theme.CardElevated
import com.example.auralingo.ui.theme.GlowCyan
import com.example.auralingo.ui.theme.NeonPink
import com.example.auralingo.ui.theme.NeonViolet
import com.example.auralingo.ui.theme.ObsidianDark
import com.example.auralingo.ui.theme.SlateVioletSurface
import com.example.auralingo.ui.theme.TextMuted
import com.example.auralingo.ui.theme.TextPrimary
import com.example.auralingo.ui.theme.TextSecondary

/**
 * Tab 3: Interactive Flashcards & Active Recall Training backed by Room Database with 3D Flip animation, unified filter container, and reverse direction support.
 */
@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var isFilterExpanded by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val allLanguagesStr = stringResource(R.string.all_languages)
    val allTypesStr = stringResource(R.string.all_types)
    val wordFirstStr = stringResource(R.string.word_first_mode)
    val translationFirstStr = stringResource(R.string.translation_first_mode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Header & Unified Collapsible Filter Panel
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.active_recall_review),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    ),
                )
                Text(
                    text = stringResource(R.string.flashcard_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Unified Filter Surface Panel
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .border(1.dp, CardBorder, RoundedCornerShape(16.dp)),
                    color = SlateVioletSurface,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Header bar (clickable to expand/collapse)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isFilterExpanded = !isFilterExpanded }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.session_filters),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                    ),
                                    color = NeonViolet,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = buildFilterSummary(uiState.selectedLanguage, uiState.selectedPartOfSpeech, uiState.isReversed, allLanguagesStr, allTypesStr, wordFirstStr, translationFirstStr),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                // Live Available Deck Badge
                                Surface(
                                    color = GlowCyan.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(8.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, GlowCyan.copy(alpha = 0.4f)),
                                ) {
                                    Text(
                                        text = stringResource(R.string.cards_count, uiState.availableDeckCount),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                        ),
                                        color = GlowCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }

                                IconButton(
                                    onClick = { isFilterExpanded = !isFilterExpanded },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FilterList,
                                        contentDescription = "Toggle Filters",
                                        tint = NeonViolet,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        // Expanded Filter Controls Panel inside same Surface
                        AnimatedVisibility(
                            visible = isFilterExpanded,
                            enter = expandVertically(),
                            exit = shrinkVertically(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .padding(bottom = 16.dp),
                            ) {
                                HorizontalDivider(color = CardBorder, thickness = 1.dp)
                                Spacer(modifier = Modifier.height(12.dp))

                                VocabularyFilterBar(
                                    selectedLanguage = uiState.selectedLanguage,
                                    selectedPartOfSpeech = uiState.selectedPartOfSpeech,
                                    onLanguageSelected = { viewModel.onLanguageFilterSelected(it) },
                                    onPartOfSpeechSelected = { viewModel.onPartOfSpeechFilterSelected(it) },
                                    onClearFilters = { viewModel.clearFilters() },
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.translation_first_mode),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = TextSecondary,
                                    )

                                    Switch(
                                        checked = uiState.isReversed,
                                        onCheckedChange = { viewModel.toggleReverseDirection(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = TextPrimary,
                                            checkedTrackColor = NeonViolet,
                                            uncheckedThumbColor = TextMuted,
                                            uncheckedTrackColor = CardElevated,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (uiState.sessionQueue.isNotEmpty() && !uiState.isSessionComplete) {
                    LinearProgressIndicator(
                        progress = { uiState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = NeonViolet,
                        trackColor = CardBorder,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.card_progress, uiState.currentIndex + 1, uiState.totalCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = stringResource(R.string.review_stats_summary, uiState.knownCount, uiState.toReviewCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = GlowCyan,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = NeonViolet)
                }
            } else if (uiState.sessionQueue.isEmpty()) {
                // Empty state handling when filter matches 0 words
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.empty_review_deck),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center,
                        )

                        if (uiState.selectedLanguage != null || uiState.selectedPartOfSpeech != null) {
                            Button(
                                onClick = { viewModel.clearFilters() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonViolet,
                                    contentColor = TextPrimary,
                                ),
                            ) {
                                Text(stringResource(R.string.filter_clear_all), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (uiState.isSessionComplete) {
                // Session Completed Summary Screen
                SessionCompletedCard(
                    knownCount = uiState.knownCount,
                    reviewCount = uiState.toReviewCount,
                    totalPracticed = uiState.knownCount + uiState.toReviewCount,
                    onRestart = { viewModel.restartSession() },
                )
            } else {
                uiState.currentCard?.let { word ->
                    Interactive3DFlashcard(
                        word = word,
                        isFlipped = uiState.isFlipped,
                        isReversed = uiState.isReversed,
                        onCardClick = { viewModel.toggleCardFlip() },
                    )
                }
            }

            // Action Feedback Buttons ("Review Again" / "Got It!")
            if (uiState.sessionQueue.isNotEmpty() && !uiState.isSessionComplete) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Button(
                        onClick = { viewModel.markCardForReview() },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SlateVioletSurface,
                            contentColor = NeonPink,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = NeonPink,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.review_again_button), fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { viewModel.markCardAsKnown() },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonViolet,
                            contentColor = TextPrimary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.got_it_button), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * 3D Interactive Flashcard with horizontal rotation animation, crisp perspective formatting, and optional reverse direction support.
 */
@Composable
fun Interactive3DFlashcard(
    word: VocabularyWord,
    isFlipped: Boolean,
    isReversed: Boolean = false,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(400),
        label = "cardFlipAnimation",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp, max = 320.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .clickable { onCardClick() }
            .border(1.dp, NeonViolet, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(CardElevated),
        contentAlignment = Alignment.Center,
    ) {
        if (rotation <= 90f) {
            // Front Face: Shows original word (normal) or translation (reversed)
            val rawMainText = if (!isReversed) word.originalWord else word.translatedWord
            val mainText = rawMainText
                .removePrefix("Translation: ")
                .removePrefix("translation: ")
                .removePrefix("(Translation: ")
                .removePrefix("(translation: ")
                .removeSuffix(")")
                .trim()

            val headerTag = if (!isReversed) {
                "${word.languageCode.uppercase()} • ${word.partOfSpeech.capitalize()}"
            } else {
                "TRANSLATION (${word.languageCode.uppercase()})"
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = SlateVioletSurface,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = headerTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonViolet,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.tap_to_flip),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = mainText,
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 36.sp,
                    ),
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.category_label, word.categoryTag),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        } else {
            // Back Face: Shows translation (normal) or original word (reversed) + context sentence (Un-mirrored text)
            val backHeader = stringResource(R.string.translation_face_header)
            val rawBackMainText = if (!isReversed) word.translatedWord else word.originalWord
            val backMainText = rawBackMainText
                .removePrefix("Translation: ")
                .removePrefix("translation: ")
                .removePrefix("(Translation: ")
                .removePrefix("(translation: ")
                .removeSuffix(")")
                .trim()

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .graphicsLayer { rotationY = 180f },
            ) {
                Text(
                    text = backHeader,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = NeonViolet,
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = backMainText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                        ),
                        textAlign = TextAlign.Center,
                    )

                    if (word.contextSentence.isNotBlank()) {
                        Text(
                            text = "\"${word.contextSentence}\"",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary,
                                fontStyle = FontStyle.Italic,
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.tap_to_flip_back),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }
    }
}

/**
 * Summary Card displayed when the flashcard training session is completed (no emojis).
 */
@Composable
fun SessionCompletedCard(
    knownCount: Int,
    reviewCount: Int,
    totalPracticed: Int,
    onRestart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp)
            .border(1.dp, GlowCyan, RoundedCornerShape(24.dp)),
        colors = CardDefaults.cardColors(containerColor = CardElevated),
        shape = RoundedCornerShape(24.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(GlowCyan.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = GlowCyan,
                    modifier = Modifier.size(36.dp),
                )
            }

            Text(
                text = stringResource(R.string.session_completed_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                ),
            )

            Text(
                text = stringResource(R.string.session_completed_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            HorizontalDivider(color = CardBorder, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "$knownCount", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = GlowCyan))
                    Text(text = stringResource(R.string.mastered_count), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "$reviewCount", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = NeonPink))
                    Text(text = stringResource(R.string.requeued_count), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "$totalPracticed", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = NeonViolet))
                    Text(text = stringResource(R.string.total_reviews), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Button(
                onClick = onRestart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonViolet,
                    contentColor = TextPrimary,
                ),
            ) {
                Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.restart_session), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Builds a friendly summary string of active session filters.
 */
private fun buildFilterSummary(
    language: String?,
    partOfSpeech: String?,
    isReversed: Boolean,
    allLang: String,
    allTypes: String,
    wordFirst: String,
    transFirst: String,
): String {
    val langLabel = language?.uppercase() ?: allLang
    val posLabel = partOfSpeech?.capitalize() ?: allTypes
    val modeLabel = if (isReversed) transFirst else wordFirst
    return "$langLabel • $posLabel • $modeLabel"
}

/**
 * Extension helper to capitalize strings cleanly.
 */
private fun String.capitalize(): String = replaceFirstChar {
    if (it.isLowerCase()) it.titlecase() else it.toString()
}
