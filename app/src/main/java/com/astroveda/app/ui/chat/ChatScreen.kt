package com.astroveda.app.ui.chat

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.astroveda.app.data.ChatEvent
import com.astroveda.app.data.ChatMessage
import com.astroveda.app.data.GeminiChatClient
import com.astroveda.app.data.Persona
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class UiMsg(val role: String, val text: String)

class ChatViewModel(private val persona: Persona) : ViewModel() {
    val messages = mutableStateListOf<UiMsg>()
    var streaming by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private val client = GeminiChatClient()

    // Handle to the in-flight stream so it can be cancelled if the wallet
    // runs dry mid-reply (see [cancelStream]).
    private var streamJob: Job? = null

    /**
     * Start a chat exchange. If [canSend] returns false (e.g. paywalled), the
     * request is silently dropped — the UI should already be showing a paywall.
     */
    fun send(text: String, canSend: () -> Boolean = { true }) {
        val trimmed = text.trim()
        if (streaming || trimmed.isEmpty()) return
        if (!canSend()) return
        error = null
        messages.add(UiMsg("user", trimmed))
        val assistantIndex = messages.size
        messages.add(UiMsg("assistant", ""))
        streaming = true

        val history = messages.subList(0, assistantIndex).map { ChatMessage(it.role, it.text) }
        val chartSummary = com.astroveda.app.data.UserProfile.chartSummary()
        streamJob = viewModelScope.launch {
            client.stream(persona, history, chartSummary).collect { ev ->
                when (ev) {
                    is ChatEvent.Delta ->
                        messages[assistantIndex] =
                            messages[assistantIndex].copy(text = messages[assistantIndex].text + ev.text)
                    is ChatEvent.Failed -> {
                        error = ev.message
                        streaming = false
                    }
                    ChatEvent.Done -> streaming = false
                }
            }
            streaming = false
            streamJob = null
        }
    }

    /**
     * Cancel the currently streaming reply, if any. Used when billing flips to
     * paywalled mid-stream so we do not deliver unpaid content.
     */
    fun cancelStream() {
        streamJob?.cancel()
        streamJob = null
        if (streaming) streaming = false
    }
}

@Composable
fun ChatScreen(
    persona: Persona,
    onBack: () -> Unit,
    onRecharge: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = viewModel { ChatViewModel(persona) },
) {
    val listState = rememberLazyListState()

    // Per-minute consultation metering: free minutes first, then debit the
    // wallet each paid minute; a paywall replaces the input when funds run out.
    val billing = remember(persona) { com.astroveda.app.billing.ChatBillingController(persona) }

    // Only meter while a chat exchange is actually active — i.e. a request is
    // in flight or the reply is streaming. When not streaming, this effect is
    // cancelled and neither free seconds nor wallet paise are consumed.
    LaunchedEffect(billing, viewModel.streaming) {
        if (!viewModel.streaming) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(1_000L)
            billing.onTick()
        }
    }

    // If the wallet runs dry mid-reply, cancel the in-flight stream so we do
    // not deliver unpaid content. The billing controller sets isPaywalled from
    // onTick() when a debit fails.
    LaunchedEffect(billing, viewModel.streaming) {
        if (!viewModel.streaming) return@LaunchedEffect
        snapshotFlow { billing.isPaywalled }
            .distinctUntilChanged()
            .collect { paywalled ->
                if (paywalled && viewModel.streaming) viewModel.cancelStream()
            }
    }

    // Auto-scroll to the latest message as new content arrives (message added
    // or streaming delta appended to the tail bubble).
    LaunchedEffect(viewModel.messages) {
        snapshotFlow {
            val last = viewModel.messages.lastOrNull()
            viewModel.messages.size to (last?.text?.length ?: 0)
        }
            .distinctUntilChanged()
            .collect {
                val lastIndex = viewModel.messages.lastIndex
                if (lastIndex >= 0) listState.animateScrollToItem(lastIndex)
            }
    }

    Column(modifier = modifier.fillMaxSize()) {
        ChatHeader(persona = persona, onBack = onBack)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (viewModel.messages.isEmpty()) {
                EmptyState(
                    persona = persona,
                    onQuickPrompt = { viewModel.send(it, canSend = { billing.canSend() }) },
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    itemsIndexed(viewModel.messages) { i, m ->
                        val streamingLast =
                            viewModel.streaming && i == viewModel.messages.lastIndex
                        MessageBubble(
                            m = m,
                            showTyping = streamingLast && m.text.isEmpty(),
                        )
                    }
                }
            }
        }

        viewModel.error?.let {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    "⚠︎ $it",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (billing.isPaywalled) {
            com.astroveda.app.ui.wallet.Paywall(persona = persona, onRecharge = onRecharge)
        } else {
            InputBar(
                enabled = !viewModel.streaming && billing.canSend(),
                streaming = viewModel.streaming,
                onSend = { viewModel.send(it, canSend = { billing.canSend() }) },
            )
        }
    }
}

// -- Header ---------------------------------------------------------------

@Composable
private fun ChatHeader(persona: Persona, onBack: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Back affordance — plain TextButton to avoid experimental
                // TopAppBar opt-in (matches PersonaDetailScreen).
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("← Back") }

                Spacer(Modifier.width(4.dp))
                PersonaAvatar(persona = persona, size = 40.dp)
                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        persona.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "First ${persona.freeMinutes} min free · ₹${persona.pricePerMin}/min",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun PersonaAvatar(persona: Persona, size: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(persona.accent)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            persona.name.first().toString(),
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun AiBadge() {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            "AI",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

// -- Empty state ----------------------------------------------------------

// Starter prompts shown on the empty chat state — a one-tap way to begin,
// which lifts first-message conversion (and thus the paid-chat funnel).
private val STARTER_PROMPTS = listOf(
    "What does my career hold this year?",
    "When is a good time for marriage?",
    "How will my finances be?",
    "What are my key strengths?",
)

@Composable
private fun EmptyState(persona: Persona, onQuickPrompt: (String) -> Unit) {
    val grounded = com.astroveda.app.data.UserProfile.chart != null
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PersonaAvatar(persona = persona, size = 72.dp)
        Spacer(Modifier.size(16.dp))
        Text(
            "Ask ${persona.name} about your career, relationships, timing, or your kundli.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.size(16.dp))
        Surface(
            color = if (grounded) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(999.dp),
        ) {
            Text(
                text = if (grounded) "✓ Grounded in the kundli you cast."
                else "Tip: cast your kundli (Kundli tab) first for guidance personalized to your chart.",
                style = MaterialTheme.typography.labelMedium,
                color = if (grounded) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        Spacer(Modifier.size(24.dp))
        Text(
            "Try asking",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(8.dp))
        STARTER_PROMPTS.forEach { prompt ->
            StarterPromptChip(prompt = prompt, onClick = { onQuickPrompt(prompt) })
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun StarterPromptChip(prompt: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(999.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = prompt,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

// -- Message bubble -------------------------------------------------------

@Composable
private fun MessageBubble(m: UiMsg, showTyping: Boolean) {
    val isUser = m.role == "user"
    // Asymmetric corner radii for a subtle "tail" on the anchored side.
    val bubbleShape = if (isUser)
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    else
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface,
            shape = bubbleShape,
            modifier = Modifier.fillMaxWidth(0.85f),
        ) {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (showTyping) {
                    TypingIndicator()
                } else {
                    Text(
                        text = m.text,
                        // System font so messages render in any Indian script.
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Default,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    // Three staggered dots pulsing between 0.3 and 1.0 alpha. Uses only
    // built-in Compose animation primitives — no external icon or Lottie dep.
    val transition = rememberInfiniteTransition(label = "typing")
    val period = 900
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.heightIn(min = 20.dp),
    ) {
        listOf(0, 150, 300).forEach { delayMs ->
            val alpha by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = period,
                        delayMillis = delayMs,
                        easing = LinearEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot-$delayMs",
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                    ),
            )
        }
    }
}

// -- Input bar ------------------------------------------------------------

@Composable
private fun InputBar(
    enabled: Boolean,
    streaming: Boolean,
    onSend: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // Insets are handled by the outer Scaffold in MainNavigation; do
            // not add imePadding/navigationBarsPadding here or the input bar
            // will double-shift above the keyboard.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            if (streaming) "Replying…" else "Message…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                )
                Button(
                    onClick = {
                        val toSend = text
                        text = ""
                        onSend(toSend)
                    },
                    enabled = enabled && text.isNotBlank(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        "Send",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

