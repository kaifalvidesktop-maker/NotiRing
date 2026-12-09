package com.codone.notiring

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

class MainActivity : ComponentActivity() {
    private val tick = mutableIntStateOf(0)
    private val askPost = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 && !Perms.postOn(this)) askPost.launch(Manifest.permission.POST_NOTIFICATIONS)
        val store = Store(this)
        setContent { NotiTheme { Root(store, tick.intValue) } }
    }

    override fun onResume() {
        super.onResume()
        if (Perms.listenerOn(this)) try { // nudge Android to (re)bind the listener
            android.service.notification.NotificationListenerService.requestRebind(
                android.content.ComponentName(this, NotiListener::class.java)
            )
        } catch (_: Exception) {}
        tick.intValue++ // lets screens re-check permissions after returning from Settings
    }
}

private val tabs: List<Pair<String, ImageVector>> = listOf(
    "Home" to Icons.Default.Home,
    "Rules" to Icons.Default.Notifications,
    "Log" to Icons.Default.List,
    "Stats" to Icons.Default.DateRange,
    "Setup" to Icons.Default.Settings
)

@Composable
private fun Root(store: Store, tick: Int) {
    var onboarding by remember { mutableStateOf(!store.onboarded) }
    if (onboarding) OnboardingScreen(store, tick) { store.onboarded = true; onboarding = false }
    else App(store, tick, onReplay = { onboarding = true })
}

@Composable
private fun App(store: Store, tick: Int, onReplay: () -> Unit) {
    var tab by remember { mutableIntStateOf(0) }
    var page by remember { mutableStateOf("") } // "", "sim", "diag"
    BackHandler(enabled = page.isNotEmpty()) { page = "" }

    Scaffold(
        containerColor = C.Bg,
        bottomBar = {
            NavigationBar(containerColor = C.Card) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i; page = "" },
                        icon = { Icon(icon, null) }, label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, indicatorColor = C.Violet,
                            selectedTextColor = C.VioletLight,
                            unselectedIconColor = C.Dim, unselectedTextColor = C.Dim
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when {
                page == "sim" -> SimScreen(store, tick) { page = "" }
                page == "diag" -> DiagScreen(store, tick) { page = "" }
                tab == 0 -> HomeScreen(store, tick)
                tab == 1 -> RulesScreen(store)
                tab == 2 -> LogScreen(store, tick)
                tab == 3 -> StatsScreen(store, tick)
                else -> SetupScreen(store, tick, onOpen = { page = it }, onReplay = onReplay)
            }
        }
    }
}
