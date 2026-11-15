package com.astroveda.app.ui.language

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings

/**
 * A compact toolbar action that shows the current language and opens
 * [LanguageSheet] when tapped.
 *
 * Designed to sit inside a `TopAppBar` actions slot or any `Row`-based toolbar:
 *
 * ```kotlin
 * TopAppBar(
 *     title = { Text("AstroVeda") },
 *     actions = {
 *         LanguageSwitchButton()
 *     }
 * )
 * ```
 *
 * State (sheet visibility) is managed internally so the caller has no extra
 * wiring to do. The selected language is read from and written to
 * [AstroSettings.language] which is Compose-observable, so the label updates
 * immediately after the user picks a new language from the sheet.
 *
 * @param tint Icon and label tint; defaults to [LocalContentColor] so the button
 *   inherits whatever colour the surrounding toolbar uses automatically.
 */
@Composable
fun LanguageSwitchButton(tint: Color = LocalContentColor.current) {
    // Sheet visibility is purely local UI state — no hoisting needed because
    // this component is designed to be self-contained inside a toolbar.
    var showSheet by remember { mutableStateOf(false) }

    // Read the current language from AstroSettings. Because languageState is
    // backed by mutableStateOf, any change (including one made inside the sheet)
    // will trigger recomposition and update nativeLabel automatically.
    val currentLanguage = AstroSettings.language
    val description = LanguageText.current().switchDescription.replace("{language}", currentLanguage.nativeLabel)

    TextButton(
        onClick = { showSheet = true },
        modifier = Modifier.semantics {
            // Provide a descriptive label for TalkBack; the visual icon alone
            // is insufficient for screen-reader users.
            contentDescription = description
        },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null, // described by the parent's semantics
                tint = tint,
            )
            // Native label beside the icon so the active language is glanceable
            // without opening the sheet. FontFamily.Default ensures every Indian
            // script renders correctly regardless of the app's brand typeface.
            Text(
                text = currentLanguage.nativeLabel,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Default,
                color = tint,
                maxLines = 1,
            )
        }
    }

    if (showSheet) {
        LanguageSheet(onDismiss = { showSheet = false })
    }
}
