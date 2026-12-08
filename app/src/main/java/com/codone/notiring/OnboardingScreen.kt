package com.codone.notiring

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val LAST_STEP = 4

/** First-run wizard: explains the app and walks through every permission, then creates a first rule. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(store: Store, tick: Int, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf(setOf(Messenger.WHATSAPP.pkg)) }
    var created by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(C.Bg).systemBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(LAST_STEP + 1) { i ->
                        Box(Modifier.size(if (i == step) 24.dp else 8.dp, 8.dp).background(if (i <= step) C.Violet else C.Card2, CircleShape))
                    }
                }
                TextButton(onDone) { Text("Skip", color = C.Dim) }
            }
            Spacer(Modifier.height(12.dp))

            when (step) {
                0 -> {
                    Text("NotiRing", color = C.VioletLight, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text("Never miss the message that matters.", color = C.Text, fontSize = 20.sp)
                    Dim("NotiRing watches your WhatsApp, Messenger, Telegram and imo notifications. When someone you choose writes to you, it rings like a real alarm — only during the hours you set.")
                    Dim("Everything stays on this phone. Nothing is uploaded.")
                }
                1 -> {
                    val ok = Perms.listenerOn(ctx)
                    Heading("1. Let NotiRing read notifications")
                    Dim("Android asks you to enable this by hand. Find NotiRing in the list and switch it on.")
                    Panel {
                        StatusLine("Notification access", ok)
                        if (!ok) { Spacer(Modifier.height(8.dp)); VButton("Open settings") { Perms.openListener(ctx) } }
                    }
                }
                2 -> {
                    Heading("2. Allow loud alerts")
                    Dim("These let the alarm screen appear over your lock screen.")
                    Panel {
                        val post = Perms.postOn(ctx)
                        StatusLine("Show notifications", post)
                        if (!post) VButton("Allow", Modifier.padding(top = 6.dp)) { Perms.openPost(ctx) }
                        val full = Perms.fullScreenOn(ctx)
                        Spacer(Modifier.height(8.dp))
                        StatusLine("Full-screen alert", full)
                        if (!full) VButton("Allow", Modifier.padding(top = 6.dp)) { Perms.openFullScreen(ctx) }
                    }
                }
                3 -> {
                    Heading("3. Keep it alive")
                    Dim("Some phones stop background apps to save battery. That would silence your alarms.")
                    Panel {
                        val ok = Perms.batteryOk(ctx)
                        StatusLine("Unrestricted battery", ok)
                        if (!ok) VButton("Allow", Modifier.padding(top = 6.dp)) { Perms.openBattery(ctx) }
                    }
                    OemGuide()
                }
                else -> {
                    Heading("4. Your first rule")
                    Dim("Who should ring like an alarm? Use the name exactly as it appears in the notification. It rings 22:00–06:00 by default — you can change this later in Rules.")
                    OutlinedTextField(name, { name = it }, label = { Text("Person or group name") }, singleLine = true, colors = fieldColors(), modifier = Modifier.fillMaxWidth())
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
                    if (created) Text("✓ Rule created", color = C.Ok)
                    else VButton("Create rule") {
                        if (name.isBlank() || apps.isEmpty()) Toast.makeText(ctx, "Enter a name and pick an app", Toast.LENGTH_SHORT).show()
                        else { store.upsert(Rule.blank().copy(name = name.trim(), apps = apps)); created = true }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
            if (step > 0) OutlinedButton({ step-- }, Modifier.weight(1f).height(52.dp)) { Text("Back", color = C.VioletLight) }
            VButton(if (step == LAST_STEP) "Finish" else "Next", Modifier.weight(1f).height(52.dp)) {
                if (step == LAST_STEP) onDone() else step++
            }
        }
    }
}
