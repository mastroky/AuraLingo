package com.example.auralingo.ui.vocabulary

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auralingo.R
import com.example.auralingo.ui.components.VocabularyFilterBar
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
 * Tab 2: Vocabolario personale e dizionario interattivo con supporto per filtri, modifica ed eliminazione delle parole.
 */
@Composable
fun VocabularyScreen(
    viewModel: VocabularyViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<Int?>(null) }
    var showAddWordSheet by remember { mutableStateOf(false) }

    // Osserva i messaggi di conferma e mostra la Snackbar M3 con Undo
    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { messageKey ->
            val displayMessage = when (messageKey) {
                "msg_word_deleted" -> context.getString(R.string.msg_word_deleted)
                "msg_word_restored" -> context.getString(R.string.msg_word_restored)
                else -> messageKey
            }
            val result = snackbarHostState.showSnackbar(
                message = displayMessage,
                actionLabel = if (messageKey == "msg_word_deleted") context.getString(R.string.action_undo) else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && messageKey == "msg_word_deleted") {
                viewModel.undoDelete()
            }
            viewModel.clearSuccessMessage()
        }
    }

    // Filtra localmente le parole salvate anche per la query di ricerca
    val filteredWords = uiState.savedWords.filter {
        it.originalWord.contains(searchQuery, ignoreCase = true) ||
                it.translatedWord.contains(searchQuery, ignoreCase = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianDark),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            // Intestazione
            Text(
                text = stringResource(R.string.vocabulary_bank),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                ),
            )
            Text(
                text = stringResource(R.string.saved_words_subtitle, uiState.savedWords.size),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Barra di Filtraggio per Lingua e Categoria Grammaticale
            VocabularyFilterBar(
                selectedLanguage = uiState.selectedLanguage,
                selectedPartOfSpeech = uiState.selectedPartOfSpeech,
                onLanguageSelected = { viewModel.onLanguageFilterSelected(it) },
                onPartOfSpeechSelected = { viewModel.onPartOfSpeechFilterSelected(it) },
                onClearFilters = { viewModel.clearFilters() },
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Barra di Ricerca
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.search_vocabulary_hint), color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SlateVioletSurface,
                    unfocusedContainerColor = SlateVioletSurface,
                    focusedBorderColor = NeonViolet,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                ),
                singleLine = true,
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filteredWords.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp),
                    ) {
                        Text(
                            text = if (searchQuery.isNotEmpty()) {
                                "No matching words found for '$searchQuery'."
                            } else if (uiState.selectedLanguage != null || uiState.selectedPartOfSpeech != null) {
                                "No vocabulary matches this filter combination."
                            } else {
                                stringResource(R.string.empty_vocabulary)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )

                        if (uiState.selectedLanguage != null || uiState.selectedPartOfSpeech != null || searchQuery.isNotEmpty()) {
                            Button(
                                onClick = {
                                    viewModel.clearFilters()
                                    searchQuery = ""
                                },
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
            } else {
                // Elenco delle Parole Salvate
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(filteredWords, key = { it.id }) { item ->
                        val isExpanded = expandedId == item.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (isExpanded) NeonViolet else CardBorder, RoundedCornerShape(16.dp))
                                .clickable { expandedId = if (isExpanded) null else item.id },
                            colors = CardDefaults.cardColors(containerColor = CardElevated),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.originalWord,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                fontSize = 18.sp,
                                            ),
                                        )
                                        val cleanTranslation = item.translatedWord
                                            .removePrefix("Translation: ")
                                            .removePrefix("translation: ")
                                            .removePrefix("(Translation: ")
                                            .removePrefix("(translation: ")
                                            .removeSuffix(")")
                                            .trim()

                                        Text(
                                            text = cleanTranslation,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = NeonViolet,
                                        )
                                    }

                                    // Badge categoria e pulsanti azione Modifica / Elimina
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Surface(
                                            color = SlateVioletSurface,
                                            shape = RoundedCornerShape(10.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, NeonViolet.copy(alpha = 0.6f)),
                                        ) {
                                            val parts = item.categoryTag.split("•")
                                            val langPart = parts.getOrNull(0)?.trim() ?: item.languageCode
                                            val posPart = parts.getOrNull(1)?.trim() ?: item.partOfSpeech
                                            val localizedPos = getLocalizedPosLabel(posPart)
                                            val displayTag = "$langPart • $localizedPos"

                                            Text(
                                                text = displayTag,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                ),
                                                color = GlowCyan,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.onStartEditingWord(item) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = stringResource(R.string.edit),
                                                tint = NeonViolet,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }

                                        IconButton(
                                            onClick = { viewModel.onStartDeletingWord(item) },
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = stringResource(R.string.delete),
                                                tint = NeonPink,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp),
                                    ) {
                                        HorizontalDivider(color = CardBorder, thickness = 1.dp)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = stringResource(R.string.context_sentence_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextMuted,
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "\"${item.contextSentence}\"",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = TextSecondary,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button Aggiungi Parola
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .size(60.dp)
                .shadow(12.dp, CircleShape, spotColor = NeonViolet)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(NeonViolet, NeonIndigo)))
                .clickable { showAddWordSheet = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.add_word_title),
                tint = TextPrimary,
                modifier = Modifier.size(28.dp),
            )
        }

        // Host Snackbar M3 per riscontro visivo
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp),
        )
    }

    // Modal Bottom Sheet per l'aggiunta manuale nel vocabolario
    if (showAddWordSheet) {
        AddWordBottomSheet(
            onDismiss = { showAddWordSheet = false },
            onSave = { orig, trans, ctx, lang, pos ->
                viewModel.saveManualWord(
                    originalWord = orig,
                    translatedWord = trans,
                    contextSentence = ctx,
                    languageCode = lang,
                    partOfSpeech = pos,
                    onSuccess = {
                        showAddWordSheet = false
                    },
                )
            },
        )
    }

    // Modal Bottom Sheet per la modifica della parola selezionata
    uiState.editingWord?.let { wordToEdit ->
        EditWordBottomSheet(
            wordToEdit = wordToEdit,
            onDismiss = { viewModel.onDismissEditDialog() },
            onSave = { updatedWord ->
                viewModel.updateWord(updatedWord)
            },
        )
    }

    // Dialogo di conferma eliminazione della parola
    uiState.deletingWord?.let { wordToDelete ->
        AlertDialog(
            onDismissRequest = { viewModel.onDismissDeleteDialog() },
            title = {
                Text(
                    text = stringResource(R.string.delete_word_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.delete_word_message, wordToDelete.originalWord),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            },
            containerColor = SlateVioletSurface,
            confirmButton = {
                TextButton(onClick = { viewModel.deleteWord(wordToDelete) }) {
                    Text(text = stringResource(R.string.delete), color = NeonPink, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.onDismissDeleteDialog() }) {
                    Text(text = stringResource(R.string.cancel), color = TextSecondary)
                }
            },
        )
    }
}

@Composable
fun getLocalizedPosLabel(pos: String): String {
    return when (pos.trim().lowercase()) {
        "noun" -> stringResource(R.string.pos_noun)
        "verb" -> stringResource(R.string.pos_verb)
        "adjective" -> stringResource(R.string.pos_adjective)
        "adverb" -> stringResource(R.string.pos_adverb)
        "phrase" -> stringResource(R.string.pos_phrase)
        else -> stringResource(R.string.pos_other)
    }
}
