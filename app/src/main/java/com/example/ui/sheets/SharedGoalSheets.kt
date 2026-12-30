package com.example.ui.sheets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.*
import com.example.ui.PtaskUiState
import com.example.ui.SnackbarTone
import com.example.ui.components.ColorSwatchRow
import com.example.ui.components.DatePickerField
import com.example.ui.components.QrCodeImage
import com.example.ui.theme.LocalPtaskColors
import com.example.ui.theme.parseHexColor
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.math.roundToInt

@Composable
fun NameEditorSheetContent(current: String, onSave: (String) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(current) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Comment dois-je t'appeler ?", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Prénom ou pseudo") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Passer") }
            Button(onClick = { onSave(name) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Enregistrer") }
        }
    }
}

@Composable
fun LoginSheetContent(
    busy: Boolean = false,
    onSignIn: (String, String) -> Unit,
    onOpenRegister: () -> Unit,
    onOpenForgot: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Connexion", style = MaterialTheme.typography.titleLarge)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, enabled = !busy, label = { Text("E-mail") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("login_email"))
        OutlinedTextField(value = pass, onValueChange = { pass = it }, enabled = !busy, label = { Text("Mot de passe") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("login_password"))
        TextButton(onClick = onOpenForgot, enabled = !busy, modifier = Modifier.align(Alignment.End)) { Text("Mot de passe oublié ?") }
        Button(onClick = { onSignIn(email, pass) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("login_submit")) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Se connecter")
            }
        }
        OutlinedButton(onClick = onOpenRegister, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Créer un compte") }
    }
}

@Composable
fun RegisterSheetContent(
    busy: Boolean = false,
    onRegister: (String, String, String, String, String, String, String) -> Unit,
    onOpenLogin: () -> Unit
) {
    var first by remember { mutableStateOf("") }
    var last by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Créer un compte", style = MaterialTheme.typography.titleLarge)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = first, onValueChange = { first = it }, enabled = !busy, label = { Text("Prénom") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            OutlinedTextField(value = last, onValueChange = { last = it }, enabled = !busy, label = { Text("Nom") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = user, onValueChange = { user = it }, enabled = !busy, label = { Text("Nom d'utilisateur") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, enabled = !busy, label = { Text("E-mail") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = phone, onValueChange = { phone = it }, enabled = !busy, label = { Text("Téléphone") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pass, onValueChange = { pass = it }, enabled = !busy, label = { Text("Mot de passe") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pass2, onValueChange = { pass2 = it }, enabled = !busy, label = { Text("Confirmer") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Button(onClick = { onRegister(first, last, user, email, phone, pass, pass2) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp).testTag("register_submit")) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("S'inscrire")
            }
        }
        TextButton(onClick = onOpenLogin, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("J'ai déjà un compte") }
    }
}

@Composable
fun ForgotPasswordSheetContent(busy: Boolean = false, onReset: (String) -> Unit, onClose: () -> Unit) {
    var email by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Réinitialiser le mot de passe", style = MaterialTheme.typography.titleLarge)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = email, onValueChange = { email = it }, enabled = !busy, label = { Text("E-mail") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Button(onClick = { onReset(email) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Envoyer le lien")
            }
        }
        TextButton(onClick = onClose, enabled = !busy, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Annuler") }
    }
}

@Composable
fun ProfileSheetContent(
    account: AccountProfile,
    syncBusy: Boolean = false,
    syncError: String = "",
    lastSyncMs: Long = 0L,
    onSyncNow: () -> Unit = {},
    onSignOut: () -> Unit,
    onClose: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(shape = CircleShape, color = cs.primaryContainer, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(PtaskLogic.initials("${account.firstName} ${account.lastName}".ifBlank { account.username }), style = MaterialTheme.typography.titleLarge, color = cs.onPrimaryContainer)
            }
        }
        Text("${account.firstName} ${account.lastName}".trim().ifBlank { account.username }, style = MaterialTheme.typography.titleLarge)
        Text(account.email, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (syncError.isNotBlank()) Icons.Rounded.SyncProblem else Icons.Rounded.CloudDone,
                        contentDescription = null,
                        tint = if (syncError.isNotBlank()) cs.error else cs.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            syncBusy -> "Synchronisation en cours…"
                            syncError.isNotBlank() -> syncError
                            lastSyncMs > 0L -> "Synchronisation cloud active (tâches, objectifs, habitudes, bilans)"
                            else -> "Compte connecté — prêt à synchroniser"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (syncError.isNotBlank()) cs.error else cs.onSurfaceVariant
                    )
                }
                if (syncBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        FilledTonalButton(
            onClick = onSyncNow,
            enabled = !syncBusy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("profile_sync_now")
        ) {
            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (syncBusy) "Synchronisation…" else "Synchroniser maintenant")
        }

        OutlinedButton(onClick = onSignOut, colors = ButtonDefaults.outlinedButtonColors(contentColor = cs.error), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Se déconnecter")
        }
        TextButton(onClick = onClose) { Text("Fermer") }
    }
}

@Composable
fun SharedNewSheetContent(
    busy: Boolean = false,
    presetName: String = "",
    presetDue: String? = null,
    presetColor: String = PtaskConstants.COLORS[0],
    presetTasks: List<Pair<String, Int?>> = emptyList(),
    onCreate: (String, String, String?, Int, String, List<Pair<String, Int?>>) -> Unit
) {
    var name by remember(presetName) { mutableStateOf(presetName.take(80)) }
    var desc by remember { mutableStateOf("") }
    var due by remember(presetDue) { mutableStateOf(presetDue) }
    var capacity by remember { mutableStateOf(4) }
    var color by remember(presetColor) { mutableStateOf(presetColor.takeIf { PtaskLogic.okColor(it) } ?: PtaskConstants.COLORS[0]) }
    var stepText by remember { mutableStateOf("") }
    var stepDur by remember { mutableStateOf<Int?>(null) }
    var steps by remember(presetTasks) { mutableStateOf(presetTasks) }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Nouvel objectif partagé", style = MaterialTheme.typography.titleLarge)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, enabled = !busy, label = { Text("Nom") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = desc, onValueChange = { desc = it.take(600) }, enabled = !busy, label = { Text("Description") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        DatePickerField(dateStr = due, label = "Échéance (optionnel)", onDatePicked = { due = it }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Places max", style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconButton(onClick = { capacity = (capacity - 1).coerceAtLeast(1) }, enabled = !busy) { Icon(Icons.Rounded.Remove, contentDescription = "Moins") }
                Text("$capacity", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 10.dp))
                FilledTonalIconButton(onClick = { capacity = (capacity + 1).coerceAtMost(100) }, enabled = !busy) { Icon(Icons.Rounded.Add, contentDescription = "Plus") }
            }
        }
        ColorSwatchRow(selectedHex = color, onSelect = { color = it })
        SheetLabel("Premières tâches")
        steps.forEachIndexed { idx, (title, dur) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("• $title${dur?.let { " (${PtaskLogic.fmtDur(it)})" }.orEmpty()}", modifier = Modifier.weight(1f))
                IconButton(onClick = { steps = steps.filterIndexed { i, _ -> i != idx } }, enabled = !busy) {
                    Icon(Icons.Rounded.Close, contentDescription = "Retirer", modifier = Modifier.size(18.dp))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = stepText, onValueChange = { stepText = it.take(200) }, enabled = !busy, placeholder = { Text("Ajouter une tâche…") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
            FilledTonalIconButton(onClick = {
                if (stepText.isNotBlank()) {
                    steps = steps + (stepText.trim() to stepDur)
                    stepText = ""
                    stepDur = null
                }
            }, enabled = !busy, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "Ajouter")
            }
        }
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PtaskConstants.DURS.take(5).forEach { d ->
                FilterChip(
                    selected = stepDur == d,
                    onClick = { stepDur = if (stepDur == d) null else d },
                    label = { Text(PtaskLogic.fmtDur(d)) }
                )
            }
        }
        Button(
            onClick = {
                val finalSteps = if (stepText.isNotBlank()) steps + (stepText.trim() to stepDur) else steps
                onCreate(name, desc, due, capacity, color, finalSteps)
            },
            enabled = !busy,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("shared_create_button")
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Créer et partager")
            }
        }
    }
}

@Composable
fun SharedJoinBoxSheetContent(busy: Boolean = false, onPreview: (String) -> Unit) {
    var link by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Rejoindre un objectif", style = MaterialTheme.typography.titleLarge)
        Text("Colle le lien d'invitation (ptask://join?s=…) ou le code partagé.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = link, onValueChange = { link = it }, enabled = !busy, label = { Text("Lien ou code") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().testTag("shared_join_input"))
        Button(onClick = { onPreview(link) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Voir l'objectif")
            }
        }
    }
}

@Composable
fun SharedJoinPreviewSheetContent(busy: Boolean = false, goal: SharedGoal, onJoin: (String) -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(goal.name, style = MaterialTheme.typography.titleLarge)
        if (goal.description.isNotBlank()) Text(goal.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("${goal.members.size}/${goal.capacity} membres · ${goal.tasks.size} tâches", style = MaterialTheme.typography.bodySmall)
        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onClose, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) { Text("Annuler") }
            Button(onClick = { onJoin(goal.slug) }, enabled = !busy, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Rejoindre")
                }
            }
        }
    }
}

@Composable
fun SharedDetailSheetContent(
    state: PtaskUiState,
    goalId: String,
    busy: Boolean = false,
    onRefresh: () -> Unit,
    onStartFocus: (String, Int?) -> Unit,
    onAction: (String, JsonObject, String?) -> Unit,
    onVoidAction: (String, JsonObject, String?, String?, (() -> Unit)?) -> Unit,
    onShowToast: (String, SnackbarTone) -> Unit,
    onClose: () -> Unit
) {
    val g = state.sharedGoals.firstOrNull { it.id == goalId } ?: return
    val uid = state.account?.userId.orEmpty()
    val isAdmin = g.role == "admin"
    val color = parseHexColor(g.color)
    val cs = MaterialTheme.colorScheme
    val extra = LocalPtaskColors.current
    val context = LocalContext.current
    val inviteUrl = "ptask://join?s=${g.slug}"
    val doneCount = g.tasks.count { it.status == "validated" }
    val pct = if (g.tasks.isEmpty()) 0 else (doneCount.toDouble() / g.tasks.size * 100).roundToInt()

    var newTaskTitle by remember { mutableStateOf("") }
    var newTaskDur by remember { mutableStateOf<Int?>(null) }

    // Admin dialogs state
    var showEditGoal by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<SharedTask?>(null) }
    var assigningTask by remember { mutableStateOf<SharedTask?>(null) }
    var rejectingTask by remember { mutableStateOf<SharedTask?>(null) }
    var deletingTask by remember { mutableStateOf<SharedTask?>(null) }
    var confirmLeaveOrDelete by remember { mutableStateOf(false) }

    if (showEditGoal) {
        EditSharedGoalDialog(
            goal = g,
            onDismiss = { showEditGoal = false },
            onSave = { name, desc, due, cap, col ->
                onAction(
                    "sg_update",
                    buildJsonObject {
                        put("p_goal", JsonPrimitive(g.id))
                        put("p_name", JsonPrimitive(name.trim()))
                        put("p_description", JsonPrimitive(desc.trim()))
                        put("p_due", due?.let { JsonPrimitive(it) } ?: JsonNull)
                        put("p_capacity", JsonPrimitive(cap))
                        put("p_color", JsonPrimitive(col))
                    },
                    "Objectif mis à jour"
                )
                showEditGoal = false
            }
        )
    }

    editingTask?.let { task ->
        EditSharedTaskDialog(
            task = task,
            onDismiss = { editingTask = null },
            onSave = { title, notes, dur ->
                onAction(
                    "sg_task_save",
                    buildJsonObject {
                        put("p_goal", JsonPrimitive(g.id))
                        put("p_task", JsonPrimitive(task.id))
                        put("p_title", JsonPrimitive(title.trim()))
                        put("p_dur", dur?.let { JsonPrimitive(it) } ?: JsonNull)
                        put("p_notes", JsonPrimitive(notes.trim()))
                    },
                    "Tâche mise à jour"
                )
                editingTask = null
            }
        )
    }

    assigningTask?.let { task ->
        AssignMemberDialog(
            task = task,
            members = g.members,
            onDismiss = { assigningTask = null },
            onAssign = { targetUserId ->
                onAction(
                    "sg_assign",
                    buildJsonObject {
                        put("p_task", JsonPrimitive(task.id))
                        put("p_user", targetUserId?.let { JsonPrimitive(it) } ?: JsonNull)
                    },
                    if (targetUserId != null) "Tâche attribuée" else "Tâche libérée"
                )
                assigningTask = null
            }
        )
    }

    rejectingTask?.let { task ->
        RejectNoteDialog(
            taskTitle = task.title,
            onDismiss = { rejectingTask = null },
            onConfirm = { note ->
                onAction(
                    "sg_validate",
                    buildJsonObject {
                        put("p_task", JsonPrimitive(task.id))
                        put("p_ok", JsonPrimitive(false))
                        put("p_note", JsonPrimitive(note.trim().take(300)))
                    },
                    "Renvoyée à corriger"
                )
                rejectingTask = null
            }
        )
    }

    deletingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { deletingTask = null },
            title = { Text("Supprimer la tâche ?") },
            text = { Text("« ${task.title} » sera retirée pour tous les membres.") },
            confirmButton = {
                Button(
                    onClick = {
                        deletingTask = null
                        onAction("sg_task_delete", buildJsonObject { put("p_task", JsonPrimitive(task.id)) }, "Tâche supprimée")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                ) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { deletingTask = null }) { Text("Annuler") } }
        )
    }

    if (confirmLeaveOrDelete) {
        AlertDialog(
            onDismissRequest = { confirmLeaveOrDelete = false },
            title = { Text(if (isAdmin) "Supprimer l'objectif ?" else "Quitter l'objectif ?") },
            text = {
                Text(
                    if (isAdmin) "Cet objectif partagé et toutes ses tâches seront supprimés pour tous les membres."
                    else "Tu ne feras plus partie de « ${g.name} »."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmLeaveOrDelete = false
                        if (isAdmin) {
                            onVoidAction(
                                "sg_delete",
                                buildJsonObject { put("p_goal", JsonPrimitive(g.id)) },
                                g.id,
                                "Objectif supprimé",
                                onClose
                            )
                        } else {
                            onVoidAction(
                                "sg_leave",
                                buildJsonObject { put("p_goal", JsonPrimitive(g.id)) },
                                g.id,
                                "Tu as quitté l'objectif",
                                onClose
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError)
                ) { Text(if (isAdmin) "Supprimer" else "Quitter") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeaveOrDelete = false }) { Text("Annuler") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(g.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onRefresh, enabled = !busy) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser")
            }
            if (isAdmin) {
                IconButton(onClick = { showEditGoal = true }, enabled = !busy) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier l'objectif")
                }
            }
        }
        if (busy || state.sharedLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (g.status == "done") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = extra.success.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Celebration, contentDescription = null, tint = extra.success)
                    Text(
                        "Objectif accompli par toute l'équipe !",
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.success
                    )
                }
            }
        }
        if (g.description.isNotBlank()) Text(g.description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
        LinearProgressIndicator(progress = { pct / 100f }, color = if (g.status == "done") extra.success else color, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
        val dueLabel = g.due?.let { " · échéance ${PtaskLogic.fmtDate(it)}" }.orEmpty()
        Text("$pct% validé ($doneCount/${g.tasks.size}) · ${g.members.size}/${g.capacity} membres$dueLabel", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)

        // Invite QR & share
        Surface(shape = RoundedCornerShape(18.dp), color = cs.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                QrCodeImage(content = inviteUrl, size = 140.dp)
                Text("Code : ${g.slug}", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Lien Ptask", inviteUrl))
                        onShowToast("Lien copié", SnackbarTone.SUCCESS)
                    }) { Text("Copier") }
                    FilledTonalButton(onClick = {
                        val i = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Rejoins mon objectif « ${g.name} » sur Ptask : $inviteUrl (code : ${g.slug})")
                        }
                        context.startActivity(Intent.createChooser(i, "Partager l'objectif"))
                    }) { Text("Partager") }
                }
            }
        }

        // Tasks
        SheetLabel("Tâches partagées")
        g.tasks.forEach { t ->
            Surface(shape = RoundedCornerShape(14.dp), color = cs.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            val meta = listOfNotNull(
                                t.dur?.let { PtaskLogic.fmtDur(it) },
                                t.notes.takeIf { it.isNotBlank() }
                            ).joinToString(" · ")
                            if (meta.isNotEmpty()) {
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                            if (t.note.isNotBlank() && t.status == "todo") {
                                Text("Note admin : ${t.note}", style = MaterialTheme.typography.labelSmall, color = cs.error)
                            }
                        }
                        if (t.status != "validated") {
                            IconButton(
                                onClick = {
                                    onClose()
                                    onStartFocus("${g.name} · ${t.title}", t.dur)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Timer, contentDescription = "Lancer concentration", tint = cs.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                        val stTxt = when (t.status) {
                            "validated" -> "Validée"
                            "submitted" -> "À valider"
                            else -> t.assigneeName ?: "Libre"
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when (t.status) {
                                "validated" -> extra.success.copy(alpha = 0.16f)
                                "submitted" -> cs.tertiaryContainer
                                else -> if (t.assigneeId != null) color.copy(alpha = 0.15f) else cs.surfaceContainerHigh
                            }
                        ) {
                            Text(stTxt, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    if (t.status != "validated") {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (t.assigneeId == null) {
                                TextButton(
                                    enabled = !busy,
                                    onClick = { onAction("sg_claim", buildJsonObject { put("p_task", JsonPrimitive(t.id)) }, "Tâche prise en charge") }
                                ) { Text("Je m'en occupe") }
                            } else if (t.assigneeId == uid && t.status == "todo") {
                                TextButton(
                                    enabled = !busy,
                                    onClick = { onAction("sg_submit", buildJsonObject { put("p_task", JsonPrimitive(t.id)) }, "Soumise pour validation") }
                                ) { Text("Marquer faite") }
                                TextButton(
                                    enabled = !busy,
                                    onClick = { onAction("sg_release", buildJsonObject { put("p_task", JsonPrimitive(t.id)) }, "Tâche libérée") }
                                ) { Text("Libérer") }
                            } else if (t.assigneeId == uid && t.status == "submitted") {
                                TextButton(
                                    enabled = !busy,
                                    onClick = { onAction("sg_unsubmit", buildJsonObject { put("p_task", JsonPrimitive(t.id)) }, "Retirée") }
                                ) { Text("Annuler l'envoi") }
                            }
                            if (isAdmin && t.status == "submitted") {
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        onAction(
                                            "sg_validate",
                                            buildJsonObject {
                                                put("p_task", JsonPrimitive(t.id))
                                                put("p_ok", JsonPrimitive(true))
                                                put("p_note", JsonPrimitive(""))
                                            },
                                            "Validée !"
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) { Text("Valider") }
                                TextButton(enabled = !busy, onClick = { rejectingTask = t }) { Text("Refuser") }
                            }
                            if (isAdmin) {
                                IconButton(enabled = !busy, onClick = { assigningTask = t }) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Attribuer", tint = cs.primary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(enabled = !busy, onClick = { editingTask = t }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier la tâche", tint = cs.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    enabled = !busy,
                                    onClick = { deletingTask = t }
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = cs.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (isAdmin) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newTaskTitle, onValueChange = { newTaskTitle = it.take(200) }, enabled = !busy, placeholder = { Text("Nouvelle tâche…") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                FilledTonalIconButton(
                    enabled = !busy,
                    onClick = {
                        if (newTaskTitle.isNotBlank()) {
                            onAction(
                                "sg_task_save",
                                buildJsonObject {
                                    put("p_goal", JsonPrimitive(g.id))
                                    put("p_task", JsonNull)
                                    put("p_title", JsonPrimitive(newTaskTitle.trim()))
                                    put("p_dur", newTaskDur?.let { JsonPrimitive(it) } ?: JsonNull)
                                    put("p_notes", JsonPrimitive(""))
                                },
                                "Tâche ajoutée"
                            )
                            newTaskTitle = ""
                            newTaskDur = null
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Ajouter")
                }
            }
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PtaskConstants.DURS.take(5).forEach { d ->
                    FilterChip(
                        selected = newTaskDur == d,
                        onClick = { newTaskDur = if (newTaskDur == d) null else d },
                        label = { Text(PtaskLogic.fmtDur(d)) }
                    )
                }
            }
        }

        // Members
        SheetLabel("Membres")
        g.members.forEach { m ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${m.name}${if (m.role == "admin") " (admin)" else ""} · ${m.validated} validées", style = MaterialTheme.typography.bodyMedium)
                if (isAdmin && m.userId != uid) {
                    TextButton(
                        enabled = !busy,
                        onClick = {
                            onVoidAction(
                                "sg_remove_member",
                                buildJsonObject {
                                    put("p_goal", JsonPrimitive(g.id))
                                    put("p_user", JsonPrimitive(m.userId))
                                },
                                null,
                                "Membre retiré",
                                null
                            )
                        }
                    ) {
                        Text("Retirer", color = cs.error)
                    }
                }
            }
        }

        TextButton(
            enabled = !busy,
            onClick = { confirmLeaveOrDelete = true },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(if (isAdmin) "Supprimer l'objectif partagé" else "Quitter l'objectif", color = cs.error)
        }
    }
}

@Composable
private fun EditSharedGoalDialog(
    goal: SharedGoal,
    onDismiss: () -> Unit,
    onSave: (String, String, String?, Int, String) -> Unit
) {
    var name by remember { mutableStateOf(goal.name) }
    var desc by remember { mutableStateOf(goal.description) }
    var due by remember { mutableStateOf(goal.due) }
    var capacity by remember { mutableStateOf(goal.capacity) }
    var color by remember { mutableStateOf(goal.color) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier l'objectif") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(80) }, label = { Text("Nom") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it.take(600) }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
                DatePickerField(dateStr = due, label = "Échéance (optionnel)", onDatePicked = { due = it }, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Places max", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(onClick = { capacity = (capacity - 1).coerceAtLeast(1) }) { Icon(Icons.Rounded.Remove, contentDescription = "Moins") }
                        Text("$capacity", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 8.dp))
                        FilledTonalIconButton(onClick = { capacity = (capacity + 1).coerceAtMost(100) }) { Icon(Icons.Rounded.Add, contentDescription = "Plus") }
                    }
                }
                ColorSwatchRow(selectedHex = color, onSelect = { color = it })
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSave(name, desc, due, capacity, color) }) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun EditSharedTaskDialog(
    task: SharedTask,
    onDismiss: () -> Unit,
    onSave: (String, String, Int?) -> Unit
) {
    var title by remember { mutableStateOf(task.title) }
    var notes by remember { mutableStateOf(task.notes) }
    var dur by remember { mutableStateOf(task.dur) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier la tâche") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(200) }, label = { Text("Titre") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it.take(500) }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                Text("Durée estimée", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PtaskConstants.DURS.forEach { d ->
                        FilterChip(
                            selected = dur == d,
                            onClick = { dur = if (dur == d) null else d },
                            label = { Text(PtaskLogic.fmtDur(d)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = title.isNotBlank(), onClick = { onSave(title, notes, dur) }) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun AssignMemberDialog(
    task: SharedTask,
    members: List<SharedMember>,
    onDismiss: () -> Unit,
    onAssign: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Attribuer « ${task.title} »") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onAssign(null) }.padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadioButton(selected = task.assigneeId == null, onClick = { onAssign(null) })
                    Text("Personne (libre)", style = MaterialTheme.typography.bodyMedium)
                }
                members.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onAssign(m.userId) }.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(selected = task.assigneeId == m.userId, onClick = { onAssign(m.userId) })
                        Text("${m.name}${if (m.role == "admin") " (admin)" else ""}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

@Composable
private fun RejectNoteDialog(
    taskTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refuser « $taskTitle »") },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(300) },
                label = { Text("Commentaire (optionnel)") },
                placeholder = { Text("Ex. Peux-tu préciser le lien ?") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
            ) { Text("Refuser") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
