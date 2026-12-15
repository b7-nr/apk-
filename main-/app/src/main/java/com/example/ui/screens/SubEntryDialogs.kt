package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.DateUtils
import com.example.data.model.Device
import com.example.data.model.NoteType
import com.example.data.model.RepairEntryType
import com.example.data.model.RepairLog
import com.example.data.model.TechNote
import com.example.ui.components.DatePickerField
import com.example.ui.i18n.LocalAppStrings

@Composable
fun RepairLogEditorDialog(
    deviceId: String,
    existing: RepairLog?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (RepairLog) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var entryType by remember(existing) { mutableStateOf(existing?.entryTypeEnum ?: RepairEntryType.REPAIR) }
    var eventDate by remember(existing) { mutableLongStateOf(existing?.eventEpochDay ?: DateUtils.todayEpochDay()) }
    var costText by remember(existing) {
        mutableStateOf(if ((existing?.cost ?: 0.0) > 0.0) existing?.cost.toString() else "")
    }
    var technician by remember(existing) { mutableStateOf(existing?.technician ?: "") }
    var details by remember(existing) { mutableStateOf(existing?.details ?: "") }
    var titleError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.addRepairDialogTitle else s.editRepairDialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepairEntryType.entries.forEach { type ->
                        FilterChip(
                            selected = entryType == type,
                            onClick = { entryType = type },
                            label = { Text(s.repairTypeLabelOf(type)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (titleError != null) titleError = null
                    },
                    label = { Text(s.entryTitleLabel) },
                    placeholder = { Text(s.entryTitlePlaceholder) },
                    isError = titleError != null,
                    supportingText = titleError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repair_title_input")
                )
                DatePickerField(
                    label = s.dateLabel,
                    epochDay = eventDate,
                    onEpochDaySelected = { eventDate = it }
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text(s.costInputLabel) },
                    placeholder = { Text(s.priceInputPlaceholder) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = technician,
                    onValueChange = { technician = it },
                    label = { Text(s.technicianInputLabel) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(s.repairDetailsLabel) },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = s.entryTitleRequiredError
                        return@Button
                    }
                    onSave(
                        RepairLog(
                            deviceId = deviceId,
                            title = title.trim(),
                            entryType = entryType.name,
                            eventEpochDay = eventDate,
                            cost = costText.toDoubleOrNull()?.coerceIn(0.0, 10_000_000.0) ?: 0.0,
                            technician = technician.trim(),
                            details = details.trim()
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_repair_button")
            ) {
                if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun TechNoteEditorDialog(
    deviceId: String,
    existing: TechNote?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (TechNote) -> Unit
) {
    val s = LocalAppStrings.current
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var noteType by remember(existing) { mutableStateOf(existing?.noteTypeEnum ?: NoteType.NETWORK) }
    var quickValue by remember(existing) { mutableStateOf(existing?.quickValue ?: "") }
    var content by remember(existing) { mutableStateOf(existing?.content ?: "") }
    var titleError by remember { mutableStateOf<String?>(null) }

    val quickHint = when (noteType) {
        NoteType.NETWORK -> s.noteHintNetwork
        NoteType.FACTORY_RESET -> s.noteHintFactoryReset
        NoteType.MAINTENANCE -> s.noteHintMaintenance
        NoteType.CONFIG -> s.noteHintConfig
        NoteType.GENERAL -> s.noteHintGeneral
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) s.addNoteDialogTitle else s.editNoteDialogTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NoteType.entries.forEach { type ->
                        FilterChip(
                            selected = noteType == type,
                            onClick = { noteType = type },
                            label = { Text(s.noteTypeLabelOf(type)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (titleError != null) titleError = null
                    },
                    label = { Text(s.noteTitleLabel) },
                    placeholder = { Text(s.noteTitlePlaceholder) },
                    isError = titleError != null,
                    supportingText = titleError?.let { { Text(it) } },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )
                OutlinedTextField(
                    value = quickValue,
                    onValueChange = { quickValue = it },
                    label = { Text(s.noteQuickValueLabel) },
                    placeholder = { Text(quickHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(s.noteDetailsLabel) },
                    placeholder = { Text(s.noteDetailsPlaceholder) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        titleError = s.noteTitleRequiredError
                        return@Button
                    }
                    onSave(
                        TechNote(
                            deviceId = deviceId,
                            title = title.trim(),
                            noteType = noteType.name,
                            quickValue = quickValue.trim(),
                            content = content.trim()
                        )
                    )
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_note_button")
            ) {
                if (isSaving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun CompleteMaintenanceDialog(
    device: Device,
    onDismiss: () -> Unit,
    onConfirm: (notes: String, cost: Double, epochDay: Long) -> Unit
) {
    val s = LocalAppStrings.current
    var notes by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var date by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.completeMaintDialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = s.completeMaintDialogBody(
                        device.name,
                        s.formatInterval(device.maintenanceIntervalDays)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DatePickerField(
                    label = s.completeMaintDateLabel,
                    epochDay = date,
                    onEpochDaySelected = { date = it }
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it },
                    label = { Text(s.optionalCostLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.optionalWorkDoneLabel) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cost = costText.toDoubleOrNull()?.coerceIn(0.0, 10_000_000.0) ?: 0.0
                    onConfirm(notes.trim(), cost, date)
                },
                modifier = Modifier.testTag("confirm_complete_maintenance_btn")
            ) {
                Text(s.confirmCompleteBtn)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
