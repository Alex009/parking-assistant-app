package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog

@Composable internal fun ParkingShareDialog(entry: SavedParking, copy: Copy, close: () -> Unit) {
    AnalyticsScreen("parking_share")
    val link = remember(entry) { ParkingLinks.encode(entry) }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t(T.share_parking), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp)); Text(entry.name, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(copy.t(T.send_this_link_to_a_friend_with_parking_coach), fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(12.dp))
                    SelectionContainer { Text(link, Modifier.testTag("parking-share-link"), fontSize = 11.sp, lineHeight = 16.sp, color = Muted) }
                }
                Spacer(Modifier.height(20.dp))
                Primary(copy.t(T.share), modifier = Modifier.testTag("parking-share-system"), onClick = {
                    Analytics.event("share_requested", "content_type" to "parking_link")
                    try { shareParkingLink(link); Analytics.event("share", "content_type" to "parking_link", "method" to "system", "status" to "sheet_opened") }
                    catch (_: Exception) { Analytics.event("share_error", "content_type" to "parking_link") }
                })
                TextButton(onClick = { clipboard.setText(AnnotatedString(link)); copied = true; Analytics.event("share", "content_type" to "parking_link", "method" to "clipboard", "status" to "copied") }, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.t(if (copied) T.link_copied else T.copy_link))
                }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth().testTag("parking-share-close")) { Text(copy.t(T.done)) }
            }
        }
    }
}

@Composable internal fun ParkingImportDialog(request: PendingParkingLink, library: ParkingLibrary, copy: Copy,
    close: () -> Unit, add: (SharedParking) -> Unit) {
    AnalyticsScreen("parking_import")
    var link by remember(request.sequence) { mutableStateOf(request.value) }
    val decoded = remember(link) { ParkingLinks.decode(link) }
    val parking = (decoded as? ParkingLinkResult.Valid)?.parking
    val existing = parking?.let { library.findShared(it) }
    val seen = remember(request.sequence) { mutableSetOf<String>() }
    val status = when(decoded) { is ParkingLinkResult.Valid -> "valid"; ParkingLinkResult.Unsupported -> "unsupported"; else -> if(link.isBlank()) "empty" else "invalid" }
    LaunchedEffect(status) {
        if (seen.add(status)) Analytics.event("parking_import_preview", "status" to status, "entry_point" to if(request.value.isBlank()) "manual" else "app_link")
    }
    val clipboard = LocalClipboardManager.current
    Dialog(onDismissRequest = close) {
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t(T.add_shared_parking), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(link, onValueChange = { link = it.take(ParkingLinks.MAX_LENGTH + 1) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); keyboard?.hide() }),
                        label = { Text(copy.t(T.link)) }, modifier = Modifier.fillMaxWidth().testTag("parking-import-link"))
                    TextButton(onClick = { link = clipboard.getText()?.text.orEmpty().take(ParkingLinks.MAX_LENGTH + 1) }) {
                        Text(copy.t(T.paste_link))
                    }
                    if (parking != null) {
                        Text(parking.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        ParkingMap(parking.draft.lesson(), parking.draft.initial, 0f, false, miniature = true,
                            modifier = Modifier.fillMaxWidth().height(132.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(copy.t(if (existing == null) T.this_layout_will_be_added_to_your_saved_parkings else T.this_parking_is_already_saved), fontSize = 13.sp, lineHeight = 19.sp)
                    } else if (link.isNotBlank()) Text(copy.t(if (decoded == ParkingLinkResult.Unsupported) T.this_link_needs_a_newer_parking_coach_update_the else T.the_link_is_incomplete_or_damaged_ask_your_friend),
                        color = MaterialTheme.colors.error, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { parking?.let(add) }, enabled = parking != null, shape = SmallRounded,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("parking-import-add")) {
                    ActionLabel(copy.t(if (existing == null) T.add_to_saved else T.show_saved),
                        copy.t(if (existing == null) T.add else T.open))
                }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth().testTag("parking-import-cancel")) { Text(copy.t(T.cancel)) }
            }
        }
    }
}
