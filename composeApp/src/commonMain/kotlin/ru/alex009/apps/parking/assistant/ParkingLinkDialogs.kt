package ru.alex009.apps.parking.assistant

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog

@Composable internal fun ParkingShareDialog(entry: SavedParking, copy: Copy, close: () -> Unit) {
    val link = remember(entry) { ParkingLinks.encode(entry) }
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = close) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t("Share parking", "Поделиться парковкой"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp)); Text(entry.name, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(copy.t("Send this link to a friend with Parking Coach. They can preview and save your layout.",
                        "Отправь ссылку другу с Parking Coach. Он сможет посмотреть схему и сохранить её у себя."), fontSize = 14.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(12.dp))
                    SelectionContainer { Text(link, Modifier.testTag("parking-share-link"), fontSize = 11.sp, lineHeight = 16.sp, color = Muted) }
                }
                Spacer(Modifier.height(20.dp))
                Primary(copy.t("Share", "Поделиться"), onClick = { shareParkingLink(link) })
                TextButton(onClick = { clipboard.setText(AnnotatedString(link)); copied = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(copy.t(if (copied) "Link copied" else "Copy link", if (copied) "Ссылка скопирована" else "Копировать ссылку"))
                }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text(copy.t("Done", "Готово")) }
            }
        }
    }
}

@Composable internal fun ParkingImportDialog(request: PendingParkingLink, library: ParkingLibrary, copy: Copy,
    close: () -> Unit, add: (SharedParking) -> Unit) {
    var link by remember(request.sequence) { mutableStateOf(request.value) }
    val decoded = remember(link) { ParkingLinks.decode(link) }
    val parking = (decoded as? ParkingLinkResult.Valid)?.parking
    val existing = parking?.let { library.findShared(it) }
    val clipboard = LocalClipboardManager.current
    Dialog(onDismissRequest = close) {
        Surface(shape = Rounded) {
            Column(Modifier.padding(24.dp)) {
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    Text(copy.t("Add shared parking", "Добавить парковку"), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(link, onValueChange = { link = it.take(ParkingLinks.MAX_LENGTH + 1) }, singleLine = true,
                        label = { Text(copy.t("Link", "Ссылка")) }, modifier = Modifier.fillMaxWidth().testTag("parking-import-link"))
                    TextButton(onClick = { link = clipboard.getText()?.text.orEmpty().take(ParkingLinks.MAX_LENGTH + 1) }) {
                        Text(copy.t("Paste link", "Вставить ссылку"))
                    }
                    if (parking != null) {
                        Text(parking.name, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        ParkingMap(parking.draft.lesson(), parking.draft.initial, 0f, false, miniature = true,
                            modifier = Modifier.fillMaxWidth().height(132.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(copy.t(if (existing == null) "This layout will be added to your saved parkings." else "This parking is already saved.",
                            if (existing == null) "Схема будет добавлена в твои сохранённые парковки." else "Эта парковка уже есть в сохранённых."), fontSize = 13.sp, lineHeight = 19.sp)
                    } else if (link.isNotBlank()) Text(copy.t(
                        if (decoded == ParkingLinkResult.Unsupported) "This link needs a newer Parking Coach. Update the app to open it." else "The link is incomplete or damaged. Ask your friend to copy it again.",
                        if (decoded == ParkingLinkResult.Unsupported) "Для этой ссылки нужна новая версия Parking Coach. Обнови приложение." else "Ссылка неполная или повреждена. Попроси друга скопировать её ещё раз."),
                        color = MaterialTheme.colors.error, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(20.dp))
                Button(onClick = { parking?.let(add) }, enabled = parking != null, shape = SmallRounded,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("parking-import-add")) {
                    ActionLabel(copy.t(if (existing == null) "Add to saved" else "Show saved", if (existing == null) "Добавить к себе" else "К сохранённым"),
                        copy.t(if (existing == null) "Add" else "Open", if (existing == null) "Добавить" else "Открыть"))
                }
                TextButton(onClick = close, modifier = Modifier.fillMaxWidth()) { Text(copy.t("Cancel", "Отмена")) }
            }
        }
    }
}
