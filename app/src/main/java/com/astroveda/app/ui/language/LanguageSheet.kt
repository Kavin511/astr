package com.astroveda.app.ui.language

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings

/**
 * A Material3 [ModalBottomSheet] that lets the user pick an app language from
 * all [AstroSettings.Language] entries.
 *
 * Each row shows the language's native-script label (rendered with
 * [FontFamily.Default] so every Indian script displays correctly) alongside its
 * English name in a muted style. The currently active language is pre-selected.
 * Tapping a row immediately commits the choice to [AstroSettings.language] and
 * calls [onDismiss] so the caller can hide the sheet.
 *
 * Usage:
 * ```
 * var show by remember { mutableStateOf(false) }
 * if (show) {
 *     LanguageSheet(onDismiss = { show = false })
 * }
 * ```
 *
 * @param onDismiss Called after the user picks a language OR dismisses the sheet
 *   by swiping / tapping the scrim. The caller should set its `show` flag to
 *   `false` here so the sheet is removed from the composition.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            // Sheet title
            Text(
                text = LanguageText.current().chooseLanguage,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Selectable radio group — annotated so TalkBack announces
            // "n of 11 selected" and navigates correctly with D-pad.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
            ) {
                AstroSettings.Language.entries.forEach { lang ->
                    LanguageSheetRow(
                        language = lang,
                        selected = AstroSettings.language == lang,
                        onSelect = {
                            AstroSettings.language = lang
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageSheetRow(
    language: AstroSettings.Language,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // selectable sets the semantics role so TalkBack reads "radio button"
            // and handles the click; the child RadioButton gets onClick = null.
            .selectable(
                selected = selected,
                onClick = onSelect,
                role = Role.RadioButton,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected = selected,
            onClick = null, // handled by parent's selectable modifier
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
            ),
        )

        Column(modifier = Modifier.weight(1f)) {
            // Native label: FontFamily.Default is the system font, which carries
            // the correct glyph tables for Devanagari, Tamil, Malayalam, etc.
            // Brand fonts are Latin-only and would render as placeholder boxes.
            Text(
                text = language.nativeLabel,
                style = MaterialTheme.typography.bodyLarge,
                fontFamily = FontFamily.Default,
                color = if (selected) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Show English subtitle only when it differs from the native label
            // (i.e. every language except English itself).
            if (language.nativeLabel != language.label) {
                Text(
                    text = language.label,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Default,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
