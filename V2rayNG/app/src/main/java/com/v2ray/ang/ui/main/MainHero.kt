package com.v2ray.ang.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.extension.toTrafficString
import com.v2ray.ang.handler.MeasurementStore
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.ServerIntel
import com.v2ray.ang.util.CountryFlag
import com.v2ray.ang.ui.compose.colorPing
import com.v2ray.ang.ui.compose.colorPingRed
import kotlinx.coroutines.delay

/**
 * Model 1 hero: big glass connect disc, selected-server card, ping /
 * connection-time stats and the one-tap best-server action.
 * All actions go through the existing MainAction contract.
 */
@Composable
fun MainHero(
    uiState: MainUiState,
    displayText: String,
    onAction: (MainAction) -> Unit,
    onOpenLab: () -> Unit = {},
    onOpenSecurity: () -> Unit = {},
) {
    val isRunning = uiState.isRunning
    val discScale by animateFloatAsState(
        targetValue = if (isRunning) 1.03f else 1f,
        label = "connectDiscScale"
    )
    val primary = MaterialTheme.colorScheme.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(168.dp)
                .scale(discScale)
                .clip(CircleShape)
                .background(primary.copy(alpha = if (isRunning) 0.10f else 0.05f))
                .border(
                    width = 1.dp,
                    color = primary.copy(alpha = if (isRunning) 0.65f else 0.40f),
                    shape = CircleShape
                )
                .clickable { onAction(MainAction.ToggleService) }
                .semantics {
                    role = Role.Button
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_power_24dp),
                    contentDescription = stringResource(
                        if (isRunning) R.string.acc_stop else R.string.acc_start
                    ),
                    tint = if (isRunning) primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(52.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                uiState.isTesting -> displayText
                isRunning -> stringResource(R.string.x_connected)
                else -> stringResource(R.string.x_ready_to_connect)
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = if (isRunning) stringResource(R.string.x_tap_to_disconnect)
            else stringResource(R.string.x_tap_to_connect),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(16.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = isRunning) { onAction(MainAction.TestCurrentServer) },
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(primary.copy(alpha = 0.14f))
                        .border(1.dp, primary.copy(alpha = 0.35f), CircleShape),
                    Alignment.Center
                ) {
                    Text(
                        text = CountryFlag.flagForRemarks(uiState.selectedServerName),
                        fontSize = 20.sp
                    )
                }
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.x_selected_server),
                        style = MaterialTheme.typography.labelMedium,
                        color = primary
                    )
                    Text(
                        text = uiState.selectedServerName.ifBlank {
                            stringResource(R.string.x_no_server_selected)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (uiState.selectedServerType.isNotBlank()) {
                        Text(
                            text = uiState.selectedServerType,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                DelayText(delayMillis = uiState.selectedDelayMillis)
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeroStatCard(
                label = stringResource(R.string.x_ping),
                modifier = Modifier.weight(1f)
            ) {
                DelayText(delayMillis = uiState.selectedDelayMillis)
            }
            HeroStatCard(
                label = stringResource(R.string.x_connection_time),
                modifier = Modifier.weight(1f)
            ) {
                ConnectionTimeText(connectedSinceMillis = uiState.connectedSinceMillis)
            }
        }

        // Session traffic: accumulated by the daemon-process stats poller
        // (the only core-counter reader) and published through multi-process
        // MMKV. Poll that here; never query core counters from the UI.
        var sessionDownloadBytes by remember { mutableLongStateOf(0L) }
        var sessionUploadBytes by remember { mutableLongStateOf(0L) }
        LaunchedEffect(isRunning) {
            if (!isRunning) {
                sessionDownloadBytes = 0L
                sessionUploadBytes = 0L
            } else {
                while (true) {
                    val (download, upload) = MmkvManager.decodeSessionTraffic()
                    sessionDownloadBytes = download
                    sessionUploadBytes = upload
                    delay(1_000L)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeroStatCard(
                label = stringResource(R.string.x_download),
                iconRes = R.drawable.ic_download_24dp,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = sessionDownloadBytes.toTrafficString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HeroStatCard(
                label = stringResource(R.string.x_upload),
                iconRes = R.drawable.ic_upload_24dp,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = sessionUploadBytes.toTrafficString(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !uiState.isTesting) {
                    onAction(MainAction.SelectBestServer)
                }
                .semantics { role = Role.Button },
            shape = RoundedCornerShape(999.dp),
            color = primary
        ) {
            Row(
                modifier = Modifier.padding(vertical = 13.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_flash_on_24dp),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.x_best_server),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        RankingProfileChips()
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeroNavCard(
                title = stringResource(R.string.x_lab),
                subtitle = stringResource(R.string.x_lab_sub),
                modifier = Modifier.weight(1f),
                onClick = onOpenLab
            )
            HeroNavCard(
                title = stringResource(R.string.x_security),
                subtitle = stringResource(R.string.x_security_sub),
                modifier = Modifier.weight(1f),
                onClick = onOpenSecurity
            )
        }
        Spacer(Modifier.height(10.dp))
        HeroToggleRow(
            title = stringResource(R.string.x_data_saver),
            subtitle = stringResource(R.string.x_data_saver_sub),
            checked = uiState.dataSaverEnabled,
            onCheckedChange = { onAction(MainAction.SetDataSaver(it)) }
        )
        Spacer(Modifier.height(10.dp))
        HeroToggleRow(
            title = stringResource(R.string.x_notification),
            subtitle = stringResource(R.string.x_notification_sub),
            checked = uiState.notificationEnabled,
            onCheckedChange = { onAction(MainAction.SetNotificationEnabled(it)) }
        )
    }
}

@Composable
private fun HeroToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (checked) primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.size(10.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = primary,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    }
}

@Composable
private fun HeroStatCard(
    label: String,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.size(5.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(3.dp))
            content()
        }
    }
}

@Composable
private fun DelayText(delayMillis: Long) {
    when {
        delayMillis > 0L -> Text(
            text = stringResource(R.string.server_test_delay_value, delayMillis),
            style = MaterialTheme.typography.titleMedium,
            color = colorPing
        )

        delayMillis < 0L -> Text(
            text = "—",
            style = MaterialTheme.typography.titleMedium,
            color = colorPingRed
        )

        else -> Text(
            text = "—",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConnectionTimeText(connectedSinceMillis: Long?) {
    var nowMillis by remember(connectedSinceMillis) {
        mutableLongStateOf(System.currentTimeMillis())
    }
    LaunchedEffect(connectedSinceMillis) {
        while (connectedSinceMillis != null) {
            nowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val text = if (connectedSinceMillis == null) {
        "—"
    } else {
        val totalSeconds = ((nowMillis - connectedSinceMillis) / 1_000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3_600L
        val minutes = (totalSeconds % 3_600L) / 60L
        val seconds = totalSeconds % 60L
        if (hours > 0L) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%02d:%02d".format(minutes, seconds)
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
}


@Composable
private fun RankingProfileChips() {
    var profile by remember { mutableStateOf(MeasurementStore.rankingProfile()) }
    val options = listOf(
        ServerIntel.RankingProfile.BALANCED to R.string.x_rank_balanced,
        ServerIntel.RankingProfile.LOW_LATENCY to R.string.x_rank_low_latency,
        ServerIntel.RankingProfile.STABILITY to R.string.x_rank_stability,
        ServerIntel.RankingProfile.LOW_DATA to R.string.x_rank_low_data,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, labelRes) ->
            val selected = profile == value
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        profile = value
                        MeasurementStore.setRankingProfile(value)
                    }
                    .semantics { role = Role.Button },
                shape = RoundedCornerShape(999.dp),
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Text(
                    text = stringResource(labelRes),
                    modifier = Modifier.padding(vertical = 8.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HeroNavCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clickable { onClick() }
            .semantics { role = Role.Button },
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
