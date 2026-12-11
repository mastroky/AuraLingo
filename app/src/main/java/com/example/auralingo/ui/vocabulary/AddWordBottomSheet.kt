package com.example.auralingo.ui.vocabulary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.auralingo.R
import com.example.auralingo.ui.components.LanguageDropdownSelector
import com.example.auralingo.ui.components.PartOfSpeechDropdownSelector
import com.example.auralingo.ui.theme.CardBorder
import com.example.auralingo.ui.theme.NeonViolet
import com.example.auralingo.ui.theme.SlateVioletSurface
import com.example.auralingo.ui.theme.TextMuted
import com.example.auralingo.ui.theme.TextPrimary
import com.example.auralingo.ui.theme.TextSecondary
import com.example.auralingo.ui.util.ContextExtractor

/**
 * Modal Bottom Sheet per l'aggiunta manuale di parole al vocabolario.
 * Configurato per aprirsi sempre completamente espanso senza lo stato intermedio PartiallyExpanded.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddWordBottomSheet(
    onDismiss: () -> Unit,
    onSave: (originalWord: String, translation: String, contextSentence: String, languageCode: String, partOfSpeech: String) -> Unit,
    nativeLanguageCode: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val cleanNative = ContextExtractor.normalizeLanguageCode(nativeLanguageCode)
    val defaultSourceLang = if (ContextExtractor.normalizeLanguageCode("es") != cleanNative) "es" else "en"

    var originalWord by remember { mutableStateOf("") }
    var translation by remember { mutableStateOf("") }
    var contextSentence by remember { mutableStateOf("") }
    var languageCode by remember { mutableStateOf(defaultSourceLang) }
    var partOfSpeech by remember { mutableStateOf("noun") }

    val isFormValid = originalWord.isNotBlank() && translation.isNotBlank()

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
            // Intestazione Titolo
            Text(
                text = stringResource(R.string.add_word_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                ),
            )

            // Campo Parola Originale
            OutlinedTextField(
                value = originalWord,
                onValueChange = { originalWord = it },
                label = { Text(stringResource(R.string.original_word_label), color = TextSecondary) },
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

            // Campo Traduzione
            OutlinedTextField(
                value = translation,
                onValueChange = { translation = it },
                label = { Text(stringResource(R.string.translated_word_label), color = TextSecondary) },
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

            // Campo Frase di Contesto
            OutlinedTextField(
                value = contextSentence,
                onValueChange = { contextSentence = it },
                label = { Text(stringResource(R.string.context_sentence_label), color = TextSecondary) },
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
                maxLines = 2,
            )

            // Selettori Dropdown per Lingua e Categoria Grammaticale
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LanguageDropdownSelector(
                    selectedLanguageCode = languageCode,
                    onLanguageSelected = { languageCode = it },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.native_language_label),
                    excludedLanguageCode = nativeLanguageCode,
                )

                PartOfSpeechDropdownSelector(
                    selectedKey = partOfSpeech,
                    onSelected = { partOfSpeech = it },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.category_pos_label),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Pulsante Salva Parola
            Button(
                onClick = {
                    if (isFormValid) {
                        onSave(originalWord, translation, contextSentence, languageCode, partOfSpeech)
                    }
                },
                enabled = isFormValid,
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
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = TextPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.save),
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
