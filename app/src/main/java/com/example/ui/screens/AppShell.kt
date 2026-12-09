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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.model.AuthSession
import com.example.model.TabKey
import com.example.ui.components.AcademicEmblem
import com.example.ui.components.EmblemVariant
import com.example.ui.components.InstituteWordmark
import com.example.ui.components.OfflineIndicatorBanner
import com.example.ui.theme.BrandColors

private data class NavTabItem(
    val key: TabKey,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val publisherTabs = listOf(
    NavTabItem(TabKey.DASHBOARD, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabItem(TabKey.NOTES, Icons.AutoMirrored.Filled.MenuBook, Icons.Outlined.MenuBook),
    NavTabItem(TabKey.MARKS_ATTENDANCE, Icons.Filled.AssignmentTurnedIn, Icons.Outlined.AssignmentTurnedIn),
    NavTabItem(TabKey.REGISTRATIONS, Icons.Filled.PersonAdd, Icons.Outlined.PersonAdd)
)

private val studentTabs = listOf(
    NavTabItem(TabKey.DASHBOARD, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavTabItem(TabKey.NOTES, Icons.AutoMirrored.Filled.MenuBook, Icons.Outlined.MenuBook)
)

@Composable
fun AppShell(
    session: AuthSession,
    activeTab: TabKey,
    isOnline: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectTab: (TabKey) -> Unit,
    onLogout: () -> Unit,
    onResetSampleData: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val isPublisher = session is AuthSession.Publisher
    val navItems = if (isPublisher) publisherTabs else studentTabs
    var menuOpen by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(BrandColors.WarmParchment)
    ) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            containerColor = BrandColors.WarmParchment,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(
                    color = BrandColors.CardCream,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .height(60.dp)
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BrandColors.Crimson.copy(alpha = 0.12f))
                                        .border(
                                            1.dp,
                                            BrandColors.Crimson.copy(alpha = 0.25f),
                                            RoundedCornerShape(10.dp)
                                        )
                                ) {
                                    AcademicEmblem(size = 22.dp, variant = EmblemVariant.DARK)
                                }
                                Column {
                                    InstituteWordmark(
                                        color = BrandColors.InkPrimary,
                                        fontSize = 17.sp
                                    )
                                    Text(
                                        text = "Beyond Rote",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandColors.InkSecondary,
                                        maxLines = 1
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isPublisher) {
                                    Box {
                                        IconButton(
                                            onClick = { menuOpen = true },
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(BrandColors.InputCream)
                                                .border(
                                                    1.dp,
                                                    BrandColors.OutlineSubtle,
                                                    RoundedCornerShape(10.dp)
                                                )
                                                .testTag("publisher_menu_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.MoreVert,
                                                contentDescription = "Publisher options",
                                                tint = BrandColors.InkPrimary
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false },
                                            modifier = Modifier.background(BrandColors.CardCream)
                                        ) {
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.Filled.RestartAlt,
                                                        contentDescription = null,
                                                        tint = BrandColors.InkSecondary
                                                    )
                                                },
                                                text = {
                                                    Text(
                                                        text = "Reset Sample Data",
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BrandColors.InkPrimary
                                                    )
                                                },
                                                onClick = {
                                                    menuOpen = false
                                                    confirmReset = true
                                                }
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                                        contentDescription = null,
                                                        tint = BrandColors.CrimsonDark
                                                    )
                                                },
                                                text = {
                                                    Text(
                                                        text = "Switch Role / Logout",
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = BrandColors.CrimsonDark
                                                    )
                                                },
                                                onClick = {
                                                    menuOpen = false
                                                    onLogout()
                                                }
                                            )
                                        }
                                    }
                                }

                                OutlinedButton(
                                    onClick = onLogout,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BrandColors.OutlineSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = BrandColors.InputCream,
                                        contentColor = BrandColors.InkPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 40.dp)
                                        .testTag("switch_role_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Switch Role",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BrandColors.OutlineSubtle)
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Surface(
                        color = BrandColors.CardCream,
                        shadowElevation = 4.dp
                    ) {
                        Column {
                            HorizontalDivider(color = BrandColors.OutlineSubtle)
                            NavigationBar(
                                containerColor = BrandColors.CardCream,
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
                                            selectedIconColor = BrandColors.Crimson,
                                            selectedTextColor = BrandColors.Crimson,
                                            indicatorColor = BrandColors.Crimson.copy(alpha = 0.12f),
                                            unselectedIconColor = BrandColors.InkSecondary,
                                            unselectedTextColor = BrandColors.InkSecondary
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${item.key.name.lowercase()}")
                                    )
                                }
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
                    Surface(
                        color = BrandColors.CardCream,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Row {
                            NavigationRail(
                                containerColor = BrandColors.CardCream,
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
                                            selectedIconColor = BrandColors.Crimson,
                                            selectedTextColor = BrandColors.Crimson,
                                            indicatorColor = BrandColors.Crimson.copy(alpha = 0.12f),
                                            unselectedIconColor = BrandColors.InkSecondary,
                                            unselectedTextColor = BrandColors.InkSecondary
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                HorizontalDivider(color = BrandColors.OutlineSubtle)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (isPublisher) "Administrator Mode" else "Student View",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandColors.InkPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Text(
                                    text = if (isPublisher) {
                                        "All marks, attendance, notes, and admission workflows unlocked."
                                    } else {
                                        "Read-Only: Personal Academic and Attendance Report & Study Materials"
                                    },
                                    fontSize = 11.sp,
                                    color = BrandColors.InkSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(1.dp)
                                    .background(BrandColors.OutlineSubtle)
                            )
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

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = BrandColors.CardCream,
            title = {
                Text(
                    text = "Reset Sample Data?",
                    style = MaterialTheme.typography.titleLarge,
                    color = BrandColors.InkPrimary
                )
            },
            text = {
                Text(
                    text = "This restores all batches, students, attendance registers, weekly scores, notes, and registration inquiries back to the default sample dataset.",
                    fontSize = 14.sp,
                    color = BrandColors.InkSecondary
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { confirmReset = false },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = BrandColors.InputCream,
                        contentColor = BrandColors.InkPrimary
                    )
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetSampleData()
                        confirmReset = false
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.Crimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_reset_data_button")
                ) {
                    Text("Reset Data", fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}
