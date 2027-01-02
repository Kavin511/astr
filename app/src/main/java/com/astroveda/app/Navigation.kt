package com.astroveda.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.astroveda.app.ui.AppStrings
import com.astroveda.app.ui.PredictiveBackContainer
import com.astroveda.app.ui.strings
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.data.PeopleStore
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.RevealStore
import com.astroveda.app.data.Viewing
import com.astroveda.app.ui.profile.PersonFormScreen
import com.astroveda.app.ui.profile.PersonFormTarget
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.astroveda.app.ui.auth.AuthScreen
import com.astroveda.app.ui.consent.ConsentScreen
import com.astroveda.app.ui.ask.AskScreen
import com.astroveda.app.ui.language.LanguageSwitchButton
import com.astroveda.app.ui.onboarding.OnboardingLanguageScreen
import com.astroveda.app.ui.onboarding.OnboardingWalkthroughScreen
import com.astroveda.app.ui.planner.PlannerScreen
import com.astroveda.app.ui.kundli.KundliScreen
import com.astroveda.app.ui.match.MatchScreen
import com.astroveda.app.ui.premium.PremiumOfferPolicy
import com.astroveda.app.ui.premium.PremiumScreen
import com.astroveda.app.ui.profile.ProfileScreen
import com.astroveda.app.ui.reports.ReportsScreen
import com.astroveda.app.ui.reveal.RevealScreen
import com.astroveda.app.ui.settings.SettingsScreen
import com.astroveda.app.ui.today.TodayScreen

private enum class Tab(
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    TODAY(Icons.Filled.WbSunny, Icons.Outlined.WbSunny),
    REPORTS(Icons.Filled.AutoStories, Icons.Outlined.AutoStories),
    ASK(Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    MATCH(Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    KUNDLI(Icons.Filled.GridView, Icons.Outlined.GridView),
    PROFILE(Icons.Filled.Person, Icons.Outlined.Person),
}

// Profile lives behind the top-bar icon so the bottom bar keeps five tabs; Ask
// hides when its Remote Config switch is off.
private fun visibleTabs(askEnabled: Boolean): List<Tab> =
    Tab.entries.filter { it != Tab.PROFILE && (askEnabled || it != Tab.ASK) }

private val StartTab: Tab = Tab.TODAY

private const val TAB_LAYER = "tabs"

/** [action] when Ask is switched on, otherwise null so entry points hide. */
private fun askEntry(action: () -> Unit): (() -> Unit)? = if (FirebaseServices.askEnabled()) action else null

/** Localized bottom-nav label for [tab]. */
private fun Tab.label(s: AppStrings): String = when (this) {
    Tab.TODAY -> s.navToday
    Tab.ASK -> s.navAsk
    Tab.REPORTS -> s.navReadings
    Tab.MATCH -> s.navMatch
    Tab.KUNDLI -> s.navKundli
    Tab.PROFILE -> s.navProfile
}

/**
 * Full-screen sub-destinations reached from Profile / a paywall, plus the
 * one-time cosmic-profile REVEAL shown while [RevealStore.pending].
 */
private enum class Overlay { AUTH, SETTINGS, PREMIUM, REVEAL, PLANNER, TIMELINE, PERSON_FORM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainNavigation(
    deepLinkTopic: ReadingTopic? = null,
    onConsumeDeepLink: () -> Unit = {},
) {
    // First-run: choose a language before anything else (India-first).
    if (!AstroSettings.languageChosen) {
        OnboardingLanguageScreen(onDone = { AstroSettings.markLanguageChosen() })
        return
    }
    // Then the privacy-consent gate (DPDP / Play). Both flags are observable.
    if (!ConsentStore.hasConsented) {
        ConsentScreen(onAgree = {})
        return
    }
    if (AstroSettings.walkthroughPending) {
        OnboardingWalkthroughScreen(onDone = { AstroSettings.markWalkthroughSeen() })
        return
    }

    val s = strings()
    var tab by rememberSaveable { mutableStateOf(StartTab) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    // When set, the Readings tab opens straight into this topic (used by the
    // Home daily-horoscope card to deep-link into today's reading).
    var pendingReadingTopic by remember { mutableStateOf<ReadingTopic?>(null) }
    // Where the paywall was opened from, for its analytics source.
    var premiumSource by rememberSaveable { mutableStateOf("") }
    var premiumYear by rememberSaveable { mutableStateOf<Int?>(null) }
    var premiumFirstOffer by rememberSaveable { mutableStateOf(false) }
    val openPremium = { source: String ->
        premiumSource = source
        premiumYear = null
        premiumFirstOffer = false
        overlay = Overlay.PREMIUM
    }
    // Ask opens on this topic when reached from Today or a reading.
    var pendingAskTopic by remember { mutableStateOf<com.astroveda.app.data.ask.AskTopic?>(null) }
    // Person form overlay target: edit a saved person, add a new one, or edit me.
    var personFormTarget by remember { mutableStateOf<PersonFormTarget?>(null) }
    val viewingScope = rememberCoroutineScope()
    val switchToPerson = { personId: String ->
        viewingScope.launch {
            val person = PeopleStore.get(personId)
            if (person != null) {
                runCatching { withContext(Dispatchers.Default) { Viewing.switchTo(person) } }
            }
        }
        tab = Tab.KUNDLI
        overlay = null
    }
    // Saves the tab layer's state (an open reading, scroll positions) while an
    // overlay covers it; leaving the overlay for another tab drops it.
    val tabStates = rememberSaveableStateHolder()
    val matchState = rememberSaveableStateHolder()
    val switchTab = { t: Tab ->
        if (overlay != null && t != tab) tabStates.removeState(TAB_LAYER)
        tab = t
    }

    // A notification deep-link (e.g. the daily reminder) opens straight into its
    // topic on the Readings tab. Handled here — after the language/consent gates
    // — so a tap always lands correctly once the app is usable.
    LaunchedEffect(deepLinkTopic) {
        deepLinkTopic?.let {
            pendingReadingTopic = it
            switchTab(Tab.REPORTS)
            if (overlay != Overlay.REVEAL) overlay = null
            onConsumeDeepLink()
        }
    }

    // The first saved profile queues the reveal; closing it (Continue or back)
    // marks it shown and lands on Today.
    val revealPending by RevealStore.pending.collectAsState()
    LaunchedEffect(revealPending) {
        if (revealPending) overlay = Overlay.REVEAL
    }
    val closeReveal = { notificationStepDone: Boolean ->
        val firstReveal = !RevealStore.shown.value
        RevealStore.markShown()
        overlay = null
        if (pendingReadingTopic == null) switchTab(Tab.TODAY)
        if (PremiumOfferPolicy.shouldShow(
                revealSeen = firstReveal,
                notificationStepDone = notificationStepDone,
                alreadyShown = RevealStore.offerShown,
                premiumActive = PremiumStore.isPremium.value,
                plansKnown = PremiumStore.plans.value.isNotEmpty(),
            )
        ) {
            RevealStore.markOfferShown()
            openPremium("first_reveal")
            premiumFirstOffer = true
        }
    }

    // System back off the start tab returns to the start tab. Overlays and
    // nested detail screens install their own predictive-back handlers (which
    // peel with the gesture) and take priority when active. Disabled on the
    // start tab so the OS default (leave the app) runs.
    BackHandler(enabled = overlay == null && tab != StartTab) { tab = StartTab }

    val compactHeight = LocalConfiguration.current.screenHeightDp < 480
    val topBarScroll = TopAppBarDefaults.enterAlwaysScrollBehavior()

    Row(Modifier.fillMaxWidth()) {
    if (compactHeight && overlay != Overlay.REVEAL) NavigationRail {
        visibleTabs(FirebaseServices.askEnabled()).forEach { t ->
            val selected = tab == t && overlay == null
            NavigationRailItem(
                selected = selected,
                onClick = {
                    switchTab(t)
                    overlay = null
                },
                icon = {
                    Icon(
                        imageVector = if (selected) t.selectedIcon else t.icon,
                        contentDescription = t.label(s),
                    )
                },
                label = { Text(t.label(s)) },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
    val railShown = compactHeight && overlay != Overlay.REVEAL
    Scaffold(
        modifier = (if (compactHeight) Modifier.nestedScroll(topBarScroll.nestedScrollConnection) else Modifier).weight(1f),
        contentWindowInsets = if (railShown) {
            ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Vertical + WindowInsetsSides.End)
        } else {
            ScaffoldDefaults.contentWindowInsets
        },
        topBar = {
            // Wordmark + language switcher on the main tabs only (overlays carry
            // their own back header). Stays pinned while content scrolls.
            if (overlay == null) {
                TopAppBar(
                    title = { Text("JeeveAstro", style = MaterialTheme.typography.titleLarge) },
                    actions = {
                        LanguageSwitchButton()
                        IconButton(onClick = {
                            switchTab(Tab.PROFILE)
                            overlay = null
                        }) {
                            Icon(
                                imageVector = if (tab == Tab.PROFILE) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = s.navProfile,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    windowInsets = if (railShown) {
                        TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Top + WindowInsetsSides.End)
                    } else {
                        TopAppBarDefaults.windowInsets
                    },
                    scrollBehavior = if (compactHeight) topBarScroll else null,
                )
            }
        },
        bottomBar = {
            if (overlay != Overlay.REVEAL && !compactHeight) NavigationBar {
                visibleTabs(FirebaseServices.askEnabled()).forEach { t ->
                    val selected = tab == t && overlay == null
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            switchTab(t)
                            overlay = null
                        },
                        icon = {
                            Icon(
                                imageVector = if (selected) t.selectedIcon else t.icon,
                                contentDescription = t.label(s),
                            )
                        },
                        label = { Text(t.label(s)) },
                        alwaysShowLabel = !compactHeight,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        },
    ) { inner ->
        // Only apply system-bar insets here — each screen owns its own horizontal
        // gutter (a single 12dp), so content isn't double-padded.
        val contentPadding = if (overlay == Overlay.REVEAL) PaddingValues(bottom = inner.calculateBottomPadding()) else inner
        Box(Modifier.padding(contentPadding).consumeWindowInsets(contentPadding).imePadding()) {
            // Full-screen overlays (Settings/Auth/Premium) slide up over the tabs
            // and back down on close; the tab layer underneath fades.
            AnimatedContent(
                targetState = overlay,
                transitionSpec = {
                    if (targetState != null) {
                        (slideInVertically(tween(280)) { it / 5 } + fadeIn(tween(200))) togetherWith
                            fadeOut(tween(140))
                    } else {
                        fadeIn(tween(200)) togetherWith
                            (slideOutVertically(tween(280)) { it / 5 } + fadeOut(tween(200)))
                    }
                },
                label = "overlay",
            ) { ov ->
                when (ov) {
                    Overlay.AUTH -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        AuthScreen(onSignedIn = { overlay = null }, onBack = { overlay = null })
                    }
                    Overlay.SETTINGS -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        SettingsScreen(onBack = { overlay = null })
                    }
                    Overlay.PREMIUM -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        PremiumScreen(
                            source = premiumSource.ifEmpty { tab.name.lowercase() },
                            onBack = { overlay = null },
                            year = premiumYear,
                            onNotNow = if (premiumFirstOffer) ({ overlay = null }) else null,
                        )
                    }
                    Overlay.REVEAL -> PredictiveBackContainer(overlay == ov, { closeReveal(false) }) {
                        RevealScreen(onDone = { closeReveal(true) })
                    }
                    Overlay.PLANNER -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        PlannerScreen(onBack = { overlay = null }, onOpenPremium = { openPremium(it) })
                    }
                    Overlay.TIMELINE -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        com.astroveda.app.ui.timeline.TimelineScreen(onBack = { overlay = null }, onOpenPremium = { source, year ->
                            openPremium(source)
                            premiumYear = year
                        })
                    }
                    Overlay.PERSON_FORM -> PredictiveBackContainer(overlay == ov, { overlay = null }) {
                        PersonFormScreen(
                            target = personFormTarget ?: PersonFormTarget.New,
                            onDone = { overlay = null; personFormTarget = null },
                            onOpenPremium = { openPremium("person_form") },
                        )
                    }
                    null -> tabStates.SaveableStateProvider(TAB_LAYER) {
                        AnimatedContent(
                            targetState = tab,
                            // Material fade-through between tabs (fade + gentle scale).
                            transitionSpec = {
                                (fadeIn(tween(210, delayMillis = 70)) +
                                    scaleIn(tween(210, delayMillis = 70), initialScale = 0.94f)) togetherWith
                                    fadeOut(tween(90))
                            },
                            label = "tab",
                        ) { t ->
                            when (t) {
                                Tab.TODAY -> TodayScreen(
                                    onOpenReading = { topic ->
                                        pendingReadingTopic = topic
                                        tab = Tab.REPORTS
                                    },
                                    onOpenReadings = { tab = Tab.REPORTS },
                                    onOpenKundli = { tab = Tab.KUNDLI },
                                    onOpenMatch = { tab = Tab.MATCH },
                                    onOpenPremium = { openPremium(tab.name.lowercase()) },
                                    onOpenPlanner = { overlay = Overlay.PLANNER },
                                    onOpenTimeline = { overlay = Overlay.TIMELINE },
                                    onAsk = askEntry { pendingAskTopic = com.astroveda.app.data.ask.AskTopic.DAY; tab = Tab.ASK },
                                )
                                Tab.ASK -> AskScreen(
                                    onOpenKundli = { tab = Tab.KUNDLI },
                                    onOpenPremium = { openPremium(it) },
                                    initialTopic = pendingAskTopic,
                                    onConsumeInitialTopic = { pendingAskTopic = null },
                                )
                                Tab.REPORTS -> ReportsScreen(
                                    initialTopic = pendingReadingTopic,
                                    onConsumeInitialTopic = { pendingReadingTopic = null },
                                    onOpenPremium = { openPremium(tab.name.lowercase()) },
                                    onAsk = if (FirebaseServices.askEnabled()) { t -> pendingAskTopic = t; tab = Tab.ASK } else null,
                                )
                                Tab.KUNDLI -> KundliScreen(
                                    onOpenPremium = { openPremium(tab.name.lowercase()) },
                                    onEditPerson = { personId ->
                                        personFormTarget = PersonFormTarget.Edit(personId)
                                        overlay = Overlay.PERSON_FORM
                                    },
                                )
                                Tab.MATCH -> matchState.SaveableStateProvider(Tab.MATCH.name) {
                                    MatchScreen(onOpenPremium = { openPremium(it) })
                                }
                                Tab.PROFILE -> ProfileScreen(
                                    onOpenSettings = { overlay = Overlay.SETTINGS },
                                    onOpenAuth = { overlay = Overlay.AUTH },
                                    onOpenPremium = { openPremium(tab.name.lowercase()) },
                                    onOpenPersonKundli = { personId -> switchToPerson(personId) },
                                    onAccountDeleted = { matchState.removeState(Tab.MATCH.name) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    }
}
