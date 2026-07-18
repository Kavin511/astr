package com.astroveda.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Insights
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
import com.astroveda.app.ui.home.HomeScreen
import com.astroveda.app.ui.kundli.KundliScreen
import com.astroveda.app.ui.match.MatchScreen
import com.astroveda.app.ui.predictions.PredictionsScreen
import com.astroveda.app.ui.profile.ProfileScreen
import com.astroveda.app.ui.settings.SettingsScreen

private enum class Tab(
    val label: String,
    val selectedIcon: ImageVector,
    val icon: ImageVector,
) {
    HOME("Astrologers", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    KUNDLI("Kundli", Icons.Filled.GridView, Icons.Outlined.GridView),
    PREDICT("Predict", Icons.Filled.Insights, Icons.Outlined.Insights),
    MATCH("Match", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

@Composable
fun MainNavigation() {
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showSettings by remember { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    val selected = tab == t && !showSettings
                    NavigationBarItem(
                        selected = selected,
                        onClick = { tab = t; showSettings = false },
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
            when {
                showSettings -> SettingsScreen(onBack = { showSettings = false })
                tab == Tab.HOME -> HomeScreen()
                tab == Tab.KUNDLI -> KundliScreen()
                tab == Tab.PREDICT -> PredictionsScreen()
                tab == Tab.MATCH -> MatchScreen()
                tab == Tab.PROFILE -> ProfileScreen(onOpenSettings = { showSettings = true })
            }
        }
    }
}
