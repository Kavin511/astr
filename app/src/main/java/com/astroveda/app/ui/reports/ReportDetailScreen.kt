package com.astroveda.app.ui.reports

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.data.ReadingClient
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.UserProfile
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// ViewModel state
// ---------------------------------------------------------------------------

/** UI state for a single reading topic fetch. */
sealed class ReadingState {
    object Loading : ReadingState()
    data class Ready(val text: String) : ReadingState()
    data class Error(val message: String) : ReadingState()
}

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

/**
 * Fetches and caches the AI reading for a single [ReadingTopic].
 *
 * The result is cached inside the ViewModel lifetime so that navigating back
 * and returning to the same detail screen does not trigger a second network
 * call.  The ViewModel is keyed by [topic.id] via [ReportDetailViewModelFactory]
 * so each topic gets its own instance.
 */
class ReportDetailViewModel(private val topic: ReadingTopic) : ViewModel() {

    var state by mutableStateOf<ReadingState>(ReadingState.Loading)
        private set

    private val client = ReadingClient()

    /**
     * Triggers the reading fetch exactly once.  Subsequent calls are no-ops
     * because [state] will already be [ReadingState.Ready] or
     * [ReadingState.Error].
     */
    fun fetchIfNeeded() {
        if (state !is ReadingState.Loading) return
        val chart = UserProfile.chart ?: run {
            state = ReadingState.Error("Birth details are required to generate this reading.")
            return
        }
        viewModelScope.launch {
            val result = runCatching { client.generate(topic, chart) }
            state = result.fold(
                onSuccess = { ReadingState.Ready(it) },
                onFailure = {
                    Log.e("ReportDetail", "generate() threw for ${topic.id}", it)
                    ReadingState.Error(it.message ?: "Something went wrong. Please try again.")
                },
            )
        }
    }

    fun retry() {
        state = ReadingState.Loading
        fetchIfNeeded()
    }
}

/** Factory that keys ViewModel instances by topic so each reading is cached independently. */
class ReportDetailViewModelFactory(private val topic: ReadingTopic) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ReportDetailViewModel(topic) as T
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

/**
 * Full-page reading for a single [ReadingTopic].
 *
 * Back navigation: callers supply [onBack]; the composable renders a
 * "← Back" [TextButton] at the top, matching the pattern used in
 * [SettingsScreen].
 *
 * Guard: if [UserProfile.chart] is null when the composable enters
 * composition the ViewModel surfaces a message asking the user to add birth
 * details rather than crashing.
 */
@Composable
fun ReportDetailScreen(
    topic: ReadingTopic,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: ReportDetailViewModel = viewModel(
        key = topic.id,
        factory = ReportDetailViewModelFactory(topic),
    )

    // Trigger the fetch the first time this composable enters composition.
    LaunchedEffect(topic.id) { viewModel.fetchIfNeeded() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        TextButton(onClick = onBack) {
            Text("← Back", style = MaterialTheme.typography.labelLarge)
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = topic.title,
                style = MaterialTheme.typography.headlineMedium,
            )
            Text(
                text = topic.blurb,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ReadingContent(state = viewModel.state, onRetry = { viewModel.retry() })

        ReadingDisclaimer()
    }
}

// ---------------------------------------------------------------------------
// Content composables
// ---------------------------------------------------------------------------

@Composable
private fun ReadingContent(state: ReadingState, onRetry: () -> Unit) {
    when (state) {
        is ReadingState.Loading -> ReadingLoadingCard()
        is ReadingState.Ready   -> ReadingTextCard(text = state.text)
        is ReadingState.Error   -> ReadingErrorCard(message = state.message, onRetry = onRetry)
    }
}

@Composable
private fun ReadingLoadingCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 48.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(36.dp),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                strokeWidth = 3.dp,
            )
        }
    }
}

@Composable
private fun ReadingTextCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                lineHeight = 28.sp,
                // System font so readings render in any Indian script (brand
                // fonts are Latin-only).
                fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
            ),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(20.dp),
        )
    }
}

@Composable
private fun ReadingErrorCard(message: String, onRetry: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            )
        }
        TextButton(onClick = onRetry) {
            Text("Try again", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ---------------------------------------------------------------------------
// Disclaimer
// ---------------------------------------------------------------------------

@Composable
private fun ReadingDisclaimer() {
    Text(
        text = "For reflective guidance only — not certainties.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}
