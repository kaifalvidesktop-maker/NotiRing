package com.codone.notiring

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** "Group: Sender" / "Group (3 messages)" → "Group" — best guess of the name to use in a rule. */
fun guessName(title: String) = title.substringBefore(":").substringBefore(" (").trim()

@Composable
fun LogScreen(store: Store, tick: Int) {
    var log by remember(tick) { mutableStateOf(store.log()) }
    val ctx = LocalContext.current
    var draft by remember { mutableStateOf<Rule?>(null) }
    var filter by remember { mutableStateOf(false) } // true = only rang
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val shown = if (filter) log.filter { it.rang } else log

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) { Heading("Activity log"); Dim("${shown.size} of ${log.size} shown (max 500)") }
            OutlinedButton({ filter = !filter }) { Text(if (filter) "All" else "Rang only", color = C.VioletLight) }
            OutlinedButton({
                val body = shown.joinToString("\n") { "${fmt.format(Date(it.time))} | ${it.app} | ${it.title} | ${if (it.rang) "RANG" else "silent: " + it.why}" }
                ctx.startActivity(
                    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, body), "Share log")
                )
            }) { Text("Share", color = C.VioletLight) }
            OutlinedButton({ store.clearLog(); log = emptyList() }) { Text("Clear", color = C.VioletLight) }
        }
        if (shown.isEmpty()) Dim("Nothing captured yet.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown) { e ->
                Panel {
                    Row {
                        Text(e.app, color = C.VioletLight, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(if (e.rang) "🔔 RANG" else "silent", color = if (e.rang) C.Ok else C.Dim, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(e.title, color = C.Text, fontWeight = FontWeight.SemiBold)
                    if (e.text.isNotBlank()) Dim(e.text.take(120))
                    if (!e.rang && e.why.isNotBlank()) Text("Why silent: ${e.why}", color = C.VioletLight, fontSize = 12.sp)
                    if (e.rang && e.rule.isNotBlank()) Text("Rule: ${e.rule}", color = C.Ok, fontSize = 12.sp)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { Dim(fmt.format(Date(e.time))) }
                        if (!e.rang) TextButton({
                            val pkg = Messenger.entries.firstOrNull { it.label == e.app }?.pkg ?: Messenger.WHATSAPP.pkg
                            draft = Rule.blank().copy(name = guessName(e.title), apps = setOf(pkg))
                        }) { Text("Ring for this", color = C.VioletLight) }
                    }
                }
            }
        }
    }

    draft?.let { r ->
        RuleDialog(r, onDismiss = { draft = null }, onSave = { saved -> store.upsert(saved); draft = null })
    }
}
