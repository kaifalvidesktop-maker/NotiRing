package com.codone.notiring

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.IntentCompat

@Composable
fun RulesScreen(store: Store) {
    var rules by remember { mutableStateOf(store.rules()) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var query by remember { mutableStateOf("") }
    fun reload() { rules = store.rules() }
    val shown = rules.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .sortedWith(compareByDescending<Rule> { it.enabled }.thenBy { it.name.lowercase() })

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (rules.size > 3) OutlinedTextField(
                query, { query = it }, singleLine = true, label = { Text("Search rules") },
                colors = fieldColors(), modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp)
            )
            if (rules.isNotEmpty()) {
                val anyOn = rules.any { it.enabled }
                TextButton(
                    { rules.forEach { store.upsert(it.copy(enabled = !anyOn)) }; reload() },
                    Modifier.padding(horizontal = 8.dp)
                ) { Text(if (anyOn) "Pause all rules" else "Resume all rules", color = C.VioletLight) }
            }
            if (rules.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading("No rules yet")
                    Dim("Tap + to add a person or group that should ring like an alarm, or start from a template:")
                    Spacer(Modifier.height(10.dp))
                    Templates.all.forEach { t ->
                        OutlinedButton({ editing = t.build() }, Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("${t.title}  •  ${t.hint}", color = C.VioletLight, fontSize = 13.sp)
                        }
                    }
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(shown, key = { it.id }) { r ->
                    RuleCard(
                        r,
                        onToggle = { v -> store.upsert(r.copy(enabled = v)); reload() },
                        onEdit = { editing = r },
                        onCopy = { store.upsert(r.copy(id = System.currentTimeMillis(), name = r.name + " copy")); reload() },
                        onDelete = { store.delete(r.id); reload() }
                    )
                }
            }
        }
        FloatingActionButton(
            onClick = { editing = Rule.blank() },
            containerColor = C.Violet, contentColor = Color.White,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
        ) { Icon(Icons.Default.Add, "Add rule") }
    }

    editing?.let { r ->
        RuleDialog(r, onDismiss = { editing = null }, onSave = { saved -> store.upsert(saved); editing = null; reload() })
    }
}

@Composable
private fun RuleCard(r: Rule, onToggle: (Boolean) -> Unit, onEdit: () -> Unit, onCopy: () -> Unit, onDelete: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(r.name, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Dim(r.apps.mapNotNull { Messenger.fromPkg(it)?.label }.joinToString(" • "))
                Text("⏰ ${r.windowText()}  •  ${r.daysText()}", color = C.VioletLight, fontSize = 14.sp)
                if (r.keyword.isNotBlank()) Dim("keyword: ${r.keyword}")
                if (r.optionsText().isNotBlank()) Dim(r.optionsText())
            }
            Switch(
                checked = r.enabled, onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = C.Violet, checkedThumbColor = Color.White)
            )
        }
        Row {
            IconButton(onEdit) { Icon(Icons.Default.Edit, "Edit", tint = C.Dim) }
            IconButton(onCopy) { Icon(Icons.Default.AddCircle, "Duplicate", tint = C.Dim) }
            IconButton(onDelete) { Icon(Icons.Default.Delete, "Delete", tint = C.Bad) }
        }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = C.Violet, unfocusedBorderColor = C.VioletDark,
    focusedLabelColor = C.VioletLight, cursorColor = C.Violet,
    focusedTextColor = C.Text, unfocusedTextColor = C.Text
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleDialog(initial: Rule, onDismiss: () -> Unit, onSave: (Rule) -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var keyword by remember { mutableStateOf(initial.keyword) }
    var exclude by remember { mutableStateOf(initial.exclude) }
    var apps by remember { mutableStateOf(initial.apps) }
    var start by remember { mutableIntStateOf(initial.startMin) }
    var end by remember { mutableIntStateOf(initial.endMin) }
    var allDay by remember { mutableStateOf(initial.allDay) }
    var days by remember { mutableIntStateOf(initial.days) }
    var extra by remember { mutableStateOf(initial.extra) }
    var tone by remember { mutableStateOf(initial.tone) }
    var vibrate by remember { mutableStateOf(initial.vibrate) }
    var volume by remember { mutableFloatStateOf(initial.volume.toFloat()) }
    var snooze by remember { mutableIntStateOf(initial.snooze) }
    var vibPattern by remember { mutableIntStateOf(initial.vibPattern) }
    var voice by remember { mutableIntStateOf(initial.voice) }

    val toneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            tone = uri?.toString().orEmpty()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.Card,
        title = { Heading(if (initial.name.isBlank()) "New rule" else "Edit rule") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Person / group name") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(keyword, { keyword = it }, label = { Text("Keywords (comma = any)") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(exclude, { exclude = it }, label = { Text("Ignore words (optional)") }, singleLine = true, colors = fieldColors())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Messenger.entries.forEach { m ->
                        FilterChip(
                            selected = m.pkg in apps,
                            onClick = { apps = if (m.pkg in apps) apps - m.pkg else apps + m.pkg },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Violet, selectedLabelColor = Color.White)
                        )
                    }
                }
                Dim("Days")
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DAY_NAMES.forEachIndexed { i, d ->
                        DayDot(d.take(1), days and (1 shl i) != 0) { days = days xor (1 shl i) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(allDay, { allDay = it }, colors = CheckboxDefaults.colors(checkedColor = C.Violet))
                    Text("All day", color = C.Text)
                }
                if (!allDay) {
                    SlotRow(start, end, onStart = { start = it }, onEnd = { end = it }, onRemove = null)
                    extra.forEachIndexed { i, sl ->
                        SlotRow(sl.s, sl.e,
                            onStart = { v -> extra = extra.toMutableList().also { it[i] = sl.copy(s = v) } },
                            onEnd = { v -> extra = extra.toMutableList().also { it[i] = sl.copy(e = v) } },
                            onRemove = { extra = extra.toMutableList().also { it.removeAt(i) } })
                    }
                    if (extra.size < 3) TextButton({ extra = extra + Slot(9 * 60, 17 * 60) }) { Text("+ Add time slot", color = C.VioletLight) }
                }

                Dim("Alarm for this rule")
                Dim("Sound: speak \"<name> says <message>\" on repeat")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VOICE_NAMES.forEachIndexed { i, n ->
                        FilterChip(
                            selected = voice == i, onClick = { voice = i }, label = { Text(n) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Violet, selectedLabelColor = Color.White)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ringtone", color = C.Text)
                        Dim(if (tone.isBlank()) "Global default" else toneTitle(ctx, tone))
                    }
                    TextButton({
                        toneLauncher.launch(
                            Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        )
                    }) { Text("Pick", color = C.VioletLight) }
                    if (tone.isNotBlank()) TextButton({ tone = "" }) { Text("Reset", color = C.Dim) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(vibrate, { vibrate = it }, colors = CheckboxDefaults.colors(checkedColor = C.Violet))
                    Text("Vibrate", color = C.Text)
                }
                if (vibrate) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VIB_NAMES.forEachIndexed { i, n ->
                        FilterChip(
                            selected = vibPattern == i, onClick = { vibPattern = i }, label = { Text(n) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Violet, selectedLabelColor = Color.White)
                        )
                    }
                }
                Dim("Volume ${volume.toInt()}%")
                Slider(
                    volume, { volume = it }, valueRange = 20f..100f,
                    colors = SliderDefaults.colors(thumbColor = C.Violet, activeTrackColor = C.Violet, inactiveTrackColor = C.VioletDark)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Snooze", color = C.Text)
                        Dim(if (snooze == 0) "Global default" else "$snooze min")
                    }
                    OutlinedButton({ snooze = (snooze - 1).coerceAtLeast(0) }) { Text("−", color = C.VioletLight) }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton({ snooze = (snooze + 1).coerceAtMost(30) }) { Text("+", color = C.VioletLight) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && apps.isNotEmpty() && days != 0,
                onClick = {
                    val e = if (allDay) start else if (end == start) (end + 1) % 1440 else end
                    onSave(
                        initial.copy(
                            name = name.trim(), keyword = keyword.trim(), exclude = exclude.trim(), apps = apps,
                            startMin = start, endMin = e, days = days,
                            extra = if (allDay) emptyList() else extra.filter { it.s != it.e },
                            tone = tone, vibrate = vibrate, volume = volume.toInt(), snooze = snooze, vibPattern = vibPattern, voice = voice
                        )
                    )
                }
            ) { Text("Save", color = C.VioletLight) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = C.Dim) } }
    )
}

@Composable
private fun SlotRow(start: Int, end: Int, onStart: (Int) -> Unit, onEnd: (Int) -> Unit, onRemove: (() -> Unit)?) {
    val ctx = LocalContext.current
    fun pick(current: Int, set: (Int) -> Unit) =
        TimePickerDialog(ctx, { _, h, m -> set(h * 60 + m) }, current / 60, current % 60, true).show()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton({ pick(start, onStart) }) { Text("From ${fmtMin(start)}", color = C.VioletLight, fontSize = 13.sp) }
        OutlinedButton({ pick(end, onEnd) }) { Text("To ${fmtMin(end)}", color = C.VioletLight, fontSize = 13.sp) }
        if (onRemove != null) IconButton(onRemove) { Icon(Icons.Default.Delete, "Remove slot", tint = C.Bad) }
    }
}

@Composable
internal fun DayDot(label: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape)
            .background(if (on) C.Violet else C.Card2)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (on) Color.White else C.Dim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}
