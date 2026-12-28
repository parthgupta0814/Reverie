package com.parth.reverie.features.admin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.parth.reverie.core.designsystem.components.AppCard
import com.parth.reverie.core.designsystem.components.LoadingState
import com.parth.reverie.core.designsystem.components.PrimaryButton
import com.parth.reverie.core.designsystem.components.SectionHeader
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults
import com.parth.reverie.core.firebase.ProfileAvatar
import com.parth.reverie.domain.models.AdminUserSummary
import com.parth.reverie.domain.models.DailyTrendPoint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

@Composable
fun AdminDashboardRoute(
    onBack: () -> Unit,
    onOpenUserDetail: (String) -> Unit,
    viewModel: AdminDashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isCheckingAuth, uiState.isAuthorized) {
        if (!uiState.isCheckingAuth && !uiState.isAuthorized) {
            onBack()
        }
    }

    if (uiState.isCheckingAuth) {
        LoadingState()
        return
    }

    if (!uiState.isAuthorized) {
        return
    }

    AdminDashboardScreen(
        uiState = uiState,
        onBack = onBack,
        onRefresh = viewModel::refreshMetrics,
        onSelectTrendTab = viewModel::selectTrendTab,
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onSearch = viewModel::searchUsers,
        onOpenUser = onOpenUserDetail,
    )
}

@Composable
fun AdminDashboardScreen(
    uiState: AdminDashboardUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectTrendTab: (AdminTrendTab) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSearch: () -> Unit,
    onOpenUser: (String) -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val metrics = uiState.metrics

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = ReverieSpacing.MaxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ReverieSpacing.ScreenHorizontal)
                .padding(top = ReverieSpacing.sm, bottom = ReverieSpacing.xxl),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column {
                        Text(
                            text = "Admin Dashboard",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (metrics.reportingRangeLabel.isNotBlank()) {
                            Text(
                                text = "${metrics.reportingRangeLabel} · ${metrics.timezoneLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                IconButton(onClick = onRefresh, enabled = !uiState.isLoading) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = extended.accent)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh analytics")
                    }
                }
            }

            uiState.errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.cardBackground,
                    elevation = 0.dp,
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.lg))

            // 2x2 KPI Cards
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpiCard(
                    label = "Total Users",
                    value = metrics.totalRegisteredUsers.toString(),
                    caption = "Registered accounts",
                    modifier = Modifier.weight(1f),
                )
                AdminKpiCard(
                    label = "Daily Active",
                    value = metrics.dau.toString(),
                    caption = "Distinct UIDs today",
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AdminKpiCard(
                    label = "Weekly Active",
                    value = metrics.wau.toString(),
                    caption = "Last 7 days (unique)",
                    modifier = Modifier.weight(1f),
                )
                AdminKpiCard(
                    label = "Monthly Active",
                    value = metrics.mau.toString(),
                    caption = "Last 30 days (unique)",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Activity Trends Card
            SectionHeader(
                title = "Activity Trends",
                subtitle = "Real-time distinct user counts over the last 14 days",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AdminTrendTab.entries.forEach { tab ->
                        val selected = tab == uiState.selectedTrendTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) MaterialTheme.colorScheme.onBackground else extended.cardBackground)
                                .clickable { onSelectTrendTab(tab) }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) extended.secondaryBackground else MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(ReverieSpacing.md))

                val activeSeries = when (uiState.selectedTrendTab) {
                    AdminTrendTab.DAU -> metrics.dailyActiveTrend
                    AdminTrendTab.WAU -> metrics.weeklyActiveTrend
                    AdminTrendTab.MAU -> metrics.monthlyActiveTrend
                    AdminTrendTab.REGISTRATIONS -> metrics.registrationTrend
                }

                if (activeSeries.isEmpty()) {
                    Text(
                        text = if (uiState.isLoading) "Loading analytics..." else "No activity recorded yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    if (uiState.selectedTrendTab == AdminTrendTab.REGISTRATIONS) {
                        AdminBarChart(points = activeSeries, barColor = extended.accent)
                    } else {
                        AdminLineChart(points = activeSeries, lineColor = extended.accent, fillColor = extended.gold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Search Users by Email
            SectionHeader(
                title = "Search Users",
                subtitle = "Look up any registered account by email address",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            AppCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = extended.secondaryBackground,
                elevation = 1.dp,
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = { Text("user@example.com") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = extended.accent,
                        unfocusedBorderColor = extended.subtleBorder,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                PrimaryButton(
                    text = "Search",
                    isLoading = uiState.isSearching,
                    onClick = onSearch,
                    modifier = Modifier.fillMaxWidth(),
                )

                uiState.searchError?.let { err ->
                    Spacer(modifier = Modifier.height(ReverieSpacing.sm))
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                if (uiState.hasSearched && !uiState.isSearching && uiState.searchError == null) {
                    Spacer(modifier = Modifier.height(ReverieSpacing.md))
                    if (uiState.searchResults.isEmpty()) {
                        Text(
                            text = "No matching users found.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            uiState.searchResults.forEach { user ->
                                AdminUserRowCard(user = user, onClick = { onOpenUser(user.uid) })
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(ReverieSpacing.xl))

            // Recent Users
            SectionHeader(
                title = "Recent Activity",
                subtitle = "Privacy-safe metadata only · private content stays encrypted & hidden",
            )
            Spacer(modifier = Modifier.height(ReverieSpacing.sm))

            if (metrics.recentUsers.isEmpty()) {
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = extended.secondaryBackground,
                    elevation = 0.dp,
                ) {
                    Text(
                        text = if (uiState.isLoading) "Loading user activity..." else "No registered activity records yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    metrics.recentUsers.forEach { user ->
                        AdminUserRowCard(user = user, onClick = { onOpenUser(user.uid) })
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminKpiCard(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val extended = ReverieThemeDefaults.colors
    AppCard(
        modifier = modifier,
        containerColor = if (highlight) extended.cardBackground else extended.secondaryBackground,
        elevation = 1.dp,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Normal,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = extended.accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AdminLineChart(
    points: List<DailyTrendPoint>,
    lineColor: Color,
    fillColor: Color,
) {
    val extended = ReverieThemeDefaults.colors
    val maxVal = max(1, points.maxOfOrNull { it.value } ?: 1)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Peak: $maxVal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Latest: ${points.lastOrNull()?.value ?: 0}", style = MaterialTheme.typography.labelSmall, color = extended.accent)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            val w = size.width
            val h = size.height
            val padY = 14f
            val usableH = h - padY * 2f

            // Subtle baseline grid
            drawLine(
                color = extended.divider,
                start = Offset(0f, h - padY),
                end = Offset(w, h - padY),
                strokeWidth = 2f,
            )
            drawLine(
                color = extended.divider.copy(alpha = 0.6f),
                start = Offset(0f, padY + usableH / 2f),
                end = Offset(w, padY + usableH / 2f),
                strokeWidth = 1.5f,
            )

            if (points.size < 2) return@Canvas
            val stepX = w / (points.size - 1).toFloat()

            val linePath = Path()
            val fillPath = Path()
            val coords = points.mapIndexed { idx, p ->
                val x = idx * stepX
                val y = (h - padY) - (p.value.toFloat() / maxVal.toFloat()) * usableH
                Offset(x, y)
            }

            linePath.moveTo(coords.first().x, coords.first().y)
            fillPath.moveTo(coords.first().x, h - padY)
            fillPath.lineTo(coords.first().x, coords.first().y)
            for (i in 1 until coords.size) {
                linePath.lineTo(coords[i].x, coords[i].y)
                fillPath.lineTo(coords[i].x, coords[i].y)
            }
            fillPath.lineTo(coords.last().x, h - padY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(fillColor.copy(alpha = 0.35f), Color.Transparent),
                ),
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )
            coords.forEach { pt ->
                drawCircle(color = lineColor, radius = 6f, center = pt)
                drawCircle(color = extended.secondaryBackground, radius = 3f, center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.firstOrNull()?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.getOrNull(points.size / 2)?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.lastOrNull()?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminBarChart(
    points: List<DailyTrendPoint>,
    barColor: Color,
) {
    val extended = ReverieThemeDefaults.colors
    val maxVal = max(1, points.maxOfOrNull { it.value } ?: 1)

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Peak: $maxVal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Total (14d): ${points.sumOf { it.value }}", style = MaterialTheme.typography.labelSmall, color = extended.accent)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        ) {
            val w = size.width
            val h = size.height
            val padY = 12f
            val usableH = h - padY * 2f

            drawLine(
                color = extended.divider,
                start = Offset(0f, h - padY),
                end = Offset(w, h - padY),
                strokeWidth = 2f,
            )

            val slotW = w / points.size.toFloat()
            val barW = (slotW * 0.56f).coerceAtLeast(6f)
            points.forEachIndexed { idx, p ->
                val barH = if (p.value == 0) 4f else (p.value.toFloat() / maxVal.toFloat()) * usableH
                val left = idx * slotW + (slotW - barW) / 2f
                val top = (h - padY) - barH
                drawRoundRect(
                    color = if (p.value == 0) extended.progressTrack else barColor,
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(points.firstOrNull()?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.getOrNull(points.size / 2)?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(points.lastOrNull()?.label.orEmpty(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminUserRowCard(
    user: AdminUserSummary,
    onClick: () -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(extended.secondaryBackground)
            .border(1.dp, extended.subtleBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(
            localPath = null,
            remoteUrl = user.photoUrl,
            displayName = user.displayName.ifBlank { user.email },
            size = 44.dp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.displayName.ifBlank { "Reverie Member" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = user.email,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${user.totalActiveDays} active day(s) · Last: ${formatEpochDateTime(user.lastActiveEpochMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = extended.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = "Inspect activity history",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun formatEpochDateTime(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown"
    return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(epochMs))
}
