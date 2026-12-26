package com.v2ray.ang.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R

/** Real tabs of the main screen; Settings is a destination, not a tab. */
enum class MainTab { Home, Servers, Lab, History, Security }

/**
 * Model 1 floating pill navigation: frosted-glass bar over the content,
 * petrol selected pill. The drawer stays available from the top bar, so
 * every existing destination remains reachable.
 */
@Composable
fun MainBottomBar(
    selectedTab: MainTab,
    onHomeClick: () -> Unit,
    onServersClick: () -> Unit,
    onLabClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {},
    onSettingsClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        val glassShape = RoundedCornerShape(999.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(glassShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.38f)
                        )
                    )
                )
                .border(
                    BorderStroke(
                        1.dp,
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.22f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            )
                        )
                    ),
                    glassShape
                )
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillNavItem(
                    label = stringResource(R.string.x_home),
                    iconRes = R.drawable.ic_home_24dp,
                    selected = selectedTab == MainTab.Home,
                    modifier = Modifier.weight(1f),
                    onClick = onHomeClick
                )
                PillNavItem(
                    label = stringResource(R.string.x_servers),
                    iconRes = R.drawable.ic_servers_24dp,
                    selected = selectedTab == MainTab.Servers,
                    modifier = Modifier.weight(1f),
                    onClick = onServersClick
                )
                PillNavItem(
                    label = stringResource(R.string.x_lab),
                    iconRes = R.drawable.ic_lab_24dp,
                    selected = selectedTab == MainTab.Lab,
                    modifier = Modifier.weight(1f),
                    onClick = onLabClick
                )
                PillNavItem(
                    label = stringResource(R.string.x_history),
                    iconRes = R.drawable.ic_history_24dp,
                    selected = selectedTab == MainTab.History,
                    modifier = Modifier.weight(1f),
                    onClick = onHistoryClick
                )
                PillNavItem(
                    label = stringResource(R.string.title_settings),
                    iconRes = R.drawable.ic_settings_24dp,
                    selected = false,
                    modifier = Modifier.weight(1f),
                    onClick = onSettingsClick
                )
            }
        }
    }
}

@Composable
private fun PillNavItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.95f),
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.82f)
                            )
                        )
                    )
                } else {
                    Modifier.background(Color.White.copy(alpha = 0.04f))
                }
            )
            .border(
                1.dp,
                if (selected) Color.White.copy(alpha = 0.35f)
                else Color.White.copy(alpha = 0.08f),
                shape
            )
            .clickable { onClick() }
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
