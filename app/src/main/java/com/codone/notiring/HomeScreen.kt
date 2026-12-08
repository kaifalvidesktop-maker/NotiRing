package com.codone.notiring

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HomeScreen(store: Store, tick: Int) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(store.masterOn) }
    val listener = remember(tick) { Perms.listenerOn(ctx) }
    val rules = remember(tick) { store.rules() }
    var mutedUntil by remember(tick) { mutableStateOf(store.mutedUntil) }
    val muted = mutedUntil > System.currentTimeMillis()
    val today = remember(tick) { store.log().count { it.rang && it.time >= startOfDay() } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("NotiRing", color = C.VioletLight, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Dim("A loud alarm for the messages that matter")

        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Heading("Alarm engine")
                    Dim(if (on) "Active — watching your messengers" else "Paused — no alarms will ring")
                }
                Switch(
                    checked = on, onCheckedChange = { on = it; store.masterOn = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = C.Violet, checkedThumbColor = androidx.compose.ui.graphics.Color.White)
                )
            }
        }

        Panel {
            Heading(if (muted) "Muted until ${fmtClock(mutedUntil)}" else "Quick mute")
            Spacer(Modifier.height(4.dp))
            Dim(if (muted) "Alarms are silenced. Messages are still logged." else "Silence alarms for a while (e.g. meeting, sleep-in).")
            Spacer(Modifier.height(10.dp))
            if (muted) VButton("Unmute now") { store.mutedUntil = 0L; mutedUntil = 0L }
            else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1, 4, 8).forEach { hrs ->
                    OutlinedButton({
                        mutedUntil = System.currentTimeMillis() + hrs * 3_600_000L
                        store.mutedUntil = mutedUntil
                    }) { Text("${hrs}h", color = C.VioletLight) }
                }
            }
        }

        if (!listener) Panel {
            Heading("Notification access is OFF")
            Spacer(Modifier.height(4.dp))
            Dim("Without it, the app cannot see WhatsApp, Messenger, Telegram or imo messages.")
            Spacer(Modifier.height(12.dp))
            VButton("Enable access") { Perms.openListener(ctx) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f)) { Dim("Rules"); Text("${rules.count { it.enabled }}", color = C.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
            Panel(Modifier.weight(1f)) { Dim("Alarms today"); Text("$today", color = C.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold) }
        }

        val recent = remember(tick) { store.log().filter { it.rang }.take(3) }
        if (recent.isNotEmpty()) Panel {
            Heading("Recent alarms")
            Spacer(Modifier.height(6.dp))
            val f = remember { java.text.SimpleDateFormat("dd MMM HH:mm", java.util.Locale.getDefault()) }
            recent.forEach { Dim("${f.format(java.util.Date(it.time))}  •  ${it.app}  •  ${it.title}") }
        }

        VButton("Test alarm", Modifier.fillMaxWidth().height(54.dp)) {
            AlarmService.start(ctx, "NotiRing", "Test alarm", "If you can hear this, everything works.")
        }
    }
}
