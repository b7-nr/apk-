package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ReceiptImageStore
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.MaintenanceStatus
import com.example.data.model.RepairLog
import com.example.data.model.TechNote
import com.example.data.model.UserSettings
import com.example.ui.components.CopyableCodeRow
import com.example.ui.components.DeviceCategoryAvatar
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.MaintenanceBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.WarrantyBadge
import com.example.ui.components.WarrantyProgressBar
import com.example.ui.components.colorPair
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.state.UiState
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    deviceState: UiState<Device?>,
    repairsState: UiState<List<RepairLog>>,
    notesState: UiState<List<TechNote>>,
    settings: UserSettings,
    isSaving: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onEditDevice: (Device) -> Unit,
    onDeleteDevice: (Device) -> Unit,
    onSaveRepair: (RepairLog, RepairLog?, () -> Unit) -> Unit,
    onDeleteRepair: (RepairLog, Long, Double) -> Unit,
    onSaveNote: (TechNote, TechNote?, () -> Unit) -> Unit,
    onDeleteNote: (String, Long) -> Unit,
    onUpdatePhoto: (isReceipt: Boolean, fileName: String) -> Unit,
    onCompleteMaintenance: (Device, String, Double, Long) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteDeviceDialog by remember { mutableStateOf(false) }
    var showRepairSheet by remember { mutableStateOf(false) }
    var editingRepair by remember { mutableStateOf<RepairLog?>(null) }
    var showNoteSheet by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<TechNote?>(null) }
    var showCompleteMaintenanceDialog by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<Pair<String, Bitmap>?>(null) }

    val device = (deviceState as? UiState.Success)?.data

    // Zero-permission Android Photo Picker launchers (Google Play compliant)
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && device != null) {
            scope.launch {
                val res = ReceiptImageStore.savePickedImage(context, uri, device.id, isReceipt = true)
                res.onSuccess { newFileName ->
                    if (device.receiptFileName.isNotBlank()) {
                        ReceiptImageStore.deleteFile(context, device.receiptFileName)
                    }
                    onUpdatePhoto(true, newFileName)
                }.onFailure {
                    onShowMessage(s.msgReceiptSaveError)
                }
            }
        }
    }

    val barcodePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && device != null) {
            scope.launch {
                val res = ReceiptImageStore.savePickedImage(context, uri, device.id, isReceipt = false)
                res.onSuccess { newFileName ->
                    if (device.barcodeFileName.isNotBlank()) {
                        ReceiptImageStore.deleteFile(context, device.barcodeFileName)
                    }
                    onUpdatePhoto(false, newFileName)
                }.onFailure {
                    onShowMessage(s.msgBarcodeSaveError)
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = device?.name ?: s.deviceProfileTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = s.back
                        )
                    }
                },
                actions = {
                    if (device != null) {
                        IconButton(
                            onClick = { onEditDevice(device) },
                            modifier = Modifier.testTag("detail_edit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = s.edit
                            )
                        }
                        IconButton(
                            onClick = { showDeleteDeviceDialog = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = s.delete,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (device != null && (selectedTab == 1 || selectedTab == 2)) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (selectedTab == 1) {
                            editingRepair = null
                            showRepairSheet = true
                        } else {
                            editingNote = null
                            showNoteSheet = true
                        }
                    },
                    icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                    text = {
                        Text(if (selectedTab == 1) s.addRepairFab else s.addNoteFab)
                    },
                    modifier = Modifier.testTag(
                        if (selectedTab == 1) "add_repair_fab" else "add_note_fab"
                    )
                )
            }
        }
    ) { padding ->
        when (deviceState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = deviceState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                if (device == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(s.deviceNotFound, textAlign = TextAlign.Center)
                    }
                } else {
                    val receiptBitmap by produceState<Bitmap?>(initialValue = null, device.receiptFileName) {
                        value = ReceiptImageStore.loadBitmap(context, device.receiptFileName)
                    }
                    val barcodeBitmap by produceState<Bitmap?>(initialValue = null, device.barcodeFileName) {
                        value = ReceiptImageStore.loadBitmap(context, device.barcodeFileName)
                    }

                    val repairs = (repairsState as? UiState.Success)?.data ?: emptyList()
                    val notes = (notesState as? UiState.Success)?.data ?: emptyList()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        // Compact Profile Tabs
                        val tabs = listOf(
                            s.tabWarrantyReceipt,
                            s.tabRepairs(repairs.size),
                            s.tabNotes(notes.size)
                        )
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = MaterialTheme.colorScheme.background
                        ) {
                            tabs.forEachIndexed { index, title ->
                                Tab(
                                    selected = selectedTab == index,
                                    onClick = { selectedTab = index },
                                    text = {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("detail_tab_$index")
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Header Card (always visible for quick identity context)
                            item {
                                DeviceHeaderCard(
                                    device = device,
                                    settings = settings,
                                    onCompleteMaintenanceClick = { showCompleteMaintenanceDialog = true }
                                )
                            }

                            when (selectedTab) {
                                0 -> {
                                    // Specs & Dates
                                    item {
                                        DeviceSpecsCard(
                                            device = device,
                                            onCopied = { onShowMessage(s.copied) }
                                        )
                                    }
                                    // Receipt Photo Card
                                    item {
                                        PhotoAttachmentCard(
                                            title = s.receiptPhotoTitle,
                                            subtitle = s.receiptPhotoSubtitle,
                                            icon = Icons.Outlined.ReceiptLong,
                                            bitmap = receiptBitmap,
                                            onPick = {
                                                receiptPicker.launch(
                                                    PickVisualMediaRequest(
                                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                                    )
                                                )
                                            },
                                            onPreview = { bmp -> previewImage = s.receiptPhotoTitle to bmp },
                                            onRemove = {
                                                ReceiptImageStore.deleteFile(context, device.receiptFileName)
                                                onUpdatePhoto(true, "")
                                            },
                                            testTag = "pick_receipt_photo_btn"
                                        )
                                    }
                                    // Barcode Photo Card
                                    item {
                                        PhotoAttachmentCard(
                                            title = s.barcodePhotoTitle,
                                            subtitle = s.barcodePhotoSubtitle,
                                            icon = Icons.Outlined.QrCode2,
                                            bitmap = barcodeBitmap,
                                            onPick = {
                                                barcodePicker.launch(
                                                    PickVisualMediaRequest(
                                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                                    )
                                                )
                                            },
                                            onPreview = { bmp -> previewImage = s.barcodePhotoTitle to bmp },
                                            onRemove = {
                                                ReceiptImageStore.deleteFile(context, device.barcodeFileName)
                                                onUpdatePhoto(false, "")
                                            },
                                            testTag = "pick_barcode_photo_btn"
                                        )
                                    }
                                }

                                1 -> {
                                    item {
                                        val totalSpend = repairs.sumOf { it.cost }
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = s.totalDeviceRepairCost,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = s.formatCurrency(totalSpend),
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }

                                    when (repairsState) {
                                        is UiState.Loading -> item {
                                            Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                                                CircularProgressIndicator()
                                            }
                                        }
                                        is UiState.Error -> item {
                                            Text(repairsState.message, color = MaterialTheme.colorScheme.error)
                                        }
                                        is UiState.Success -> {
                                            if (repairs.isEmpty()) {
                                                item {
                                                    SubEmptyCard(
                                                        icon = Icons.Outlined.Build,
                                                        title = s.emptyRepairsTitle,
                                                        body = s.emptyRepairsBody
                                                    )
                                                }
                                            } else {
                                                items(repairs, key = { it.id }) { log ->
                                                    RepairLogCard(
                                                        log = log,
                                                        onEdit = {
                                                            editingRepair = log
                                                            showRepairSheet = true
                                                        },
                                                        onDelete = {
                                                            onDeleteRepair(
                                                                log,
                                                                device.repairsCount,
                                                                device.totalRepairCost
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                2 -> {
                                    when (notesState) {
                                        is UiState.Loading -> item {
                                            Box(Modifier.fillMaxWidth().padding(32.dp), Alignment.Center) {
                                                CircularProgressIndicator()
                                            }
                                        }
                                        is UiState.Error -> item {
                                            Text(notesState.message, color = MaterialTheme.colorScheme.error)
                                        }
                                        is UiState.Success -> {
                                            if (notes.isEmpty()) {
                                                item {
                                                    SubEmptyCard(
                                                        icon = Icons.Outlined.Description,
                                                        title = s.emptyNotesTitle,
                                                        body = s.emptyNotesBody
                                                    )
                                                }
                                            } else {
                                                items(notes, key = { it.id }) { note ->
                                                    TechNoteCard(
                                                        note = note,
                                                        onCopied = { onShowMessage(s.copied) },
                                                        onEdit = {
                                                            editingNote = note
                                                            showNoteSheet = true
                                                        },
                                                        onDelete = {
                                                            onDeleteNote(note.id, device.notesCount)
                                                        }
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
        }
    }

    if (showDeleteDeviceDialog && device != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDeviceDialog = false },
            title = { Text(s.deleteDeviceDialogTitle(device.name)) },
            text = { Text(s.deleteDeviceDialogBody) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDeviceDialog = false
                        ReceiptImageStore.deleteFile(context, device.receiptFileName)
                        ReceiptImageStore.deleteFile(context, device.barcodeFileName)
                        onDeleteDevice(device)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(s.delete) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDeviceDialog = false }) { Text(s.cancel) }
            }
        )
    }

    if (showRepairSheet && device != null) {
        RepairLogEditorDialog(
            deviceId = device.id,
            existing = editingRepair,
            isSaving = isSaving,
            onDismiss = { showRepairSheet = false },
            onSave = { log ->
                onSaveRepair(log, editingRepair) { showRepairSheet = false }
            }
        )
    }

    if (showNoteSheet && device != null) {
        TechNoteEditorDialog(
            deviceId = device.id,
            existing = editingNote,
            isSaving = isSaving,
            onDismiss = { showNoteSheet = false },
            onSave = { note ->
                onSaveNote(note, editingNote) { showNoteSheet = false }
            }
        )
    }

    if (showCompleteMaintenanceDialog && device != null) {
        CompleteMaintenanceDialog(
            device = device,
            onDismiss = { showCompleteMaintenanceDialog = false },
            onConfirm = { notesText, cost, epochDay ->
                onCompleteMaintenance(device, notesText, cost, epochDay)
                showCompleteMaintenanceDialog = false
            }
        )
    }

    previewImage?.let { (title, bmp) ->
        FullScreenImageDialog(title = title, bitmap = bmp, onDismiss = { previewImage = null })
    }
}

@Composable
private fun DeviceHeaderCard(
    device: Device,
    settings: UserSettings,
    onCompleteMaintenanceClick: () -> Unit
) {
    val s = LocalAppStrings.current
    val wStatus = device.warrantyStatus(settings.warrantyAlertDays.toInt())
    val wDays = device.warrantyDaysRemaining()
    val wExpiry = device.warrantyExpiryEpochDay()
    val mStatus = device.maintenanceStatus(settings.maintenanceAlertDays.toInt())
    val mDays = device.maintenanceDaysRemaining()
    val mDue = device.nextMaintenanceEpochDay()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DeviceCategoryAvatar(category = device.categoryEnum, size = 56.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleLarge
                    )
                    val meta = buildList {
                        add(s.categoryLabelOf(device.categoryEnum))
                        if (device.brand.isNotBlank()) add(device.brand)
                        if (device.model.isNotBlank()) add(device.model)
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (device.location.isNotBlank()) {
                        Text(
                            text = s.locationLabel(device.location),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (device.summary.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = device.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WarrantyBadge(status = wStatus, daysRemaining = wDays)
                if (wExpiry != null) {
                    Text(
                        text = s.expiresLabel(DateUtils.formatDate(wExpiry)),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (device.warrantyMonths > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                WarrantyProgressBar(progress = device.warrantyProgress(), status = wStatus)
            }

            if (mDue != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            MaintenanceBadge(status = mStatus, daysRemaining = mDays)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = s.nextMaintenanceLabel(
                                    s.formatInterval(device.maintenanceIntervalDays),
                                    DateUtils.formatDate(mDue)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (mStatus == MaintenanceStatus.OVERDUE || mStatus == MaintenanceStatus.DUE_SOON) {
                            FilledTonalButton(
                                onClick = onCompleteMaintenanceClick,
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = EmeraldContainer,
                                    contentColor = EmeraldActive
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.done, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSpecsCard(
    device: Device,
    onCopied: () -> Unit
) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = s.purchaseAndWarrantyTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            SpecRow(s.purchaseDateLabel, DateUtils.formatDate(device.purchaseDateEpochDay), monospace = true)
            SpecRow(
                s.warrantyDurationLabel,
                s.monthsUnit(device.warrantyMonths)
            )
            if (device.storeName.isNotBlank()) {
                SpecRow(s.storeVendorLabel, device.storeName)
            }
            if (device.purchasePrice > 0.0) {
                SpecRow(s.purchasePriceLabel, s.formatCurrency(device.purchasePrice), monospace = true)
            }
            if (device.maintenanceIntervalDays > 0L) {
                SpecRow(s.maintenanceIntervalLabel, s.formatInterval(device.maintenanceIntervalDays))
            }
            if (device.lastMaintenanceEpochDay != null) {
                SpecRow(s.lastMaintenanceLabel, DateUtils.formatDate(device.lastMaintenanceEpochDay), monospace = true)
            }

            if (device.serialNumber.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                CopyableCodeRow(label = s.serialNumberLabel, value = device.serialNumber, onCopied = onCopied)
            }
            if (device.barcode.isNotBlank()) {
                CopyableCodeRow(label = s.barcodeLabel, value = device.barcode, onCopied = onCopied)
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String, monospace: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (monospace) {
                MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium
                )
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
            },
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PhotoAttachmentCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    bitmap: Bitmap?,
    onPick: () -> Unit,
    onPreview: (Bitmap) -> Unit,
    onRemove: () -> Unit,
    testTag: String
) {
    val s = LocalAppStrings.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (bitmap != null) {
                    IconButton(onClick = onRemove) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (bitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPreview(bitmap) }
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ZoomIn,
                            contentDescription = s.zoomPhotoCd,
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onPick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().testTag(testTag)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.replacePhotoBtn)
                }
            } else {
                Surface(
                    onClick = onPick,
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .testTag(testTag)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = s.photoSavedLocallyNote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RepairLogCard(
    log: RepairLog,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val (fg, bg) = log.entryTypeEnum.colorPair()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = s.repairTypeLabelOf(log.entryTypeEnum), contentColor = fg, containerColor = bg)
                Text(
                    text = DateUtils.formatDate(log.eventEpochDay),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = log.title, style = MaterialTheme.typography.titleMedium)
            if (log.details.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = log.details,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (log.cost > 0.0) {
                        Text(
                            text = s.costLabel(s.formatCurrency(log.cost)),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (log.technician.isNotBlank()) {
                        Text(
                            text = s.technicianLabel(log.technician),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TechNoteCard(
    note: TechNote,
    onCopied: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val (fg, bg) = note.noteTypeEnum.colorPair()
    val clipboard = LocalClipboardManager.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(text = s.noteTypeLabelOf(note.noteTypeEnum), contentColor = fg, containerColor = bg)
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Outlined.Edit, contentDescription = s.edit, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = s.delete,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = note.title, style = MaterialTheme.typography.titleMedium)
            if (note.quickValue.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = {
                        clipboard.setText(AnnotatedString(note.quickValue))
                        onCopied()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = note.quickValue,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = s.copy,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SubEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
