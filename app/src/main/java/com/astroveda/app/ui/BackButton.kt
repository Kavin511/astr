package com.astroveda.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Standard back affordance used across full-screen sub-destinations.
 *
 * Uses a filled [Icons.AutoMirrored.Filled.ArrowBack] (clearly visible, RTL-aware)
 * tinted in the primary colour, with a localized "Back" label — replacing the
 * old low-contrast "← Back" text glyph. Height honours the 48dp touch target.
 */
@Composable
fun BackButton(
    onBack: () -> Unit,
    label: String? = null,
) {
    val s = strings()
    TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = s.back,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label ?: s.back,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}
