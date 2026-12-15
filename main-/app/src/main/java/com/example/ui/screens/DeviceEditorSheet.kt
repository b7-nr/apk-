package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.DeviceCategory
import com.example.ui.components.DatePickerField
import com.example.ui.components.icon
import com.example.ui.i18n.LocalAppStrings

/**
 * Full-screen in-window device editor overlay.
 *
 * Rendered directly inside the Activity window (instead of a separate Dialog window)
 * so edge-to-edge WindowInsets (navigationBars + IME) always pad the bottom Save button
 * cleanly without ever clipping it on gesture/3-button navigation bars.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceEditorScreen(
    existingDevice: Device?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Device) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val s = LocalAppStrings.current
    val isEditing = existingDevice != null

    var name by remember(existingDevice) { mutableStateOf(existingDevice?.name ?: "") }
    var category by remember(existingDevice) {
        mutableStateOf(existingDevice?.categoryEnum ?: DeviceCategory.APPLIANCE)
    }
    var brand by remember(existingDevice) { mutableStateOf(existingDevice?.brand ?: "") }
    var model by remember(existingDevice) { mutableStateOf(existingDevice?.model ?: "") }
    var location by remember(existingDevice) { mutableStateOf(existingDevice?.location ?: "") }
    var storeName by remember(existingDevice) { mutableStateOf(existingDevice?.storeName ?: "") }
    var serialNumber by remember(existingDevice) { mutableStateOf(existingDevice?.serialNumber ?: "") }
    var barcode by remember(existingDevice) { mutableStateOf(existingDevice?.barcode ?: "") }
    var purchaseDate by remember(existingDevice) {
        mutableLongStateOf(existingDevice?.purchaseDateEpochDay ?: DateUtils.todayEpochDay())
    }
    var warrantyMonthsText by remember(existingDevice) {
        mutableStateOf((existingDevice?.warrantyMonths ?: 12L).toString())
    }
    var purchasePriceText by remember(existingDevice) {
        mutableStateOf(
            if ((existingDevice?.purchasePrice ?: 0.0) > 0.0) existingDevice?.purchasePrice.toString() else ""
        )
    }
    var maintenanceDaysText by remember(existingDevice) {
        mutableStateOf(
            if ((existingDevice?.maintenanceIntervalDays ?: 0L) > 0L) existingDevice?.maintenanceIntervalDays.toString() else ""
        )
    }
    var summary by remember(existingDevice) { mutableStateOf(existingDevice?.summary ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            // Zero scaffold insets so topBar handles statusBars and bottomBar handles
            // navigationBars + IME exactly once without double padding or clipping.
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isEditing) s.editDevice else s.addDevice,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_device_editor_btn")
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = s.close)
                        }
                    },
                    windowInsets = TopAppBarDefaults.windowInsets,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Button(
                            onClick = {
                                if (name.trim().isEmpty()) {
                                    nameError = s.deviceNameRequiredError
                                    return@Button
                                }
                                nameError = null
                                val warrantyMonths = warrantyMonthsText.toLongOrNull()?.coerceIn(0L, 240L) ?: 0L
                                val price = purchasePriceText.toDoubleOrNull()?.coerceIn(0.0, 10_000_000.0) ?: 0.0
                                val interval = maintenanceDaysText.toLongOrNull()?.coerceIn(0L, 1825L) ?: 0L
                                val updated = (existingDevice ?: Device()).copy(
                                    name = name.trim(),
                                    category = category.name,
                                    brand = brand.trim(),
                                    model = model.trim(),
                                    location = location.trim(),
                                    storeName = storeName.trim(),
                                    serialNumber = serialNumber.trim(),
                                    barcode = barcode.trim(),
                                    purchaseDateEpochDay = purchaseDate,
                                    warrantyMonths = warrantyMonths,
                                    purchasePrice = price,
                                    maintenanceIntervalDays = interval,
                                    lastMaintenanceEpochDay = existingDevice?.lastMaintenanceEpochDay
                                        ?: if (interval > 0L) purchaseDate else null,
                                    summary = summary.trim()
                                )
                                onSave(updated)
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("save_device_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isEditing) s.saveChanges else s.addDevice,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeading(s.sectionBasicInfo)

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (nameError != null) nameError = null
                    },
                    label = { Text(s.deviceNameLabel) },
                    placeholder = { Text(s.deviceNamePlaceholder) },
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("device_name_input")
                )

                Text(s.categoryLabel, style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DeviceCategory.entries.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            leadingIcon = {
                                Icon(item.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(s.categoryLabelOf(item)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text(s.brandLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text(s.modelLabel) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text(s.roomLocationLabel) },
                    placeholder = { Text(s.roomLocationPlaceholder) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))
                SectionHeading(s.sectionPurchaseWarranty)

                DatePickerField(
                    label = s.purchaseDateLabel,
                    epochDay = purchaseDate,
                    onEpochDaySelected = { purchaseDate = it },
                    testTag = "purchase_date_picker"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = warrantyMonthsText,
                        onValueChange = { warrantyMonthsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(s.warrantyMonthsInputLabel) },
                        placeholder = { Text("12") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = purchasePriceText,
                        onValueChange = { purchasePriceText = it },
                        label = { Text(s.purchasePriceLabel) },
                        placeholder = { Text(s.priceInputPlaceholder) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick warranty presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        0L to s.presetNoWarranty,
                        6L to s.preset6Months,
                        12L to s.preset1Year,
                        24L to s.preset2Years,
                        36L to s.preset3Years,
                        60L to s.preset5Years
                    ).forEach { (months, label) ->
                        FilterChip(
                            selected = warrantyMonthsText == months.toString(),
                            onClick = { warrantyMonthsText = months.toString() },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text(s.storeVendorLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))
                SectionHeading(s.sectionIdAndMaintenance)

                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                    label = { Text(s.serialInputLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(s.barcodeInputLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = maintenanceDaysText,
                    onValueChange = { maintenanceDaysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(s.maintenanceDaysInputLabel) },
                    placeholder = { Text(s.maintenanceDaysPlaceholder) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "" to s.presetNoWarranty,
                        "30" to s.presetMonthly,
                        "90" to s.presetQuarterly,
                        "180" to s.presetSemiAnnual,
                        "365" to s.presetAnnual
                    ).forEach { (days, label) ->
                        FilterChip(
                            selected = maintenanceDaysText == days,
                            onClick = { maintenanceDaysText = days },
                            label = { Text(label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text(s.summaryLabel) },
                    placeholder = { Text(s.summaryPlaceholder) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.primary
    )
}
