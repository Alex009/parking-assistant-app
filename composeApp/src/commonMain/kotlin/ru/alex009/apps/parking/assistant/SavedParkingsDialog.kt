package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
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
                Text(copy.t(T.saved_parkings), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                if (library.entries.isEmpty()) Text(copy.t(T.save_your_layouts_here_to_practice_them_again),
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
                                        Text(copy.t(T.obstacles, entry.draft.barriers.size), fontSize = 11.sp, color = Muted)
                                    }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { edit(entry.id) }, modifier = Modifier.testTag("saved-edit-${entry.id}").semantics {
                                        contentDescription = copy.t(T.open_2, entry.name)
                                    }) { Text(copy.t(T.open), fontSize = 12.sp) }
                                    TextButton(onClick = { practice(entry.id) }, enabled = entry.draft.problem() == null, modifier = Modifier.testTag("saved-practice-${entry.id}").semantics {
                                        contentDescription = copy.t(T.practice_2, entry.name)
                                    }) {
                                        Text(copy.t(T.practice), fontSize = 12.sp)
                                    }
                                    TextButton(onClick = { share(entry.id) }, modifier = Modifier.testTag("saved-share-${entry.id}")) {
                                        Text(copy.t(T.share), fontSize = 12.sp)
                                    }
                                    IconButton(onClick = { delete(entry.id) }, modifier = Modifier.testTag("saved-delete-${entry.id}")) {
                                        Icon(Icons.Default.Delete, copy.t(T.delete_2, entry.name), Modifier.size(20.dp), tint = Muted)
                                    }
                                }
                                if (entry.draft.problem() != null) Text(copy.t(T.adjust_the_layout_before_practicing),
                                    fontSize = 11.sp, lineHeight = 15.sp, color = Muted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Primary(copy.t(T.new_parking), compactText = copy.t(T.create),
                    modifier = Modifier.testTag("saved-new").semantics { contentDescription = copy.t(T.new_parking) }, onClick = create)
                TextButton(onClick = importLink, modifier = Modifier.fillMaxWidth()) { Text(copy.t(T.add_from_link)) }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth().testTag("saved-close")) { Text(copy.t(T.back_to_editor)) }
            }
        }
    }
}

@Composable internal fun SaveParkingDialog(copy: Copy, initialName: String, canSaveCopy: Boolean,
    dismiss: () -> Unit, save: (String, Boolean) -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var separate by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = dismiss) {
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t(T.save_parking), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(name, onValueChange = { if (it.length <= 80) name = it },
                        label = { Text(copy.t(T.field_name)) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); keyboard?.hide() }),
                        modifier = Modifier.fillMaxWidth().testTag("parking-name"))
                    if (canSaveCopy) Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(copy.t(T.save_as_a_separate_variant), Modifier.weight(1f), fontSize = 13.sp)
                        Checkbox(separate, onCheckedChange = { separate = it }, modifier = Modifier.semantics {
                            contentDescription = copy.t(T.save_as_a_separate_variant)
                        })
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { save(name.trim(), separate) }, enabled = name.isNotBlank(), shape = SmallRounded,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("parking-save-confirm")) { ActionLabel(copy.t(T.save)) }
                TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text(copy.t(T.cancel)) }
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
