package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.DystopiaSchedule
import com.example.model.EventDay
import com.example.model.EventStage
import com.example.model.LineupTextParser
import com.example.model.Slot
import com.example.model.StageColor
import com.example.model.TimetableEvent
import com.example.model.TimetableLibrary
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.DystopiaPalette
import com.example.ui.theme.InterFontFamily
import java.util.Calendar
import kotlin.math.floor

@Composable
fun TimetableManagerDialog(
    library: TimetableLibrary,
    onDismiss: () -> Unit,
    onSelectEvent: (String) -> Unit,
    onNewEvent: () -> Unit,
    onEditCurrentEvent: () -> Unit,
    onDuplicateCurrentEvent: () -> Unit,
    onDeleteEvent: (String) -> Unit,
    onOpenJsonTransfer: () -> Unit,
) {
    EditorModalFrame(
        title = stringResource(R.string.manager_title),
        onDismiss = onDismiss,
        testTag = "timetable_manager_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            library.events.forEach { evt ->
                val isActive = evt.id == library.activeEventId
                val totalSets = evt.days.sumOf { it.slots.size }
                val nightsLabel = if (evt.days.size == 1) "1 soirée" else "${evt.days.size} soirées"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isActive) Color(0xFFEAF2DE) else Color.White)
                        .border(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) DystopiaPalette.PaperAccent else DystopiaPalette.PaperBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable(role = Role.Button) { onSelectEvent(evt.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = evt.title,
                            style = TextStyle(
                                fontFamily = AntonFontFamily,
                                fontSize = 18.sp,
                                color = DystopiaPalette.PaperInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (evt.subtitle.isNotBlank()) append(evt.subtitle).append(" · ")
                                append("$nightsLabel · $totalSets sets")
                            },
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = DystopiaPalette.PaperDim,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(DystopiaPalette.PaperInk)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "ACTIF",
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    color = DystopiaPalette.Paper,
                                ),
                            )
                        }
                    } else if (library.events.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onDeleteEvent(evt.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.editor_delete),
                                tint = DystopiaPalette.Now,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            PaperActionButton(
                label = stringResource(R.string.manager_new_event),
                primary = true,
                onClick = onNewEvent,
                testTag = "manager_new_event_btn",
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaperActionButton(
                    label = stringResource(R.string.manager_edit_current),
                    primary = false,
                    onClick = onEditCurrentEvent,
                    testTag = "manager_edit_current_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.manager_duplicate),
                    primary = false,
                    onClick = onDuplicateCurrentEvent,
                    testTag = "manager_duplicate_btn",
                    modifier = Modifier.weight(1f),
                )
            }
            PaperActionButton(
                label = stringResource(R.string.manager_import_export),
                primary = false,
                onClick = onOpenJsonTransfer,
                testTag = "manager_json_btn",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun EventMetaDialog(
    isCreating: Boolean,
    initialEvent: TimetableEvent?,
    onDismiss: () -> Unit,
    onCreate: (title: String, subtitle: String, stageCount: Int, nightCount: Int, year: Int, month: Int, day: Int) -> Unit,
    onSaveEdit: (title: String, subtitle: String, rulesNote: String) -> Unit,
) {
    val nowCal = remember { Calendar.getInstance() }
    var title by remember { mutableStateOf(if (isCreating) "" else initialEvent?.title.orEmpty()) }
    var subtitle by remember { mutableStateOf(if (isCreating) "" else initialEvent?.subtitle.orEmpty()) }
    var rulesNote by remember { mutableStateOf(if (isCreating) "" else initialEvent?.rulesNote.orEmpty()) }
    var stageCount by remember { mutableIntStateOf(1) }
    var nightCount by remember { mutableIntStateOf(1) }
    var dayText by remember { mutableStateOf(nowCal.get(Calendar.DAY_OF_MONTH).toString()) }
    var monthText by remember { mutableStateOf((nowCal.get(Calendar.MONTH) + 1).toString()) }
    var yearText by remember { mutableStateOf(nowCal.get(Calendar.YEAR).toString()) }

    EditorModalFrame(
        title = stringResource(if (isCreating) R.string.event_editor_new_title else R.string.event_editor_edit_title),
        onDismiss = onDismiss,
        testTag = "event_meta_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PaperTextField(
                value = title,
                onValueChange = { title = it },
                label = stringResource(R.string.event_field_title),
                placeholder = "Ex: Mon Festival 2026",
            )
            PaperTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = stringResource(R.string.event_field_subtitle),
                placeholder = "Ex: Lyon · Parc des Expositions",
            )

            if (isCreating) {
                FieldLabel(stringResource(R.string.day_field_date))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperTextField(
                        value = dayText,
                        onValueChange = { dayText = it.filter(Char::isDigit).take(2) },
                        label = "Jour",
                        modifier = Modifier.weight(1f),
                    )
                    PaperTextField(
                        value = monthText,
                        onValueChange = { monthText = it.filter(Char::isDigit).take(2) },
                        label = "Mois",
                        modifier = Modifier.weight(1f),
                    )
                    PaperTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter(Char::isDigit).take(4) },
                        label = "Année",
                        modifier = Modifier.weight(1.4f),
                    )
                }

                FieldLabel(stringResource(R.string.event_field_stages_count))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 4).forEach { count ->
                        PaperActionButton(
                            label = "$count",
                            primary = stageCount == count,
                            onClick = { stageCount = count },
                            testTag = "event_stage_count_$count",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                FieldLabel(stringResource(R.string.event_field_nights_count))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 2, 3, 4).forEach { count ->
                        PaperActionButton(
                            label = "$count",
                            primary = nightCount == count,
                            onClick = { nightCount = count },
                            testTag = "event_night_count_$count",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            } else {
                PaperTextField(
                    value = rulesNote,
                    onValueChange = { rulesNote = it },
                    label = stringResource(R.string.event_field_rules),
                    placeholder = "Auto si vide (horaires & nombre de sets)",
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.editor_cancel),
                    primary = false,
                    onClick = onDismiss,
                    testTag = "event_editor_cancel",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(if (isCreating) R.string.editor_add else R.string.editor_save),
                    primary = true,
                    onClick = {
                        if (isCreating) {
                            onCreate(
                                title,
                                subtitle,
                                stageCount,
                                nightCount,
                                yearText.toIntOrNull() ?: nowCal.get(Calendar.YEAR),
                                monthText.toIntOrNull() ?: (nowCal.get(Calendar.MONTH) + 1),
                                dayText.toIntOrNull() ?: nowCal.get(Calendar.DAY_OF_MONTH),
                            )
                        } else {
                            onSaveEdit(title, subtitle, rulesNote)
                        }
                    },
                    testTag = "event_editor_save",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun DayEditorDialog(
    existingDay: EventDay?,
    canDelete: Boolean,
    defaultBaseDay: EventDay,
    onDismiss: () -> Unit,
    onSave: (year: Int, month: Int, dayOfMonth: Int, customTitle: String, customShort: String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val initialDate = remember(existingDay, defaultBaseDay) {
        if (existingDay != null) {
            Triple(existingDay.year, existingDay.month, existingDay.dayOfMonth)
        } else {
            val cal = Calendar.getInstance().apply {
                clear()
                set(defaultBaseDay.year, defaultBaseDay.month - 1, defaultBaseDay.dayOfMonth)
                add(Calendar.DAY_OF_MONTH, 1)
            }
            Triple(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
        }
    }
    var yearText by remember { mutableStateOf(initialDate.first.toString()) }
    var monthText by remember { mutableStateOf(initialDate.second.toString()) }
    var dayText by remember { mutableStateOf(initialDate.third.toString()) }
    var customTitle by remember { mutableStateOf(existingDay?.title ?: "") }
    var customShort by remember { mutableStateOf(existingDay?.shortLabel ?: "") }

    EditorModalFrame(
        title = stringResource(if (existingDay == null) R.string.day_editor_new_title else R.string.day_editor_edit_title),
        onDismiss = onDismiss,
        testTag = "day_editor_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FieldLabel(stringResource(R.string.day_field_date))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperTextField(
                    value = dayText,
                    onValueChange = {
                        dayText = it.filter(Char::isDigit).take(2)
                        if (existingDay == null) {
                            customTitle = ""
                            customShort = ""
                        }
                    },
                    label = "Jour",
                    modifier = Modifier.weight(1f),
                )
                PaperTextField(
                    value = monthText,
                    onValueChange = {
                        monthText = it.filter(Char::isDigit).take(2)
                        if (existingDay == null) {
                            customTitle = ""
                            customShort = ""
                        }
                    },
                    label = "Mois",
                    modifier = Modifier.weight(1f),
                )
                PaperTextField(
                    value = yearText,
                    onValueChange = {
                        yearText = it.filter(Char::isDigit).take(4)
                        if (existingDay == null) {
                            customTitle = ""
                            customShort = ""
                        }
                    },
                    label = "Année",
                    modifier = Modifier.weight(1.4f),
                )
            }

            PaperTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                label = stringResource(R.string.day_field_custom_title),
                placeholder = "Auto depuis la date si vide",
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingDay != null && canDelete) {
                    PaperActionButton(
                        label = stringResource(R.string.editor_delete),
                        primary = false,
                        onClick = { onDelete(existingDay.id) },
                        testTag = "day_editor_delete",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PaperActionButton(
                        label = stringResource(R.string.editor_cancel),
                        primary = false,
                        onClick = onDismiss,
                        testTag = "day_editor_cancel",
                        modifier = Modifier.weight(1f),
                    )
                }
                PaperActionButton(
                    label = stringResource(R.string.editor_save),
                    primary = true,
                    onClick = {
                        onSave(
                            yearText.toIntOrNull() ?: initialDate.first,
                            monthText.toIntOrNull() ?: initialDate.second,
                            dayText.toIntOrNull() ?: initialDate.third,
                            customTitle,
                            customShort,
                        )
                    },
                    testTag = "day_editor_save",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun StageEditorDialog(
    existingStage: EventStage?,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, color: StageColor) -> Unit,
    onMove: (delta: Int) -> Unit,
    onDelete: (String) -> Unit,
) {
    var name by remember { mutableStateOf(existingStage?.name ?: "") }
    var color by remember { mutableStateOf(existingStage?.color ?: StageColor.LEAF) }

    EditorModalFrame(
        title = stringResource(if (existingStage == null) R.string.stage_editor_new_title else R.string.stage_editor_edit_title),
        onDismiss = onDismiss,
        testTag = "stage_editor_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PaperTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.stage_field_name),
                placeholder = "Ex: Grande Scène, Chapiteau, Club…",
            )

            FieldLabel(stringResource(R.string.stage_field_color))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StageColor.entries.forEach { option ->
                    val selected = color == option
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(option.leafHex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) DystopiaPalette.PaperInk else DystopiaPalette.PaperBorder,
                                shape = CircleShape,
                            )
                            .clickable(role = Role.RadioButton) { color = option },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = option.label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            if (existingStage != null && (canMoveLeft || canMoveRight)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canMoveLeft) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, DystopiaPalette.PaperBorder, RoundedCornerShape(10.dp))
                                .clickable { onMove(-1) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = DystopiaPalette.PaperInk, modifier = Modifier.size(16.dp))
                            Text(" Déplacer à gauche", style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DystopiaPalette.PaperInk))
                        }
                    }
                    if (canMoveRight) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, DystopiaPalette.PaperBorder, RoundedCornerShape(10.dp))
                                .clickable { onMove(1) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Déplacer à droite ", style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DystopiaPalette.PaperInk))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = DystopiaPalette.PaperInk, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingStage != null && canDelete) {
                    PaperActionButton(
                        label = stringResource(R.string.editor_delete),
                        primary = false,
                        onClick = { onDelete(existingStage.id) },
                        testTag = "stage_editor_delete",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PaperActionButton(
                        label = stringResource(R.string.editor_cancel),
                        primary = false,
                        onClick = onDismiss,
                        testTag = "stage_editor_cancel",
                        modifier = Modifier.weight(1f),
                    )
                }
                PaperActionButton(
                    label = stringResource(R.string.editor_save),
                    primary = true,
                    onClick = { onSave(name, color) },
                    testTag = "stage_editor_save",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotEditorDialog(
    existingSlot: Slot?,
    day: EventDay,
    defaultStageId: String,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onSave: (stageId: String, name: String, startHhmm: String, endHhmm: String, sub: String, addToFav: Boolean) -> Unit,
    onDelete: (String) -> Unit,
) {
    var stageId by remember { mutableStateOf(existingSlot?.stageId ?: defaultStageId) }
    var name by remember { mutableStateOf(existingSlot?.name ?: "") }
    var sub by remember { mutableStateOf(existingSlot?.sub ?: "") }
    var startMin by remember {
        mutableIntStateOf(
            existingSlot?.startMin
                ?: day.slots.filter { it.stageId == defaultStageId }.maxOfOrNull { it.endMin + 15 }
                ?: DystopiaSchedule.toEventMinutes("20:00"),
        )
    }
    var endMin by remember {
        mutableIntStateOf(existingSlot?.endMin ?: (startMin + 45))
    }
    var addToFav by remember { mutableStateOf(if (existingSlot != null) isFavorite else true) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    val startStr = DystopiaSchedule.formatTime(startMin)
    val endStr = DystopiaSchedule.formatTime(endMin)
    val overlaps = remember(stageId, startMin, endMin, day.slots, existingSlot) {
        val (s, e) = DystopiaSchedule.toSlotMinutes(startStr, endStr)
        DystopiaSchedule.findStageOverlaps(day.slots, stageId, s, e, excludeSlotId = existingSlot?.id)
    }

    EditorModalFrame(
        title = stringResource(if (existingSlot == null) R.string.slot_editor_new_title else R.string.slot_editor_edit_title),
        onDismiss = onDismiss,
        testTag = "slot_editor_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PaperTextField(
                value = name,
                onValueChange = { name = it },
                label = stringResource(R.string.slot_field_artist),
                placeholder = "Ex: Tracy De Sa",
            )

            if (day.stages.size > 1) {
                FieldLabel(stringResource(R.string.slot_field_stage))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    day.stages.forEach { st ->
                        PaperActionButton(
                            label = st.name,
                            primary = stageId == st.id,
                            onClick = { stageId = st.id },
                            testTag = "slot_stage_pick_${st.id}",
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.slot_field_start))
                    TimeBoxButton(
                        timeText = startStr,
                        onClick = { pickingStart = true },
                        testTag = "slot_start_time_btn",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.slot_field_end))
                    TimeBoxButton(
                        timeText = endStr,
                        onClick = { pickingEnd = true },
                        testTag = "slot_end_time_btn",
                    )
                }
            }

            FieldLabel(stringResource(R.string.slot_field_duration))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DystopiaSchedule.durationPresets.forEach { mins ->
                    val active = (endMin - startMin) == mins
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) DystopiaPalette.PaperInk else Color.White)
                            .border(1.dp, DystopiaPalette.PaperBorder, RoundedCornerShape(999.dp))
                            .clickable { endMin = startMin + mins }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "${mins}'",
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (active) DystopiaPalette.Paper else DystopiaPalette.PaperInk,
                            ),
                        )
                    }
                }
            }

            if (overlaps.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DystopiaPalette.Now.copy(alpha = 0.16f))
                        .border(1.dp, DystopiaPalette.Now, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.slot_overlap_warning,
                            overlaps.joinToString(", ") { it.name },
                        ),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = DystopiaPalette.NowInk,
                        ),
                    )
                }
            }

            PaperTextField(
                value = sub,
                onValueChange = { sub = it },
                label = stringResource(R.string.slot_field_sub),
                placeholder = "Ex: Live, DJ Set, B2B…",
            )

            PaperCheckboxRow(
                label = stringResource(R.string.slot_field_fav),
                checked = addToFav,
                onCheckedChange = { addToFav = it },
                testTag = "slot_fav_checkbox",
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingSlot != null) {
                    PaperActionButton(
                        label = stringResource(R.string.editor_delete),
                        primary = false,
                        onClick = { onDelete(existingSlot.id) },
                        testTag = "slot_editor_delete",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PaperActionButton(
                        label = stringResource(R.string.editor_cancel),
                        primary = false,
                        onClick = onDismiss,
                        testTag = "slot_editor_cancel",
                        modifier = Modifier.weight(1f),
                    )
                }
                PaperActionButton(
                    label = stringResource(R.string.editor_save),
                    primary = true,
                    onClick = {
                        if (name.isNotBlank()) {
                            onSave(stageId, name, startStr, endStr, sub, addToFav)
                        }
                    },
                    testTag = "slot_editor_save",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (pickingStart || pickingEnd) {
        val currentMin = if (pickingStart) startMin else endMin
        val normalized = ((floor(currentMin.toDouble()).toInt() % 1440) + 1440) % 1440
        val pickerState = rememberTimePickerState(
            initialHour = normalized / 60,
            initialMinute = normalized % 60,
            is24Hour = true,
        )
        Dialog(onDismissRequest = {
            pickingStart = false
            pickingEnd = false
        }) {
            PaperModalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(if (pickingStart) R.string.slot_field_start else R.string.slot_field_end).uppercase(),
                        style = TextStyle(
                            fontFamily = AntonFontFamily,
                            fontSize = 22.sp,
                            color = DystopiaPalette.PaperInk,
                        ),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = Color(0xFFEAF2DE),
                            selectorColor = DystopiaPalette.PaperInk,
                            containerColor = DystopiaPalette.Paper,
                            clockDialSelectedContentColor = DystopiaPalette.Paper,
                            clockDialUnselectedContentColor = DystopiaPalette.PaperInk,
                            timeSelectorSelectedContainerColor = DystopiaPalette.PaperInk,
                            timeSelectorUnselectedContainerColor = Color(0xFFEAF2DE),
                            timeSelectorSelectedContentColor = DystopiaPalette.Paper,
                            timeSelectorUnselectedContentColor = DystopiaPalette.PaperInk,
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PaperActionButton(
                            label = stringResource(R.string.editor_cancel),
                            primary = false,
                            onClick = {
                                pickingStart = false
                                pickingEnd = false
                            },
                            testTag = "slot_picker_cancel",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.alert_ok),
                            primary = true,
                            onClick = {
                                val nextEvMin = DystopiaSchedule.toEventMinutes(pickerState.hour, pickerState.minute)
                                if (pickingStart) {
                                    val oldDuration = (endMin - startMin).coerceIn(15, 360)
                                    startMin = nextEvMin
                                    endMin = startMin + oldDuration
                                } else {
                                    endMin = if (nextEvMin <= startMin) nextEvMin + 1440 else nextEvMin
                                }
                                pickingStart = false
                                pickingEnd = false
                            },
                            testTag = "slot_picker_confirm",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BulkImportDialog(
    day: EventDay,
    defaultStageId: String,
    onDismiss: () -> Unit,
    onImport: (rawText: String, stageId: String, addToFavorites: Boolean) -> Unit,
) {
    var stageId by remember { mutableStateOf(defaultStageId) }
    var rawText by remember { mutableStateOf("") }
    var addToFav by remember { mutableStateOf(true) }
    val selectedStage = day.stageById(stageId) ?: day.stages.first()
    val previewSlots = remember(rawText, selectedStage, day.id) {
        LineupTextParser.parse(rawText, day.id, selectedStage)
    }

    EditorModalFrame(
        title = stringResource(R.string.bulk_title),
        onDismiss = onDismiss,
        testTag = "bulk_import_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = stringResource(R.string.bulk_hint),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = DystopiaPalette.PaperDim,
                ),
            )

            if (day.stages.size > 1) {
                FieldLabel(stringResource(R.string.slot_field_stage))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    day.stages.forEach { st ->
                        PaperActionButton(
                            label = st.name,
                            primary = stageId == st.id,
                            onClick = { stageId = st.id },
                            testTag = "bulk_stage_${st.id}",
                        )
                    }
                }
            }

            OutlinedTextField(
                value = rawText,
                onValueChange = { rawText = it },
                placeholder = {
                    Text(
                        "19:45 - 20:15 Tracy De Sa\n20:30 - 21:15 Felhur & Andro\n21:30 - 22:15 Al'Tarba\n22:45 - 00:15 Neg'Marrons",
                        fontSize = 12.sp,
                    )
                },
                minLines = 5,
                maxLines = 8,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = DystopiaPalette.PaperInk,
                    unfocusedTextColor = DystopiaPalette.PaperInk,
                    focusedBorderColor = DystopiaPalette.PaperAccent,
                    unfocusedBorderColor = DystopiaPalette.PaperBorder,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.bulk_preview_format, previewSlots.size),
                style = TextStyle(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = DystopiaPalette.PaperAccent,
                ),
            )

            if (previewSlots.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEAF2DE))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    previewSlots.take(5).forEach { sl ->
                        Text(
                            text = "${DystopiaSchedule.formatTime(sl.startMin)}–${DystopiaSchedule.formatTime(sl.endMin)} · ${sl.name}",
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = DystopiaPalette.PaperInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (previewSlots.size > 5) {
                        Text(
                            text = "+ ${previewSlots.size - 5} autre(s)…",
                            style = TextStyle(fontFamily = InterFontFamily, fontSize = 11.5.sp, color = DystopiaPalette.PaperDim),
                        )
                    }
                }
            }

            PaperCheckboxRow(
                label = stringResource(R.string.slot_field_fav),
                checked = addToFav,
                onCheckedChange = { addToFav = it },
                testTag = "bulk_fav_checkbox",
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.editor_cancel),
                    primary = false,
                    onClick = onDismiss,
                    testTag = "bulk_cancel",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.bulk_import_btn),
                    primary = true,
                    onClick = { onImport(rawText, stageId, addToFav) },
                    testTag = "bulk_confirm",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
fun JsonTransferDialog(
    exportedJson: String,
    onDismiss: () -> Unit,
    onCopyJson: (String) -> Unit,
    onShareJson: (String) -> Unit,
    onImportJson: (String) -> Unit,
) {
    var importText by remember { mutableStateOf("") }

    EditorModalFrame(
        title = stringResource(R.string.json_title),
        onDismiss = onDismiss,
        testTag = "json_transfer_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.json_export_copy),
                    primary = false,
                    onClick = { onCopyJson(exportedJson) },
                    testTag = "json_copy_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.json_export_share),
                    primary = true,
                    onClick = { onShareJson(exportedJson) },
                    testTag = "json_share_btn",
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = DystopiaPalette.PaperSubtleDivider)

            FieldLabel(stringResource(R.string.json_import_hint))
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it },
                placeholder = { Text("{ \"title\": ... }", fontSize = 12.sp) },
                minLines = 4,
                maxLines = 7,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = DystopiaPalette.PaperInk,
                    unfocusedTextColor = DystopiaPalette.PaperInk,
                    focusedBorderColor = DystopiaPalette.PaperAccent,
                    unfocusedBorderColor = DystopiaPalette.PaperBorder,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.editor_cancel),
                    primary = false,
                    onClick = onDismiss,
                    testTag = "json_cancel_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.json_import_btn),
                    primary = true,
                    onClick = { onImportJson(importText) },
                    testTag = "json_import_btn",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun EditorModalFrame(
    title: String,
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            PaperModalCard(
                modifier = Modifier
                    .widthIn(max = 440.dp)
                    .fillMaxWidth()
                    .testTag(testTag),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = title.uppercase(),
                            style = TextStyle(
                                fontFamily = AntonFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 23.sp,
                                letterSpacing = 0.7.sp,
                                color = DystopiaPalette.PaperInk,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, DystopiaPalette.PaperBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = DystopiaPalette.PaperInk,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    content()
                }
            }
        }
    }
}

@Composable
private fun PaperTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
) {
    Column(modifier = modifier) {
        FieldLabel(label)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, fontSize = 13.sp, color = DystopiaPalette.PaperDim.copy(alpha = 0.6f)) }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = DystopiaPalette.PaperInk,
                unfocusedTextColor = DystopiaPalette.PaperInk,
                focusedBorderColor = DystopiaPalette.PaperAccent,
                unfocusedBorderColor = DystopiaPalette.PaperBorder,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TimeBoxButton(
    timeText: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, DystopiaPalette.PaperBorder, RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = timeText,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = DystopiaPalette.PaperInk,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
