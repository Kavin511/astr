package com.astroveda.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.ui.auth.AuthScreen
import com.astroveda.app.ui.consent.ConsentScreen
import com.astroveda.app.ui.home.HomeScreen
import com.astroveda.app.ui.kundli.KundliScreen
import com.astroveda.app.ui.match.MatchScreen
import com.astroveda.app.ui.profile.ProfileScreen
import com.astroveda.app.ui.reports.ReportsScreen
import com.astroveda.app.ui.settings.SettingsScreen
import com.astroveda.app.ui.wallet.WalletScreen

private enum class Tab(
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    HOME("Astrologers", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    REPORTS("Readings", Icons.Filled.AutoStories, Icons.Outlined.AutoStories),
    MATCH("Match", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    KUNDLI("Kundli", Icons.Filled.GridView, Icons.Outlined.GridView),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

/** Full-screen sub-destinations reached from Profile / a paywall. */
private enum class Overlay { AUTH, WALLET, SETTINGS }

@Composable
fun MainNavigation() {
    // First-run privacy consent gate (DPDP / Play). hasConsented is observable.
    if (!ConsentStore.hasConsented) {
        ConsentScreen(onAgree = {})
        return
    }

    var tab by remember { mutableStateOf(Tab.HOME) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    val selected = tab == t && overlay == null
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = t; overlay = null },
                        icon = {
                            Icon(
                                imageVector = if (selected) t.selectedIcon else t.icon,
                                contentDescription = t.label,
                            )
                        },
                        label = { Text(t.label) },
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
        Box(Modifier.padding(inner)) {
            when (overlay) {
                Overlay.AUTH -> AuthScreen(
                    onSignedIn = { overlay = null },
                    onBack = { overlay = null },
                )
                Overlay.WALLET -> WalletScreen(onBack = { overlay = null })
                Overlay.SETTINGS -> SettingsScreen(onBack = { overlay = null })
                null -> when (tab) {
                    Tab.HOME -> HomeScreen(onOpenWallet = { overlay = Overlay.WALLET })
                    Tab.REPORTS -> ReportsScreen()
                    Tab.KUNDLI -> KundliScreen()
                    Tab.MATCH -> MatchScreen()
                    Tab.PROFILE -> ProfileScreen(
                        onOpenSettings = { overlay = Overlay.SETTINGS },
                        onOpenWallet = { overlay = Overlay.WALLET },
                        onOpenAuth = { overlay = Overlay.AUTH },
                    )
                }
            }
        }
    }
}
