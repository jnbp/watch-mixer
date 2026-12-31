package io.github.jnbp.watchmixer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.face.DatePattern
import io.github.jnbp.watchmixer.face.FieldSource
import io.github.jnbp.watchmixer.face.FieldValues
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val DAY = 86_400_000L

/** The settings of a field that shows something of one's own. */
@Composable
fun FieldEditor(model: AppModel, source: FieldSource?) {
    val values = model.library.fields.values
    when (source) {
        FieldSource.OWN_TEXT -> Card(stringResource(R.string.source_own_text), stringResource(R.string.own_text_note, FieldValues.MAX_TEXT)) {
            OutlinedTextField(
                values.text, onValueChange = { model.changeValues(values.copy(text = it.replace("\n", "").take(FieldValues.MAX_TEXT))) },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp), singleLine = true,
            )
        }
        FieldSource.COUNTDOWN -> Card(stringResource(R.string.source_countdown), stringResource(R.string.countdown_note)) { Countdown(values, model::changeValues) }
        FieldSource.OWN_DATE -> Card(stringResource(R.string.source_own_date), null) {
            val today = LocalDate.now()
            Pick(stringResource(R.string.date_format), values.dateText(today), DatePattern.entries, { values.copy(date = it).dateText(today) }) { model.changeValues(values.copy(date = it)) }
        }
        FieldSource.SECOND_ZONE -> Card(stringResource(R.string.source_second_zone), null) {
            val now = ZonedDateTime.now()
            Pick(
                stringResource(R.string.zone_city), FieldValues.city(values.zone), FieldValues.ZONES,
                { "${FieldValues.city(it)}  ${values.copy(zone = it).zoneText(now)}" },
            ) { model.changeValues(values.copy(zone = it)) }
        }
        FieldSource.COUNTER -> Card(stringResource(R.string.source_counter), stringResource(R.string.counter_note)) {
            Amount(stringResource(R.string.counter_goal), values.goal, FieldValues.GOALS) { model.changeValues(values.copy(goal = it)) }
        }
        FieldSource.PHOTO -> Card(stringResource(R.string.surface_photo), stringResource(R.string.photo_note)) {
            val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { model.loadOwnPhoto(it, onDial = false) } }
            if (model.ownPhotoFailed) Note(stringResource(R.string.photo_failed))
            TextButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.photo_load))
            }
        }
        else -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Countdown(values: FieldValues, onChange: (FieldValues) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val day = values.countdown?.let { LocalDate.ofEpochDay(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) }
    TextButton(onClick = { picking = true }, Modifier.padding(horizontal = 8.dp)) { Text(day ?: stringResource(R.string.countdown_pick)) }
    if (!picking) return
    val state = rememberDatePickerState(initialSelectedDateMillis = values.countdown?.let { it * DAY })
    DatePickerDialog(
        onDismissRequest = { picking = false },
        confirmButton = {
            TextButton(onClick = {
                picking = false
                state.selectedDateMillis?.let { onChange(values.copy(countdown = it.floorDiv(DAY))) }
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { picking = false }) { Text(stringResource(android.R.string.cancel)) } },
    ) { DatePicker(state) }
}
