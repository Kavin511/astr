package com.astroveda.app.ui.birth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.astroveda.core.BirthInput
import com.astroveda.app.data.Cities
import com.astroveda.app.data.City

/** Hoisted state for a [BirthEntry] form; [toBirthInput] returns null until valid. */
class BirthEntryState {
    var name by mutableStateOf("")
    var day by mutableStateOf("")
    var month by mutableStateOf("")
    var year by mutableStateOf("")
    var hour by mutableStateOf("")
    var minute by mutableStateOf("")
    var city by mutableStateOf<City?>(null)

    fun toBirthInput(): BirthInput? {
        val d = day.toIntOrNull() ?: return null
        val mo = month.toIntOrNull() ?: return null
        val y = year.toIntOrNull() ?: return null
        val h = hour.toIntOrNull() ?: return null
        val mi = minute.toIntOrNull() ?: return null
        val c = city ?: return null
        if (y !in 1900..2100 || mo !in 1..12 || d !in 1..31 || h !in 0..23 || mi !in 0..59) return null
        return BirthInput(
            year = y, month = mo, day = d, hour = h, minute = mi, second = 0,
            tz = c.tz, lat = c.lat, lon = c.lon, name = name.ifBlank { "Chart" },
        )
    }
}

@Composable
fun rememberBirthEntryState(): BirthEntryState = remember { BirthEntryState() }

@Composable
fun BirthEntry(
    state: BirthEntryState,
    title: String,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = state.name,
                onValueChange = { state.name = it },
                label = { Text("Name (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Date of birth", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(state.day, { state.day = it }, "Day", Modifier.weight(1f))
                NumberField(state.month, { state.month = it }, "Month", Modifier.weight(1f))
                NumberField(state.year, { state.year = it }, "Year", Modifier.weight(1.4f))
            }

            Text("Time of birth (24h)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(state.hour, { state.hour = it }, "Hour", Modifier.weight(1f))
                NumberField(state.minute, { state.minute = it }, "Min", Modifier.weight(1f))
            }

            CityPicker(state)
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> onValueChange(new.filter { it.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun CityPicker(state: BirthEntryState) {
    var query by remember { mutableStateOf(state.city?.label ?: "") }
    var showList by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = query,
        onValueChange = { query = it; state.city = null; showList = true },
        label = { Text("Place of birth") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )

    if (showList && state.city == null && query.isNotBlank()) {
        val results = Cities.search(query)
        Column {
            results.forEach { c ->
                Text(
                    text = c.label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            state.city = c
                            query = c.label
                            showList = false
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                )
            }
        }
    }
}
