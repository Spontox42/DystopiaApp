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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CircularProgressIndicator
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
import com.example.model.EventTemplate
import com.example.model.EventTheme
import com.example.model.LineupTextParser
import com.example.model.ScheduleMode
import com.example.model.Slot
import com.example.model.StageColor
import com.example.model.TimetableEvent
import com.example.model.TimetableLibrary
import com.example.ui.PosterScanState
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalEventPalette
import java.util.Calendar
import kotlin.math.floor

@Composable
fun TimetableManagerDialog(
    library: TimetableLibrary,
    onDismiss: () -> Unit,
    onSelectEvent: (String) -> Unit,
    onNewEvent: () -> Unit,
    onOpenPosterScan: () -> Unit,
    onEditCurrentEvent: () -> Unit,
    onDuplicateCurrentEvent: () -> Unit,
    onDeleteEvent: (String) -> Unit,
    onOpenJsonTransfer: () -> Unit,
) {
    val palette = LocalEventPalette.current
    EditorModalFrame(
        title = stringResource(R.string.manager_title),
        onDismiss = onDismiss,
        testTag = "timetable_manager_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            library.events.forEach { evt ->
                val isActive = evt.id == library.activeEventId
                val totalSets = evt.days.sumOf { it.slots.size }
                val daysLabel = if (evt.days.size == 1) "1 jour" else "${evt.days.size} jours"
                val modeBadge = if (evt.scheduleMode == ScheduleMode.DAYTIME) "Journée" else "Nuit"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isActive) Color(evt.theme.accentHex).copy(alpha = 0.20f) else Color.White)
                        .border(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) Color(evt.theme.paperAccentHex) else palette.paperBorder,
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable(role = Role.Button) { onSelectEvent(evt.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(evt.theme.leafHex))
                            .border(1.dp, Color(evt.theme.bgHex), CircleShape),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = evt.title,
                            style = TextStyle(
                                fontFamily = AntonFontFamily,
                                fontSize = 18.sp,
                                color = palette.paperInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                if (evt.subtitle.isNotBlank()) append(evt.subtitle).append(" · ")
                                append("$daysLabel · $totalSets sets · $modeBadge")
                            },
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = palette.paperDim,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(palette.paperInk)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "ACTIF",
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 9.sp,
                                    color = palette.paper,
                                ),
                            )
                        }
                    } else if (library.events.size > 1) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { onDeleteEvent(evt.id) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.editor_delete),
                                tint = palette.now,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PaperActionButton(
                    label = stringResource(R.string.manager_new_event),
                    primary = true,
                    onClick = onNewEvent,
                    testTag = "manager_new_event_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.manager_scan_poster),
                    primary = false,
                    onClick = onOpenPosterScan,
                    testTag = "manager_scan_poster_btn",
                    modifier = Modifier.weight(1f),
                )
            }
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
    onCreate: (
        title: String,
        subtitle: String,
        stageCount: Int,
        nightCount: Int,
        year: Int,
        month: Int,
        day: Int,
        scheduleMode: ScheduleMode,
        theme: EventTheme,
        template: EventTemplate,
    ) -> Unit,
    onSaveEdit: (
        title: String,
        subtitle: String,
        rulesNote: String,
        theme: EventTheme,
        scheduleMode: ScheduleMode,
    ) -> Unit,
) {
    val palette = LocalEventPalette.current
    val nowCal = remember { Calendar.getInstance() }
    var template by remember { mutableStateOf(EventTemplate.FESTIVAL) }
    var title by remember { mutableStateOf(if (isCreating) "" else initialEvent?.title.orEmpty()) }
    var subtitle by remember { mutableStateOf(if (isCreating) "" else initialEvent?.subtitle.orEmpty()) }
    var rulesNote by remember { mutableStateOf(if (isCreating) "" else initialEvent?.rulesNote.orEmpty()) }
    var stageCount by remember { mutableIntStateOf(if (isCreating) template.defaultStages else 1) }
    var nightCount by remember { mutableIntStateOf(if (isCreating) template.defaultDays else 1) }
    var scheduleMode by remember {
        mutableStateOf(
            if (isCreating) template.scheduleMode else (initialEvent?.scheduleMode ?: ScheduleMode.OVERNIGHT),
        )
    }
    var selectedTheme by remember {
        mutableStateOf(
            if (isCreating) template.theme else (initialEvent?.theme ?: EventTheme.FOREST_LIME),
        )
    }
    var dayText by remember { mutableStateOf(nowCal.get(Calendar.DAY_OF_MONTH).toString()) }
    var monthText by remember { mutableStateOf((nowCal.get(Calendar.MONTH) + 1).toString()) }
    var yearText by remember { mutableStateOf(nowCal.get(Calendar.YEAR).toString()) }

    EditorModalFrame(
        title = stringResource(if (isCreating) R.string.event_editor_new_title else R.string.event_editor_edit_title),
        onDismiss = onDismiss,
        testTag = "event_meta_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (isCreating) {
                FieldLabel(stringResource(R.string.event_field_template))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    EventTemplate.entries.forEach { item ->
                        val active = template == item
                        Column(
                            modifier = Modifier
                                .widthIn(min = 120.dp)
                                .testTag("template_chip_${item.key}")
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) palette.paperInk else Color.White)
                                .border(
                                    width = 1.dp,
                                    color = if (active) palette.paperInk else palette.paperBorder,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable(role = Role.RadioButton) {
                                    template = item
                                    stageCount = item.defaultStages
                                    nightCount = item.defaultDays
                                    scheduleMode = item.scheduleMode
                                    selectedTheme = item.theme
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = item.label,
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (active) palette.paper else palette.paperInk,
                                ),
                            )
                            Text(
                                text = item.desc,
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    color = if (active) palette.paper.copy(alpha = 0.8f) else palette.paperDim,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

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

            FieldLabel(stringResource(R.string.event_field_schedule_mode))
            ScheduleModeSelector(
                selected = scheduleMode,
                onSelect = { scheduleMode = it },
                tagPrefix = "event_schedule_mode",
            )

            FieldLabel(stringResource(R.string.event_field_theme))
            EventThemePicker(
                selected = selectedTheme,
                onSelect = { selectedTheme = it },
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
                                scheduleMode,
                                selectedTheme,
                                template,
                            )
                        } else {
                            onSaveEdit(title, subtitle, rulesNote, selectedTheme, scheduleMode)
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
    onSave: (
        year: Int,
        month: Int,
        dayOfMonth: Int,
        customTitle: String,
        customShort: String,
        scheduleMode: ScheduleMode,
    ) -> Unit,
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
    var scheduleMode by remember {
        mutableStateOf(existingDay?.scheduleMode ?: defaultBaseDay.scheduleMode)
    }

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

            FieldLabel(stringResource(R.string.event_field_schedule_mode))
            ScheduleModeSelector(
                selected = scheduleMode,
                onSelect = { scheduleMode = it },
                tagPrefix = "day_schedule_mode",
            )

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
                            scheduleMode,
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
    val palette = LocalEventPalette.current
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
                placeholder = "Ex: Grande Scène, Chapiteau, Auditorium…",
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
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(option.leafHex))
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) palette.paperInk else palette.paperBorder,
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
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, palette.paperBorder, RoundedCornerShape(10.dp))
                                .clickable { onMove(-1) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = palette.paperInk, modifier = Modifier.size(16.dp))
                            Text(" Déplacer à gauche", style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.paperInk))
                        }
                    }
                    if (canMoveRight) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .border(1.dp, palette.paperBorder, RoundedCornerShape(10.dp))
                                .clickable { onMove(1) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Déplacer à droite ", style = TextStyle(fontFamily = InterFontFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.paperInk))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = palette.paperInk, modifier = Modifier.size(16.dp))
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
    val palette = LocalEventPalette.current
    var stageId by remember { mutableStateOf(existingSlot?.stageId ?: defaultStageId) }
    var name by remember { mutableStateOf(existingSlot?.name ?: "") }
    var sub by remember { mutableStateOf(existingSlot?.sub ?: "") }
    val fallbackStartHhmm = if (day.scheduleMode == ScheduleMode.DAYTIME) "09:00" else "20:00"
    var startMin by remember {
        mutableIntStateOf(
            existingSlot?.startMin
                ?: day.slots.filter { it.stageId == defaultStageId }.maxOfOrNull { it.endMin + 15 }
                ?: DystopiaSchedule.toEventMinutes(fallbackStartHhmm, day.scheduleMode),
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
    val overlaps = remember(stageId, startMin, endMin, day.slots, day.scheduleMode, existingSlot) {
        val (s, e) = DystopiaSchedule.toSlotMinutes(startStr, endStr, day.scheduleMode)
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
                            .background(if (active) palette.paperInk else Color.White)
                            .border(1.dp, palette.paperBorder, RoundedCornerShape(999.dp))
                            .clickable { endMin = startMin + mins }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "${mins}'",
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (active) palette.paper else palette.paperInk,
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
                        .background(palette.now.copy(alpha = 0.16f))
                        .border(1.dp, palette.now, RoundedCornerShape(10.dp))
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
                            color = palette.nowInk,
                        ),
                    )
                }
            }

            PaperTextField(
                value = sub,
                onValueChange = { sub = it },
                label = stringResource(R.string.slot_field_sub),
                placeholder = "Ex: Live, DJ Set, Keynote…",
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
                            color = palette.paperInk,
                        ),
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    TimePicker(
                        state = pickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = Color(0xFFE9EDF2),
                            selectorColor = palette.paperInk,
                            containerColor = palette.paper,
                            clockDialSelectedContentColor = palette.paper,
                            clockDialUnselectedContentColor = palette.paperInk,
                            timeSelectorSelectedContainerColor = palette.paperInk,
                            timeSelectorUnselectedContainerColor = Color(0xFFE9EDF2),
                            timeSelectorSelectedContentColor = palette.paper,
                            timeSelectorUnselectedContentColor = palette.paperInk,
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
                                val nextEvMin = DystopiaSchedule.toEventMinutes(
                                    pickerState.hour,
                                    pickerState.minute,
                                    day.scheduleMode,
                                )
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
    val palette = LocalEventPalette.current
    var stageId by remember { mutableStateOf(defaultStageId) }
    var rawText by remember { mutableStateOf("") }
    var addToFav by remember { mutableStateOf(true) }
    val selectedStage = day.stageById(stageId) ?: day.stages.first()
    val previewSlots = remember(rawText, selectedStage, day.id, day.scheduleMode) {
        LineupTextParser.parse(rawText, day.id, selectedStage, day.scheduleMode)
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
                    color = palette.paperDim,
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
                    val sample = if (day.scheduleMode == ScheduleMode.DAYTIME) {
                        "09:00 - 10:00 Keynote d'ouverture\n10:30 - 12:00 Table ronde\n14:00 - 15:30 Atelier pratique"
                    } else {
                        "19:45 - 20:15 Tracy De Sa\n20:30 - 21:15 Felhur & Andro\n21:30 - 22:15 Al'Tarba\n22:45 - 00:15 Neg'Marrons"
                    }
                    Text(sample, fontSize = 12.sp)
                },
                minLines = 5,
                maxLines = 8,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.paperInk,
                    unfocusedTextColor = palette.paperInk,
                    focusedBorderColor = palette.paperAccent,
                    unfocusedBorderColor = palette.paperBorder,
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
                    color = palette.paperAccent,
                ),
            )

            if (previewSlots.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.lime.copy(alpha = 0.22f))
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
                                color = palette.paperInk,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (previewSlots.size > 5) {
                        Text(
                            text = "+ ${previewSlots.size - 5} autre(s)…",
                            style = TextStyle(fontFamily = InterFontFamily, fontSize = 11.5.sp, color = palette.paperDim),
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
    lastShareCode: String?,
    shareBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveJsonFile: () -> Unit,
    onOpenJsonFile: () -> Unit,
    onExportIcsAll: () -> Unit,
    onExportIcsSelection: () -> Unit,
    onGenerateShareCode: () -> Unit,
    onCopyShareCode: (String) -> Unit,
    onImportShareCode: (String) -> Unit,
    onCopyJson: (String) -> Unit,
    onShareJson: (String) -> Unit,
    onImportJson: (String) -> Unit,
) {
    val palette = LocalEventPalette.current
    var importText by remember { mutableStateOf("") }
    var shareCodeInput by remember { mutableStateOf("") }

    EditorModalFrame(
        title = stringResource(R.string.json_title),
        onDismiss = onDismiss,
        testTag = "json_transfer_dialog",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FieldLabel(stringResource(R.string.json_files_label))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.json_save_file),
                    primary = true,
                    onClick = onSaveJsonFile,
                    testTag = "json_save_file_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.json_open_file),
                    primary = false,
                    onClick = onOpenJsonFile,
                    testTag = "json_open_file_btn",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaperActionButton(
                    label = stringResource(R.string.json_export_ics_all),
                    primary = false,
                    onClick = onExportIcsAll,
                    testTag = "ics_export_all_btn",
                    modifier = Modifier.weight(1f),
                )
                PaperActionButton(
                    label = stringResource(R.string.json_export_ics_sel),
                    primary = false,
                    onClick = onExportIcsSelection,
                    testTag = "ics_export_sel_btn",
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = palette.paperSubtleDivider)

            FieldLabel(stringResource(R.string.json_cloud_share_label))
            PaperActionButton(
                label = if (shareBusy) stringResource(R.string.cloud_sync_loading) else stringResource(R.string.json_share_generate),
                primary = true,
                onClick = { if (!shareBusy) onGenerateShareCode() },
                testTag = "cloud_share_generate_btn",
                modifier = Modifier.fillMaxWidth(),
            )
            if (!lastShareCode.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.lime.copy(alpha = 0.25f))
                        .border(1.dp, palette.paperAccent, RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button) { onCopyShareCode(lastShareCode) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.json_share_code_ready, lastShareCode),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            letterSpacing = 1.2.sp,
                            color = palette.paperInk,
                        ),
                    )
                    Text(
                        text = stringResource(R.string.selection_copy),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.paperAccent,
                        ),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = shareCodeInput,
                    onValueChange = { shareCodeInput = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(8) },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.json_share_code_hint), fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.paperInk,
                        unfocusedTextColor = palette.paperInk,
                        focusedBorderColor = palette.paperAccent,
                        unfocusedBorderColor = palette.paperBorder,
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.weight(1.2f),
                )
                PaperActionButton(
                    label = stringResource(R.string.json_share_import_btn),
                    primary = false,
                    onClick = { if (!shareBusy && shareCodeInput.isNotBlank()) onImportShareCode(shareCodeInput) },
                    testTag = "cloud_share_import_btn",
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(thickness = 1.dp, color = palette.paperSubtleDivider)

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
                    primary = false,
                    onClick = { onShareJson(exportedJson) },
                    testTag = "json_share_btn",
                    modifier = Modifier.weight(1f),
                )
            }

            FieldLabel(stringResource(R.string.json_import_hint))
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it },
                placeholder = { Text("{ \"title\": ... }", fontSize = 12.sp) },
                minLines = 3,
                maxLines = 6,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.paperInk,
                    unfocusedTextColor = palette.paperInk,
                    focusedBorderColor = palette.paperAccent,
                    unfocusedBorderColor = palette.paperBorder,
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
fun PosterScanDialog(
    scanState: PosterScanState,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onConfirmEvent: (TimetableEvent) -> Unit,
) {
    val palette = LocalEventPalette.current
    EditorModalFrame(
        title = stringResource(R.string.scan_title),
        onDismiss = onDismiss,
        testTag = "poster_scan_dialog",
    ) {
        when (scanState) {
            PosterScanState.Idle -> {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(palette.lime.copy(alpha = 0.25f))
                            .border(1.dp, palette.paperAccent, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = palette.paperAccent,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.scan_intro),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = palette.paperDim,
                        ),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperActionButton(
                            label = stringResource(R.string.editor_cancel),
                            primary = false,
                            onClick = onDismiss,
                            testTag = "scan_cancel_btn",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.scan_pick_image),
                            primary = true,
                            onClick = onPickImage,
                            testTag = "scan_pick_image_btn",
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }

            PosterScanState.Scanning -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    CircularProgressIndicator(color = palette.paperAccent)
                    Text(
                        text = stringResource(R.string.scan_loading),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = palette.paperInk,
                        ),
                    )
                }
            }

            is PosterScanState.Error -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.now.copy(alpha = 0.16f))
                            .border(1.dp, palette.now, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = scanState.message,
                            style = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                color = palette.nowInk,
                            ),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperActionButton(
                            label = stringResource(R.string.editor_cancel),
                            primary = false,
                            onClick = onDismiss,
                            testTag = "scan_error_cancel",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.scan_retry),
                            primary = true,
                            onClick = onPickImage,
                            testTag = "scan_retry_btn",
                            modifier = Modifier.weight(1.3f),
                        )
                    }
                }
            }

            is PosterScanState.Preview -> {
                val scanned = scanState.event
                var editedTitle by remember(scanned.id) { mutableStateOf(scanned.title) }
                var editedSubtitle by remember(scanned.id) { mutableStateOf(scanned.subtitle) }
                val totalSlots = scanned.days.sumOf { it.slots.size }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaperTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = stringResource(R.string.event_field_title),
                    )
                    PaperTextField(
                        value = editedSubtitle,
                        onValueChange = { editedSubtitle = it },
                        label = stringResource(R.string.event_field_subtitle),
                    )
                    Text(
                        text = stringResource(R.string.scan_preview_summary_format, scanned.days.size, totalSlots),
                        style = TextStyle(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = palette.paperAccent,
                        ),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White)
                            .border(1.dp, palette.paperBorder, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        scanned.days.take(3).forEach { day ->
                            Text(
                                text = "${day.shortLabel} · ${day.stages.joinToString(", ") { it.name }} (${day.slots.size} sets)",
                                style = TextStyle(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = palette.paperInk,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            day.slots.take(3).forEach { slot ->
                                Text(
                                    text = "  ${DystopiaSchedule.formatTime(slot.startMin)}–${DystopiaSchedule.formatTime(slot.endMin)} · ${slot.name}",
                                    style = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = palette.paperDim,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaperActionButton(
                            label = stringResource(R.string.scan_retry),
                            primary = false,
                            onClick = onPickImage,
                            testTag = "scan_preview_retry_btn",
                            modifier = Modifier.weight(1f),
                        )
                        PaperActionButton(
                            label = stringResource(R.string.scan_confirm_btn),
                            primary = true,
                            onClick = {
                                onConfirmEvent(
                                    scanned.copy(
                                        title = editedTitle,
                                        subtitle = editedSubtitle,
                                    ),
                                )
                            },
                            testTag = "scan_confirm_btn",
                            modifier = Modifier.weight(1.2f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleModeSelector(
    selected: ScheduleMode,
    onSelect: (ScheduleMode) -> Unit,
    tagPrefix: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PaperActionButton(
            label = stringResource(R.string.schedule_mode_overnight),
            primary = selected == ScheduleMode.OVERNIGHT,
            onClick = { onSelect(ScheduleMode.OVERNIGHT) },
            testTag = "${tagPrefix}_overnight",
            modifier = Modifier.weight(1f),
        )
        PaperActionButton(
            label = stringResource(R.string.schedule_mode_daytime),
            primary = selected == ScheduleMode.DAYTIME,
            onClick = { onSelect(ScheduleMode.DAYTIME) },
            testTag = "${tagPrefix}_daytime",
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun EventThemePicker(
    selected: EventTheme,
    onSelect: (EventTheme) -> Unit,
) {
    val palette = LocalEventPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            EventTheme.entries.forEach { option ->
                val isSel = selected == option
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("theme_swatch_${option.key}")
                        .clip(CircleShape)
                        .background(Color(option.bgHex))
                        .border(
                            width = if (isSel) 3.dp else 1.5.dp,
                            color = if (isSel) Color(option.accentHex) else palette.paperBorder,
                            shape = CircleShape,
                        )
                        .clickable(role = Role.RadioButton) { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color(option.accentHex)),
                    )
                }
            }
        }
        Text(
            text = selected.label,
            style = TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = palette.paperDim,
            ),
        )
    }
}

@Composable
private fun EditorModalFrame(
    title: String,
    onDismiss: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    val palette = LocalEventPalette.current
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
                                color = palette.paperInk,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.paperBorder, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = palette.paperInk,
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
    val palette = LocalEventPalette.current
    Column(modifier = modifier) {
        FieldLabel(label)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, fontSize = 13.sp, color = palette.paperDim.copy(alpha = 0.6f)) }
            } else {
                null
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.paperInk,
                unfocusedTextColor = palette.paperInk,
                focusedBorderColor = palette.paperAccent,
                unfocusedBorderColor = palette.paperBorder,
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
    val palette = LocalEventPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(testTag)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .border(1.dp, palette.paperBorder, RoundedCornerShape(12.dp))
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
                color = palette.paperInk,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}
