package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.util.Calendar

@Composable
fun SectionHeader(
    title: String,
    countText: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp, start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (countText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = countText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun LoadPill(
    load: DayLoad,
    settings: PtaskSettings,
    mini: Boolean = false,
    onPrimaryCard: Boolean = false
) {
    val extra = LocalPtaskColors.current
    val cs = MaterialTheme.colorScheme
    val (bg, fg) = when (load.state) {
        LoadState.OVER -> cs.errorContainer to cs.onErrorContainer
        LoadState.WARN -> extra.warnBg to extra.warnFg
        LoadState.OK -> if (onPrimaryCard) extra.okBg to extra.okFg else cs.secondaryContainer to cs.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(if (mini) 10.dp else 14.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (mini) 9.dp else 12.dp,
                vertical = if (mini) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (load.state == LoadState.OVER) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(if (mini) 13.dp else 15.dp)
            )
            Text(
                text = PtaskLogic.loadLabel(load),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (mini) 11.sp else 12.sp,
                    letterSpacing = 0.sp
                ),
                color = fg
            )
            Text(
                text = PtaskLogic.loadDetail(load, settings),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = if (mini) 10.sp else 11.sp),
                color = fg.copy(alpha = 0.82f)
            )
        }
    }
}

@Composable
fun ProgressRing(
    percent: Int,
    size: Dp = 72.dp,
    strokeWidth: Dp = 7.dp,
    trackColor: Color = Color.White.copy(alpha = 0.45f),
    progressColor: Color = MaterialTheme.colorScheme.primary,
    centerContent: @Composable () -> Unit
) {
    val animPct by animateFloatAsState(
        targetValue = (percent.coerceIn(0, 100)) / 100f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "ring_pct"
    )
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * animPct,
                useCenter = false,
                style = stroke
            )
        }
        centerContent()
    }
}

@Composable
fun BannerCard(
    icon: ImageVector,
    text: String,
    isErrorTone: Boolean,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val container = if (isErrorTone) cs.errorContainer else cs.tertiaryContainer
    val content = if (isErrorTone) cs.onErrorContainer else cs.onTertiaryContainer
    val btnBg = if (isErrorTone) cs.error else cs.tertiary
    val btnFg = if (isErrorTone) cs.onError else cs.onTertiary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = container,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                Text(text, style = MaterialTheme.typography.titleSmall, color = content)
            }
            if (primaryActionLabel != null || secondaryActionLabel != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (primaryActionLabel != null && onPrimaryAction != null) {
                        Button(
                            onClick = onPrimaryAction,
                            colors = ButtonDefaults.buttonColors(containerColor = btnBg, contentColor = btnFg),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Text(primaryActionLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        FilledTonalButton(
                            onClick = onSecondaryAction,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = cs.surface.copy(alpha = 0.65f),
                                contentColor = content
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Text(secondaryActionLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickAddBar(
    placeholder: String,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var text by remember { mutableStateOf("") }
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(16.dp),
            color = cs.surfaceContainerLowest,
            border = BorderStroke(1.dp, cs.outlineVariant)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (text.isEmpty()) {
                    Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = cs.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (text.isNotBlank()) { onAdd(text); text = "" }
                    }),
                    modifier = Modifier.fillMaxWidth().testTag("quick_add_input")
                )
            }
        }
        FilledIconButton(
            onClick = { if (text.isNotBlank()) { onAdd(text); text = "" } },
            shape = RoundedCornerShape(16.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = cs.primary, contentColor = cs.onPrimary),
            modifier = Modifier.size(48.dp).testTag("quick_add_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Ajouter")
        }
    }
}

@Composable
fun CheckCircle(
    checked: Boolean,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    contentDescription: String = "Terminer",
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "check_scale"
    )
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .size(48.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .scale(scale)
                .size(26.dp)
                .clip(CircleShape)
                .background(if (checked) tint else Color.Transparent)
                .border(
                    width = 2.dp,
                    color = if (checked) tint else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun TaskCard(
    task: TaskItem,
    group: GroupItem?,
    goal: GoalItem?,
    isExpanded: Boolean,
    hideTodayDate: Boolean = false,
    onToggleDone: () -> Unit,
    onTapBody: () -> Unit,
    onOpenEdit: () -> Unit,
    onFocusStart: () -> Unit,
    onToggleStar: () -> Unit,
    onSnooze: () -> Unit,
    onToggleSub: (String) -> Unit,
    onAddSub: (String) -> Unit,
    onEditSub: (String, String) -> Unit,
    onDeleteSub: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val t = PtaskLogic.today()
    val prioColor = when (task.priority) {
        2 -> extra.prioHigh
        1 -> extra.prioMed
        else -> Color.Transparent
    }
    val subCount = task.subtasks.size
    val subDone = task.subtasks.count { it.done }
    val isFocus = task.focusDate == t
    var newSubText by remember(task.id) { mutableStateOf("") }
    var editingSubId by remember(task.id) { mutableStateOf<String?>(null) }
    var editingSubText by remember(task.id) { mutableStateOf("") }

    @OptIn(ExperimentalFoundationApi::class)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (task.done) 0.72f else 1f)
            .combinedClickable(onClick = onTapBody, onLongClick = onOpenEdit)
            .testTag("task_card_${task.id}")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Left priority bar
            if (!task.done && task.priority > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(vertical = 16.dp)
                        .width(4.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(prioColor)
                )
            }
            Column(modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    CheckCircle(checked = task.done, onClick = onToggleDone)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 10.dp, bottom = 6.dp, end = 4.dp)
                    ) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
                            ),
                            color = cs.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (task.notes.isNotBlank()) {
                            Text(
                                text = task.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        // Meta tags row
                        val showDate = task.due != null && !(hideTodayDate && task.due == t)
                        val hasMeta = task.time != null || task.dur != null || showDate || group != null || goal != null ||
                            task.repeat != "none" || (task.remind != null && !task.done) || task.spent != null || task.priority > 0
                        if (hasMeta) {
                            Spacer(Modifier.height(6.dp))
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val timeTxt = when {
                                    task.time != null && task.dur != null -> "${task.time} · ${PtaskLogic.fmtDur(task.dur)}"
                                    task.time != null -> task.time
                                    task.dur != null -> PtaskLogic.fmtDur(task.dur)
                                    else -> ""
                                }
                                if (timeTxt.isNotEmpty()) {
                                    MetaTag(
                                        icon = Icons.Rounded.Schedule,
                                        text = timeTxt,
                                        tint = if (task.time != null) cs.primary else cs.onSurfaceVariant
                                    )
                                }
                                if (showDate) {
                                    val isLate = !task.done && task.due!! < t
                                    val isToday = !task.done && task.due == t
                                    MetaTag(
                                        icon = if (isLate) Icons.Rounded.History else Icons.Rounded.CalendarToday,
                                        text = PtaskLogic.fmtDate(task.due),
                                        tint = when {
                                            isLate -> cs.error
                                            isToday -> cs.primary
                                            else -> cs.onSurfaceVariant
                                        }
                                    )
                                }
                                if (group != null) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(parseHexColor(group.color)))
                                        Text(group.name, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                    }
                                }
                                if (goal != null) {
                                    val gc = parseHexColor(goal.color)
                                    MetaTag(icon = PtaskConstants.iconFor(goal.icon), text = goal.name, tint = gc)
                                }
                                if (task.repeat != "none") {
                                    MetaTag(icon = Icons.Rounded.Repeat, text = RepeatMode.fromId(task.repeat).label, tint = cs.onSurfaceVariant)
                                }
                                if (task.remind != null && !task.done) {
                                    MetaTag(icon = Icons.Rounded.Notifications, text = task.remind, tint = cs.onSurfaceVariant)
                                }
                                if (task.spent != null && task.spent > 0) {
                                    val spTxt = PtaskLogic.fmtDur(task.spent) + (task.dur?.let { " / ${PtaskLogic.fmtDur(it)}" } ?: "")
                                    MetaTag(icon = Icons.Rounded.Timer, text = spTxt, tint = cs.onSurfaceVariant)
                                }
                                if (task.priority > 0 && !task.done) {
                                    MetaTag(
                                        icon = Icons.Rounded.Flag,
                                        text = PtaskConstants.PRIO_LABELS[task.priority],
                                        tint = prioColor
                                    )
                                }
                            }
                        }
                        if (subCount > 0) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = { subDone.toFloat() / subCount },
                                    modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = cs.primary,
                                    trackColor = cs.surfaceContainerHighest
                                )
                                Text("$subDone/$subCount", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                IconButton(
                                    onClick = onOpenEdit,
                                    modifier = Modifier.testTag("edit_btn_${task.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = "Modifier la tâche",
                                        tint = cs.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    // Side quick actions
                    if (!task.done || subCount > 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row {
                                if (!task.done) {
                                    IconButton(onClick = onFocusStart, modifier = Modifier.testTag("focus_btn_${task.id}")) {
                                        Icon(Icons.Rounded.Timer, contentDescription = "Session de concentration", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                    IconButton(onClick = onToggleStar, modifier = Modifier.testTag("star_btn_${task.id}")) {
                                        Icon(
                                            if (isFocus) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = "Essentiel du jour",
                                            tint = if (isFocus) Color(0xFFD99A00) else cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                            Row {
                                if (!task.done) {
                                    IconButton(onClick = onSnooze, modifier = Modifier.testTag("snooze_btn_${task.id}")) {
                                        Icon(Icons.Rounded.EventRepeat, contentDescription = "Reporter", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                }
                                if (subCount > 0) {
                                    IconButton(onClick = onTapBody) {
                                        Icon(
                                            if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                            contentDescription = "Sous-tâches",
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Expandable subtasks drawer
                AnimatedVisibility(
                    visible = isExpanded && subCount > 0,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 10.dp, bottom = 10.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                        task.subtasks.forEach { s ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = s.done,
                                    onCheckedChange = { onToggleSub(s.id) }
                                )
                                if (editingSubId == s.id) {
                                    OutlinedTextField(
                                        value = editingSubText,
                                        onValueChange = { editingSubText = it },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(onDone = {
                                            onEditSub(s.id, editingSubText)
                                            editingSubId = null
                                        })
                                    )
                                    IconButton(onClick = { onEditSub(s.id, editingSubText); editingSubId = null }) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Valider", modifier = Modifier.size(18.dp))
                                    }
                                } else {
                                    Text(
                                        text = s.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (s.done) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (s.done) cs.onSurfaceVariant else cs.onSurface,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                editingSubId = s.id
                                                editingSubText = s.title
                                            }
                                    )
                                    IconButton(onClick = { editingSubId = s.id; editingSubText = s.title }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                    }
                                    IconButton(onClick = { onDeleteSub(s.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newSubText,
                                onValueChange = { newSubText = it },
                                placeholder = { Text("Ajouter une sous-tâche…", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (newSubText.isNotBlank()) { onAddSub(newSubText); newSubText = "" }
                                })
                            )
                            FilledTonalIconButton(
                                onClick = { if (newSubText.isNotBlank()) { onAddSub(newSubText); newSubText = "" } },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Ajouter une sous-tâche")
                            }
                        }
                        TextButton(
                            onClick = onOpenEdit,
                            modifier = Modifier.align(Alignment.Start)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Modifier la tâche")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaTag(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun HabitRowCard(
    habit: HabitItem,
    dayStr: String,
    onToggle: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val on = habit.days[dayStr] == true
    val streak = PtaskLogic.streakOf(habit)
    val hColor = parseHexColor(habit.color)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cs.surfaceContainerLow,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CheckCircle(checked = on, tint = cs.primary, onClick = onToggle, contentDescription = "Valider l'habitude")
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(hColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(PtaskConstants.iconFor(habit.icon), contentDescription = null, tint = hColor, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(habit.name, style = MaterialTheme.typography.titleSmall, color = cs.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (streak >= 3) extra.prioMed else cs.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (streak > 0) "$streak jour${if (streak > 1) "s" else ""} de suite" else "À commencer",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (streak >= 3) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (streak >= 3) extra.prioMed else cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = cs.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(6.dp))
            Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ColorSwatchRow(
    selectedHex: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PtaskConstants.COLORS.forEach { hex ->
            val selected = hex.equals(selectedHex, ignoreCase = true)
            val color = parseHexColor(hex)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (selected) 36.dp else 32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .then(
                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) Icon(Icons.Rounded.Check, contentDescription = hex, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun IconPickerGrid(
    selectedKey: String,
    accentHex: String,
    onSelect: (String) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val accent = parseHexColor(accentHex)
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PtaskConstants.HABIT_ICONS.forEach { opt ->
            val selected = opt.key == selectedKey
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (selected) accent.copy(alpha = 0.18f) else cs.surfaceContainerHigh,
                border = if (selected) BorderStroke(1.5.dp, accent) else null,
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onSelect(opt.key) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        opt.icon,
                        contentDescription = opt.label,
                        tint = if (selected) accent else cs.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DatePickerField(
    dateStr: String?,
    label: String = "Sans date",
    onDatePicked: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable {
                val cal = if (dateStr != null) PtaskLogic.parseCal(dateStr) else Calendar.getInstance()
                DatePickerDialog(
                    context,
                    { _, y, m, d ->
                        val res = "${y}-${PtaskLogic.pad(m + 1)}-${PtaskLogic.pad(d)}"
                        onDatePicked(res)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = if (dateStr != null) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                text = if (dateStr != null) PtaskLogic.fmtDate(dateStr) else label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (dateStr != null) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (dateStr != null) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Effacer la date",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable { onDatePicked(null) }
                )
            }
        }
    }
}

@Composable
fun TimePickerField(
    timeStr: String?,
    label: String = "Heure",
    icon: ImageVector = Icons.Rounded.Schedule,
    onTimePicked: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLowest,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable {
                val initMin = if (timeStr != null && PtaskLogic.okTime(timeStr)) PtaskLogic.tmin(timeStr) else 9 * 60
                TimePickerDialog(
                    context,
                    { _, h, m -> onTimePicked("${PtaskLogic.pad(h)}:${PtaskLogic.pad(m)}") },
                    initMin / 60,
                    initMin % 60,
                    true
                ).show()
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (timeStr != null) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Text(
                text = timeStr ?: label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (timeStr != null) cs.onSurface else cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (timeStr != null) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = "Effacer l'heure",
                    tint = cs.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).clickable { onTimePicked(null) }
                )
            }
        }
    }
}

@Composable
fun LockedMomentCard(
    kind: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val isEvening = kind == "evening"
    val title = if (isEvening) "Bilan du soir" else "Rituel du dimanche"
    val sub = if (isEvening) {
        val w = PtaskLogic.untilEvening()
        "Disponible à ${PtaskLogic.EVENING_HOUR}:00${if (w.isNotEmpty()) " · dans $w" else ""}"
    } else {
        "Réservé au dimanche · ${PtaskLogic.untilSunday()}"
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cs.surfaceContainer,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier.fillMaxWidth().alpha(0.76f).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                if (isEvening) Icons.Rounded.DarkMode else Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = cs.onSurfaceVariant
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = cs.onSurfaceVariant)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Icon(Icons.Rounded.Lock, contentDescription = "Verrouillé", tint = cs.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun QrCodeImage(content: String, size: Dp = 168.dp, modifier: Modifier = Modifier) {
    val bitmap = remember(content) {
        runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 400, 400)
            val bmp = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
            for (x in 0 until matrix.width) {
                for (y in 0 until matrix.height) {
                    bmp.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
    if (bitmap != null) {
        Surface(shape = RoundedCornerShape(16.dp), color = Color.White, shadowElevation = 2.dp, modifier = modifier) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "QR code d'invitation",
                modifier = Modifier.padding(10.dp).size(size)
            )
        }
    }
}
