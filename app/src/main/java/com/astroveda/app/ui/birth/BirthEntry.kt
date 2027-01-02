package com.astroveda.app.ui.birth

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.astroveda.app.ui.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.Typography
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.astroveda.core.BirthInput
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.Cities
import com.astroveda.app.data.City
import com.astroveda.app.data.NativeCityNames
import com.astroveda.app.ui.l10n.AppFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/**
 * Hoisted state for a [BirthEntry] form.
 *
 * Uses real [LocalDate]/[LocalTime] values (populated by Material date/time
 * pickers) rather than free-text numbers, so an impossible date such as 31 Feb
 * can never be constructed. [toBirthInput] returns null until the required
 * fields (date + place) are set.
 *
 * Birth time is often unknown for Indian users. When [timeUnknown] is true the
 * chart is cast for solar noon — the Moon sign, nakshatra and dasha stay usable,
 * while ascendant/house-based details are approximate. The UI warns about this.
 */
class BirthEntryState {
    var name by mutableStateOf("")
    var date by mutableStateOf<LocalDate?>(null)
    var time by mutableStateOf<LocalTime?>(null)
    var timeUnknown by mutableStateOf(false)
    var city by mutableStateOf<City?>(null)

    val isBlank: Boolean
        get() = name.isEmpty() && date == null && time == null && !timeUnknown && city == null

    /** True when every field required to cast a chart is present. */
    val isComplete: Boolean
        get() = date != null && city != null && (timeUnknown || time != null)

    fun toBirthInput(): BirthInput? {
        val d = date ?: return null
        val c = city ?: return null
        // Solar-noon fallback keeps sign/nakshatra/dasha meaningful when the exact
        // time is unknown; otherwise use the entered wall-clock time.
        val t = if (timeUnknown) LocalTime.NOON else (time ?: return null)
        return BirthInput(
            year = d.year, month = d.monthValue, day = d.dayOfMonth,
            hour = t.hour, minute = t.minute, second = 0,
            tz = c.tz, lat = c.lat, lon = c.lon,
            name = name.ifBlank { "Chart" },
        )
    }
}

/** Populate this form state from an existing [BirthInput] (edit flow). */
fun BirthEntryState.seedFrom(birth: BirthInput, cityLabel: String?) {
    // toBirthInput() stores a blank name as "Chart"; show it as blank again.
    name = birth.name.takeUnless { it == "Chart" }.orEmpty()
    date = LocalDate.of(birth.year, birth.month, birth.day)
    time = LocalTime.of(birth.hour, birth.minute)
    timeUnknown = false
    // The engine only persisted lat/lon/tz; rebuild a City so the place field
    // shows the saved location (label falls back to coordinates if unknown).
    city = City(
        name = cityLabel ?: "%.4f, %.4f".format(birth.lat, birth.lon),
        lat = birth.lat, lon = birth.lon, tz = birth.tz,
    )
}

internal val BirthEntryStateSaver: Saver<BirthEntryState, Any> = listSaver<BirthEntryState, Any?>(
    save = { state ->
        val c = state.city
        listOf(
            state.name,
            state.date?.toEpochDay(),
            state.time?.toSecondOfDay(),
            state.timeUnknown,
            c?.name,
            c?.lat,
            c?.lon,
            c?.tz,
            c?.state,
        )
    },
    restore = { v ->
        BirthEntryState().apply {
            name = v[0] as String
            date = (v[1] as Long?)?.let { LocalDate.ofEpochDay(it) }
            time = (v[2] as Int?)?.let { LocalTime.ofSecondOfDay(it.toLong()) }
            timeUnknown = v[3] as Boolean
            city = (v[4] as String?)?.let {
                City(
                    name = it,
                    lat = v[5] as Double,
                    lon = v[6] as Double,
                    tz = v[7] as String,
                    state = v[8] as String,
                )
            }
        }
    },
)

/**
 * Remembers a [BirthEntryState], optionally pre-filled from [seed] (the edit
 * flow). [seed] is read once; callers that need to re-seed on a changing value
 * should key the surrounding composition.
 */
@Composable
fun rememberBirthEntryState(
    seed: BirthInput? = null,
    cityLabel: String? = null,
): BirthEntryState = remember {
    BirthEntryState().apply { seed?.let { seedFrom(it, cityLabel) } }
}

@Composable
fun BirthEntry(
    state: BirthEntryState,
    title: String?,
    modifier: Modifier = Modifier,
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    val s = com.astroveda.app.ui.strings()
    val t = BirthText.current()
    val lang = AstroSettings.language
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = state.name,
                onValueChange = { state.name = it },
                label = { Text(s.nameOptional) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // -- Date of birth ------------------------------------------------
            PickerField(
                label = s.dateOfBirth,
                value = state.date?.let { AppFormat.date(it, lang) },
                placeholder = s.selectDate,
                leadingIcon = Icons.Filled.CalendarMonth,
                onClick = { showDatePicker = true },
            )

            // -- Time of birth ------------------------------------------------
            PickerField(
                label = s.timeOfBirth,
                value = when {
                    state.timeUnknown -> t.timeUnknownValue
                    else -> state.time?.let { AppFormat.time(it, is24Hour, lang) }
                },
                placeholder = s.selectTime,
                leadingIcon = Icons.Filled.Schedule,
                enabled = !state.timeUnknown,
                onClick = { showTimePicker = true },
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { state.timeUnknown = !state.timeUnknown },
            ) {
                Checkbox(
                    checked = state.timeUnknown,
                    onCheckedChange = { state.timeUnknown = it },
                )
                Text(
                    s.dontKnowTime,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (state.timeUnknown) {
                Text(
                    t.noonNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // -- Place of birth -----------------------------------------------
            CityPickerField(selected = state.city, onSelect = { state.city = it })
        }
    }

    if (showDatePicker) {
        BirthDatePickerDialog(
            initial = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = { state.date = it; showDatePicker = false },
        )
    }
    if (showTimePicker) {
        BirthTimePickerDialog(
            initial = state.time,
            is24Hour = is24Hour,
            onDismiss = { showTimePicker = false },
            onConfirm = { state.time = it; state.timeUnknown = false; showTimePicker = false },
        )
    }
}

// ---------------------------------------------------------------------------
// Field affordance — a tappable outlined card that reads like a text field.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerField(
    label: String,
    value: String?,
    placeholder: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedCard(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        // Transparent so the date/time pickers read as outlined fields matching
        // the name/place text fields, instead of solid white boxes on the card.
        colors = CardDefaults.outlinedCardColors(containerColor = Color.Transparent),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value ?: placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (value != null) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Date picker
// ---------------------------------------------------------------------------

/** UTC millis of the date whose month the birth-date picker opens on. */
internal fun birthPickerMonthMillis(entered: LocalDate?): Long =
    (entered ?: LocalDate.of(1995, 1, 1)).toEpochDay() * 86_400_000L

/** [system] with 0-9 digits, which is what the number keyboard types into the date field. */
internal fun birthPickerLocale(system: Locale): Locale =
    Locale.Builder().setLocale(system).setUnicodeLocaleKeyword("nu", "latn").build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDatePickerDialog(
    initial: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val s = com.astroveda.app.ui.strings()
    val todayMillis = remember { LocalDate.now().toEpochDay() * 86_400_000L }
    val configuration = LocalConfiguration.current
    val pickerLocale = birthPickerLocale(configuration.locales[0])
    val pickerState = remember {
        DatePickerState(
            locale = pickerLocale,
            initialSelectedDateMillis = initial?.let { it.toEpochDay() * 86_400_000L },
            initialDisplayedMonthMillis = birthPickerMonthMillis(initial),
            yearRange = 1900..LocalDate.now().year,
            // Birth dates cannot be in the future.
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
                override fun isSelectableYear(year: Int) = year <= LocalDate.now().year
            },
        )
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        onConfirm(
                            Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate(),
                        )
                    }
                },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text(s.ok) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } },
    ) {
        CompositionLocalProvider(
            LocalConfiguration provides Configuration(configuration).apply { setLocale(pickerLocale) },
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    todayContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    currentYearContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                title = null,
                headline = {
                    Text(
                        text = pickerState.selectedDateMillis
                            ?.let { AppFormat.date(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate(), AstroSettings.language) }
                            ?: s.selectDate,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier
                            .semantics { liveRegion = LiveRegionMode.Polite }
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                    )
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Time picker
// ---------------------------------------------------------------------------

/** [system] with text no larger than 100%: the picker's hour and minute boxes have a fixed size. */
internal fun timePickerDensity(system: Density): Density =
    Density(system.density, system.fontScale.coerceAtMost(1f))

internal fun timePickerTypography(app: Typography): Typography =
    app.copy(displayLarge = app.displayLarge.copy(letterSpacing = 0.sp))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthTimePickerDialog(
    initial: LocalTime?,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val s = com.astroveda.app.ui.strings()
    val context = LocalContext.current
    val language = AstroSettings.language
    val appLanguageContext = remember(context, language) {
        context.createConfigurationContext(
            Configuration(context.resources.configuration).apply { setLocale(AppFormat.locale(language)) },
        )
    }
    val halves = if (is24Hour) null else AppFormat.dayHalves(language)
    val pickerState = rememberTimePickerState(
        initialHour = initial?.hour ?: 12,
        initialMinute = initial?.minute ?: 0,
        is24Hour = is24Hour || halves != null,
    )
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    s.timeOfBirth,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                ) {
                    CompositionLocalProvider(
                        LocalDensity provides timePickerDensity(LocalDensity.current),
                        LocalContext provides appLanguageContext,
                        LocalConfiguration provides appLanguageContext.resources.configuration,
                    ) {
                        MaterialTheme(typography = timePickerTypography(MaterialTheme.typography)) {
                            TimePicker(state = pickerState)
                        }
                    }
                }
                if (halves != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(halves.first to false, halves.second to true).forEach { (label, afternoon) ->
                            val selected = (pickerState.hour >= 12) == afternoon
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.clickable {
                                    pickerState.hour = pickerState.hour % 12 + if (afternoon) 12 else 0
                                },
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text(s.cancel) }
                    TextButton(
                        onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) },
                    ) { Text(s.ok) }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// City picker — debounced search over the bundled India atlas
// ---------------------------------------------------------------------------

/**
 * City search field over the bundled India atlas. Emits the text field (which
 * takes [modifier]) followed by its result list, so place it in a Column.
 * [onSelect] receives the picked [City], or null as soon as the user edits or
 * clears the text.
 */
@Composable
fun CityPickerField(
    selected: City?,
    onSelect: (City?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = com.astroveda.app.ui.strings().placeOfBirth,
) {
    var query by remember { mutableStateOf(selected?.label ?: "") }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val t = BirthText.current()
    val language = AstroSettings.language
    val resultsView = remember { BringIntoViewRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(selected) { selected?.let { query = it.label } }

    // Debounce: only hit the atlas after the user pauses typing, and never while
    // a city is already chosen. Runs off the main thread via Cities.search.
    val atlasReady = Cities.ready
    LaunchedEffect(query, selected, atlasReady) {
        if (selected != null || query.isBlank() || query.length < 2) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        kotlinx.coroutines.delay(220)
        results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            Cities.search(query).map { NativeCityNames.localized(it, language) }
        }
        searching = false
    }

    LaunchedEffect(results, searching, query.length >= 2, selected) {
        if (selected == null && query.length >= 2) {
            kotlinx.coroutines.delay(150)
            resultsView.bringIntoView()
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it; onSelect(null) },
        label = { Text(label) },
        placeholder = { Text(t.cityPlaceholder) },
        singleLine = true,
        leadingIcon = {
            Icon(Icons.Filled.LocationOn, contentDescription = null)
        },
        trailingIcon = {
            when {
                selected != null -> Icon(
                    Icons.Filled.Check,
                    contentDescription = t.selected,
                    tint = MaterialTheme.colorScheme.primary,
                )
                query.isNotBlank() -> TextButton(onClick = { query = ""; onSelect(null) }) {
                    Icon(Icons.Filled.Clear, contentDescription = t.clear)
                }
            }
        },
        modifier = modifier.fillMaxWidth(),
    )

    if (selected == null && query.length >= 2) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).bringIntoViewRequester(resultsView),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            shape = RoundedCornerShape(8.dp),
        ) {
            when {
                searching -> ResultHint(t.searching)
                results.isEmpty() -> ResultHint(t.noPlace)
                else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                    results.forEach { c ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(c)
                                    query = c.label
                                    focusManager.clearFocus()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(c.name, style = MaterialTheme.typography.bodyLarge)
                            if (c.state.isNotBlank()) {
                                Text(
                                    c.state,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultHint(text: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Normal,
        )
    }
}
