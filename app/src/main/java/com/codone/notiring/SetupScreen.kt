package com.codone.notiring

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat

@Composable
fun SetupScreen(store: Store, tick: Int, onOpen: (String) -> Unit, onReplay: () -> Unit) {
    val ctx = LocalContext.current
    var snooze by remember { mutableIntStateOf(store.snoozeMin) }
    var tone by remember { mutableStateOf(store.ringtone) }
    var ramp by remember { mutableStateOf(store.ramp) }
    var confirmReset by remember { mutableStateOf(false) }
    var quiet by remember { mutableStateOf(store.quietOn) }
    var qStart by remember { mutableIntStateOf(store.quietStart) }
    var qEnd by remember { mutableIntStateOf(store.quietEnd) }
    fun pickTime(cur: Int, set: (Int) -> Unit) =
        TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, cur / 60, cur % 60, true).show()
    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(store.exportJson().toByteArray()) }
            toast("Rules exported")
        } catch (e: Exception) { toast("Export failed") }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            toast("Imported ${store.importJson(text)} rules")
        } catch (e: Exception) { toast("Invalid file") }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            tone = uri?.toString().orEmpty(); store.ringtone = tone
        }
    }
    val toneName = remember(tone) {
        if (tone.isBlank()) "Default alarm"
        else RingtoneManager.getRingtone(ctx, Uri.parse(tone))?.getTitle(ctx) ?: "Custom"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Heading("Permissions")
        PermRow("Notification access", "Read messenger notifications", remember(tick) { Perms.listenerOn(ctx) }) { Perms.openListener(ctx) }
        PermRow("Show notifications", "Required for the alarm banner", remember(tick) { Perms.postOn(ctx) }) { Perms.openPost(ctx) }
        PermRow("Full-screen alert", "Open alarm screen over lock screen", remember(tick) { Perms.fullScreenOn(ctx) }) { Perms.openFullScreen(ctx) }
        PermRow("Unrestricted battery", "Stops the phone from killing the app", remember(tick) { Perms.batteryOk(ctx) }) { Perms.openBattery(ctx) }

        Spacer(Modifier.height(4.dp))
        Heading("Alarm")
        Panel {
            Text("Ringtone", color = C.Text)
            Dim(toneName)
            Spacer(Modifier.height(8.dp))
            OutlinedButton({
                picker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                )
            }) { Text("Choose", color = C.VioletLight) }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Gentle volume ramp", color = C.Text); Dim("Start quiet, reach full volume in ~9s") }
                Switch(
                    checked = ramp, onCheckedChange = { ramp = it; store.ramp = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = C.Violet, checkedThumbColor = Color.White)
                )
            }
        }
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Snooze", color = C.Text); Dim("$snooze min") }
                OutlinedButton({ snooze = (snooze - 1).coerceAtLeast(1); store.snoozeMin = snooze }) { Text("−", color = C.VioletLight, fontSize = 18.sp) }
                Spacer(Modifier.width(8.dp))
                OutlinedButton({ snooze = (snooze + 1).coerceAtMost(30); store.snoozeMin = snooze }) { Text("+", color = C.VioletLight, fontSize = 18.sp) }
            }
        }

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Quiet hours", color = C.Text); Dim("Never ring in this window, whatever the rules say") }
                Switch(
                    checked = quiet, onCheckedChange = { quiet = it; store.quietOn = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = C.Violet, checkedThumbColor = Color.White)
                )
            }
            if (quiet) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton({ pickTime(qStart) { qStart = it; store.quietStart = it } }) { Text("From ${fmtMin(qStart)}", color = C.VioletLight) }
                    OutlinedButton({ pickTime(qEnd) { qEnd = it; store.quietEnd = it } }) { Text("To ${fmtMin(qEnd)}", color = C.VioletLight) }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Heading("Backup")
        Panel {
            Dim("Save your rules to a file or restore them on a new phone.")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ exporter.launch("notiring-rules.json") }) { Text("Export", color = C.VioletLight) }
                OutlinedButton({ importer.launch(arrayOf("application/json", "text/plain", "*/*")) }) { Text("Import", color = C.VioletLight) }
            }
        }

        Spacer(Modifier.height(4.dp))
        Heading("Tools")
        Panel {
            Dim("Test your rules without waiting for a real message, or inspect what the phone sends.")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ onOpen("sim") }) { Text("Rule simulator", color = C.VioletLight) }
                OutlinedButton({ onOpen("diag") }) { Text("Diagnostics", color = C.VioletLight) }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onReplay) { Text("Show setup guide again", color = C.VioletLight) }
        }

        Panel {
            Dim("Remove all rules, logs and settings from this phone.")
            Spacer(Modifier.height(8.dp))
            OutlinedButton({ confirmReset = true }) { Text("Reset all data", color = C.Bad) }
        }

        Spacer(Modifier.height(4.dp))
        OemGuide()
        if (confirmReset) AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = C.Card,
            title = { Heading("Reset everything?") },
            text = { Dim("All rules, the activity log and settings will be deleted. This cannot be undone.") },
            confirmButton = {
                TextButton({ store.resetAll(); confirmReset = false; onReplay() }) { Text("Delete", color = C.Bad) }
            },
            dismissButton = { TextButton({ confirmReset = false }) { Text("Cancel", color = C.Dim) } }
        )
    }
}

@Composable
private fun PermRow(title: String, sub: String, ok: Boolean, onFix: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = C.Text)
                Dim(sub)
            }
            if (ok) Text("✓ OK", color = C.Ok, fontSize = 14.sp) else VButton("Grant", onClick = onFix)
        }
    }
}
