package com.astroveda.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.data.ReadingTopic
import com.astroveda.app.data.UserProfile
import com.astroveda.app.ui.birth.BirthOnboarding
import com.astroveda.app.ui.strings

/** The Today home (start tab). Placeholder content until the Today/Panchang screen lands. */
@Composable
fun TodayScreen(
    onOpenReading: (ReadingTopic) -> Unit,
    onOpenReadings: () -> Unit,
    onOpenKundli: () -> Unit,
    onOpenMatch: () -> Unit,
    onOpenPremium: () -> Unit,
) {
    val restored by ProfileStore.restored.collectAsState()
    val s = strings()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(s.navToday, style = MaterialTheme.typography.headlineMedium)
        when {
            !restored -> Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
            UserProfile.chart == null -> BirthOnboarding()
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onOpenReading(ReadingTopic.TODAY) }, modifier = Modifier.fillMaxWidth()) {
                    Text(s.todaysHoroscope)
                }
                OutlinedButton(onClick = onOpenReadings, modifier = Modifier.fillMaxWidth()) { Text(s.navReadings) }
                OutlinedButton(onClick = onOpenKundli, modifier = Modifier.fillMaxWidth()) { Text(s.navKundli) }
                OutlinedButton(onClick = onOpenMatch, modifier = Modifier.fillMaxWidth()) { Text(s.navMatch) }
            }
        }
    }
}
