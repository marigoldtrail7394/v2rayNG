package com.v2ray.ang.ui.main

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MeasurementStore
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.ServerIntel
import com.v2ray.ang.handler.V7Logic
import com.v2ray.ang.handler.V7Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * v7 screens: history, compare, inspector, profiles, subscriptions,
 * diagnostics, notifications, customize, automation, duplicates and
 * the tools hub. Persian labels are hardcoded in Compose, matching
 * the v6 IntelScreens style. Every number comes from real stored
 * data (V7Store / MeasurementStore / MmkvManager) or a live check;
 * missing data is labeled, never invented. Secrets are never shown:
 * passwords are masked and subscription URLs go through maskUrl.
 */

// ---------------------------------------------------------------------
// Shared private helpers (black/petrol glass cards, like IntelScreens)
// ---------------------------------------------------------------------

@Composable
private fun V7Card(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

@Composable
private fun V7Row(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun V7Header(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            modifier = Modifier.clickable { onBack() },
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Text(
                "‹ بازگشت",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.size(12.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun V7Screen(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        V7Header(title, onBack)
        content()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun V7Button(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(
            alpha = if (enabled) 0.65f else 0.3f,
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 0.45f else 0.15f),
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(vertical = 14.dp),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (enabled) 1f else 0.45f,
            ),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun V7Toggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun V7Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
        },
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun V7ChipRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun V7Empty(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun V7Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun V7StepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        V7Chip("−", selected = false, onClick = onMinus)
        Text(
            valueText,
            modifier = Modifier.padding(horizontal = 12.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
        V7Chip("+", selected = false, onClick = onPlus)
    }
}

private fun v7ShareText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, subject))
    }
}

private fun v7FmtDate(millis: Long): String =
    if (millis <= 0L) "نامشخص"
    else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))

private fun v7FmtDay(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))

private fun v7Today(): String = v7FmtDay(System.currentTimeMillis())

private fun v7FmtDuration(millis: Long): String {
    if (millis <= 0L) return "۰ ثانیه"
    val totalSeconds = millis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0L -> "$hours ساعت و $minutes دقیقه"
        minutes > 0L -> "$minutes دقیقه و $seconds ثانیه"
        else -> "$seconds ثانیه"
    }
}

private fun v7ServerName(guid: String): String {
    V7Store.label(guid)?.takeIf { it.isNotBlank() }?.let { return it }
    val remarks = MmkvManager.decodeServerConfig(guid)?.remarks.orEmpty()
    return remarks.ifBlank { guid.take(8) }
}

private fun v7HealthText(guid: String, now: Long): String {
    val health = ServerIntel.healthScore(MeasurementStore.history(guid), now)
    return health?.let { "سلامت $it از ۱۰۰" } ?: "بدون اندازه‌گیری"
}

private fun v7IssueText(issue: ServerIntel.Issue): String = when (issue) {
    ServerIntel.Issue.MISSING_SERVER -> "آدرس سرور خالی است"
    ServerIntel.Issue.BAD_PORT -> "پورت نامعتبر است"
    ServerIntel.Issue.MISSING_CREDENTIAL -> "مشخصات ورود (UUID/رمز) خالی است"
    ServerIntel.Issue.INSECURE_TLS -> "بررسی گواهی TLS خاموش است (insecure)"
    ServerIntel.Issue.NO_SNI -> "SNI مشخص نیست؛ ممکن است فیلتر راحت‌تر شناسایی‌اش کند"
}

private fun v7StrategyText(strategy: ServerIntel.RankingProfile): String = when (strategy) {
    ServerIntel.RankingProfile.BALANCED -> "متعادل"
    ServerIntel.RankingProfile.LOW_LATENCY -> "کم‌پینگ"
    ServerIntel.RankingProfile.STABILITY -> "پایداری"
    ServerIntel.RankingProfile.LOW_DATA -> "کم‌مصرف"
}

// ---------------------------------------------------------------------
// 1. History
// ---------------------------------------------------------------------

@Composable
fun HistoryScreen(uiState: MainUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshTick by remember { mutableLongStateOf(0L) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var expandedKey by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val sessions = remember(refreshTick) {
        V7Store.sessions().sortedByDescending { it.startMillis }
    }
    val now = System.currentTimeMillis()
    val filtered = sessions.filter { session ->
        val inWindow = when (filter) {
            "today" -> v7FmtDay(session.startMillis) == v7FmtDay(now)
            "week" -> session.startMillis >= now - 7L * 24 * 60 * 60 * 1000
            "month" -> session.startMillis >= now - 30L * 24 * 60 * 60 * 1000
            else -> true
        }
        inWindow && (query.isBlank() ||
            session.serverName.contains(query.trim(), ignoreCase = true))
    }
    val summary = V7Logic.sessionSummary(filtered)

    V7Screen("تاریخچه اتصال", onBack) {
        V7Card("خلاصه") {
            V7Row("تعداد اتصال", summary.first.toString())
            V7Row("مجموع مدت اتصال", v7FmtDuration(summary.second))
            V7Row("مجموع ترافیک", summary.third.toTrafficString())
            if (uiState.isRunning) {
                V7Note("الان متصلی؛ اتصال فعلی بعد از قطع شدن به تاریخچه اضافه می‌شود.")
            }
        }
        V7Card("دقیقه‌های اتصال در ۱۴ روز اخیر") {
            if (sessions.isEmpty()) {
                V7Empty("هنوز اتصالی ثبت نشده؛ بعد از اولین اتصال و قطع، اینجا پر می‌شود.")
            } else {
                HistoryMinutesChart(sessions)
                V7Note("هر ستون = مجموع دقیقه‌های اتصال آن روز؛ سمت راست امروز است.")
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("جستجو بر اساس نام سرور") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        V7ChipRow {
            V7Chip("همه", filter == "all") { filter = "all" }
            V7Chip("امروز", filter == "today") { filter = "today" }
            V7Chip("هفته", filter == "week") { filter = "week" }
            V7Chip("ماه", filter == "month") { filter = "month" }
        }
        if (filtered.isEmpty()) {
            V7Card("اتصال‌ها") {
                V7Empty(
                    if (sessions.isEmpty()) {
                        "تاریخچه‌ای وجود ندارد؛ چیزی برای نمایش نیست."
                    } else {
                        "با این جستجو/فیلتر اتصالی پیدا نشد."
                    },
                )
            }
        } else {
            filtered.forEach { session ->
                val key = session.startMillis.toString() + ":" + session.serverGuid
                val expanded = expandedKey == key
                V7Card(session.serverName.ifBlank { "سرور بدون نام" }) {
                    V7Row("شروع", v7FmtDate(session.startMillis))
                    V7Row("مدت", v7FmtDuration(session.durationMillis))
                    V7Row(
                        "ترافیک",
                        "↓ ${session.downloadBytes.toTrafficString()}  " +
                            "↑ ${session.uploadBytes.toTrafficString()}",
                    )
                    if (expanded) {
                        V7Row("پایان", v7FmtDate(session.endMillis))
                        V7Row("قطعی‌ها", session.interruptions.toString())
                        V7Row("شناسه سرور", session.serverGuid.take(8) + "…")
                    }
                    Spacer(Modifier.height(6.dp))
                    V7Button(if (expanded) "بستن جزئیات" else "جزئیات") {
                        expandedKey = if (expanded) null else key
                    }
                }
            }
        }
        V7Card("خروجی و پاک‌سازی") {
            V7Button("اشتراک‌گذاری CSV", enabled = filtered.isNotEmpty()) {
                v7ShareText(
                    context,
                    "تاریخچه اتصال v2rayNG X",
                    V7Logic.sessionsToCsv(filtered),
                )
            }
            Spacer(Modifier.height(8.dp))
            V7Button("اشتراک‌گذاری JSON", enabled = filtered.isNotEmpty()) {
                v7ShareText(
                    context,
                    "تاریخچه اتصال v2rayNG X",
                    V7Logic.sessionsToJson(filtered),
                )
            }
            Spacer(Modifier.height(8.dp))
            if (confirmClear) {
                V7Note("مطمئنی؟ همه تاریخچه اتصال پاک می‌شود و برگشتی ندارد.")
                Spacer(Modifier.height(6.dp))
                V7Button("بله، همه را پاک کن") {
                    V7Store.clearSessions()
                    confirmClear = false
                    expandedKey = null
                    refreshTick++
                }
                Spacer(Modifier.height(8.dp))
                V7Button("انصراف") { confirmClear = false }
            } else {
                V7Button("پاک کردن تاریخچه", enabled = sessions.isNotEmpty()) {
                    confirmClear = true
                }
            }
        }
    }
}

@Composable
private fun HistoryMinutesChart(sessions: List<V7Logic.SessionRecord>) {
    val primary = MaterialTheme.colorScheme.primary
    val minutesByDay = remember(sessions) {
        val map = mutableMapOf<String, Long>()
        sessions.forEach { session ->
            val day = v7FmtDay(session.startMillis)
            map[day] = (map[day] ?: 0L) + session.durationMillis / 60_000L
        }
        val calendar = Calendar.getInstance()
        val days = mutableListOf<Pair<String, Long>>()
        repeat(14) {
            val day = v7FmtDay(calendar.timeInMillis)
            days += day to (map[day] ?: 0L)
            calendar.add(Calendar.DAY_OF_YEAR, -1)
        }
        days.reversed()
    }
    val maxMinutes = minutesByDay.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
    ) {
        val slot = size.width / minutesByDay.size
        minutesByDay.forEachIndexed { index, (_, minutes) ->
            val barWidth = (slot * 0.62f).coerceAtLeast(2f)
            val x = index * slot + (slot - barWidth) / 2f
            val h = if (minutes <= 0L) {
                3f
            } else {
                (minutes.toFloat() / maxMinutes.toFloat()) * (size.height - 12f)
            }
            drawRect(
                color = primary.copy(alpha = if (minutes <= 0L) 0.25f else 1f),
                topLeft = Offset(x, size.height - 6f - h),
                size = Size(barWidth, h),
            )
        }
    }
    V7Row("بیشترین روز", "$maxMinutes دقیقه")
}

// ---------------------------------------------------------------------
// 2. Compare
// ---------------------------------------------------------------------

@Composable
fun CompareScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onSelectServer: (String) -> Unit,
) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val guids = remember(refreshTick) { MmkvManager.decodeAllServerList() }
    val allHistory = remember(refreshTick) { MeasurementStore.allHistory() }
    val selected = remember(refreshTick) { V7Store.compareSelection() }
    val now = System.currentTimeMillis()
    val ranked = remember(selected, refreshTick) {
        V7Logic.rankComparison(
            selected.map { guid ->
                V7Logic.compareEntry(
                    guid,
                    v7ServerName(guid),
                    allHistory[guid].orEmpty(),
                    now,
                )
            },
        )
    }
    val winner = ranked.firstOrNull()?.takeIf { ranked.size >= 2 && it.health != null }

    V7Screen("مقایسه سرورها", onBack) {
        V7Card("انتخاب سرورها (حداکثر ۴ تا)") {
            if (guids.isEmpty()) {
                V7Empty("سروری ذخیره نشده؛ اول از تب سرورها یا اشتراک، سرور اضافه کن.")
            } else {
                V7Note("برای مقایسه منصفانه، سرورها را اول تست پینگ بگیر؛ بدون اندازه‌گیری، امتیازی ساخته نمی‌شود.")
                Spacer(Modifier.height(6.dp))
                guids.forEach { guid ->
                    val checked = guid in selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked || selected.size < 4) {
                                    V7Store.toggleCompare(guid)
                                    refreshTick++
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = {
                                if (checked || selected.size < 4) {
                                    V7Store.toggleCompare(guid)
                                    refreshTick++
                                }
                            },
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                v7ServerName(guid),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                v7HealthText(guid, now) +
                                    if (guid == uiState.selectedGuid) "  ·  انتخاب فعلی" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (selected.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    V7Button("پاک کردن انتخاب‌ها") {
                        V7Store.clearCompare()
                        refreshTick++
                    }
                }
            }
        }
        V7Card("نتیجه مقایسه") {
            when {
                selected.isEmpty() ->
                    V7Empty("هنوز سروری برای مقایسه انتخاب نشده.")
                selected.size == 1 ->
                    V7Empty("یک سرور دیگر هم انتخاب کن تا مقایسه معنا پیدا کند.")
                else -> {
                    ranked.forEach { entry ->
                        val isWinner = winner != null && entry.guid == winner.guid
                        Text(
                            (if (isWinner) "🏆 " else "") + entry.name,
                            color = if (isWinner) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                        V7Row("سلامت", entry.health?.let { "$it از ۱۰۰" } ?: "بدون اندازه‌گیری")
                        V7Row(
                            "میانگین پینگ",
                            entry.avgDelay?.let { "${it.toInt()} ms" } ?: "—",
                        )
                        V7Row("جیتر", entry.jitter?.let { "${it.toInt()} ms" } ?: "—")
                        V7Row(
                            "نرخ موفقیت",
                            entry.successRate?.let { "${(it * 100).toInt()}٪" } ?: "—",
                        )
                        V7Row("تست‌های ناموفق", entry.failures.toString())
                        V7Row(
                            "آخرین اندازه‌گیری",
                            entry.lastMeasuredAt?.let { v7FmtDate(it) } ?: "هرگز",
                        )
                        V7Row(
                            "اطمینان داده",
                            when (entry.confidence) {
                                "high" -> "بالا"
                                "medium" -> "متوسط"
                                "low" -> "کم"
                                "none" -> "بدون داده"
                                else -> entry.confidence
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    if (winner != null) {
                        V7Button("انتخاب برنده: ${winner.name}") {
                            onSelectServer(winner.guid)
                        }
                    } else {
                        V7Note("برنده‌ای اعلام نمی‌شود؛ داده اندازه‌گیری کافی نیست.")
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 3. Inspector
// ---------------------------------------------------------------------

@Composable
fun InspectorScreen(uiState: MainUiState, guid: String, onBack: () -> Unit) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val profile = remember(guid, refreshTick) { MmkvManager.decodeServerConfig(guid) }
    var labelText by remember(guid, refreshTick) {
        mutableStateOf(V7Store.label(guid).orEmpty())
    }
    var noteText by remember(guid, refreshTick) {
        mutableStateOf(V7Store.note(guid).orEmpty())
    }
    var savedTick by remember { mutableLongStateOf(0L) }
    val now = System.currentTimeMillis()
    val fingerprint = remember(guid, refreshTick) {
        profile?.let { ServerIntel.fingerprint(it) }.orEmpty()
    }
    val duplicateCount = remember(guid, refreshTick) {
        if (fingerprint.isEmpty()) {
            0
        } else {
            MmkvManager.decodeAllServerList().count { other ->
                other != guid &&
                    MmkvManager.decodeServerConfig(other)
                        ?.let { ServerIntel.fingerprint(it) } == fingerprint
            }
        }
    }
    val history = remember(guid, refreshTick) { MeasurementStore.history(guid) }
    val health = ServerIntel.healthScore(history, now)

    V7Screen("بازرس کانفیگ", onBack) {
        if (profile == null) {
            V7Card("کانفیگ") {
                V7Empty("این سرور پیدا نشد؛ شاید حذف شده باشد.")
            }
        } else {
        val issues = ServerIntel.validate(profile)

        V7Card("مشخصات کانفیگ (بدون رمز)") {
            V7Row("نام", profile.remarks.ifBlank { "—" })
            V7Row("پروتکل", profile.configType.name)
            V7Row("سرور", profile.server?.takeIf { it.isNotBlank() } ?: "—")
            V7Row("پورت", profile.serverPort?.takeIf { it.isNotBlank() } ?: "—")
            V7Row("شبکه", profile.network?.takeIf { it.isNotBlank() } ?: "—")
            V7Row("امنیت", profile.security?.takeIf { it.isNotBlank() } ?: "—")
            V7Row("SNI", profile.sni?.takeIf { it.isNotBlank() } ?: "—")
            V7Row(
                "رمز / UUID",
                if (profile.password.isNullOrBlank()) "ندارد" else "•••",
            )
            V7Row("اثر انگشت", fingerprint.take(16) + "…")
            if (guid == uiState.selectedGuid) {
                V7Note("این سرور، انتخاب فعلی توست.")
            }
            if (duplicateCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "⚠ $duplicateCount سرور دیگر دقیقاً همین کانفیگ را دارند (تکراری).",
                    color = Color(0xFFFFB020),
                )
            }
        }
        V7Card("هشدارها") {
            if (issues.isEmpty()) {
                Text(
                    "هشداری برای این کانفیگ نیست.",
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                issues.forEach { issue ->
                    Text("⚠ " + v7IssueText(issue), color = Color(0xFFFFB020))
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
        V7Card("سلامت و سابقه تست") {
            if (history.isEmpty()) {
                V7Empty("هنوز اندازه‌گیری واقعی برای این سرور ثبت نشده.")
            } else {
                V7Row("امتیاز سلامت", health?.let { "$it از ۱۰۰" } ?: "—")
                V7Row(
                    "تازگی داده",
                    when (ServerIntel.freshness(history, now)) {
                        ServerIntel.Freshness.FRESH -> "تازه"
                        ServerIntel.Freshness.STALE -> "قدیمی (بیش از ۲۴ ساعت)"
                        ServerIntel.Freshness.UNMEASURED -> "—"
                    },
                )
                V7Row(
                    "میانگین پینگ",
                    ServerIntel.averageDelay(history)?.let { "${it.toInt()} ms" } ?: "—",
                )
                V7Row(
                    "جیتر",
                    ServerIntel.jitterMillis(history)?.let { "${it.toInt()} ms" }
                        ?: "کمتر از ۲ نمونه",
                )
                V7Row(
                    "موفق / ناموفق",
                    "${history.count { it.success }} / ${history.count { !it.success }}",
                )
                V7Row(
                    "آخرین تست",
                    history.maxOfOrNull { it.atMillis }?.let { v7FmtDate(it) } ?: "—",
                )
            }
        }
        V7Card("برچسب و یادداشت شخصی") {
            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it },
                label = { Text("برچسب (مثلاً: سریع‌ترین)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("یادداشت") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            V7Button("ذخیره برچسب و یادداشت") {
                V7Store.setLabel(guid, labelText.trim().ifBlank { null })
                V7Store.setNote(guid, noteText.trim().ifBlank { null })
                savedTick++
                refreshTick++
            }
            if (savedTick > 0L) {
                Spacer(Modifier.height(6.dp))
                V7Note("ذخیره شد؛ فقط روی همین گوشی می‌ماند.")
            }
        }
        }
    }
}

// ---------------------------------------------------------------------
// 4. Smart profiles
// ---------------------------------------------------------------------

@Composable
fun ProfilesScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onApplyProfile: (V7Logic.SmartProfile) -> Unit,
) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val profiles = remember(refreshTick) { V7Store.profiles() }
    val activeId = remember(refreshTick) { V7Store.activeProfileId() }
    var renaming by remember { mutableStateOf<V7Logic.SmartProfile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    var newStrategy by remember { mutableStateOf(ServerIntel.RankingProfile.BALANCED) }
    var newDataSaver by remember { mutableStateOf(false) }
    var newAutoTest by remember { mutableStateOf(false) }

    V7Screen("پروفایل‌های هوشمند", onBack) {
        V7Note(
            "پروفایل فقط نحوه انتخاب بهترین سرور و رفتارهای همراه را تعیین می‌کند؛ " +
                "اعمالش با دکمه خودت است و هیچ تعویض پنهانی در کار نیست." +
                if (uiState.isRunning) " الان متصلی؛ اعمال پروفایل اتصال فعلی را قطع نمی‌کند." else "",
        )
        if (profiles.isEmpty()) {
            V7Card("پروفایل‌ها") {
                V7Empty("پروفایلی وجود ندارد؛ از پایین یکی بساز یا پیش‌فرض‌ها را برگردان.")
            }
        }
        profiles.forEach { profile ->
            val isActive = profile.id == activeId
            V7Card(profile.name + if (isActive) "  ·  فعال" else "") {
                V7Row("استراتژی", v7StrategyText(profile.strategy))
                V7Row("صرفه‌جویی داده", if (profile.dataSaver) "روشن" else "خاموش")
                V7Row("تست خودکار", if (profile.autoTest) "روشن" else "خاموش")
                profile.pinnedGuid?.takeIf { it.isNotBlank() }?.let { pinned ->
                    V7Row("سرور سنجاق‌شده", v7ServerName(pinned))
                }
                Spacer(Modifier.height(6.dp))
                V7Button(if (isActive) "دوباره اعمال کن" else "اعمال این پروفایل") {
                    V7Store.setActiveProfileId(profile.id)
                    refreshTick++
                    onApplyProfile(profile)
                }
                Spacer(Modifier.height(8.dp))
                V7ChipRow {
                    V7Chip("تکثیر", selected = false) {
                        V7Store.saveProfile(
                            profile.copy(
                                id = "custom-" + System.currentTimeMillis(),
                                name = profile.name + " (کپی)",
                            ),
                        )
                        refreshTick++
                    }
                    V7Chip("تغییر نام", selected = false) {
                        renaming = profile
                        renameText = profile.name
                    }
                    V7Chip("حذف", selected = false) { pendingDeleteId = profile.id }
                }
                if (pendingDeleteId == profile.id) {
                    Spacer(Modifier.height(8.dp))
                    V7Note("این پروفایل حذف شود؟")
                    Spacer(Modifier.height(6.dp))
                    V7Button("بله، حذف کن") {
                        V7Store.deleteProfile(profile.id)
                        if (isActive) V7Store.setActiveProfileId(null)
                        pendingDeleteId = null
                        refreshTick++
                    }
                    Spacer(Modifier.height(8.dp))
                    V7Button("انصراف") { pendingDeleteId = null }
                }
            }
        }
        V7Card("ساخت پروفایل سفارشی") {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("نام پروفایل") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            V7ChipRow {
                ServerIntel.RankingProfile.values().forEach { strategy ->
                    V7Chip(v7StrategyText(strategy), newStrategy == strategy) {
                        newStrategy = strategy
                    }
                }
            }
            V7Toggle(
                "صرفه‌جویی داده",
                "تست و فعالیت پس‌زمینه کمتر",
                newDataSaver,
            ) { newDataSaver = it }
            V7Toggle(
                "تست خودکار",
                "بعد از به‌روزرسانی اشتراک، سرورها تست شوند",
                newAutoTest,
            ) { newAutoTest = it }
            Spacer(Modifier.height(6.dp))
            V7Button("ساخت پروفایل", enabled = newName.isNotBlank()) {
                V7Store.saveProfile(
                    V7Logic.SmartProfile(
                        id = "custom-" + System.currentTimeMillis(),
                        name = newName.trim(),
                        strategy = newStrategy,
                        dataSaver = newDataSaver,
                        autoTest = newAutoTest,
                        pinnedGuid = null,
                    ),
                )
                newName = ""
                refreshTick++
            }
        }
        V7Card("بازنشانی") {
            V7Button("برگرداندن پروفایل‌های پیش‌فرض") {
                V7Store.restoreDefaultProfiles()
                refreshTick++
            }
        }
    }

    renaming?.let { profile ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("تغییر نام پروفایل") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("نام جدید") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = renameText.isNotBlank(),
                    onClick = {
                        V7Store.saveProfile(profile.copy(name = renameText.trim()))
                        renaming = null
                        refreshTick++
                    },
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { renaming = null }) { Text("انصراف") }
            },
        )
    }
}

// ---------------------------------------------------------------------
// 5. Subscriptions dashboard
// ---------------------------------------------------------------------

@Composable
fun SubscriptionsScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onRefreshAll: () -> Unit,
) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val subscriptions = remember(refreshTick) { MmkvManager.decodeSubscriptions() }

    V7Screen("داشبورد اشتراک‌ها", onBack) {
        V7Button("به‌روزرسانی همه اشتراک‌ها", enabled = subscriptions.isNotEmpty()) {
            onRefreshAll()
            refreshTick++
        }
        if (subscriptions.isEmpty()) {
            V7Card("اشتراک‌ها") {
                V7Empty("اشتراکی ثبت نشده؛ از منوی وارد کردن، لینک اشتراک را اضافه کن.")
            }
        }
        subscriptions.forEach { sub ->
            val item = sub.subscription
            val serverCount = remember(sub.guid, refreshTick) {
                MmkvManager.decodeServerList(sub.guid).size
            }
            val intervalHours = remember(sub.guid, refreshTick) {
                V7Store.subIntervalHours(sub.guid)
            }
            val meta = MeasurementStore.subMeta(sub.guid)
            val events = remember(sub.guid, refreshTick) { V7Store.subEvents(sub.guid) }
            V7Card(item.remarks.ifBlank { "اشتراک بدون نام" }) {
                V7Row("آدرس", ServerIntel.maskUrl(item.url))
                V7Row("سرورها", serverCount.toString())
                V7Row(
                    "آخرین به‌روزرسانی",
                    if (item.lastUpdated > 0L) v7FmtDate(item.lastUpdated) else "نامشخص",
                )
                if (item.autoUpdate && item.lastUpdated > 0L) {
                    val effectiveHours = if (intervalHours > 0) {
                        intervalHours.toLong()
                    } else {
                        (item.updateInterval / 60L).coerceAtLeast(1L)
                    }
                    V7Row(
                        "به‌روزرسانی بعدی (تخمینی)",
                        v7FmtDate(item.lastUpdated + effectiveHours * 3_600_000L),
                    )
                } else {
                    V7Row("به‌روزرسانی خودکار", if (item.autoUpdate) "روشن" else "خاموش")
                }
                item.usageInfo?.let { usage ->
                    if (usage.total > 0L) {
                        V7Row(
                            "سهمیه",
                            "${usage.used.toTrafficString()} از ${usage.total.toTrafficString()}",
                        )
                    }
                    if (usage.expire > 0L) {
                        V7Row("انقضا", v7FmtDate(usage.expire * 1000L))
                    }
                }
                if (meta != null) {
                    V7Row(
                        "تغییرات آخرین آپدیت",
                        "+${meta.added} اضافه، −${meta.removed} حذف، ${meta.kept} ثابت",
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "فاصله به‌روزرسانی",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                V7ChipRow {
                    listOf(0 to "پیش‌فرض", 6 to "۶ ساعت", 12 to "۱۲ ساعت", 24 to "۲۴ ساعت")
                        .forEach { (hours, label) ->
                            V7Chip(label, intervalHours == hours) {
                                V7Store.setSubIntervalHours(sub.guid, hours)
                                refreshTick++
                            }
                        }
                }
                if (events.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "سابقه به‌روزرسانی",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    events.takeLast(5).reversed().forEach { (at, ok, summary) ->
                        V7Row(
                            v7FmtDate(at),
                            (if (ok) "✓ " else "✕ ") + summary,
                        )
                    }
                }
            }
        }
        if (uiState.isRunning) {
            V7Note("به‌روزرسانی اشتراک اتصال فعلی را قطع نمی‌کند.")
        }
    }
}

// ---------------------------------------------------------------------
// 6. Diagnostics
// ---------------------------------------------------------------------

private fun v7DiagText(code: String): Triple<String, String, String> = when (code) {
    "network", "no_network", "connectivity", "network_available" -> Triple(
        "شبکه دستگاه",
        "بررسی می‌کند گوشی اصلاً به اینترنت (وای‌فای/موبایل) وصل است یا نه.",
        "اگر خراب بود، داده موبایل یا وای‌فای را چک کن؛ بدون شبکه هیچ سروری وصل نمی‌شود.",
    )
    "dns", "dns_resolution", "dns_unavailable", "dns_resolved" -> Triple(
        "حل نام دامنه (DNS)",
        "یک دامنه واقعی را حل می‌کند و زمانش را اندازه می‌گیرد؛ کندی یا خطا یعنی DNS مشکل دارد.",
        "اگر خراب بود، یک بار قطع و وصل کن یا شبکه را عوض کن.",
    )
    "engine", "engine_running", "core", "vpn_engine" -> Triple(
        "موتور اتصال",
        "نشان می‌دهد هسته v2rayNG الان در حال اجراست یا نه.",
        "اگر خاموش بود و انتظار اتصال داشتی، دکمه اتصال را بزن.",
    )
    "config", "config_valid", "invalid_config", "selected_server",
    "no_server_selected", "has_selected_server" -> Triple(
        "کانفیگ سرور انتخاب‌شده",
        "آدرس، پورت و مشخصات ورود سرور انتخاب‌شده را بررسی می‌کند.",
        "اگر خراب بود، اشتراک را به‌روز کن یا سرور دیگری انتخاب کن.",
    )
    "tls", "insecure_tls", "tls_security", "certificate" -> Triple(
        "امنیت TLS",
        "بررسی می‌کند بررسی گواهی سرور خاموش نشده باشد و SNI مشخص باشد.",
        "اگر هشدار بود، اگر انتخاب داری سرور دیگری بگیر؛ اتصال ناامن‌تر است.",
    )
    "endpoint", "endpoint_delay", "latency", "server_delay" -> Triple(
        "پاسخ سرور",
        "آخرین پینگ واقعی اندازه‌گیری‌شده سرور انتخاب‌شده را نشان می‌دهد.",
        "اگر بالا بود، با پروفایل «کم‌پینگ» بهترین سرور را بگیر.",
    )
    "storage", "free_storage", "disk" -> Triple(
        "فضای ذخیره‌سازی",
        "فضای خالی حافظه داخلی را بررسی می‌کند؛ فضای خیلی کم کار برنامه را مختل می‌کند.",
        "اگر کم بود، فایل‌های اضافی را پاک کن.",
    )
    else -> Triple(
        code,
        "نتیجه بررسی محلی روی خود گوشی است.",
        "اگر وضعیت خراب بود، یک بار قطع و وصل کن و دوباره عیب‌یابی بگیر.",
    )
}

@Composable
fun DiagnosticsScreen(uiState: MainUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<V7Logic.DiagResult>>(emptyList()) }
    var lastRunAt by remember { mutableLongStateOf(0L) }

    V7Screen("عیب‌یابی شبکه", onBack) {
        V7Note(
            "همه بررسی‌ها روی خود گوشی انجام می‌شود؛ فقط برای تست DNS یک دامنه واقعی " +
                "حل می‌شود و هیچ داده‌ای از کانفیگت به بیرون فرستاده نمی‌شود.",
        )
        if (running) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(22.dp))
                Spacer(Modifier.size(10.dp))
                Text(
                    "در حال اجرای بررسی‌های واقعی…",
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        } else {
            V7Button("اجرای عیب‌یابی شبکه") {
                running = true
                scope.launch {
                    val input = withContext(Dispatchers.IO) {
                        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                            as? ConnectivityManager
                        val network = cm?.activeNetwork
                        val caps = network?.let { cm.getNetworkCapabilities(it) }
                        val networkAvailable = network != null &&
                            caps?.hasCapability(
                                NetworkCapabilities.NET_CAPABILITY_INTERNET,
                            ) == true
                        var dnsResolved: Boolean? = null
                        var dnsMillis: Long? = null
                        val dnsStart = System.currentTimeMillis()
                        try {
                            InetAddress.getByName("one.one.one.one")
                            dnsResolved = true
                            dnsMillis = System.currentTimeMillis() - dnsStart
                        } catch (e: Exception) {
                            dnsResolved = false
                            dnsMillis = null
                        }
                        val selected = uiState.selectedGuid
                            ?.let { MmkvManager.decodeServerConfig(it) }
                        val freeStorageMb = runCatching {
                            StatFs(context.filesDir.path).availableBytes /
                                (1024L * 1024L)
                        }.getOrDefault(0L)
                        V7Logic.DiagInput(
                            networkAvailable = networkAvailable,
                            dnsResolved = dnsResolved,
                            dnsMillis = dnsMillis,
                            engineRunning = uiState.isRunning,
                            hasSelectedServer = selected != null,
                            selectedIssues = selected
                                ?.let { ServerIntel.validate(it) }.orEmpty(),
                            endpointDelayMillis = uiState.selectedDelayMillis
                                .takeIf { it > 0L },
                            freeStorageMb = freeStorageMb,
                        )
                    }
                    results = V7Logic.runDiagnostics(input, System.currentTimeMillis())
                    lastRunAt = System.currentTimeMillis()
                    running = false
                }
            }
        }
        if (results.isEmpty() && !running) {
            V7Card("نتیجه") {
                V7Empty("هنوز عیب‌یابی اجرا نشده؛ دکمه بالا را بزن.")
            }
        }
        if (results.isNotEmpty()) {
            V7Card("نتیجه عیب‌یابی — " + v7FmtDate(lastRunAt)) {
                results.forEach { result ->
                    val (icon, color) = when (result.status) {
                        V7Logic.DiagStatus.HEALTHY -> "✓" to Color(0xFF2FBF71)
                        V7Logic.DiagStatus.WARNING -> "⚠" to Color(0xFFFFB020)
                        V7Logic.DiagStatus.FAILED -> "✕" to Color(0xFFE5484D)
                        V7Logic.DiagStatus.NOT_TESTED -> "؟" to
                            MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val (title, explanation, nextAction) = v7DiagText(result.code)
                    Text(
                        "$icon  $title",
                        color = color,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (result.evidence.isNotBlank()) {
                        V7Row("شواهد", result.evidence)
                    }
                    V7Row("زمان بررسی", v7FmtDate(result.atMillis))
                    if (result.status != V7Logic.DiagStatus.HEALTHY) {
                        Text(
                            "قدم بعدی: $nextAction",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                V7Note("تشخیص قانون‌محور و محلی است و قطعی نیست؛ بر اساس همین بررسی‌های واقعی همین لحظه است.")
            }
        }
    }
}

// ---------------------------------------------------------------------
// 7. Notifications
// ---------------------------------------------------------------------

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val kinds = listOf(
        "interruption" to ("قطعی اتصال" to "وقتی اتصال وسط کار قطع می‌شود"),
        "expiry" to ("نزدیک شدن انقضای اشتراک" to "قبل از تمام شدن اشتراک خبرت می‌کند"),
        "refresh_failure" to ("خطای به‌روزرسانی اشتراک" to "وقتی آپدیت اشتراک ناموفق است"),
        "quota" to ("نزدیک شدن سهمیه" to "وقتی مصرف اشتراک به سقف نزدیک می‌شود"),
        "long_session" to ("اتصال خیلی طولانی" to "یادآوری وقتی ساعت‌ها متصلی"),
        "diagnostics" to ("هشدار عیب‌یابی" to "وقتی بررسی سلامت مشکلی پیدا می‌کند"),
    )
    var quietStart by remember(refreshTick) { mutableIntStateOf(V7Store.quietStart()) }
    var quietEnd by remember(refreshTick) { mutableIntStateOf(V7Store.quietEnd()) }
    val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val inQuiet = V7Logic.inQuietHours(currentHour, quietStart, quietEnd)

    V7Screen("اعلان‌ها", onBack) {
        V7Card("انواع هشدار") {
            kinds.forEach { (kind, texts) ->
                var enabled by remember(kind, refreshTick) {
                    mutableStateOf(V7Store.notifEnabled(kind))
                }
                V7Toggle(texts.first, texts.second, enabled) { value ->
                    enabled = value
                    V7Store.setNotifEnabled(kind, value)
                }
            }
        }
        V7Card("ساعات سکوت") {
            V7StepperRow("شروع سکوت", "ساعت $quietStart", onMinus = {
                quietStart = (quietStart + 23) % 24
                V7Store.setQuiet(quietStart, quietEnd)
            }, onPlus = {
                quietStart = (quietStart + 1) % 24
                V7Store.setQuiet(quietStart, quietEnd)
            })
            V7StepperRow("پایان سکوت", "ساعت $quietEnd", onMinus = {
                quietEnd = (quietEnd + 23) % 24
                V7Store.setQuiet(quietStart, quietEnd)
            }, onPlus = {
                quietEnd = (quietEnd + 1) % 24
                V7Store.setQuiet(quietStart, quietEnd)
            })
            Spacer(Modifier.height(6.dp))
            Text(
                if (inQuiet) {
                    "الان (ساعت $currentHour) در ساعت سکوت هستی؛ هشدارها نگه داشته می‌شوند."
                } else {
                    "الان (ساعت $currentHour) در ساعت سکوت نیستی."
                },
                color = MaterialTheme.colorScheme.primary,
            )
        }
        V7Card("چطور کار می‌کند؟") {
            V7Note(
                "صادقانه: این هشدارها پس‌زمینه دائمی ندارند؛ هنگام اتصال، قطع و " +
                    "به‌روزرسانی اشتراک بررسی می‌شوند و ساعات سکوت در همان لحظه رعایت می‌شود. " +
                    "پس ممکن است هشداری دقیقاً سر ساعت نیاید، ولی اینترنت و باتری هم هدر نمی‌رود.",
            )
        }
    }
}

// ---------------------------------------------------------------------
// 8. Customize
// ---------------------------------------------------------------------

@Composable
fun CustomizeScreen(onBack: () -> Unit) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    var accent by remember(refreshTick) { mutableStateOf(V7Store.accent()) }
    var compact by remember(refreshTick) { mutableStateOf(V7Store.compactCards()) }
    var speedUnit by remember(refreshTick) { mutableStateOf(V7Store.speedUnit()) }
    var graphRange by remember(refreshTick) { mutableIntStateOf(V7Store.graphRangeDays()) }
    var haptics by remember(refreshTick) { mutableStateOf(V7Store.haptics()) }
    var animations by remember(refreshTick) { mutableStateOf(V7Store.animations()) }
    val accents = listOf(
        Triple("petrol", "پترولی", Color(0xFF0E7C86)),
        Triple("emerald", "زمردی", Color(0xFF10B981)),
        Triple("cyan", "فیروزه‌ای", Color(0xFF06B6D4)),
        Triple("violet", "بنفش", Color(0xFF8B5CF6)),
        Triple("amber", "کهربایی", Color(0xFFF59E0B)),
    )
    val cards = listOf(
        "speed" to "کارت سرعت",
        "health" to "کارت سلامت سرور",
        "history" to "کارت تاریخچه",
        "subscription" to "کارت اشتراک‌ها",
        "profiles" to "کارت پروفایل‌ها",
        "diagnostics" to "کارت عیب‌یابی",
    )

    V7Screen("شخصی‌سازی", onBack) {
        V7Card("رنگ تأکیدی") {
            V7ChipRow {
                accents.forEach { (key, label, color) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(14.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(color),
                        )
                        Spacer(Modifier.size(6.dp))
                        V7Chip(label, accent == key) {
                            accent = key
                            V7Store.setAccent(key)
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            V7Note("رنگ انتخاب‌شده ذخیره می‌شود و روی لهجه‌های X اعمال می‌شود؛ اگر جایی فوری عوض نشد، با باز کردن دوباره برنامه اعمال شده است.")
        }
        V7Card("چیدمان و نمایش") {
            V7Toggle("کارت‌های فشرده", "فاصله و ارتفاع کمتر کارت‌ها", compact) { value ->
                compact = value
                V7Store.setCompactCards(value)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "واحد نمایش سرعت",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            V7ChipRow {
                V7Chip("بایت", speedUnit == V7Logic.SpeedUnit.BYTES) {
                    speedUnit = V7Logic.SpeedUnit.BYTES
                    V7Store.setSpeedUnit(speedUnit)
                }
                V7Chip("کیلوبایت", speedUnit == V7Logic.SpeedUnit.KB) {
                    speedUnit = V7Logic.SpeedUnit.KB
                    V7Store.setSpeedUnit(speedUnit)
                }
                V7Chip("مگابیت", speedUnit == V7Logic.SpeedUnit.MBPS) {
                    speedUnit = V7Logic.SpeedUnit.MBPS
                    V7Store.setSpeedUnit(speedUnit)
                }
            }
            V7Note(
                "نمونه: " + V7Logic.formatSpeed(1_500_000L, speedUnit),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "بازه نمودار مصرف",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            V7ChipRow {
                listOf(7, 30, 62).forEach { days ->
                    V7Chip("$days روز", graphRange == days) {
                        graphRange = days
                        V7Store.setGraphRangeDays(days)
                    }
                }
            }
        }
        V7Card("حس و حرکت") {
            V7Toggle("لرزش خفیف (هپتیک)", "بازخورد لمسی دکمه‌ها", haptics) { value ->
                haptics = value
                V7Store.setHaptics(value)
            }
            V7Toggle("انیمیشن‌ها", "حرکت‌های نرم رابط کاربری", animations) { value ->
                animations = value
                V7Store.setAnimations(value)
            }
        }
        V7Card("کارت‌های داشبورد") {
            cards.forEach { (key, label) ->
                var visible by remember(key, refreshTick) {
                    mutableStateOf(V7Store.cardVisible(key))
                }
                V7Toggle(label, "", visible) { value ->
                    visible = value
                    V7Store.setCardVisible(key, value)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 9. Automation
// ---------------------------------------------------------------------

@Composable
fun AutomationScreen(onBack: () -> Unit) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    var autoHealth by remember(refreshTick) {
        mutableStateOf(V7Store.autoHealthCheck())
    }
    var healthInterval by remember(refreshTick) {
        mutableIntStateOf(V7Store.healthIntervalHours())
    }
    var trafficWarn by remember(refreshTick) {
        mutableIntStateOf(V7Store.trafficWarnGb())
    }
    var backupDays by remember(refreshTick) {
        mutableIntStateOf(V7Store.backupReminderDays())
    }
    val lastHealth = remember(refreshTick) { V7Store.lastHealthCheckAt() }
    val lastBackup = remember(refreshTick) { V7Store.lastBackupAt() }

    V7Screen("خودکارسازی", onBack) {
        V7Card("بررسی سلامت خودکار") {
            V7Toggle(
                "بررسی سلامت سرورها",
                "وقتی برنامه باز می‌شود یا وصل می‌شوی، اگر وقتش رسیده باشد",
                autoHealth,
            ) { value ->
                autoHealth = value
                V7Store.setAutoHealthCheck(value)
            }
            V7StepperRow("فاصله بررسی", "$healthInterval ساعت", onMinus = {
                healthInterval = (healthInterval - 1).coerceAtLeast(1)
                V7Store.setHealthIntervalHours(healthInterval)
            }, onPlus = {
                healthInterval = (healthInterval + 1).coerceAtMost(72)
                V7Store.setHealthIntervalHours(healthInterval)
            })
            V7Row(
                "آخرین بررسی سلامت",
                if (lastHealth > 0L) v7FmtDate(lastHealth) else "هنوز انجام نشده",
            )
        }
        V7Card("هشدار مصرف") {
            V7StepperRow("هشدار در مصرف", "$trafficWarn گیگابایت", onMinus = {
                trafficWarn = (trafficWarn - 5).coerceAtLeast(0)
                V7Store.setTrafficWarnGb(trafficWarn)
            }, onPlus = {
                trafficWarn = (trafficWarn + 5).coerceAtMost(1000)
                V7Store.setTrafficWarnGb(trafficWarn)
            })
            V7Note("صفر یعنی هشدار مصرف خاموش است.")
        }
        V7Card("یادآوری پشتیبان‌گیری") {
            V7StepperRow("یادآوری هر", "$backupDays روز", onMinus = {
                backupDays = (backupDays - 1).coerceAtLeast(1)
                V7Store.setBackupReminderDays(backupDays)
            }, onPlus = {
                backupDays = (backupDays + 1).coerceAtMost(90)
                V7Store.setBackupReminderDays(backupDays)
            })
            V7Row(
                "آخرین پشتیبان‌گیری ثبت‌شده",
                if (lastBackup > 0L) v7FmtDate(lastBackup) else "هنوز ثبت نشده",
            )
            Spacer(Modifier.height(6.dp))
            V7Button("ثبت پشتیبان‌گیری الان") {
                V7Store.setLastBackupAt(System.currentTimeMillis())
                refreshTick++
            }
            V7Note("این دکمه فقط زمان پشتیبان‌گیری را ثبت می‌کند؛ خودِ خروجی گرفتن از تنظیمات برنامه انجام می‌شود.")
        }
        V7Card("چطور کار می‌کند؟") {
            V7Note(
                "صادقانه: هیچ کار پس‌زمینه سنگینی در کار نیست. بررسی‌ها وقتی برنامه " +
                    "باز می‌شود یا وصل می‌شوی اجرا می‌شوند، نه با بیدار کردن مداوم گوشی؛ " +
                    "برای همین باتری و داده‌ات هدر نمی‌رود.",
            )
        }
    }
}

// ---------------------------------------------------------------------
// 10. Duplicates
// ---------------------------------------------------------------------

@Composable
fun DuplicatesScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    onDeleteServers: (List<String>) -> Unit,
) {
    var refreshTick by remember { mutableLongStateOf(0L) }
    val groups = remember(refreshTick) {
        val profiles = MmkvManager.decodeAllServerList().mapNotNull { guid ->
            MmkvManager.decodeServerConfig(guid)?.let { guid to it }
        }.toMap()
        ServerIntel.duplicateGroups(profiles)
    }
    var pendingGroup by remember { mutableStateOf<List<String>?>(null) }
    var confirmAll by remember { mutableStateOf(false) }
    val totalDuplicates = groups.sumOf { (it.size - 1).coerceAtLeast(0) }

    V7Screen("سرورهای تکراری", onBack) {
        V7Note(
            "تکراری یعنی کانفیگ دقیقاً یکسان (همان آدرس، پورت و مشخصات)، حتی اگر اسم‌ها فرق کنند. " +
                "از هر گروه، اولی نگه داشته می‌شود.",
        )
        if (groups.isEmpty()) {
            V7Card("نتیجه") {
                V7Empty("سرور تکراری پیدا نشد؛ لیستت تمیز است.")
            }
        } else {
            V7Card("خلاصه") {
                V7Row("گروه‌های تکراری", groups.size.toString())
                V7Row("سرورهای اضافی قابل حذف", totalDuplicates.toString())
                Spacer(Modifier.height(6.dp))
                if (confirmAll) {
                    V7Note("همه $totalDuplicates سرور اضافی حذف شوند؟ از هر گروه یکی می‌ماند.")
                    Spacer(Modifier.height(6.dp))
                    V7Button("بله، همه تکراری‌ها را حذف کن") {
                        val plan = groups.flatMap { group ->
                            V7Logic.duplicateDeletePlan(listOf(group), group.first())
                        }
                        confirmAll = false
                        onDeleteServers(plan)
                        refreshTick++
                    }
                    Spacer(Modifier.height(8.dp))
                    V7Button("انصراف") { confirmAll = false }
                } else {
                    V7Button("حذف همه تکراری‌ها") { confirmAll = true }
                }
            }
            groups.forEach { group ->
                V7Card("گروه تکراری — ${group.size} سرور یکسان") {
                    group.forEachIndexed { index, guid ->
                        V7Row(
                            v7ServerName(guid) +
                                if (guid == uiState.selectedGuid) " (انتخاب فعلی)" else "",
                            if (index == 0) "نگه داشته می‌شود" else "حذف می‌شود",
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    if (pendingGroup == group) {
                        V7Note("نسخه‌های اضافی این گروه حذف شوند؟")
                        Spacer(Modifier.height(6.dp))
                        V7Button("بله، حذف کن") {
                            val plan = V7Logic.duplicateDeletePlan(
                                listOf(group),
                                group.first(),
                            )
                            pendingGroup = null
                            onDeleteServers(plan)
                            refreshTick++
                        }
                        Spacer(Modifier.height(8.dp))
                        V7Button("انصراف") { pendingGroup = null }
                    } else {
                        V7Button("حذف نسخه‌های اضافی این گروه") {
                            pendingGroup = group
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 11. Tools hub
// ---------------------------------------------------------------------

@Composable
fun ToolsHubScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    val tools = listOf(
        Triple("history", "تاریخچه اتصال", "اتصال‌های قبلی، نمودار و خروجی CSV/JSON"),
        Triple("compare", "مقایسه سرورها", "تا ۴ سرور را کنار هم بسنج و برنده را انتخاب کن"),
        Triple("inspector", "بازرس کانفیگ", "مشخصات امن کانفیگ، هشدارها، برچسب و یادداشت"),
        Triple("profiles", "پروفایل‌های هوشمند", "استراتژی انتخاب بهترین سرور به سلیقه خودت"),
        Triple("subscriptions", "داشبورد اشتراک‌ها", "سهمیه، انقضا، تغییرات و سابقه به‌روزرسانی"),
        Triple("diagnostics", "عیب‌یابی شبکه", "بررسی واقعی شبکه، DNS، موتور و سرور"),
        Triple("notifications", "اعلان‌ها", "هشدارهای مهم و ساعات سکوت"),
        Triple("customize", "شخصی‌سازی", "رنگ، چیدمان، واحد سرعت و کارت‌های داشبورد"),
        Triple("automation", "خودکارسازی", "بررسی سلامت، هشدار مصرف و یادآوری پشتیبان"),
        Triple("duplicates", "سرورهای تکراری", "کانفیگ‌های یکسان را پیدا و تمیز کن"),
        Triple("security", "امنیت و حریم خصوصی", "هشدارهای کانفیگ، داده محلی و مجوزها"),
    )
    V7Screen("ابزارها", onBack) {
        tools.forEach { (route, title, subtitle) ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(route) },
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "‹",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 12. Lab extras card (integrator inserts into the Lab screen)
// ---------------------------------------------------------------------

@Composable
fun LabExtrasCard(uiState: MainUiState) {
    val context = LocalContext.current
    var samples by remember { mutableStateOf<List<Long>>(emptyList()) }
    var currentRate by remember { mutableLongStateOf(0L) }
    LaunchedEffect(uiState.isRunning) {
        if (!uiState.isRunning) {
            currentRate = 0L
        } else {
            var lastDown = -1L
            var lastUp = -1L
            var lastAt = 0L
            while (true) {
                val (down, up) = MmkvManager.decodeSessionTraffic()
                val now = System.currentTimeMillis()
                if (lastDown >= 0L && now > lastAt) {
                    val seconds = (now - lastAt) / 1000.0
                    val rate = (
                        ((down - lastDown).coerceAtLeast(0L) +
                            (up - lastUp).coerceAtLeast(0L)) / seconds
                        ).toLong()
                    currentRate = rate
                    samples = (samples + rate).takeLast(60)
                }
                lastDown = down
                lastUp = up
                lastAt = now
                delay(1_000L)
            }
        }
    }
    val daily = remember { MeasurementStore.dailyTraffic() }
    val today = v7Today()
    val week = V7Logic.aggregateTraffic(daily, 7, today)
    val month = V7Logic.aggregateTraffic(daily, 30, today)
    val speedUnit = remember { V7Store.speedUnit() }

    V7Card("نمودار سرعت و مصرف دوره‌ای") {
        V7Row(
            "سرعت فعلی (دانلود+آپلود)",
            if (uiState.isRunning) {
                V7Logic.formatSpeed(currentRate, speedUnit)
            } else {
                "قطع"
            },
        )
        Spacer(Modifier.height(6.dp))
        SpeedLineChart(samples)
        V7Note("خط سرعت ۶۰ ثانیه اخیر از شمارنده واقعی هسته؛ هر نقطه یک ثانیه است.")
        Spacer(Modifier.height(6.dp))
        V7Row(
            "۷ روز اخیر",
            "↓ ${week.first.toTrafficString()}  ↑ ${week.second.toTrafficString()}",
        )
        V7Row(
            "۳۰ روز اخیر",
            "↓ ${month.first.toTrafficString()}  ↑ ${month.second.toTrafficString()}",
        )
        Spacer(Modifier.height(8.dp))
        V7Button("اشتراک‌گذاری مصرف روزانه (CSV)", enabled = daily.isNotEmpty()) {
            v7ShareText(
                context,
                "مصرف روزانه v2rayNG X",
                V7Logic.trafficToCsv(daily),
            )
        }
        if (daily.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            V7Note("هنوز مصرف روزانه‌ای ثبت نشده؛ بعد از اتصال و مصرف، اینجا پر می‌شود.")
        }
    }
}

@Composable
private fun SpeedLineChart(samples: List<Long>) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
    ) {
        if (samples.size < 2) return@Canvas
        val maxRate = samples.maxOrNull()?.coerceAtLeast(1L) ?: 1L
        val stepX = size.width / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        samples.forEachIndexed { index, rate ->
            val x = index * stepX
            val y = size.height - 6f -
                (rate.toFloat() / maxRate.toFloat()) * (size.height - 16f)
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = primary, style = Stroke(width = 3f))
    }
}

// ---------------------------------------------------------------------
// 13. Recent servers card
// ---------------------------------------------------------------------

@Composable
fun RecentServersCard(onSelectServer: (String) -> Unit) {
    val recent = remember { V7Store.recentGuids() }
    val now = System.currentTimeMillis()
    V7Card("سرورهای اخیر") {
        if (recent.isEmpty()) {
            V7Empty("هنوز سروری استفاده نشده؛ بعد از اولین اتصال، اینجا می‌آید.")
        } else {
            recent.forEach { guid ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectServer(guid) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            v7ServerName(guid),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            v7HealthText(guid, now),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "انتخاب",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------
// 14. Subscription overview card
// ---------------------------------------------------------------------

@Composable
fun SubscriptionOverviewCard(onOpen: () -> Unit) {
    val subscriptions = remember { MmkvManager.decodeSubscriptions() }
    val serverCount = remember { MmkvManager.decodeAllServerList().size }
    val lastRefresh = subscriptions.maxOfOrNull { it.subscription.lastUpdated } ?: 0L
    val quotaUsed = subscriptions.sumOf { it.subscription.usageInfo?.used ?: 0L }
    val quotaTotal = subscriptions.sumOf { it.subscription.usageInfo?.total ?: 0L }

    V7Card("اشتراک‌ها") {
        if (subscriptions.isEmpty()) {
            V7Empty("اشتراکی ثبت نشده.")
        } else {
            V7Row("تعداد اشتراک‌ها", subscriptions.size.toString())
            V7Row("سرورهای ذخیره‌شده", serverCount.toString())
            V7Row(
                "آخرین به‌روزرسانی",
                if (lastRefresh > 0L) v7FmtDate(lastRefresh) else "نامشخص",
            )
            if (quotaTotal > 0L) {
                V7Row(
                    "سهمیه مجموع",
                    "${quotaUsed.toTrafficString()} از ${quotaTotal.toTrafficString()}",
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        V7Button("داشبورد اشتراک‌ها") { onOpen() }
    }
}
