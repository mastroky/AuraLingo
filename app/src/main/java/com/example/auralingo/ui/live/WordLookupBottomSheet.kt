package com.example.auralingo.ui.live

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.auralingo.R
import com.example.auralingo.data.repository.TranslationState
import com.example.auralingo.ui.components.PartOfSpeechDropdownSelector
import com.example.auralingo.ui.theme.CardBorder
import com.example.auralingo.ui.theme.CardElevated
import com.example.auralingo.ui.theme.GlowCyan
import com.example.auralingo.ui.theme.NeonPink
import com.example.auralingo.ui.theme.NeonViolet
import com.example.auralingo.ui.theme.SlateVioletSurface
import com.example.auralingo.ui.theme.TextMuted
import com.example.auralingo.ui.theme.TextPrimary
import com.example.auralingo.ui.theme.TextSecondary

/**
 * Modal Bottom Sheet per la ricerca parola e traduzione contestuale della frase in tempo reale.
 * Configurato per aprirsi sempre completamente espanso senza lo stato intermedio PartiallyExpanded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordLookupBottomSheet(
    selectedWord: String,
    editableTranslation: String,
    contextSentence: String,
    contextTranslation: String = "",
    isContextTranslating: Boolean = false,
    partOfSpeech: String,
    sourceLanguageCode: String = "es",
    targetLanguageCode: String = "en",
    translationState: TranslationState,
    isSaving: Boolean,
    onTranslationChanged: (String) -> Unit,
    onPartOfSpeechChanged: (String) -> Unit,
    onDismiss: () -> Unit,
    onSaveToVocabulary: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SlateVioletSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Intestazione con etichetta e badge della coppia linguistica
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.selected_term),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = NeonViolet,
                )

                Surface(
                    color = SlateVioletSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, CardBorder),
                ) {
                    Text(
                        text = "${sourceLanguageCode.uppercase()} → ${targetLanguageCode.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = GlowCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            // Visualizzazione della parola selezionata
            Text(
                text = selectedWord,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                ),
            )

            // Indicatore di stato della traduzione ML Kit per la singola parola
            when (translationState) {
                is TranslationState.Loading -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonViolet, strokeWidth = 2.dp)
                        Text(text = stringResource(R.string.translating_on_device), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                is TranslationState.DownloadingModel -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = NeonViolet, strokeWidth = 2.dp)
                        Text(text = stringResource(R.string.downloading_language_pack), style = MaterialTheme.typography.bodySmall, color = NeonViolet)
                    }
                }
                is TranslationState.Error -> {
                    Text(
                        text = stringResource(R.string.translation_notice, translationState.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonPink,
                    )
                }
                is TranslationState.Success -> {
                    // Traduzione parola pronta
                }
            }

            // Campo di testo per la traduzione modificabile
            OutlinedTextField(
                value = editableTranslation,
                onValueChange = onTranslationChanged,
                label = { Text(stringResource(R.string.translation_label), color = TextSecondary) },
                modifier = Modifier.fillMaxWidth(),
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
            )

            // Selettore della categoria grammaticale
            PartOfSpeechDropdownSelector(
                selectedKey = partOfSpeech,
                onSelected = onPartOfSpeechChanged,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.category_pos_label),
            )

            // Etichetta e scheda del contesto di frase delimitato
            Text(
                text = stringResource(R.string.surrounding_context),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                ),
                color = TextSecondary,
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = CardElevated),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Frase originale delimitata
                    Text(
                        text = "\"$contextSentence\"",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextPrimary,
                            lineHeight = 22.sp,
                        ),
                    )

                    // Traduzione contestuale della frase
                    if (isContextTranslating) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = GlowCyan, strokeWidth = 1.8.dp)
                            Text(text = stringResource(R.string.translating_context), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    } else if (contextTranslation.isNotBlank()) {
                        HorizontalDivider(color = CardBorder, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
                        Text(text = stringResource(R.string.sentence_translation_label), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "\"$contextTranslation\"",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = GlowCyan,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 22.sp,
                            ),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Pulsante di salvataggio nel vocabolario
            Button(
                onClick = onSaveToVocabulary,
                enabled = !isSaving && editableTranslation.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonViolet,
                    disabledContainerColor = TextMuted.copy(alpha = 0.3f),
                ),
            ) {
                Icon(
                    imageVector = Icons.Default.BookmarkAdd,
                    contentDescription = null,
                    tint = TextPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isSaving) stringResource(R.string.saving_to_vocabulary) else stringResource(R.string.save_to_vocabulary),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
