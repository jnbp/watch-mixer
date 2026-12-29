package io.github.jnbp.watchmixer.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.jnbp.watchmixer.AppModel
import io.github.jnbp.watchmixer.GuideStep
import io.github.jnbp.watchmixer.R
import io.github.jnbp.watchmixer.data.DeviceNotes

@Composable
fun SettingsPage(model: AppModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val backup = remember { DeviceNotes(context).backupTime }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(pagePadding()), Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back)) }
            Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)
        }
        Card(
            stringResource(R.string.backup),
            if (backup == null) stringResource(R.string.backup_never) else stringResource(R.string.backup_last, moment(context, backup)),
        ) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), Arrangement.spacedBy(10.dp)) {
                for (title in listOfNotNull(R.string.backup_looks, R.string.backup_fields, R.string.backup_plan, R.string.backup_own_font.takeIf { model.hasOwnFont }, R.string.backup_own_photo.takeIf { model.hasOwnPhoto })) Item(R.drawable.ic_backup, stringResource(title))
            }
            Note(stringResource(R.string.backup_text))
            Wide(stringResource(R.string.backup_open)) { openBackupSettings(context) }
        }
        Card(stringResource(R.string.mixer), null) { PartsMove(model) }
        Card(stringResource(R.string.guide_repeat), stringResource(R.string.guide_repeat_text)) {
            Wide(stringResource(R.string.guide_start)) { onBack(); model.guideTo(GuideStep.START) }
        }
    }
}

@Composable
fun PartsMove(model: AppModel) = Option(stringResource(R.string.parts_move), stringResource(R.string.parts_move_text), model.partsMove) { model.partsMove = it }

@Composable
private fun Item(@DrawableRes icon: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(painterResource(icon), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
    Text(text)
}

@Composable
private fun Wide(text: String, onClick: () -> Unit) =
    FilledTonalButton(onClick, Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 6.dp)) { Text(text) }

private fun moment(context: Context, time: Long): String =
    DateUtils.getRelativeDateTimeString(context, time, DateUtils.DAY_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0).toString()

/** Not every phone has a page for the backup alone, so the settings themselves follow. */
private fun openBackupSettings(context: Context) {
    for (action in listOf("android.settings.BACKUP_AND_RESET_SETTINGS", Settings.ACTION_SETTINGS)) {
        try {
            return context.startActivity(Intent(action))
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
}
