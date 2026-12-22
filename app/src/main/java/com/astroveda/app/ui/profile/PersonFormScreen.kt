package com.astroveda.app.ui.profile

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astroveda.app.data.Astro
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PeopleOps
import com.astroveda.app.data.PeopleStore
import com.astroveda.app.data.Person
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.Viewing
import com.astroveda.app.data.toBirthInput
import com.astroveda.app.data.toSavedBirth
import com.astroveda.app.ui.birth.BirthEntry
import com.astroveda.app.ui.birth.BirthEntryState
import com.astroveda.app.ui.birth.seedFrom
import com.astroveda.core.ChartConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The target a [PersonFormScreen] writes to. Writes always name their target so
 * switching the viewed person resets the form state (see [rememberPersonFormState]).
 */
sealed class PersonFormTarget {
    /** Edit the signed-in user's own chart (the legacy ProfileStore keys). */
    object Me : PersonFormTarget()

    /** Edit an existing saved person. */
    data class Edit(val personId: String) : PersonFormTarget()

    /** Add a new saved person. */
    object New : PersonFormTarget()
}

/**
 * Keyed on [target] so switching Me → Edit(person) → New resets the form and
 * seeds from the new target's saved details — no stale state survives a switch.
 */
@Composable
fun rememberPersonFormState(target: PersonFormTarget): BirthEntryState =
    remember(targetKey(target)) {
        BirthEntryState().apply {
            when (target) {
                is PersonFormTarget.Me -> {
                    val b = UserProfile.birth
                    if (b != null) seedFrom(b, UserProfile.cityLabel)
                }
                is PersonFormTarget.Edit -> {
                    PeopleStore.get(target.personId)?.let { seedFrom(it.birth.toBirthInput(), it.cityLabel) }
                }
                is PersonFormTarget.New -> Unit
            }
        }
    }

private fun targetKey(target: PersonFormTarget): String = when (target) {
    is PersonFormTarget.Me -> "me"
    is PersonFormTarget.Edit -> "edit:${target.personId}"
    is PersonFormTarget.New -> "new"
}

/**
 * Full-screen add/edit chart form with Save (new), Save changes + Save as new
 * person (edit) or Save (me) actions. Hosts its own relation field for people.
 */
@Composable
fun PersonFormScreen(
    target: PersonFormTarget,
    initialTarget: PersonFormTarget = target,
    onDone: () -> Unit,
    onOpenPremium: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var mutableTarget by remember { mutableStateOf(initialTarget) }
    LaunchedEffect(target) { mutableTarget = target }
    val state = rememberPersonFormState(mutableTarget)
    val initialRelation = when (val mt = mutableTarget) {
        is PersonFormTarget.Edit -> PeopleStore.get(mt.personId)?.relation.orEmpty()
        else -> ""
    }
    var relation by remember(mutableTarget) { mutableStateOf(initialRelation) }
    val scope = rememberCoroutineScope()
    val t = PeopleText.current()
    val s = com.astroveda.app.ui.strings()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        com.astroveda.app.ui.BackButton(onBack = onDone)
        Text(
            when (mutableTarget) {
                is PersonFormTarget.Me -> t.myDetails
                is PersonFormTarget.Edit -> t.editPersonTitle
                is PersonFormTarget.New -> t.addPersonTitle
            },
            style = MaterialTheme.typography.headlineMedium,
        )

        BirthEntry(state = state, title = s.birthDetails)

        if (mutableTarget !is PersonFormTarget.Me) {
            OutlinedTextField(
                value = relation,
                onValueChange = { relation = it.take(40) },
                label = { Text(t.relation) },
                placeholder = { Text(t.relationHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (failed) {
            Text(
                com.astroveda.app.ui.birth.BirthText.current().castFailed,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        val birth = state.toBirthInput()
        val isPremium by PremiumStore.isPremium.collectAsState()

        fun save(saveAsNew: Boolean) {
            val b = birth ?: return
            busy = true
            failed = false
            scope.launch {
                runCatching {
                    withContext(Dispatchers.Default) {
                        val config = AstroSettings.chartConfig()
                        val chart = Astro.engine(config).computeChart(b)
                        when (val mt = mutableTarget) {
                            is PersonFormTarget.Me -> {
                                UserProfile.set(b, chart, config, state.city?.label)
                            }
                            is PersonFormTarget.Edit -> {
                                if (saveAsNew) {
                                    PeopleStore.add(newPerson(b, config, state.city?.label, relation))
                                } else {
                                    PeopleStore.update(
                                        Person(
                                            id = mt.personId,
                                            birth = b.toSavedBirth(),
                                            ayanamsa = config.ayanamsa.name,
                                            cityLabel = state.city?.label,
                                            relation = relation.trim().takeIf { it.isNotEmpty() },
                                        ),
                                    )
                                }
                            }
                            is PersonFormTarget.New -> {
                                PeopleStore.add(newPerson(b, config, state.city?.label, relation))
                            }
                        }
                    }
                }
                    .onSuccess {
                        busy = false
                        onDone()
                    }
                    .onFailure {
                        Log.w("PersonFormScreen", "save failed", it)
                        busy = false
                        failed = true
                    }
            }
        }

        val canAddNew = PeopleStore.canAdd(isPremium)

        when (mutableTarget) {
            is PersonFormTarget.Me -> {
                Button(
                    onClick = { save(saveAsNew = false) },
                    enabled = birth != null && !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text(t.savePerson, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            is PersonFormTarget.Edit -> {
                Button(
                    onClick = { save(saveAsNew = false) },
                    enabled = birth != null && !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text(t.saveChanges, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = { save(saveAsNew = true) },
                    enabled = birth != null && !busy && canAddNew,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(t.saveAsNew)
                }
                if (!canAddNew) {
                    LimitAndUpgrade(onOpenPremium = onOpenPremium)
                }
            }
            is PersonFormTarget.New -> {
                Button(
                    onClick = { save(saveAsNew = false) },
                    enabled = birth != null && !busy && canAddNew,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                ) {
                    Text(t.savePerson, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                if (!canAddNew) {
                    LimitAndUpgrade(onOpenPremium = onOpenPremium)
                }
            }
        }
    }
}

@Composable
private fun LimitAndUpgrade(onOpenPremium: () -> Unit) {
    val t = PeopleText.current()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            t.limitReached,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
            Button(onClick = onOpenPremium) { Text(t.goPremium) }
        }
    }
}

private fun newPerson(
    b: com.astroveda.core.BirthInput,
    config: ChartConfig,
    cityLabel: String?,
    relation: String,
): Person = Person(
    id = PeopleOps.newId(),
    birth = b.toSavedBirth(),
    ayanamsa = config.ayanamsa.name,
    cityLabel = cityLabel,
    relation = relation.trim().takeIf { it.isNotEmpty() },
)
