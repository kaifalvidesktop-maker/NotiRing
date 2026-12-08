package com.codone.notiring

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val app = intent.getStringExtra(AlarmService.X_APP).orEmpty()
        val title = intent.getStringExtra(AlarmService.X_TITLE).orEmpty()
        val text = intent.getStringExtra(AlarmService.X_TEXT).orEmpty()
        val rule = intent.getStringExtra(AlarmService.X_RULE).orEmpty()
        val received = fmtClock(System.currentTimeMillis())
        setContent {
            NotiTheme {
                AlarmScreen(app, title, text, rule, received,
                    onStop = { send(AlarmService.ACTION_STOP) },
                    onSnooze = { send(AlarmService.ACTION_SNOOZE) },
                    onGone = { finish() })
            }
        }
    }

    private fun send(action: String) {
        startService(Intent(this, AlarmService::class.java).setAction(action))
        finish()
    }
}

@Composable
private fun AlarmScreen(app: String, title: String, text: String, rule: String, received: String, onStop: () -> Unit, onSnooze: () -> Unit, onGone: () -> Unit) {
    val ringing by AlarmService.ringing.collectAsState()
    LaunchedEffect(ringing) { if (!ringing) onGone() }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val s by pulse.animateFloat(1f, 1.18f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s")

    Column(
        Modifier.fillMaxSize().background(C.Bg).padding(28.dp).systemBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(170.dp).scale(s)
                    .background(Brush.radialGradient(listOf(C.Violet, C.VioletDark, Color.Transparent)), CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Notifications, null, tint = Color.White, modifier = Modifier.size(70.dp)) }
            Text(app.uppercase() + "  •  " + received, color = C.VioletLight, fontSize = 14.sp, letterSpacing = 3.sp)
            if (rule.isNotBlank()) Text("Rule: $rule", color = C.Dim, fontSize = 13.sp)
            Text(title, color = C.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(text, color = C.Dim, fontSize = 16.sp, textAlign = TextAlign.Center, maxLines = 4)
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SlideToStop("Slide to stop  ›››", onDone = onStop)
            OutlinedButton(
                onSnooze, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = C.VioletLight)
            ) { Text("Snooze") }
        }
    }
}
