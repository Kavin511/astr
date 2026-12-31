package com.astroveda.wear

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.astroveda.wearlink.WatchDay
import com.astroveda.wearlink.WatchLabels
import com.astroveda.wearlink.WatchToday
import kotlinx.coroutines.delay
import java.time.Instant

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppScaffold { TodayScreen() }
            }
        }
    }
}

@Composable
private fun TodayScreen() {
    val context = LocalContext.current
    var today by remember { mutableStateOf(WatchStore.read(context)) }
    var now by remember { mutableStateOf(Instant.now()) }
    DisposableEffect(Unit) {
        val prefs = context.getSharedPreferences("watch_today", 0)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> today = WatchStore.read(context) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = Instant.now()
        }
    }
    val day = today?.dayAt(now)
    LaunchedEffect(day == null) {
        if (day == null) {
            if (today == null) WatchStore.pull(context)
            WatchStore.askPhone(context)
        }
    }
    val current = today
    if (current == null || day == null) Waiting() else Today(current, day, now)
}

@Composable
private fun Waiting() {
    ScreenScaffold {
        Box(Modifier.fillMaxSize().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Text(
                stringResource(R.string.open_on_phone),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun Today(today: WatchToday, day: WatchDay, now: Instant) {
    val listState = rememberScalingLazyListState()
    val l: WatchLabels = today.labels
    val score = day.scoreAt(now)
    val band = Color(bandColor(score.band))
    val side = (LocalConfiguration.current.screenWidthDp * 0.08f).dp
    ScreenScaffold(scrollState = listState) { padding ->
        ScalingLazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                start = side,
                end = side,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding(),
            ),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item { ListHeader { Text(l.yourDay, style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) } }
            item {
                Text(
                    day.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(score.score.toString(), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = band)
                    Text(score.bandName, style = MaterialTheme.typography.titleMedium, color = band)
                }
            }
            item { Body(score.why) }
            item { ListHeader { Text("${l.panchang} · ${today.city}", style = MaterialTheme.typography.titleSmall, textAlign = TextAlign.Center) } }
            item { Entry(l.tithi, day.tithisFrom(now).joinToString("\n") { it.line }) }
            item { Entry(l.nakshatra, day.nakshatrasFrom(now).joinToString("\n") { it.line }) }
            item {
                Entry(
                    l.rahuKaal,
                    day.rahuKaal,
                    if (day.rahuKaalNow(now)) Color(0xFFF28B82) else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    )
}

@Composable
private fun Entry(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color, textAlign = TextAlign.Center)
    }
}
