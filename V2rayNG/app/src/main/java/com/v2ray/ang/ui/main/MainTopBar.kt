package com.v2ray.ang.ui.main

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.v2ray.ang.R
import com.v2ray.ang.ui.compose.AppTopBar
import com.v2ray.ang.ui.compose.verticalScrollbar

/**
 * Model 1 top bar: transparent over the petrol gradient, small quiet
 * wordmark, glass circular icon buttons. Search behavior and every
 * action are unchanged.
 */
@Composable
fun MainTopBar(
    isLoading: Boolean,
    showSearch: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onMenuClick: () -> Unit,
    onAction: (MainAction) -> Unit,
    onMoreMenuAction: (MainMoreMenuAction) -> Unit
) {
    var showImportMenu by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val importMenuScrollState = rememberScrollState()
    val moreMenuScrollState = rememberScrollState()
    val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarHeight = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val maxMenuHeight = LocalConfiguration.current.screenHeightDp.dp - statusBarHeight - navBarHeight - 20.dp
    val menuShape = RoundedCornerShape(24.dp)
    val menuColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f)

    AppTopBar(
        title = stringResource(R.string.app_name),
        onBackClick = {},
        isLoading = isLoading,
        isSearchActive = showSearch,
        searchQuery = searchQuery,
        onSearchQueryChange = onSearchQueryChange,
        onSearchClose = onSearchClose,
        searchPlaceholder = stringResource(R.string.menu_item_search),
        containerColor = Color.Transparent,
        titleTextStyle = MaterialTheme.typography.titleSmall.copy(
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.4.sp
        ),
        navigationIcon = {
          Box(modifier = Modifier.padding(start = 12.dp)) {
            if (showSearch) {
                GlassIconButton(
                    iconRes = R.drawable.ic_arrow_back_24dp,
                    contentDescription = stringResource(R.string.acc_back),
                    onClick = onSearchClose
                )
            } else {
                GlassIconButton(
                    iconRes = R.drawable.ic_menu_24dp,
                    contentDescription = stringResource(R.string.acc_open_menu),
                    onClick = onMenuClick
                )
            }
          }
        },
        actions = {
            Row(
                modifier = Modifier.padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!showSearch) {
                    GlassIconButton(
                        iconRes = R.drawable.ic_search_24dp,
                        contentDescription = stringResource(R.string.acc_search),
                        onClick = { onSearchToggle(true) }
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    GlassIconButton(
                        iconRes = R.drawable.ic_add_24dp,
                        contentDescription = stringResource(R.string.acc_add),
                        onClick = { showImportMenu = true }
                    )
                    DropdownMenu(
                        expanded = showImportMenu,
                        onDismissRequest = { showImportMenu = false },
                        scrollState = importMenuScrollState,
                        shape = menuShape,
                        containerColor = menuColor,
                        shadowElevation = 12.dp,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .heightIn(max = maxMenuHeight)
                            .verticalScrollbar(importMenuScrollState)
                    ) {
                        ImportMenuContent(
                            onAction = { action ->
                                showImportMenu = false
                                onAction(action)
                            }
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    GlassIconButton(
                        iconRes = R.drawable.ic_more_vert_24dp,
                        contentDescription = stringResource(R.string.acc_more),
                        onClick = { showMenu = true }
                    )
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        scrollState = moreMenuScrollState,
                        shape = menuShape,
                        containerColor = menuColor,
                        shadowElevation = 12.dp,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .heightIn(max = maxMenuHeight)
                            .verticalScrollbar(moreMenuScrollState)
                    ) {
                        MoreMenuContent { action ->
                            showMenu = false
                            onMoreMenuAction(action)
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun GlassIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit
) {
    // A plain Box, not IconButton: IconButton enforces a 48dp minimum that
    // inflated the glass circle and clipped it at the screen edge.
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                CircleShape
            )
            .clickable { onClick() }
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
    }
}
