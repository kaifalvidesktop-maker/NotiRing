package com.codone.notiring

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shows the last raw notifications NotiListener saw, so parsing can be tuned per messenger/version.
 * "Copy all" puts them on the clipboard — paste into a chat with an AI agent to fix parsing.
 */
@Composable
fun DiagScreen(store: Store, tick: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var dumps by remember(tick) { mutableStateOf(store.dumps()) }
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault()) }
    val rules = remember(tick) { store.rules() }

    fun report(): String = buildString {
        appendLine("NotiRing diagnostics — ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.SDK_INT}")
        dumps.forEach {
            appendLine("---")
            appendLine("time=${fmt.format(Date(it.time))} pkg=${it.pkg} summary=${it.summary} category=${it.category}")
            appendLine("title=${it.title}")
            appendLine("conversation=${it.conv}")
            appendLine("senders=${it.senders}")
            appendLine("text=${it.text}")
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ScreenHeader("Diagnostics", onBack)

        Panel {
            StatusLine("Notification access", Perms.listenerOn(ctx))
            StatusLine("Listener connected", NotiListener.connected)
            StatusLine("Alarm engine", store.masterOn, if (store.masterOn) "ON" else "PAUSED")
            StatusLine("Mute", !store.isMuted(), if (store.isMuted()) "until ${fmtClock(store.mutedUntil)}" else "off")
            StatusLine("Active rules", rules.any { it.enabled }, "${rules.count { it.enabled }} / ${rules.size}")
            StatusLine("Captured notifications", dumps.isNotEmpty(), "${dumps.size}")
            if (dumps.isNotEmpty()) StatusLine("Last capture", true, fmt.format(Date(dumps.first().time)))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                ctx.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("NotiRing diagnostics", report()))
                Toast.makeText(ctx, "Copied ${dumps.size} entries", Toast.LENGTH_SHORT).show()
            }) { Text("Copy all", color = C.VioletLight) }
            OutlinedButton({ dumps = store.dumps() }) { Text("Refresh", color = C.VioletLight) }
            OutlinedButton({ store.clearDumps(); dumps = emptyList() }) { Text("Clear", color = C.VioletLight) }
        }

        if (dumps.isEmpty()) Dim("Nothing captured yet. Ask a friend to message you, then press Refresh.")
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(dumps) { d ->
                Panel {
                    Text(
                        (Messenger.fromPkg(d.pkg)?.label ?: d.pkg) + if (d.summary) "  (group summary)" else "",
                        color = C.VioletLight, fontSize = 12.sp
                    )
                    Text("title: ${d.title}", color = C.Text, fontSize = 14.sp)
                    if (d.conv.isNotBlank()) Dim("conversation: ${d.conv}")
                    if (d.senders.isNotBlank()) Dim("senders: ${d.senders}")
                    if (d.text.isNotBlank()) Dim("text: ${d.text.take(100)}")
                    Dim(fmt.format(Date(d.time)) + if (d.category.isNotBlank()) " • ${d.category}" else "")
                }
            }
        }
    }
}
