package com.codone.notiring

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/** "What if" tester: type a fake notification, see which rule would ring and why others would not. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SimScreen(store: Store, tick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val now = remember { Calendar.getInstance() }
    var pkg by remember { mutableStateOf(Messenger.WHATSAPP.pkg) }
    var who by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var minutes by remember { mutableIntStateOf(now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) }
    var day by remember { mutableIntStateOf(dayIndex(now.get(Calendar.DAY_OF_WEEK))) }
    val rules = remember(tick) { store.rules() }

    val matched = Matcher.match(rules, pkg, who, text, minutes, day)
    val label = Messenger.fromPkg(pkg)?.label.orEmpty()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader("Rule simulator", onBack)
        Dim("Pretend a message arrives. Nothing is sent or saved.")

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Messenger.entries.forEach { m ->
                FilterChip(
                    selected = pkg == m.pkg, onClick = { pkg = m.pkg }, label = { Text(m.label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Violet, selectedLabelColor = Color.White)
                )
            }
        }
        OutlinedTextField(who, { who = it }, label = { Text("Notification title (person / group)") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(text, { text = it }, label = { Text("Message text") }, colors = fieldColors(), modifier = Modifier.fillMaxWidth())

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DAY_NAMES.forEachIndexed { i, d -> DayDot(d.take(1), day == i) { day = i } }
        }
        OutlinedButton({
            TimePickerDialog(ctx, { _, h, m -> minutes = h * 60 + m }, minutes / 60, minutes % 60, true).show()
        }) { Text("Time: ${fmtMin(minutes)}", color = C.VioletLight) }

        Panel {
            when {
                who.isBlank() -> Dim("Type a title above to test.")
                store.isMuted() -> { Heading("🔕 Muted"); Dim("Mute is active until ${fmtClock(store.mutedUntil)}.") }
                store.inQuiet(minutes) -> {
                    Heading("🔕 Quiet hours")
                    Dim("Global quiet hours (${fmtMin(store.quietStart)}–${fmtMin(store.quietEnd)}) block every alarm.")
                }
                matched != null -> {
                    Heading("🔔 Would ring")
                    Text("Rule: ${matched.name}", color = C.Ok, fontSize = 15.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton({ AlarmService.start(ctx, label, who, text, matched) }) { Text("Play it now", color = C.VioletLight) }
                }
                else -> { Heading("🔕 Silent"); Dim(Matcher.explain(rules, pkg, who, text, minutes, day)) }
            }
        }

        if (who.isNotBlank() && rules.isNotEmpty()) {
            Heading("Every rule, one by one")
            rules.forEach { r ->
                val reason = Matcher.check(r, pkg, who, text, minutes, day)
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, color = C.Text, modifier = Modifier.weight(1f))
                        Text(if (reason == null) "✓ matches" else "✗ $reason", color = if (reason == null) C.Ok else C.Dim, fontSize = 13.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
