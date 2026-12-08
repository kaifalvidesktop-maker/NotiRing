package com.codone.notiring

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Per-manufacturer steps that stop the system from killing the alarm service. */
private data class Oem(val key: String, val name: String, val steps: List<String>)

private val OEMS = listOf(
    Oem("xiaomi", "Xiaomi / Redmi / POCO", listOf(
        "Settings → Apps → Manage apps → NotiRing → Autostart: ON",
        "Battery saver → No restrictions",
        "Recent apps: long-press NotiRing card → Lock")),
    Oem("oppo", "Oppo / Realme / OnePlus", listOf(
        "Settings → Battery → App battery management → NotiRing → Allow background activity",
        "Enable Auto-launch for NotiRing",
        "Recent apps: pull card down to Lock")),
    Oem("vivo", "Vivo / iQOO", listOf(
        "Settings → Battery → Background power consumption → NotiRing → Allow",
        "i Manager → App manager → Autostart: ON")),
    Oem("samsung", "Samsung", listOf(
        "Settings → Battery → Background usage limits → Never sleeping apps → add NotiRing",
        "Settings → Apps → NotiRing → Battery → Unrestricted")),
    Oem("huawei", "Huawei / Honor", listOf(
        "Settings → Battery → App launch → NotiRing → Manage manually (allow all 3)",
        "Lock NotiRing in recent apps")),
    Oem("tecno", "Tecno / Infinix / itel", listOf(
        "Phone Master → Auto-start management → NotiRing: ON",
        "Settings → Battery → App power saving → NotiRing: No restriction"))
)

@Composable
fun OemGuide() {
    val ctx = LocalContext.current
    val me = Build.MANUFACTURER.lowercase()
    val mine = OEMS.firstOrNull { me.contains(it.key) || (it.key == "oppo" && (me.contains("realme") || me.contains("oneplus"))) }
        ?: OEMS.firstOrNull { it.key == "tecno" && (me.contains("infinix") || me.contains("itel")) }

    Heading("Keep it alive")
    Panel {
        if (mine == null) {
            Text("Your phone (${Build.MANUFACTURER}) usually needs no extra steps.", color = C.Text)
            Dim("If alarms stop after some hours, set battery to Unrestricted for NotiRing.")
        } else {
            Text(mine.name, color = C.VioletLight)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                mine.steps.forEachIndexed { i, step -> Dim("${i + 1}. $step") }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            {
                try {
                    ctx.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                } catch (_: Exception) {}
            },
            Modifier.padding(top = 2.dp)
        ) { Text("Open app settings", color = C.VioletLight) }
    }
}
