package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SavedParkingsDialog(library: ParkingLibrary, copy: Copy, close: () -> Unit,
    create: () -> Unit, edit: (Long) -> Unit, practice: (Long) -> Unit, delete: (Long) -> Unit,
    share: (Long) -> Unit, importLink: () -> Unit) {
    val previews = LocalDensity.current.fontScale < 1.5f
    Dialog(onDismissRequest = close) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(20.dp)) {
                Text(copy.t("Saved parkings", "Сохранённые парковки"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                if (library.entries.isEmpty()) Text(copy.t("Save your layouts here to practice them again.",
                    "Сохраняй свои схемы, чтобы возвращаться к ним и тренироваться снова."),
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 16.dp), color = Muted)
                else LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(library.entries, key = { it.id }) { entry ->
                        Surface(shape = SmallRounded, color = Paper) {
                            Column(Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (previews) ParkingMap(entry.lesson(), entry.draft.initial, 0f, false, miniature = true,
                                        modifier = Modifier.size(80.dp, 72.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(entry.name, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold)
                                        Text(copy.t("Obstacles: ${entry.draft.barriers.size}", "Препятствий: ${entry.draft.barriers.size}"), fontSize = 11.sp, color = Muted)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { edit(entry.id) }, modifier = Modifier.testTag("saved-edit-${entry.id}").semantics {
                                        contentDescription = copy.t("Open ${entry.name}", "Открыть ${entry.name}")
                                    }) { Text(copy.t("Open", "Открыть"), fontSize = 12.sp) }
                                    TextButton(onClick = { practice(entry.id) }, enabled = entry.draft.problem() == null, modifier = Modifier.testTag("saved-practice-${entry.id}").semantics {
                                        contentDescription = copy.t("Practice ${entry.name}", "Практика: ${entry.name}")
                                    }) {
                                        Text(copy.t("Practice", "Практика"), fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { share(entry.id) }, modifier = Modifier.testTag("saved-share-${entry.id}")) {
                                        Text(copy.t("Share", "Поделиться"), fontSize = 12.sp)
                                    }
                                    IconButton(onClick = { delete(entry.id) }, modifier = Modifier.testTag("saved-delete-${entry.id}")) {
                                        Icon(Icons.Default.Delete, copy.t("Delete ${entry.name}", "Удалить ${entry.name}"), Modifier.size(20.dp), tint = Muted)
                                    }
                                }
                                if (entry.draft.problem() != null) Text(copy.t("Adjust the layout before practicing.", "Поправь схему перед практикой."),
                                    fontSize = 11.sp, lineHeight = 15.sp, color = Muted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Primary(copy.t("New parking", "Новая парковка"), compactText = copy.t("Create", "Создать"),
                    modifier = Modifier.testTag("saved-new").semantics { contentDescription = copy.t("New parking", "Новая парковка") }, onClick = create)
                TextButton(onClick = importLink, modifier = Modifier.fillMaxWidth()) { Text(copy.t("Add from link", "Добавить по ссылке")) }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text(copy.t("Back to editor", "К редактору")) }
            }
        }
    }
}

@Composable internal fun SaveParkingDialog(copy: Copy, initialName: String, canSaveCopy: Boolean,
    dismiss: () -> Unit, save: (String, Boolean) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var separate by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t("Save parking", "Сохранить парковку"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(name, onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(copy.t("Name", "Название")) }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("parking-name"))
                    if (canSaveCopy) Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(copy.t("Save as a separate variant", "Сохранить отдельным вариантом"), Modifier.weight(1f), fontSize = 13.sp)
                        Checkbox(separate, onCheckedChange = { separate = it }, modifier = Modifier.semantics {
                            contentDescription = copy.t("Save as a separate variant", "Сохранить отдельным вариантом")
                        })
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { save(name.trim(), separate) }, enabled = name.isNotBlank(), shape = SmallRounded,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { ActionLabel(copy.t("Save", "Сохранить")) }
                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text(copy.t("Cancel", "Отмена")) }
            }
        }
    }
}

@Composable internal fun ParkingChoiceDialog(title: String, message: String, confirmLabel: String, confirm: () -> Unit,
    dismissLabel: String, dismiss: () -> Unit, alternateLabel: String? = null, alternate: (() -> Unit)? = null) {
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp)); Text(message, fontSize = 14.sp, lineHeight = 21.sp)
                }
                Spacer(Modifier.height(20.dp))
                Primary(confirmLabel, onClick = confirm)
                if (alternateLabel != null && alternate != null) TextButton(onClick = alternate, modifier = Modifier.fillMaxWidth()) { Text(alternateLabel) }
                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text(dismissLabel) }
            }
        }
    }
}
