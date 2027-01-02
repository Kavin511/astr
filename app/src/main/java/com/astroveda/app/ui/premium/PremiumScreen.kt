package com.astroveda.app.ui.premium

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.astroveda.app.ui.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.astroveda.app.ui.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.astroveda.app.BuildConfig
import com.astroveda.app.LegalLinks
import com.astroveda.app.billing.OfferCatalog
import com.astroveda.app.billing.PlanOption
import com.astroveda.app.billing.PlanPeriod
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumPurchaseResult
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.RefreshResult
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.data.ValueMoments
import com.astroveda.app.notif.NotificationPermission
import com.astroveda.app.notif.rememberNotificationPermissionRequester
import com.astroveda.app.notif.trialReminderDelay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** The Pushya Premium paywall; [source] names the tab it was opened from, for analytics. */
@Composable
fun PremiumScreen(
    source: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    year: Int? = null,
    onNotNow: (() -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val t = PremiumText.current()
    val locale = PremiumCopy.locale(AstroSettings.language)

    val isPremium by PremiumStore.isPremium.collectAsState()
    val plans by PremiumStore.plans.collectAsState()
    var selectedPlanId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = plans.firstOrNull { it.basePlanId == selectedPlanId } ?: OfferCatalog.defaultChoice(plans)
    var busy by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val trialEnd = selected?.trial?.let { OfferCatalog.trialEnd(now, it, zone) }
    val trialEndDate = trialEnd?.let { PremiumCopy.formatDate(it.atZone(zone).toLocalDate(), locale) }.orEmpty()
    val canAskNotifications =
        NotificationPermission.needsRuntimePermission(context) && !ReminderSettings.permissionAsked
    val canRemind = trialEnd != null && trialReminderDelay(now, trialEnd) != null &&
        (canAskNotifications || NotificationManagerCompat.from(context).areNotificationsEnabled())
    val requestNotifications = rememberNotificationPermissionRequester(onResult = {})

    LaunchedEffect(Unit) {
        if (!PremiumStore.isPremium.value) {
            Analytics.log(Analytics.Event.PAYWALL_VIEW, mapOf("source" to source))
        }
        PremiumStore.refresh()
    }
    DisposableEffect(Unit) {
        onDispose { if (!PremiumStore.isPremium.value) ValueMoments.paywallDismissed() }
    }

    Surface(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val pinnedMaxHeight = maxHeight * 0.65f
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        com.astroveda.app.ui.BackButton(onBack = onBack)

                        Hero(t)
                        if (year != null && !isPremium) {
                            Text(
                                t.forYear.replace("{year}", year.toString()),
                                style = MaterialTheme.typography.titleSmall.script(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        FeatureList(t)

                        if (isPremium) {
                            ActiveCard(t)
                            Button(
                                onClick = { openManageSubscription(context) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(t.manage, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge.script())
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    if (busy) return@OutlinedButton
                                    busy = true
                                    scope.launch {
                                        val refreshed = PremiumStore.refresh()
                                        busy = false
                                        if (refreshed is RefreshResult.Unavailable) ValueMoments.errorShown()
                                        snackbar.showSnackbar(
                                            when {
                                                refreshed is RefreshResult.Unavailable -> t.playUnreachable
                                                PremiumStore.isPremium.value -> t.restored
                                                else -> t.noSubscription
                                            }
                                        )
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(t.restore, style = MaterialTheme.typography.labelLarge.script())
                            }

                            TextButton(
                                onClick = { openManageSubscription(context) },
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text(t.manage, style = MaterialTheme.typography.labelLarge.script()) }
                        }

                        LegalFooter(
                            legal = if (isPremium) null else PremiumCopy.legal(selected, trialEndDate, t),
                            privacyLabel = t.privacyPolicy,
                            onPrivacyClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LegalLinks.PRIVACY_POLICY_URL))
                                context.startActivity(intent)
                            },
                        )

                        Spacer(Modifier.height(8.dp))
                    }

                    Column(
                        modifier = Modifier
                            .matchParentSize()
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SnackbarHost(hostState = snackbar)
                    }
                }

                if (!isPremium) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = pinnedMaxHeight)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Plans(
                                plans = plans,
                                selected = selected,
                                locale = locale,
                                t = t,
                                onSelect = { option ->
                                    if (option.basePlanId != selected?.basePlanId) {
                                        selectedPlanId = option.basePlanId
                                        Analytics.log(Analytics.Event.PLAN_SELECT, mapOf("plan" to option.period.analyticsName()))
                                    }
                                },
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    selected?.let { PremiumCopy.terms(it, trialEndDate, t) } ?: t.termsMonthly,
                                    style = MaterialTheme.typography.bodyMedium.script(),
                                )
                                if (canRemind) {
                                    Text(
                                        t.trialReminderNote,
                                        style = MaterialTheme.typography.bodySmall.script(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                if (busy) return@Button
                                busy = true
                                val choice = selected
                                scope.launch {
                                    val activity = context.findActivity()
                                    val result = if (activity == null) {
                                        PremiumPurchaseResult.Error(t.reopenApp)
                                    } else {
                                        PremiumStore.subscribe(activity, choice)
                                    }
                                    busy = false
                                    Analytics.log(
                                        Analytics.Event.PURCHASE_RESULT,
                                        mapOf(
                                            "result" to result.analyticsName(),
                                            "plan" to (choice?.period ?: PlanPeriod.MONTHLY).analyticsName(),
                                            "trial" to (choice?.trial != null),
                                        ),
                                    )
                                    val bought = result is PremiumPurchaseResult.Success ||
                                        result is PremiumPurchaseResult.Pending
                                    if (bought && choice?.trial != null && canAskNotifications) {
                                        requestNotifications()
                                    }
                                    if (result is PremiumPurchaseResult.Error) ValueMoments.errorShown()
                                    snackbar.showSnackbar(result.toUserMessage(t))
                                }
                            },
                            enabled = !busy && selected != null,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Text(
                                    if (selected?.trial != null) t.startTrial else t.subscribe,
                                    style = MaterialTheme.typography.titleMedium.script(),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        onNotNow?.let { notNow ->
                            TextButton(
                                onClick = notNow,
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) { Text(t.notNow, style = MaterialTheme.typography.labelLarge.script()) }
                        }
                    }
                }
            }
        }
    }
}

// --- Pieces -----------------------------------------------------------------

@Composable
private fun Hero(t: PremiumStrings) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(34.dp),
            )
        }
        Text(
            t.title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            t.subtitle,
            style = MaterialTheme.typography.bodyMedium.script(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FeatureList(t: PremiumStrings) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            t.features.forEach { FeatureRow(it) }
        }
    }
}

@Composable
private fun FeatureRow(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.script(),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

@Composable
private fun ActiveCard(t: PremiumStrings) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(t.active, style = MaterialTheme.typography.titleSmall.script())
            Text(
                t.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                t.activeNote,
                style = MaterialTheme.typography.bodySmall.script(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Two or more plans: a radio picker. One plan: a single card, as in 1.0.
 * No plan data (Play unreachable and nothing cached): the fallback text,
 * and Subscribe stays disabled until Play's prices load.
 */
@Composable
private fun Plans(
    plans: List<PlanOption>,
    selected: PlanOption?,
    locale: Locale,
    t: PremiumStrings,
    onSelect: (PlanOption) -> Unit,
) {
    if (plans.size < 2) {
        val only = plans.firstOrNull()
        SinglePlanCard(
            title = PremiumCopy.planTitle(only?.period ?: PlanPeriod.MONTHLY, t),
            price = only?.let { PremiumCopy.recurringPrice(it, t) } ?: t.fallbackPrice,
            badges = listOfNotNull(only?.trial?.let { PremiumCopy.trialBadge(it, t) }),
        )
        return
    }
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        plans.forEach { option ->
            PlanCard(
                option = option,
                selected = option.basePlanId == selected?.basePlanId,
                badges = listOfNotNull(
                    option.trial?.let { PremiumCopy.trialBadge(it, t) },
                    PremiumCopy.saveBadge(option, plans, t),
                ),
                perMonth = PremiumCopy.perMonth(option, t, locale),
                t = t,
                onClick = { onSelect(option) },
            )
        }
    }
}

@Composable
private fun PlanCard(
    option: PlanOption,
    selected: Boolean,
    badges: List<String>,
    perMonth: String?,
    t: PremiumStrings,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) colors.primaryContainer.copy(alpha = 0.35f) else colors.surface,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RadioButton(selected = selected, onClick = null)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(PremiumCopy.periodLabel(option.period, t), style = MaterialTheme.typography.titleSmall.script())
                Text(
                    PremiumCopy.recurringPrice(option, t),
                    style = MaterialTheme.typography.titleLarge.script(),
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
                perMonth?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.script(), color = colors.onSurfaceVariant)
                }
                Badges(badges)
            }
        }
    }
}

@Composable
private fun SinglePlanCard(title: String, price: String, badges: List<String>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall.script())
            Text(
                price,
                style = MaterialTheme.typography.headlineSmall.script(),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Badges(badges)
        }
    }
}

@Composable
private fun Badges(badges: List<String>) {
    if (badges.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        badges.forEach { badge ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelMedium.script(),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun LegalFooter(legal: String?, privacyLabel: String, onPrivacyClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        legal?.let {
            Text(
                it,
                style = MaterialTheme.typography.labelSmall.script(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(
            onClick = onPrivacyClick,
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(privacyLabel, style = MaterialTheme.typography.labelMedium.script())
        }
    }
}

// --- Helpers ----------------------------------------------------------------

/** The system font for every language but English. */
@Composable
private fun TextStyle.script(): TextStyle =
    if (AstroSettings.language == AstroSettings.Language.ENGLISH) this else copy(fontFamily = FontFamily.Default)

private fun PlanPeriod.analyticsName(): String = name.lowercase(Locale.ROOT)

private fun PremiumPurchaseResult.analyticsName(): String = when (this) {
    is PremiumPurchaseResult.Success -> "success"
    is PremiumPurchaseResult.Pending -> "pending"
    is PremiumPurchaseResult.UserCancelled -> "cancelled"
    is PremiumPurchaseResult.OfferChanged -> "offer_changed"
    is PremiumPurchaseResult.Error -> "error"
}

private fun openManageSubscription(context: Context) {
    val url = PremiumStore.managementUrl(context.packageName)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private fun PremiumPurchaseResult.toUserMessage(t: PremiumStrings): String = when (this) {
    is PremiumPurchaseResult.Success -> if (BuildConfig.DEBUG) "Premium unlocked (debug stub)." else t.welcome
    is PremiumPurchaseResult.Pending -> t.pending
    is PremiumPurchaseResult.UserCancelled -> t.notCompleted
    is PremiumPurchaseResult.OfferChanged -> t.offerChanged
    is PremiumPurchaseResult.Error -> message
}
