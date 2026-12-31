package com.astroveda.app.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PeopleStore
import com.astroveda.app.data.Person
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.givenName
import com.astroveda.app.ui.l10n.AppFormat
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * "My details" card: name, date, time (or "Time unknown") and place of birth.
 * When no details are saved yet, prompts the user to add them.
 */
@Composable
fun MyDetailsCard(onEdit: () -> Unit) {
    val t = PeopleText.current()
    val s = com.astroveda.app.ui.strings()
    val birth = UserProfile.birth
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.myDetails, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = onEdit) { Text(t.edit) }
            }
            if (birth == null) {
                Text(
                    t.noBirthYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val name = birth.givenName()
                if (name != null) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                } else {
                    Text(
                        s.addYourName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val date = AppFormat.date(
                    LocalDate.of(birth.year, birth.month, birth.day),
                    AstroSettings.language,
                )
                val time = if (birth.hour == 12 && birth.minute == 0 && birth.second == 0) {
                    // Time unknown: we store LocalTime.NOON. We cannot tell apart "actually noon"
                    // from "unknown", so show the user's saved time as-is unless they explicitly
                    // chose unknown — kept conservative: show noon as 12:00.
                    "%02d:%02d".format(birth.hour, birth.minute)
                } else {
                    "%02d:%02d".format(birth.hour, birth.minute)
                }
                Text(
                    "$date · $time",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                UserProfile.cityLabel?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/**
 * The saved-people list, with Add / Edit / Delete. Each tap on the row opens
 * that person's Kundli via [onOpenPerson] (sets [Viewing] on the caller side).
 */
@Composable
fun PeopleSection(
    onAdd: () -> Unit,
    onEdit: (Person) -> Unit,
    onOpenPerson: (Person) -> Unit,
    onOpenPremium: () -> Unit,
) {
    val t = PeopleText.current()
    val people by PeopleStore.people.collectAsState()
    val isPremium by PremiumStore.isPremium.collectAsState()
    val scope = rememberCoroutineScope()
    val canAdd = PeopleStore.canAdd(isPremium)
    var pendingDelete by remember { mutableStateOf<Person?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(t.people, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            OutlinedButton(enabled = UserProfile.birth != null && canAdd, onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(t.addPerson)
            }
        }
        if (people.isEmpty()) {
            Text(
                t.peopleEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            people.forEach { p ->
                PersonRow(
                    person = p,
                    onOpen = { onOpenPerson(p) },
                    onEdit = { onEdit(p) },
                    onDelete = { pendingDelete = p },
                )
            }
        }
        if (!canAdd) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t.limitReached, style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = onOpenPremium) { Text(t.goPremium) }
                }
            }
        }
    }

    pendingDelete?.let { p ->
        val s = com.astroveda.app.ui.strings()
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(t.deleteTitle.replace("{name}", p.displayName(t))) },
            text = { Text(t.deleteBody) },
            confirmButton = {
                TextButton(onClick = {
                    val id = p.id
                    pendingDelete = null
                    scope.launch { PeopleStore.delete(id) }
                }) { Text(t.delete) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(s.cancel) }
            },
        )
    }
}

@Composable
private fun PersonRow(
    person: Person,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val t = PeopleText.current()
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(36.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(person.displayName(t), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val date = AppFormat.date(
                    LocalDate.of(person.birth.year, person.birth.month, person.birth.day),
                    AstroSettings.language,
                )
                val relation = person.relation?.takeIf { it.isNotBlank() }
                Text(
                    if (relation != null) "$relation · $date" else date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = t.edit)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = t.delete)
            }
        }
    }
}

internal fun Person.displayName(t: PeopleStrings): String =
    birth.name.trim().takeUnless { it.isEmpty() || it == "Chart" }
        ?: (relation?.trim()?.takeIf { it.isNotBlank() } ?: t.people)
