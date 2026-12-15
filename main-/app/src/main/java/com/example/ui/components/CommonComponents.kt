package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.HomeMax
import androidx.compose.material.icons.outlined.Kitchen
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DateUtils
import com.example.data.model.DeviceCategory
import com.example.data.model.MaintenanceStatus
import com.example.data.model.NoteType
import com.example.data.model.RepairEntryType
import com.example.data.model.WarrantyStatus
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.CopperAmber
import com.example.ui.theme.CopperAmberContainer
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonUrgent
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OnCopperAmberContainer
import com.example.ui.theme.SteelContainer
import com.example.ui.theme.SteelInfo

fun DeviceCategory.icon(): ImageVector = when (this) {
    DeviceCategory.APPLIANCE -> Icons.Outlined.Kitchen
    DeviceCategory.NETWORK -> Icons.Outlined.Router
    DeviceCategory.SMART_HOME -> Icons.Outlined.HomeMax
    DeviceCategory.PHONE_PC -> Icons.Outlined.LaptopMac
    DeviceCategory.EQUIPMENT -> Icons.Outlined.Build
    DeviceCategory.OTHER -> Icons.Outlined.DevicesOther
}

fun DeviceCategory.tintPair(): Pair<Color, Color> = when (this) {
    DeviceCategory.APPLIANCE -> Color(0xFF0B6E6E) to Color(0xFFD9F0EE)
    DeviceCategory.NETWORK -> Color(0xFF265D97) to Color(0xFFE5EFFA)
    DeviceCategory.SMART_HOME -> Color(0xFF5A4BA8) to Color(0xFFECE9FA)
    DeviceCategory.PHONE_PC -> Color(0xFF335663) to Color(0xFFE4ECF0)
    DeviceCategory.EQUIPMENT -> Color(0xFFB5601A) to Color(0xFFFEEFD9)
    DeviceCategory.OTHER -> Color(0xFF4D6059) to Color(0xFFE7EDE9)
}

fun RepairEntryType.colorPair(): Pair<Color, Color> = when (this) {
    RepairEntryType.FAULT -> CrimsonUrgent to CrimsonContainer
    RepairEntryType.REPAIR -> SteelInfo to SteelContainer
    RepairEntryType.PART_CHANGE -> CopperAmber to CopperAmberContainer
    RepairEntryType.MAINTENANCE -> EmeraldActive to EmeraldContainer
    RepairEntryType.MODIFICATION -> Color(0xFF5A4BA8) to Color(0xFFECE9FA)
}

fun NoteType.colorPair(): Pair<Color, Color> = when (this) {
    NoteType.NETWORK -> SteelInfo to SteelContainer
    NoteType.FACTORY_RESET -> CrimsonUrgent to CrimsonContainer
    NoteType.MAINTENANCE -> EmeraldActive to EmeraldContainer
    NoteType.CONFIG -> CopperAmber to CopperAmberContainer
    NoteType.GENERAL -> Color(0xFF4D6059) to Color(0xFFE7EDE9)
}

@Composable
fun DeviceCategoryAvatar(
    category: DeviceCategory,
    size: Dp = 46.dp,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = category.tintPair()
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.icon(),
            contentDescription = LocalAppStrings.current.categoryLabelOf(category),
            tint = fg,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    contentColor: Color,
    containerColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun WarrantyBadge(
    status: WarrantyStatus,
    daysRemaining: Long?,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    when (status) {
        WarrantyStatus.ACTIVE -> StatusPill(
            text = daysRemaining?.let { "${s.warrantyActivePrefix} • ${s.formatDaysDelta(it)}" } ?: s.warrantyActive,
            contentColor = EmeraldActive,
            containerColor = EmeraldContainer,
            icon = Icons.Rounded.CheckCircle,
            modifier = modifier
        )
        WarrantyStatus.EXPIRING_SOON -> StatusPill(
            text = daysRemaining?.let { s.formatDaysDelta(it) } ?: s.warrantyExpiringSoon,
            contentColor = OnCopperAmberContainer,
            containerColor = CopperAmberContainer,
            icon = Icons.Rounded.Schedule,
            modifier = modifier
        )
        WarrantyStatus.EXPIRED -> StatusPill(
            text = s.warrantyExpired,
            contentColor = CrimsonUrgent,
            containerColor = CrimsonContainer,
            icon = Icons.Rounded.ErrorOutline,
            modifier = modifier
        )
        WarrantyStatus.NO_WARRANTY -> StatusPill(
            text = s.noWarranty,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = Icons.Rounded.Shield,
            modifier = modifier
        )
    }
}

@Composable
fun MaintenanceBadge(
    status: MaintenanceStatus,
    daysRemaining: Long?,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    when (status) {
        MaintenanceStatus.OVERDUE -> StatusPill(
            text = "${s.maintenancePrefix} ${daysRemaining?.let { s.formatMaintenanceDelta(it) } ?: s.maintenanceOverdueFallback}",
            contentColor = CrimsonUrgent,
            containerColor = CrimsonContainer,
            modifier = modifier
        )
        MaintenanceStatus.DUE_SOON -> StatusPill(
            text = "${s.maintenancePrefix} ${daysRemaining?.let { s.formatMaintenanceDelta(it) } ?: s.maintenanceDueFallback}",
            contentColor = OnCopperAmberContainer,
            containerColor = CopperAmberContainer,
            modifier = modifier
        )
        MaintenanceStatus.UPCOMING -> StatusPill(
            text = "${s.maintenancePrefix} ${daysRemaining?.let { s.formatMaintenanceDelta(it) } ?: ""}".trim(),
            contentColor = SteelInfo,
            containerColor = SteelContainer,
            modifier = modifier
        )
        MaintenanceStatus.NONE -> Unit
    }
}

@Composable
fun WarrantyProgressBar(
    progress: Float,
    status: WarrantyStatus,
    modifier: Modifier = Modifier
) {
    val barColor = when (status) {
        WarrantyStatus.ACTIVE -> EmeraldActive
        WarrantyStatus.EXPIRING_SOON -> CopperAmber
        WarrantyStatus.EXPIRED -> CrimsonUrgent
        WarrantyStatus.NO_WARRANTY -> MaterialTheme.colorScheme.outline
    }
    LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp)),
        color = barColor,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
}

@Composable
fun CopyableCodeRow(
    label: String,
    value: String,
    onCopied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                clipboard.setText(AnnotatedString(value))
                onCopied()
            }
            .testTag("copy_code_row"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(value))
                    onCopied()
                },
                modifier = Modifier
                    .size(40.dp)
                    .minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = LocalAppStrings.current.copy,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    label: String,
    epochDay: Long,
    onEpochDaySelected: (Long) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "date_picker_field"
) {
    var open by remember { mutableStateOf(false) }

    OutlinedCard(
        onClick = { open = true },
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = DateUtils.formatDate(epochDay),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (open) {
        val s = LocalAppStrings.current
        val state = rememberDatePickerState(
            initialSelectedDateMillis = DateUtils.epochDayToMillis(epochDay)
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let {
                            onEpochDaySelected(DateUtils.millisToEpochDay(it))
                        }
                        open = false
                    }
                ) { Text(s.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(s.cancel) }
            }
        ) {
            DatePicker(state = state)
        }
    }
}

@Composable
fun FullScreenImageDialog(
    title: String,
    bitmap: Bitmap,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentScale = ContentScale.Fit
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 40.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = LocalAppStrings.current.close,
                        tint = Color.White
                    )
                }
            }
        }
    }
}
