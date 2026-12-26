package com.v2ray.ang.ui.main

import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.R
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MeasurementStore
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.ServerIntel
import com.v2ray.ang.handler.V7Logic
import com.v2ray.ang.handler.V7Store
import com.v2ray.ang.handler.SubscriptionUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.Inet4Address
import java.net.Inet6Address
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v6 Network Lab + Security/Privacy screens. Every number shown comes
 * from real stored measurements, real session counters, or Android
 * networking APIs; unavailable data is labeled, never invented.
 */

@Composable
private fun IntelCard(title: String, content: @Composable () -> Unit) {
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
private fun IntelRow(label: String, value: String) {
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
private fun IntelHeader(titleRes: Int, onBack: () -> Unit) {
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
                "‹  " + stringResource(R.string.x_back),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.size(12.dp))
        Text(
            stringResource(titleRes),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private data class NetInfo(
    val available: Boolean,
    val transport: String,
    val dns: String?,
    val ipv4: Boolean,
    val ipv6: Boolean,
)

private fun readNetInfo(context: Context): NetInfo {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return NetInfo(false, "—", null, false, false)
    val network = cm.activeNetwork
        ?: return NetInfo(false, "—", null, false, false)
    val caps = cm.getNetworkCapabilities(network)
    val transport = when {
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "VPN"
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "موبایل"
        caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "اترنت"
        else -> "نامشخص"
    }
    val link = cm.getLinkProperties(network)
    val dns = link?.dnsServers?.firstOrNull()?.hostAddress
    val addresses = link?.linkAddresses?.map { it.address }.orEmpty()
    return NetInfo(
        available = true,
        transport = transport,
        dns = dns,
        ipv4 = addresses.any { it is Inet4Address },
        ipv6 = addresses.any { it is Inet6Address },
    )
}

@Composable
fun NetworkLabScreen(
    uiState: MainUiState,
    onBack: () -> Unit,
    extraContent: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    var downRate by remember { mutableLongStateOf(0L) }
    var upRate by remember { mutableLongStateOf(0L) }
    var totalDown by remember { mutableLongStateOf(0L) }
    var totalUp by remember { mutableLongStateOf(0L) }
    LaunchedEffect(uiState.isRunning) {
        if (!uiState.isRunning) {
            downRate = 0L; upRate = 0L; totalDown = 0L; totalUp = 0L
        } else {
            var lastDown = -1L
            var lastUp = -1L
            var lastAt = 0L
            while (true) {
                val (down, up) = MmkvManager.decodeSessionTraffic()
                val now = System.currentTimeMillis()
                if (lastDown >= 0L && now > lastAt) {
                    val seconds = (now - lastAt) / 1000.0
                    downRate = ((down - lastDown).coerceAtLeast(0L) / seconds).toLong()
                    upRate = ((up - lastUp).coerceAtLeast(0L) / seconds).toLong()
                }
                lastDown = down; lastUp = up; lastAt = now
                totalDown = down; totalUp = up
                delay(1_000L)
            }
        }
    }
    val netInfo = remember(uiState.isRunning) { readNetInfo(context) }
    val selectedGuid = uiState.selectedGuid
    val history = remember(selectedGuid, uiState.selectedDelayMillis) {
        selectedGuid?.let { MeasurementStore.history(it) }.orEmpty()
    }
    val now = System.currentTimeMillis()
    val health = ServerIntel.healthScore(history, now)
    val jitter = ServerIntel.jitterMillis(history)
    val average = ServerIntel.averageDelay(history)
    val daily = remember { MeasurementStore.dailyTraffic() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IntelHeader(R.string.x_lab, onBack)
        IntelCard("سرعت لحظه‌ای (از شمارنده واقعی هسته)") {
            IntelRow("دانلود", V7Logic.formatSpeed(downRate, V7Store.speedUnit()))
            IntelRow("آپلود", V7Logic.formatSpeed(upRate, V7Store.speedUnit()))
            IntelRow("مجموع این اتصال — دانلود", totalDown.toTrafficString())
            IntelRow("مجموع این اتصال — آپلود", totalUp.toTrafficString())
            IntelRow("وضعیت", if (uiState.isRunning) "متصل" else "قطع")
        }
        IntelCard("شبکه دستگاه") {
            IntelRow("نوع اتصال", netInfo.transport)
            IntelRow("DNS", netInfo.dns ?: "نامشخص")
            IntelRow("IPv4", if (netInfo.ipv4) "دارد" else "ندارد")
            IntelRow("IPv6", if (netInfo.ipv6) "دارد" else "ندارد")
        }
        IntelCard("سلامت سرور انتخاب‌شده") {
            when {
                history.isEmpty() ->
                    Text(
                        "هنوز اندازه‌گیری واقعی برای این سرور ثبت نشده. یه تست پینگ بگیر.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else -> {
                    IntelRow("امتیاز سلامت", "${health ?: "—"} از ۱۰۰")
                    IntelRow(
                        "تازگی داده",
                        when (ServerIntel.freshness(history, now)) {
                            ServerIntel.Freshness.FRESH -> "تازه"
                            ServerIntel.Freshness.STALE -> "قدیمی (بیش از ۲۴ ساعت)"
                            ServerIntel.Freshness.UNMEASURED -> "—"
                        },
                    )
                    IntelRow("میانگین پینگ", average?.let { "${it.toInt()} ms" } ?: "—")
                    IntelRow("جیتر", jitter?.let { "${it.toInt()} ms" } ?: "کمتر از ۲ نمونه")
                    IntelRow(
                        "موفق / ناموفق",
                        "${history.count { it.success }} / ${history.count { !it.success }}",
                    )
                    Spacer(Modifier.height(8.dp))
                    LatencyChart(history)
                }
            }
        }
        IntelCard("مصرف روزانه خود برنامه") {
            if (daily.isEmpty()) {
                Text(
                    "از وقتی این نسخه نصب شده هنوز مصرفی ثبت نشده.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                daily.takeLast(V7Store.graphRangeDays()).reversed().forEach { day ->
                    IntelRow(
                        day.date,
                        "↓ ${day.downloadBytes.toTrafficString()}  ↑ ${day.uploadBytes.toTrafficString()}",
                    )
                }
            }
        }
        DoctorCard(uiState, netInfo, history)
        BackgroundControlsCard()
        extraContent()
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun LatencyChart(history: List<ServerIntel.Measurement>) {
    val primary = MaterialTheme.colorScheme.primary
    val failColor = Color(0xFFE5484D)
    val samples = history.takeLast(30)
    val maxDelay = samples.filter { it.success }.maxOfOrNull { it.delayMillis } ?: 1L
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)),
    ) {
        if (samples.isEmpty()) return@Canvas
        val slot = size.width / samples.size
        samples.forEachIndexed { index, sample ->
            val barWidth = (slot * 0.62f).coerceAtLeast(2f)
            val x = index * slot + (slot - barWidth) / 2f
            if (sample.success) {
                val h = (sample.delayMillis.toFloat() / maxDelay.toFloat()) *
                    (size.height - 12f)
                drawRect(
                    color = primary,
                    topLeft = Offset(x, size.height - 6f - h),
                    size = Size(barWidth, h),
                )
            } else {
                drawRect(
                    color = failColor,
                    topLeft = Offset(x, size.height - 14f),
                    size = Size(barWidth, 8f),
                )
            }
        }
    }
    Text(
        "هر ستون = یه تست واقعی؛ قرمز = ناموفق",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DoctorCard(
    uiState: MainUiState,
    netInfo: NetInfo,
    history: List<ServerIntel.Measurement>,
) {
    val selected = remember(uiState.selectedGuid) {
        uiState.selectedGuid?.let { MmkvManager.decodeServerConfig(it) }
    }
    val diagnoses = ServerIntel.diagnose(
        ServerIntel.DoctorInput(
            isRunning = uiState.isRunning,
            hasSelectedServer = selected != null,
            selectedIssues = selected?.let { ServerIntel.validate(it) }.orEmpty(),
            recentFailures = history.takeLast(10).count { !it.success },
            recentSuccesses = history.takeLast(10).count { it.success },
            networkAvailable = netInfo.available,
            dnsAvailable = netInfo.dns != null,
            lastDelayMillis = uiState.selectedDelayMillis,
        ),
    )
    IntelCard("پزشک شبکه (محلی، بدون اینترنت)") {
        diagnoses.forEach { diagnosis ->
            val (title, steps) = doctorText(diagnosis.code)
            Text(
                title + "  ·  اطمینان: " + when (diagnosis.confidence) {
                    ServerIntel.Confidence.HIGH -> "بالا"
                    ServerIntel.Confidence.MEDIUM -> "متوسط"
                    ServerIntel.Confidence.LOW -> "کم"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                steps,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            "تشخیص قانون‌محور روی خود گوشی است و قطعی نیست؛ هیچ داده‌ای به بیرون فرستاده نمی‌شود.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun doctorText(code: String): Pair<String, String> = when (code) {
    "no_network" -> "شبکه‌ای در دسترس نیست" to
        "داده موبایل یا وای‌فای را چک کن؛ بدون شبکه هیچ سروری وصل نمی‌شود."
    "no_server_selected" -> "سروری انتخاب نشده" to
        "از تب سرورها یکی را انتخاب کن یا «بهترین سرور» را بزن."
    "invalid_config" -> "کانفیگ سرور ناقص است" to
        "آدرس، پورت یا مشخصات ورود این سرور مشکل دارد؛ اشتراک را به‌روز کن یا سرور دیگری انتخاب کن."
    "insecure_tls" -> "TLS ناامن فعال است" to
        "این سرور بررسی گواهی را خاموش کرده؛ امنیت اتصال کمتر است. اگر انتخاب داری، سرور دیگری بگیر."
    "dns_unavailable" -> "DNS دیده نمی‌شود" to
        "ممکن است نام دامنه‌ها حل نشود؛ یک بار قطع و وصل کن یا شبکه را عوض کن."
    "server_unstable" -> "این سرور ناپایدار است" to
        "بیشتر تست‌های اخیرش ناموفق بوده؛ با پروفایل «پایداری» بهترین سرور را بگیر."
    "high_latency" -> "پینگ بالاست" to
        "سرور فعلی کند پاسخ می‌دهد؛ پروفایل «کم‌پینگ» را امتحان کن."
    "looks_healthy" -> "ظاهراً سالم است" to
        "نشانه خرابی از داده‌های واقعی دیده نمی‌شود."
    else -> "متصل نیستی" to "دکمه اتصال را بزن؛ اگر وصل نشد دوباره اینجا را چک کن."
}

@Composable
private fun BackgroundControlsCard() {
    val context = LocalContext.current
    var autoUpdate by remember {
        mutableStateOf(
            MmkvManager.decodeSubscriptions().any { it.subscription.autoUpdate },
        )
    }
    var autoTest by remember {
        mutableStateOf(
            MmkvManager.decodeSettingsBool(
                AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, false,
            ),
        )
    }
    var richNotification by remember {
        mutableStateOf(MmkvManager.decodeSettingsBool(AppConfig.PREF_X_NOTIFICATION, true))
    }
    IntelCard("کنترل پس‌زمینه و صرفه‌جویی") {
        IntelToggleRow(
            "آپدیت خودکار اشتراک‌ها",
            "خاموش = هیچ دانلود پس‌زمینه‌ای برای اشتراک‌ها",
            autoUpdate,
        ) { enabled ->
            autoUpdate = enabled
            MmkvManager.decodeSubscriptions().forEach { sub ->
                sub.subscription.autoUpdate = enabled
                MmkvManager.encodeSubscription(sub.guid, sub.subscription)
                if (enabled) SubscriptionUpdater.syncOne(context, sub.guid)
                else SubscriptionUpdater.cancelOne(context, sub.guid)
            }
        }
        IntelToggleRow(
            "تست خودکار بعد از آپدیت اشتراک",
            "خاموش = بعد از آپدیت، تست همه سرورها اینترنت نمی‌سوزاند",
            autoTest,
        ) { enabled ->
            autoTest = enabled
            MmkvManager.encodeSettings(
                AppConfig.PREF_AUTO_TEST_AFTER_UPDATE_SUBSCRIPTION, enabled,
            )
        }
        IntelToggleRow(
            "اعلان کامل سرعت و مصرف",
            "خاموش = اعلان کمینه اجباری اندروید",
            richNotification,
        ) { enabled ->
            richNotification = enabled
            MmkvManager.encodeSettings(AppConfig.PREF_X_NOTIFICATION, enabled)
        }
        Text(
            "این کنترل‌ها سرعت اتصال را کم نمی‌کنند؛ فقط فعالیت پس‌زمینه را مدیریت می‌کنند.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IntelToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SecurityScreen(uiState: MainUiState, onBack: () -> Unit) {
    val context = LocalContext.current
    var refreshTick by remember { mutableLongStateOf(0L) }
    val subscriptions = remember(refreshTick) { MmkvManager.decodeSubscriptions() }
    val serverCount = remember(refreshTick) { MmkvManager.decodeAllServerList().size }
    var storageBytes by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(refreshTick) {
        storageBytes = withContext(Dispatchers.IO) {
            dirSize(context.filesDir) + dirSize(context.cacheDir)
        }
    }
    val permissions = remember {
        runCatching {
            val info = context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_PERMISSIONS,
            )
            info.requestedPermissions?.toList().orEmpty()
        }.getOrDefault(emptyList())
    }
    val selected = remember(uiState.selectedGuid) {
        uiState.selectedGuid?.let { MmkvManager.decodeServerConfig(it) }
    }
    val issues = selected?.let { ServerIntel.validate(it) }.orEmpty()
    val dateFormat = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IntelHeader(R.string.x_security, onBack)
        IntelCard("سرور انتخاب‌شده") {
            if (selected == null) {
                Text("سروری انتخاب نشده.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                IntelRow("نام", selected.remarks.ifBlank { "—" })
                IntelRow("پروتکل", selected.configType.name)
                if (issues.isEmpty()) {
                    Text(
                        "هشدار امنیتی برای این کانفیگ نیست.",
                        color = MaterialTheme.colorScheme.primary,
                    )
                } else {
                    issues.forEach { issue ->
                        Text(
                            "⚠ " + when (issue) {
                                ServerIntel.Issue.INSECURE_TLS ->
                                    "بررسی گواهی TLS خاموش است (insecure)"
                                ServerIntel.Issue.NO_SNI ->
                                    "SNI مشخص نیست؛ ممکن است فیلتر راحت‌تر شناسایی‌اش کند"
                                ServerIntel.Issue.MISSING_SERVER -> "آدرس سرور خالی است"
                                ServerIntel.Issue.BAD_PORT -> "پورت نامعتبر است"
                                ServerIntel.Issue.MISSING_CREDENTIAL ->
                                    "مشخصات ورود (UUID/رمز) خالی است"
                            },
                            color = Color(0xFFFFB020),
                        )
                    }
                }
            }
        }
        IntelCard("اشتراک‌ها") {
            if (subscriptions.isEmpty()) {
                Text("اشتراکی ثبت نشده.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            subscriptions.forEach { sub ->
                val meta = MeasurementStore.subMeta(sub.guid)
                Text(
                    sub.subscription.remarks,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                )
                IntelRow("آدرس", ServerIntel.maskUrl(sub.subscription.url))
                IntelRow(
                    "آخرین به‌روزرسانی",
                    if (sub.subscription.lastUpdated > 0L) {
                        dateFormat.format(Date(sub.subscription.lastUpdated))
                    } else "نامشخص",
                )
                if (meta != null) {
                    IntelRow(
                        "تغییرات آخرین آپدیت",
                        "+${meta.added} اضافه، −${meta.removed} حذف، ${meta.kept} ثابت",
                    )
                }
                sub.subscription.usageInfo?.let { usage ->
                    if (usage.total > 0L) {
                        IntelRow(
                            "سهمیه",
                            "${usage.used.toTrafficString()} از ${usage.total.toTrafficString()}",
                        )
                    }
                    if (usage.expire > 0L) {
                        IntelRow(
                            "انقضا",
                            dateFormat.format(Date(usage.expire * 1000L)),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
        IntelCard("داده محلی و حریم خصوصی") {
            IntelRow("سرورهای ذخیره‌شده", serverCount.toString())
            IntelRow("اشتراک‌ها", subscriptions.size.toString())
            IntelRow(
                "حجم داده برنامه",
                if (storageBytes < 0L) "در حال محاسبه…" else storageBytes.toTrafficString(),
            )
            IntelRow("تبلیغات و ردیابی", "هیچ‌کدام")
            IntelRow("ارسال داده به سرور ما", "ندارد؛ همه‌چیز روی گوشی است")
            Spacer(Modifier.height(8.dp))
            IntelActionButton("پاک کردن تاریخچه اندازه‌گیری‌ها") {
                MeasurementStore.clearHistory()
                refreshTick++
            }
            Spacer(Modifier.height(8.dp))
            IntelActionButton("پاک کردن آمار مصرف روزانه") {
                MeasurementStore.clearDailyTraffic()
                refreshTick++
            }
        }
        IntelCard("مجوزهای برنامه") {
            if (permissions.isEmpty()) {
                Text("مجوزی ثبت نشده.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            permissions.forEach { permission ->
                val granted = context.checkSelfPermission(permission) ==
                    PackageManager.PERMISSION_GRANTED
                IntelRow(
                    permission.substringAfterLast('.'),
                    if (granted) "داده شده" else "داده نشده",
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun IntelActionButton(text: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        ),
    ) {
        Text(
            text,
            modifier = Modifier.padding(vertical = 11.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

private fun dirSize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
