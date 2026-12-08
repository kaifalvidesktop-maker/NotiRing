package com.codone.notiring

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = C.Card),
        border = BorderStroke(1.dp, C.VioletDark.copy(alpha = 0.5f))
    ) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable fun Heading(text: String) = Text(text, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
@Composable fun Dim(text: String) = Text(text, color = C.Dim, fontSize = 13.sp)

@Composable
fun VButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Button(
    onClick, modifier, shape = RoundedCornerShape(14.dp),
    colors = ButtonDefaults.buttonColors(containerColor = C.Violet, contentColor = Color.White)
) { Text(text) }

fun startOfDay(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Display title of a stored ringtone uri. */
fun toneTitle(ctx: android.content.Context, uri: String): String = try {
    android.media.RingtoneManager.getRingtone(ctx, android.net.Uri.parse(uri))?.getTitle(ctx) ?: "Custom"
} catch (_: Exception) { "Custom" }

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        androidx.compose.material3.TextButton(onBack) { Text("‹ Back", color = C.VioletLight) }
        Heading(title)
    }
}

@Composable
fun StatusLine(label: String, ok: Boolean, detail: String = "") {
    androidx.compose.foundation.layout.Row(Modifier.padding(vertical = 3.dp)) {
        Text(label, color = C.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(if (detail.isNotBlank()) detail else if (ok) "✓" else "✗", color = if (ok) C.Ok else C.Bad, fontSize = 14.sp)
    }
}
