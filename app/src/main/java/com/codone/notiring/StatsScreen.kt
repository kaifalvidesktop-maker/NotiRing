package com.codone.notiring

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

data class DayStat(val label: String, val rang: Int, val silent: Int) { val total get() = rang + silent }

/** Pure statistics over the activity log (unit tested). */
object Stats {
    fun lastDays(log: List<LogEntry>, now: Long, days: Int = 7): List<DayStat> {
        val today = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        return (days - 1 downTo 0).map { back ->
            val from = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) }
            val to = (from.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val inDay = log.filter { it.time >= from.timeInMillis && it.time < to.timeInMillis }
            DayStat(DAY_NAMES[dayIndex(from.get(Calendar.DAY_OF_WEEK))], inDay.count { it.rang }, inDay.count { !it.rang })
        }
    }

    fun topRules(log: List<LogEntry>, limit: Int = 5): List<Pair<String, Int>> =
        log.filter { it.rang }.groupingBy { it.rule.ifBlank { guessName(it.title) } }.eachCount()
            .toList().sortedByDescending { it.second }.take(limit)

    fun byApp(log: List<LogEntry>): List<Pair<String, Int>> =
        log.groupingBy { it.app }.eachCount().toList().sortedByDescending { it.second }

    /** Share of captured messages that rang, 0..100. */
    fun ringPercent(log: List<LogEntry>): Int = if (log.isEmpty()) 0 else log.count { it.rang } * 100 / log.size
}

@Composable
fun StatsScreen(store: Store, tick: Int) {
    val log = remember(tick) { store.log() }
    val week = remember(tick) { Stats.lastDays(log, System.currentTimeMillis()) }
    val top = remember(tick) { Stats.topRules(log) }
    val apps = remember(tick) { Stats.byApp(log) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Stats", color = C.VioletLight, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Captured", "${log.size}", Modifier.weight(1f))
            Tile("Rang", "${log.count { it.rang }}", Modifier.weight(1f))
            Tile("Ring rate", "${Stats.ringPercent(log)}%", Modifier.weight(1f))
        }
        Panel {
            Heading("Last 7 days")
            Dim("violet = rang • dark = silent")
            Spacer(Modifier.height(12.dp))
            BarChart(week)
        }
        Panel {
            Heading("Top rules")
            Spacer(Modifier.height(8.dp))
            if (top.isEmpty()) Dim("No alarms yet.")
            top.forEach { (name, n) -> HBar(name, n, top.first().second) }
        }
        Panel {
            Heading("By messenger")
            Spacer(Modifier.height(8.dp))
            if (apps.isEmpty()) Dim("Nothing captured yet.")
            apps.forEach { (name, n) -> HBar(name, n, apps.first().second) }
        }
    }
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier) {
    Panel(modifier) {
        Dim(label)
        Text(value, color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BarChart(data: List<DayStat>) {
    val max = (data.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        data.forEach { d ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text("${d.total}", color = C.Dim, fontSize = 11.sp)
                Canvas(Modifier.width(22.dp).height(100.dp)) {
                    val total = size.height * d.total / max
                    val rang = size.height * d.rang / max
                    val r = CornerRadius(6f, 6f)
                    if (d.total > 0) drawRoundRect(C.VioletDark, Offset(0f, size.height - total), Size(size.width, total), r)
                    if (d.rang > 0) drawRoundRect(C.Violet, Offset(0f, size.height - rang), Size(size.width, rang), r)
                }
                Text(d.label, color = C.Dim, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun HBar(label: String, value: Int, max: Int) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.Text, fontSize = 13.sp, maxLines = 1, modifier = Modifier.width(96.dp))
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.Card2)) {
            Box(Modifier.fillMaxWidth(value / max.coerceAtLeast(1).toFloat()).fillMaxHeight().background(C.Violet))
        }
        Text("  $value", color = C.Dim, fontSize = 13.sp)
    }
}
