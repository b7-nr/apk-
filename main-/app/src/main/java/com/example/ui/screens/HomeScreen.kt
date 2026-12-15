package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Device
import com.example.data.model.DeviceCategory
import com.example.data.model.MaintenanceStatus
import com.example.data.model.UserSettings
import com.example.ui.components.DeviceCategoryAvatar
import com.example.ui.components.MaintenanceBadge
import com.example.ui.components.WarrantyBadge
import com.example.ui.components.WarrantyProgressBar
import com.example.ui.components.icon
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.state.DashboardSummary
import com.example.ui.state.HomeFilterState
import com.example.ui.state.QuickStatusFilter
import com.example.ui.state.UiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun HomeScreen(
    devicesState: UiState<List<Device>>,
    filteredDevicesState: UiState<List<Device>>,
    summary: DashboardSummary,
    settings: UserSettings,
    filter: HomeFilterState,
    userName: String,
    onSearchChange: (String) -> Unit,
    onCategoryClick: (DeviceCategory?) -> Unit,
    onStatusClick: (QuickStatusFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAddDeviceClick: () -> Unit,
    onDeviceClick: (Device) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("devices_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DashboardHeroCard(
                userName = userName,
                summary = summary,
                onFilterClick = onStatusClick
            )
        }

        item {
            OutlinedTextField(
                value = filter.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_devices_input"),
                placeholder = {
                    Text(
                        text = s.searchHint,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (filter.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Outlined.Clear,
                                contentDescription = s.clearSearch
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter.selectedCategory == null,
                    onClick = { onCategoryClick(null) },
                    label = { Text(s.all) },
                    modifier = Modifier.testTag("chip_cat_all")
                )
                DeviceCategory.entries.forEach { category ->
                    val selected = filter.selectedCategory == category
                    FilterChip(
                        selected = selected,
                        onClick = { onCategoryClick(category) },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(s.categoryLabelOf(category), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("chip_cat_${category.name.lowercase()}")
                    )
                }
            }
        }

        item {
            val hasActiveFilter = filter.selectedCategory != null ||
                filter.statusFilter != QuickStatusFilter.ALL ||
                filter.searchQuery.isNotBlank()
            AnimatedVisibility(visible = hasActiveFilter || summary.totalDevices > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickStatusFilter.entries.forEach { status ->
                        val isSelected = filter.statusFilter == status
                        FilterChip(
                            selected = isSelected,
                            onClick = { onStatusClick(status) },
                            label = {
                                Text(
                                    statusLabel(status, s),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                    if (hasActiveFilter) {
                        TextButton(onClick = onClearFilters) {
                            Text(s.clearFilters)
                        }
                    }
                }
            }
        }

        when (filteredDevicesState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = filteredDevicesState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            is UiState.Success -> {
                val totalDevices = (devicesState as? UiState.Success)?.data?.size ?: 0
                if (filteredDevicesState.data.isEmpty()) {
                    item {
                        EmptyDevicesCard(
                            isFiltered = totalDevices > 0,
                            onClearFilters = onClearFilters,
                            onAddDeviceClick = onAddDeviceClick
                        )
                    }
                } else {
                    items(
                        items = filteredDevicesState.data,
                        key = { it.id }
                    ) { device ->
                        DeviceListCard(
                            device = device,
                            warrantyAlertDays = settings.warrantyAlertDays.toInt(),
                            maintenanceAlertDays = settings.maintenanceAlertDays.toInt(),
                            onClick = { onDeviceClick(device) }
                        )
                    }
                }
            }
        }
    }
}

private fun statusLabel(status: QuickStatusFilter, s: AppStrings): String = when (status) {
    QuickStatusFilter.ALL -> s.filterAll
    QuickStatusFilter.ACTIVE_WARRANTY -> s.filterActiveWarranty
    QuickStatusFilter.EXPIRING_SOON -> s.filterExpiringSoon
    QuickStatusFilter.MAINTENANCE_DUE -> s.filterMaintenanceDue
    QuickStatusFilter.EXPIRED -> s.filterExpired
}

@Composable
private fun DashboardHeroCard(
    userName: String,
    summary: DashboardSummary,
    onFilterClick: (QuickStatusFilter) -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF0B6E6E),
        modifier = Modifier.fillMaxWidth(),
        tonalElevation = 2.dp
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_dashboard_header_1797272921567),
                contentDescription = s.cdDashboardHeader,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.greetingWithName(userName),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = s.dashboardTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = Color(0xFFF3C68A),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = s.devicesCountLabel(summary.totalDevices),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeroStatTile(
                        label = s.statActiveWarranty,
                        value = summary.activeWarranties.toString(),
                        accent = Color(0xFF88E7C2),
                        modifier = Modifier.weight(1f),
                        onClick = { onFilterClick(QuickStatusFilter.ACTIVE_WARRANTY) }
                    )
                    HeroStatTile(
                        label = s.statExpiringSoon,
                        value = summary.expiringWarranties.toString(),
                        accent = Color(0xFFF8BE75),
                        modifier = Modifier.weight(1f),
                        onClick = { onFilterClick(QuickStatusFilter.EXPIRING_SOON) }
                    )
                    HeroStatTile(
                        label = s.statMaintenanceDue,
                        value = summary.maintenanceDueCount.toString(),
                        accent = Color(0xFFFFB2A8),
                        modifier = Modifier.weight(1f),
                        onClick = { onFilterClick(QuickStatusFilter.MAINTENANCE_DUE) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroStatTile(
    label: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = accent
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviceListCard(
    device: Device,
    warrantyAlertDays: Int,
    maintenanceAlertDays: Int,
    onClick: () -> Unit
) {
    val s = LocalAppStrings.current
    val wStatus = device.warrantyStatus(warrantyAlertDays)
    val wDays = device.warrantyDaysRemaining()
    val mStatus = device.maintenanceStatus(maintenanceAlertDays)
    val mDays = device.maintenanceDaysRemaining()

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_card_${device.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeviceCategoryAvatar(category = device.categoryEnum, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitleParts = buildList {
                        if (device.brand.isNotBlank()) add(device.brand)
                        if (device.model.isNotBlank()) add(device.model)
                        if (isEmpty()) add(s.categoryLabelOf(device.categoryEnum))
                    }
                    Text(
                        text = subtitleParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (device.location.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = device.location,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (device.warrantyMonths > 0L) {
                WarrantyProgressBar(progress = device.warrantyProgress(), status = wStatus)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    WarrantyBadge(status = wStatus, daysRemaining = wDays)
                    if (mStatus == MaintenanceStatus.OVERDUE || mStatus == MaintenanceStatus.DUE_SOON) {
                        MaintenanceBadge(status = mStatus, daysRemaining = mDays)
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniCountBadge(icon = Icons.Outlined.Build, count = device.repairsCount)
                    MiniCountBadge(icon = Icons.Outlined.Description, count = device.notesCount)
                }
            }
        }
    }
}

@Composable
private fun MiniCountBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Long
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptyDevicesCard(
    isFiltered: Boolean,
    onClearFilters: () -> Unit,
    onAddDeviceClick: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_devices),
                contentDescription = s.cdEmptyDevices,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(18.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = if (isFiltered) s.emptyNoMatchTitle else s.emptyStartTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isFiltered) s.emptyNoMatchBody else s.emptyStartBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (isFiltered) {
                Button(onClick = onClearFilters, shape = RoundedCornerShape(14.dp)) {
                    Text(s.clearFilters)
                }
            } else {
                Button(
                    onClick = onAddDeviceClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("empty_add_device_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(s.addDevice)
                }
            }
        }
    }
}
