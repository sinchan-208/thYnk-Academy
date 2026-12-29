package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AcademyNotification
import com.example.model.AuthSession
import com.example.model.NotificationType
import com.example.model.TabKey
import com.example.ui.components.InstituteLogoImage
import com.example.ui.components.ObsidianChromeOpaqueMatteCard
import com.example.ui.components.OfflineIndicatorBanner
import com.example.ui.components.obsidianChromeBackdrop
import com.example.ui.components.obsidianChromeBarSurface
import com.example.ui.theme.BrandColors
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianChrome

private data class NavTabItem(
    val key: TabKey,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val adminTabs = listOf(
    NavTabItem(TabKey.DASHBOARD, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabItem(TabKey.NOTES, Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    NavTabItem(TabKey.MARKS_ATTENDANCE, Icons.Filled.AssignmentTurnedIn, Icons.Outlined.AssignmentTurnedIn),
    NavTabItem(TabKey.REGISTRATIONS, Icons.Filled.PersonAdd, Icons.Outlined.PersonAdd)
)

private val parentTabs = listOf(
    NavTabItem(TabKey.DASHBOARD, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabItem(TabKey.NOTES, Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook)
)

@Composable
fun AppShell(
    session: AuthSession,
    activeTab: TabKey,
    isOnline: Boolean,
    isSyncingCloud: Boolean,
    notifications: List<AcademyNotification> = emptyList(),
    unreadNotificationsCount: Int = 0,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (TabKey) -> Unit,
    onLogout: () -> Unit,
    onMarkNotificationsRead: () -> Unit = {},
    onClearAllNotifications: () -> Unit = {},
    onSyncCloud: () -> Unit,
    onOpenUploadModal: () -> Unit,
    onSignOutGoogle: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val isAdmin = session is AuthSession.Publisher
    val navItems = if (isAdmin) adminTabs else parentTabs
    var notificationsDialogOpen by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .obsidianChromeBackdrop()
    ) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .obsidianChromeBarSurface()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .height(62.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = BrandColors.PureWhite,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                InstituteLogoImage(
                                    modifier = Modifier
                                        .height(42.dp)
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            if (isAdmin) {
                                Surface(
                                    color = BrandColors.IndigoDyeDeep.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = !isSyncingCloud, onClick = onSyncCloud)
                                        .testTag("admin_sync_button")
                                ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        ) {
                                            if (isSyncingCloud) {
                                                CircularProgressIndicator(
                                                    color = BrandColors.PureWhite,
                                                    strokeWidth = 1.8.dp,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Filled.Sync,
                                                    contentDescription = "Sync all data",
                                                    tint = BrandColors.PureWhite,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                            Text(
                                                text = "SYNC",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandColors.PureWhite,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    color = BrandColors.PureWhite.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (isAdmin) "Admin Portal" else "Parent Portal",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.AquaIce,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                        }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                if (!isAdmin && isSyncingCloud) {
                                    CircularProgressIndicator(
                                        color = BrandColors.AquaIce,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(18.dp)
                                    )
                                }

                                // Notifications bell shown ONLY in Parent Portal (removed from Admin Portal)
                                if (!isAdmin) {
                                    IconButton(
                                        onClick = {
                                            notificationsDialogOpen = true
                                            onMarkNotificationsRead()
                                        },
                                        modifier = Modifier.testTag("notifications_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (unreadNotificationsCount > 0) {
                                                    Badge(
                                                        containerColor = BrandColors.AquaIce,
                                                        contentColor = BrandColors.RoyalNavy
                                                    ) {
                                                        Text(
                                                            text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                                            fontSize = 9.5.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (unreadNotificationsCount > 0) {
                                                    Icons.Filled.Notifications
                                                } else {
                                                    Icons.Filled.NotificationsNone
                                                },
                                                contentDescription = "Notifications",
                                                tint = if (unreadNotificationsCount > 0) BrandColors.AquaIce else BrandColors.PureWhite
                                            )
                                        }
                                    }
                                }

                                // Minimized simple Logout icon button
                                IconButton(
                                    onClick = onLogout,
                                    modifier = Modifier.testTag("switch_role_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Logout",
                                        tint = BrandColors.PureWhite
                                    )
                                }
                            }
                        }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .obsidianChromeBarSurface()
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                                navItems.forEach { item ->
                                    val selected = activeTab == item.key
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { onSelectTab(item.key) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.key.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.key.shortLabel,
                                                fontSize = 11.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = BrandColors.RoyalNavy,
                                            selectedTextColor = BrandColors.AquaIce,
                                            indicatorColor = BrandColors.AquaIce,
                                            unselectedIconColor = BrandColors.PureWhite.copy(alpha = 0.78f),
                                            unselectedTextColor = BrandColors.PureWhite.copy(alpha = 0.78f)
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${item.key.name.lowercase()}")
                                    )
                                }
                            }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .obsidianChromeBarSurface()
                    ) {
                        Row {
                            NavigationRail(
                                containerColor = Color.Transparent,
                                modifier = Modifier
                                    .width(220.dp)
                                    .padding(vertical = 16.dp, horizontal = 12.dp)
                            ) {
                                navItems.forEach { item ->
                                    val selected = activeTab == item.key
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { onSelectTab(item.key) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.key.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = item.key.label,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = BrandColors.RoyalNavy,
                                            selectedTextColor = BrandColors.AquaIce,
                                            indicatorColor = BrandColors.AquaIce,
                                            unselectedIconColor = BrandColors.PureWhite.copy(alpha = 0.78f),
                                            unselectedTextColor = BrandColors.PureWhite.copy(alpha = 0.78f)
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                HorizontalDivider(color = BrandColors.AquaIce.copy(alpha = 0.30f))
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isAdmin) "Admin Mode" else "Parent View",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.AquaIce,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = if (isAdmin) {
                                        "Manage students & staff, upload Excel/PDF sheets, edit attendance, marks, notes, and admissions."
                                    } else {
                                        "Read-Only: Child's Academic & Attendance Report and Protected Class Notes"
                                    },
                                    fontSize = 11.sp,
                                    color = BrandColors.PureWhite.copy(alpha = 0.80f),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        content(PaddingValues(0.dp))
                    }
                }
            } else {
                content(innerPadding)
            }
        }

        OfflineIndicatorBanner(
            isOnline = isOnline,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = if (useRail) 16.dp else 88.dp)
        )
    }

    if (!isAdmin && notificationsDialogOpen) {
        NotificationsFeedDialog(
            notifications = notifications,
            isAdmin = false,
            onClearAll = onClearAllNotifications,
            onDismiss = { notificationsDialogOpen = false }
        )
    }
}

@Composable
private fun NotificationsFeedDialog(
    notifications: List<AcademyNotification>,
    isAdmin: Boolean,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianChromeOpaqueMatteCard(
            shape = RoundedCornerShape(22.dp),
            shadowElevation = 14.dp,
            borderWidth = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianChrome.darkChromeMatteGradient(alpha = 1.0f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notifications & Live Updates",
                                style = MaterialTheme.typography.titleMedium,
                                color = BrandColors.PureWhite
                            )
                            Text(
                                text = if (isAdmin) {
                                    "Recent attendance, marks, and new notes alerts broadcast across batches"
                                } else {
                                    "Daily attendance, weekly test marks, and new chapter notes"
                                },
                                fontSize = 11.5.sp,
                                color = BrandColors.AquaIce
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (notifications.isNotEmpty()) {
                                TextButton(
                                    onClick = onClearAll,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("clear_all_notifications_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ClearAll,
                                        contentDescription = null,
                                        tint = BrandColors.AquaIce,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Clear All",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandColors.AquaIce
                                    )
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close notifications",
                                    tint = BrandColors.PureWhite
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = BrandColors.OutlineStrong)

                if (notifications.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = BrandColors.InkMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No recent updates yet.",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BrandColors.InkPrimary
                        )
                        Text(
                            text = "New attendance entries, updated test scores, and newly uploaded chapter notes appear here automatically.",
                            fontSize = 12.sp,
                            color = BrandColors.InkSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(
                            items = notifications,
                            key = { it.id },
                            contentType = { "notification_item" }
                        ) { notif ->
                            val (badgeIcon, badgeColor, badgeBg) = when (notif.type) {
                                NotificationType.ATTENDANCE -> Triple(
                                    Icons.Filled.CalendarMonth,
                                    BrandColors.EmeraldDark,
                                    BrandColors.EmeraldSurface
                                )
                                NotificationType.MARKS -> Triple(
                                    Icons.Filled.EditNote,
                                    BrandColors.AmberDark,
                                    BrandColors.YellowLateSurface
                                )
                                NotificationType.NOTES -> Triple(
                                    Icons.AutoMirrored.Filled.MenuBook,
                                    BrandColors.DeepNavy,
                                    BrandColors.AquaIce
                                )
                            }
                            Surface(
                                color = BrandColors.InputCream,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(badgeBg)
                                    ) {
                                        Icon(
                                            imageVector = badgeIcon,
                                            contentDescription = null,
                                            tint = badgeColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = notif.type.label.uppercase(),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeColor
                                            )
                                            Text(
                                                text = notif.createdDateLabel,
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 10.5.sp,
                                                color = BrandColors.InkMuted
                                            )
                                        }
                                        Text(
                                            text = notif.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandColors.InkPrimary
                                        )
                                        Text(
                                            text = notif.message,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = BrandColors.InkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
