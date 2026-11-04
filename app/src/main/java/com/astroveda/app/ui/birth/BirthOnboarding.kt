package com.astroveda.app.ui.birth

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * First-run birth-details prompt shown wherever a chart is required but none
 * exists yet (Readings, Today). A friendly hero, the shared [BirthEntry] form
 * and a primary CTA; casting runs on a background dispatcher and saves through
 * [UserProfile.set], so [UserProfile.chart] turning non-null recomposes the host.
 */
@Composable
fun BirthOnboarding(modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val birthState = rememberBirthEntryState()
    var isCasting by remember { mutableStateOf(false) }
    var castFailed by remember { mutableStateOf(false) }
    val t = BirthText.current()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(20.dp)) {
        // Hero prompt above the form.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = t.onboardingTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = t.onboardingBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }

        // Inline birth-entry form (reuses the shared component).
        BirthEntry(state = birthState, title = t.yourBirthDetails)

        // Error surface — shown only when the last cast attempt failed.
        if (castFailed) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = t.castFailed,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        val birth = birthState.toBirthInput()
        Button(
            onClick = {
                val b = birth ?: return@Button
                isCasting = true
                castFailed = false
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.Default) {
                            val config = AstroSettings.chartConfig()
                            val chart = Astro.engine(config).computeChart(b)
                            UserProfile.set(b, chart, config, birthState.city?.label)
                        }
                    }
                    isCasting = false
                    result
                        .onSuccess { Analytics.log(Analytics.Event.ONBOARDING_COMPLETE) }
                        .onFailure {
                            Log.w("BirthOnboarding", "cast failed", it)
                            castFailed = true
                        }
                    // On success UserProfile.chart becomes non-null via mutableStateOf,
                    // which triggers recomposition and renders the host's chart content.
                }
            },
            enabled = birth != null && !isCasting,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
        ) {
            Text(
                if (isCasting) t.settingUp else t.getReadings,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
