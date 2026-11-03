package com.astroveda.app.ui.reveal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.astroveda.app.ui.strings

/** The one-time cosmic-profile reveal overlay. Placeholder until the reveal screen lands. */
@Composable
fun RevealScreen(onDone: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Button(onClick = onDone) { Text(strings().ok) }
    }
}
