package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BuildCircle
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.UserSettings
import com.example.ui.components.DeviceCategoryAvatar
import com.example.ui.components.StatusPill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.state.AlertItem
import com.example.ui.state.AlertKind
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperAmberContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.OnCopperAmberContainer

@Composable
fun AlertsScreen(
    alerts: List<AlertItem>,
    settings: UserSettings,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onDeviceClick: (Device) -> Unit,
    onCompleteMaintenance: (Device, String, Double, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var pendingMaintenanceDevice by remember { mutableStateOf<Device?>(null) }

    val maintenanceAlerts = alerts.filter {
        it.kind == AlertKind.MAINTENANCE_OVERDUE || it.kind == AlertKind.MAINTENANCE_DUE
    }
    val warrantyAlerts = alerts.filter {
        it.kind == AlertKind.WARRANTY_EXPIRING || it.kind == AlertKind.WARRANTY_EXPIRED
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("alerts_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text(
                    text = s.alertsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = s.alertsSubtitle(settings.warrantyAlertDays, settings.maintenanceAlertDays),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!hasNotificationPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CopperAmberContainer,
                    border = BorderStroke(1.dp, CopperAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            tint = OnCopperAmberContainer,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.enableNotificationsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = OnCopperAmberContainer
                            )
                            Text(
                                text = s.enableNotificationsBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = OnCopperAmberContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onRequestNotificationPermission,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = CopperAmber,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("enable_notifications_banner_btn")
                        ) {
                            Text(s.enable, maxLines = 1)
                        }
                    }
                }
            }
        }

        if (alerts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldActive,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = s.allDevicesHealthyTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = s.allDevicesHealthyBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            if (maintenanceAlerts.isNotEmpty()) {
                item {
                    SectionLabel(
                        title = s.sectionMaintenance(maintenanceAlerts.size),
                        icon = Icons.Outlined.BuildCircle
                    )
                }
                items(maintenanceAlerts, key = { it.id }) { item ->
                    AlertCard(
                        item = item,
                        onOpenDevice = { onDeviceClick(item.device) },
                        onMarkDone = { pendingMaintenanceDevice = item.device }
                    )
                }
            }
            if (warrantyAlerts.isNotEmpty()) {
                item {
                    SectionLabel(
                        title = s.sectionWarranties(warrantyAlerts.size),
                        icon = Icons.Outlined.Shield
                    )
                }
                items(warrantyAlerts, key = { it.id }) { item ->
                    AlertCard(
                        item = item,
                        onOpenDevice = { onDeviceClick(item.device) },
                        onMarkDone = null
                    )
                }
            }
        }
    }

    pendingMaintenanceDevice?.let { device ->
        CompleteMaintenanceDialog(
            device = device,
            onDismiss = { pendingMaintenanceDevice = null },
            onConfirm = { notes, cost, epochDay ->
                onCompleteMaintenance(device, notes, cost, epochDay)
                pendingMaintenanceDevice = null
            }
        )
    }
}

@Composable
private fun SectionLabel(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun AlertCard(
    item: AlertItem,
    onOpenDevice: () -> Unit,
    onMarkDone: (() -> Unit)?
) {
    val s = LocalAppStrings.current
    val (pillText, fg, bg) = when (item.kind) {
        AlertKind.WARRANTY_EXPIRED -> Triple(
            s.formatDaysDelta(item.daysRemaining),
            CrimsonUrgent,
            CrimsonContainer
        )
        AlertKind.WARRANTY_EXPIRING -> Triple(
            s.warrantyEndingAlert(s.formatDaysDelta(item.daysRemaining)),
            OnCopperAmberContainer,
            CopperAmberContainer
        )
        AlertKind.MAINTENANCE_OVERDUE -> Triple(
            "${s.maintenancePrefix} ${s.formatMaintenanceDelta(item.daysRemaining)}",
            CrimsonUrgent,
            CrimsonContainer
        )
        AlertKind.MAINTENANCE_DUE -> Triple(
            "${s.maintenancePrefix} ${s.formatMaintenanceDelta(item.daysRemaining)}",
            OnCopperAmberContainer,
            CopperAmberContainer
        )
    }

    Surface(
        onClick = onOpenDevice,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeviceCategoryAvatar(category = item.device.categoryEnum, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.device.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = s.dueDateLabel(DateUtils.formatDate(item.targetEpochDay)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatusPill(text = pillText, contentColor = fg, containerColor = bg)
                if (onMarkDone != null) {
                    FilledTonalButton(
                        onClick = onMarkDone,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldActive
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("mark_maintenance_done_${item.device.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TaskAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(s.maintenanceDoneBtn, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }
        }
    }
}
