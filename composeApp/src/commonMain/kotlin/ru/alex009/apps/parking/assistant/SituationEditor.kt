package ru.alex009.apps.parking.assistant

import ru.alex009.apps.parking.assistant.TextKey as T

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.*

@OptIn(ExperimentalLayoutApi::class)
@Composable fun SituationEditor(copy: Copy, libraryRevision: Int = 0, onLibraryShown: () -> Unit = {}, open: (Lesson, Boolean) -> Unit) {
    val editedKinds = remember { mutableSetOf<String>() }
    val entered = remember { kotlin.time.TimeSource.Monotonic.markNow() }
    fun editorEvent(action: String) = Analytics.event("editor_action", "action" to action)
    var library by remember { mutableStateOf(ParkingLibrary.decode(readPreference("customLibrary"))) }
    var draft by remember { mutableStateOf(ParkingDraft.decode(readPreference("customDraft")) ?: ParkingDraft.preset(0)) }
    var savedId by remember { mutableStateOf(readPreference("customDraftId")?.toLongOrNull()?.takeIf { id -> library.entries.any { it.id == id } }) }
    val saved = library.entries.firstOrNull { it.id == savedId }
    val freshDraft = remember { ParkingDraft.preset(0) }
    val unsavedChanges = if (saved != null) saved.draft != draft else draft != freshDraft
    val lesson = remember(draft, saved) { saved?.copy(draft = draft)?.lesson() ?: draft.lesson() }
    var frame by remember { mutableStateOf(lesson) }
    val canvasLesson = remember(lesson, frame) {
        lesson.copy(minX=frame.minX, minY=frame.minY, maxX=frame.maxX, maxY=frame.maxY)
    }
    var camera by remember { mutableStateOf(MapCamera.fit(lesson)) }
    var selected by remember { mutableStateOf(-1) }
    var rotation by remember { mutableStateOf(false) }
    var dimensions by remember { mutableStateOf(false) }; var templates by remember { mutableStateOf(false) }
    var planning by remember { mutableStateOf(false) }; var message by remember { mutableStateOf<String?>(null) }
    var showSaved by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<Long?>(null) }
    var sharing by remember { mutableStateOf<SavedParking?>(null) }
    var pendingAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }; val scope = rememberCoroutineScope()
    var mapSize by remember { mutableStateOf(IntSize(1, 1)) }
    LaunchedEffect(libraryRevision) {
        library = ParkingLibrary.decode(readPreference("customLibrary"))
        if (libraryRevision > 0) {
            showSaved = true; saving = false; sharing = null; deleteId = null; pendingAction = null
            templates = false; dimensions = false; rotation = false
            onLibraryShown()
        }
    }
    LaunchedEffect(ParkingLinkInbox.pending) {
        if (ParkingLinkInbox.pending != null) { job?.cancel(); planning = false }
    }
    if (showSaved) AnalyticsScreen("saved_parkings")
    if (saving) AnalyticsScreen("parking_save")
    if (templates) AnalyticsScreen("editor_templates")
    if (dimensions) AnalyticsScreen("editor_dimensions")
    if (rotation) AnalyticsScreen("editor_rotation")
    if (pendingAction != null && !saving) AnalyticsScreen("unsaved_changes")
    LaunchedEffect(showSaved) { if (showSaved) Analytics.feature("saved_parkings", "open") }
    val current by rememberUpdatedState(draft)
    val currentLesson by rememberUpdatedState(canvasLesson)
    fun persistWorking() {
        writePreference("customDraft", draft.encode())
        writePreference("customDraftId", savedId?.toString().orEmpty())
    }
    DisposableEffect(Unit) { onDispose { persistWorking(); Analytics.event("editor_exit", "elapsed_ms" to entered.elapsedNow().inWholeMilliseconds, "edit_kinds" to editedKinds.size) } }
    fun update(d: ParkingDraft, action: String = "move_object") {
        if (d != draft && editedKinds.add(action)) editorEvent(action)
        job?.cancel(); planning = false; message = null; draft = d
    }
    LaunchedEffect(draft, savedId) { delay(350); persistWorking() }
    fun replaceWorking(d: ParkingDraft, id: Long?) {
        update(d, "load_layout"); savedId = id; selected = -1
        frame = d.lesson(); camera = MapCamera.fit(frame)
        persistWorking()
    }
    fun requestReplacement(action: () -> Unit) {
        showSaved = false; templates = false
        if (unsavedChanges) pendingAction = action else action()
    }
    fun openSaved(id: Long, practice: Boolean) {
        // Resolve after an optional save so opening the same layout never restores an old snapshot.
        library.entries.firstOrNull { it.id == id }?.let { entry ->
            Analytics.event("saved_parking", "action" to if(practice) "practice" else "edit", "library_count" to library.entries.size)
            replaceWorking(entry.draft, entry.id)
            if (practice) open(entry.lesson(), true)
        }
    }
    val problem = remember(draft) { draft.problem() }
    val problemCopy = when (problem) {
        "start-contact" -> copy.t(T.your_car_overlaps_an_obstacle_move_either_one)
        "goal-contact" -> copy.t(T.an_obstacle_is_inside_the_target_car_position)
        "already-parked" -> copy.t(T.move_the_car_or_the_target_to_try_a)
        else -> null
    }
    val mapContent: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier.padding(horizontal=10.dp).clip(Rounded).onSizeChanged { mapSize=it }) {
            var dragged by remember { mutableStateOf<Int?>(null) }
            fun hit(at:Offset):Int? {
                val p=mapTransform(currentLesson,mapSize.width.toFloat(),mapSize.height.toFloat(),camera).world(at.x,at.y)
                if(inside(p,footprint(current.initial,current.vehicle))) return -1
                current.barriers.indices.reversed().firstOrNull { inside(p,current.barriers[it].polygon) }?.let {return it}
                if(inside(p,currentLesson.goal.polygon())) return -2
                return null
            }
            ParkingMap(canvasLesson,draft.initial,0f,false,selected=selected,cameraProvider={camera},
                modifier=Modifier.fillMaxSize().semantics {
                    contentDescription=copy.t(T.editable_parking_layout_select_objects_on_the_map_or)
                    customActions=current.barriers.mapIndexed { i,b -> CustomAccessibilityAction(copy.t(T.select_obstacle, i+1)) {selected=i;true} }
                }.pointerInput(Unit) { detectTapGestures {hit(it)?.let {item->selected=item}} }
                .pointerInput(Unit) {
                    detectDragGestures(onDragStart={dragged=hit(it);dragged?.let {item->selected=item}},onDragEnd={dragged=null},onDragCancel={dragged=null}) {event,amount->
                        event.consume()
                        val t=mapTransform(currentLesson,mapSize.width.toFloat(),mapSize.height.toFloat(),camera)
                        val dx=amount.x/t.scale;val dy=amount.y/t.scale;val d=current
                        when(val item=dragged) {
                            -1->update(d.copy(initial=d.initial.copy(x=(d.initial.x+dx).coerceIn(-60f,60f),y=(d.initial.y+dy).coerceIn(-60f,60f))))
                            -2->update(d.copy(target=d.target.copy(x=(d.target.x+dx).coerceIn(-60f,60f),y=(d.target.y+dy).coerceIn(-60f,60f))))
                            null->camera=camera.copy(x=camera.x-dx,y=camera.y-dy)
                            else->if(item in d.barriers.indices)update(d.copy(barriers=d.barriers.mapIndexed {i,x->if(i==item)x.copy(x=(x.x+dx).coerceIn(-60f,60f),y=(x.y+dy).coerceIn(-60f,60f))else x}))
                        }
                    }
                })
            Column(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                MapButton("+",copy.t(T.zoom_in)){camera=camera.copy(zoom=(camera.zoom*1.3f).coerceAtMost(4f))}
                MapButton("−",copy.t(T.zoom_out)){camera=camera.copy(zoom=(camera.zoom/1.3f).coerceAtLeast(.4f))}
                MapButton("⊙",copy.t(T.fit_layout_2)){
                    val base=mapTransform(canvasLesson,mapSize.width.toFloat(),mapSize.height.toFloat(),MapCamera.fit(lesson))
                    val desired=mapTransform(lesson,mapSize.width.toFloat(),mapSize.height.toFloat())
                    camera=MapCamera.fit(lesson).copy(zoom=(desired.scale/base.scale).coerceIn(.2f,5f))
                }
            }
        }
    }
    val textScale = LocalDensity.current.fontScale
    val toolContent: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { selected = -1 }, contentPadding = PaddingValues(3.dp)) { Text(copy.t(T.car_3), fontSize = 11.sp, fontWeight = if (selected == -1) FontWeight.Bold else FontWeight.Normal) }
                TextButton(onClick = { selected = -2 }, contentPadding = PaddingValues(3.dp)) { Text(copy.t(T.target), fontSize = 11.sp, fontWeight = if (selected == -2) FontWeight.Bold else FontWeight.Normal) }
                TextButton(onClick = { dimensions = true }, contentPadding = PaddingValues(3.dp)) { Text(copy.t(T.dimensions), fontSize = 11.sp) }
                Row {
                IconButton(onClick = { rotation = true }) { Icon(Icons.Default.Refresh, copy.t(T.rotate_selected_object), Modifier.size(20.dp)) }
                IconButton(onClick = { if (selected >= 0) { update(draft.copy(barriers = draft.barriers.filterIndexed { i,_ -> i != selected }), "remove_obstacle"); selected = -1 } }, enabled = selected >= 0) { Icon(Icons.Default.Delete, copy.t(T.remove_selected_obstacle), Modifier.size(20.dp)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                listOf(copy.t(T.car_2), copy.t(T.post), copy.t(T.wall)).forEachIndexed { kind,label ->
                    TextButton(onClick = {
                        val w = if(kind == 0) 1.8f else if(kind == 1) .45f else .25f
                        val h = if(kind == 0) 4.4f else if(kind == 1) .45f else 5f
                        update(draft.copy(barriers = draft.barriers + Barrier(camera.x - w / 2, camera.y - h / 2, w,h,kind == 0)), "add_obstacle")
                        selected = draft.barriers.lastIndex
                    }, enabled = draft.barriers.size < 20, contentPadding = PaddingValues(3.dp)) { Text(label, fontSize = 11.sp) }
                }
            }
            val note = problemCopy ?: message
            if (note != null) Text(note, color = if (problemCopy != null) Color(0xFF9A4628) else Muted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(bottom = 4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    editorEvent("find_path")
                    val planStarted = kotlin.time.TimeSource.Monotonic.markNow()
                    val snapshot = draft; val snapshotLesson = lesson; planning = true; message = null
                    Analytics.event("planner_start", "obstacle_count" to snapshot.barriers.size)
                    job = scope.launch {
                        try {
                            val result = withContext(Dispatchers.Default) { planParking(snapshot) }
                            Analytics.event("planner_result", "status" to if(result is PlanResult.Found) "found" else "not_found",
                                "elapsed_ms" to planStarted.elapsedNow().inWholeMilliseconds, "obstacle_count" to snapshot.barriers.size)
                            if (draft == snapshot) when(result) {
                                is PlanResult.Found -> { persistWorking(); open(snapshot.lesson(result.steps).copy(id = snapshotLesson.id, title = snapshotLesson.title), true) }
                                is PlanResult.NotFound -> message = copy.t(T.no_path_found_in_this_search_try_adjusting_the)
                            }
                        } catch (cancelled: CancellationException) {
                            Analytics.event("planner_result", "status" to "cancelled", "elapsed_ms" to planStarted.elapsedNow().inWholeMilliseconds)
                            throw cancelled
                        } catch (error: Exception) {
                            Analytics.event("planner_result", "status" to "error", "elapsed_ms" to planStarted.elapsedNow().inWholeMilliseconds)
                            throw error
                        } finally { if (draft == snapshot) planning = false }
                    }
                }, enabled = problem == null && !planning, modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = SmallRounded, contentPadding = PaddingValues(6.dp)) {
                    if (planning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else ActionLabel(copy.t(T.find_path), copy.t(T.plan),fontSize=12.sp)
                }
                Button(onClick = { editorEvent("rehearse"); persistWorking(); open(lesson, true) }, enabled = problem == null,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp), shape = SmallRounded, elevation = ButtonDefaults.elevation(0.dp), contentPadding = PaddingValues(6.dp)) {
                    ActionLabel(copy.t(T.rehearse), copy.t(T.manual),fontSize=13.sp)
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (textScale >= 1.5f) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(copy.t(T.parking_layout), fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(saved?.name ?: copy.t(T.new_parking), fontSize = 11.sp, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { showSaved = true }, modifier = Modifier.testTag("editor-library")) { Icon(Icons.Default.List, copy.t(T.saved_parkings), tint = Mint) }
                TextButton(onClick = { saving = true }, modifier = Modifier.testTag("editor-save")) { Text(copy.t(T.save), fontSize = 11.sp) }
                TextButton(onClick = { templates = true }) { Text(copy.t(T.templates), fontSize = 11.sp) }
            }
            Text(copy.t(T.drag_your_car_space_or_obstacles_one_grid_square), color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.padding(vertical = 6.dp))
        } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(copy.t(T.parking_layout), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(saved?.name ?: copy.t(T.new_parking), fontSize = 11.sp, color = Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { showSaved = true }, modifier = Modifier.testTag("editor-library")) { Icon(Icons.Default.List, copy.t(T.saved_parkings), tint = Mint) }
            TextButton(onClick = { saving = true }, modifier = Modifier.testTag("editor-save")) { Text(copy.t(T.save), fontSize = 12.sp) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(copy.t(T.drag_your_car_space_or_obstacles_one_grid_square), color = Muted, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.weight(1f).padding(vertical = 6.dp))
            TextButton(onClick = { templates = true }) { Text(copy.t(T.templates), fontSize = 12.sp) }
        }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            if(maxWidth>maxHeight && maxWidth>520.dp) {
                Row(Modifier.fillMaxSize()) {
                    mapContent(Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.width(320.dp).fillMaxHeight().verticalScroll(rememberScrollState())) { toolContent() }
                }
            } else if(textScale >= 1.5f) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                mapContent(Modifier.fillMaxWidth().height(220.dp))
                toolContent()
            } else Column(Modifier.fillMaxSize()) {
                mapContent(Modifier.weight(1f).fillMaxWidth())
                toolContent()
            }
        }
    }
    if (templates) AlertDialog(onDismissRequest = { templates = false }, title = { Text(copy.t(T.start_with_a_layout)) },
        text = { Column { listOf(copy.t(T.parallel_parking), copy.t(T.reverse_into_a_bay), copy.t(T.forward_into_a_bay)).forEachIndexed { i,text ->
            TextButton(onClick = { requestReplacement { Analytics.event("editor_template", "template" to i); replaceWorking(ParkingDraft.preset(i), null) } }, Modifier.fillMaxWidth()) { Text(text) }
        } } }, confirmButton = { TextButton(onClick = { templates = false }) { Text(copy.t(T.keep_my_layout)) } })
    if (rotation) {
        val angle=when(selected) {-1->draft.initial.heading;-2->draft.target.heading;else->draft.barriers.getOrNull(selected)?.angle?:0f}
        fun rotateTo(value: Float) {
            val d=draft; val delta=value-angle
            fun rotated(p:Pose):Pose {
                val center=p.local(0f,(d.vehicle.front-d.vehicle.rearOverhang)/2)
                val rear=Pose(center.x,center.y,p.heading+delta).local(0f,-(d.vehicle.front-d.vehicle.rearOverhang)/2)
                return Pose(rear.x,rear.y,p.heading+delta)
            }
            update(when(selected) {-1->d.copy(initial=rotated(d.initial));-2->d.copy(target=rotated(d.target))
                else->d.copy(barriers=d.barriers.mapIndexed {i,b->if(i==selected)b.copy(angle=value)else b})}, "rotate_object")
        }
        AlertDialog(onDismissRequest={rotation=false},title={Text(copy.t(T.object_direction))},
            text={Column {
                val degrees=((angle*180f/PI.toFloat())%360+360)%360
                Text(copy.t(T.label_1,degrees.roundToInt()),fontSize=24.sp,fontWeight=FontWeight.Bold)
                Slider(degrees,onValueChange={rotateTo(radians((it/5).roundToInt()*5f))},valueRange=0f..359f,
                    modifier=Modifier.semantics {contentDescription=copy.t(T.object_angle)})
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                    TextButton(onClick={rotateTo(angle-radians(15f))}) {Text("−${copy.n(15)}°")}
                    TextButton(onClick={rotateTo(0f)}) {Text(copy.t(T.label_1,0))}
                    TextButton(onClick={rotateTo(angle+radians(15f))}) {Text("+${copy.n(15)}°")}
                }
            }},confirmButton={TextButton(onClick={rotation=false}){Text(copy.t(T.done))}})
    }
    if (dimensions) DimensionsDialog(draft, selected, copy, change = { update(it, "dimensions") }, close = { dimensions = false })
    if (showSaved) SavedParkingsDialog(library, copy, close = { showSaved = false },
        create = { requestReplacement { replaceWorking(freshDraft, null) } },
        edit = { id -> requestReplacement { openSaved(id, false) } },
        practice = { id -> requestReplacement { openSaved(id, true) } }, delete = { deleteId = it },
        share = { id -> sharing = library.entries.firstOrNull { it.id == id } },
        importLink = { showSaved = false; ParkingLinkInbox.receive("") })
    sharing?.let { entry -> ParkingShareDialog(entry, copy) { sharing = null } }
    if (saving) SaveParkingDialog(copy, saved?.name ?: copy.t(T.parking_2, library.nextId), saved != null,
        dismiss = { saving = false; pendingAction = null }) { name, separate ->
            Analytics.event("saved_parking", "action" to if(separate) "copy" else if(savedId != null) "update" else "create",
                "obstacle_count" to draft.barriers.size, "library_count" to library.entries.size)
            val updated = library.save(name, draft, if (separate) null else savedId)
            writePreference("customLibrary", updated.encode()); library = updated; savedId = updated.entries.first().id
            persistWorking(); saving = false; message = copy.t(T.parking_saved)
            val action = pendingAction; pendingAction = null; action?.invoke()
        }
    if (pendingAction != null && !saving) ParkingChoiceDialog(
        title = copy.t(T.save_your_changes),
        message = copy.t(T.save_this_layout_so_you_can_return_to_it),
        confirmLabel = copy.t(T.save), confirm = { saving = true },
        dismissLabel = copy.t(T.cancel), dismiss = { pendingAction = null },
        alternateLabel = copy.t(T.continue_without_saving), alternate = {
            val action = pendingAction; pendingAction = null; action?.invoke()
        })
    library.entries.firstOrNull { it.id == deleteId }?.let { entry ->
        ParkingChoiceDialog(title = copy.t(T.delete_parking),
            message = copy.t(T.will_be_removed_from_saved_parkings, entry.name),
            confirmLabel = copy.t(T.delete), confirm = {
                Analytics.event("saved_parking", "action" to "delete", "library_count" to library.entries.size)
                val updated = library.remove(entry.id); writePreference("customLibrary", updated.encode()); library = updated
                if (savedId == entry.id) { savedId = null; persistWorking() }
                deleteId = null
            }, dismissLabel = copy.t(T.cancel), dismiss = { deleteId = null })
    }
}
@Composable fun MapButton(label: String, description: String, click: () -> Unit) {
    TextButton(onClick = click, Modifier.size(40.dp).clip(SmallRounded).background(Ink.copy(alpha=.85f)).semantics { contentDescription = description }, contentPadding = PaddingValues(2.dp)) {
        Canvas(Modifier.size(22.dp)) {
            val stroke=2.dp.toPx()
            if(label=="+" || label=="−") {
                drawLine(Color.White,Offset(3.dp.toPx(),center.y),Offset(size.width-3.dp.toPx(),center.y),stroke,StrokeCap.Round)
                if(label=="+") drawLine(Color.White,Offset(center.x,3.dp.toPx()),Offset(center.x,size.height-3.dp.toPx()),stroke,StrokeCap.Round)
            } else {
                drawCircle(Color.White,size.minDimension*.36f,style=Stroke(stroke))
                drawCircle(Color.White,stroke)
            }
        }
    }
}
@Composable private fun DimensionsDialog(d: ParkingDraft, selected: Int, copy: Copy, change: (ParkingDraft) -> Unit, close: () -> Unit) {
    val b = d.barriers.getOrNull(selected)
    AlertDialog(onDismissRequest = close, title = { Text(copy.t(T.set_approximate_dimensions)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) {
            if (selected == -1) {
                Measure(copy, copy.t(T.car_length), d.vehicle.length, 3.6f..5.5f) {
                    val v = d.vehicle.copy(length=it, wheelbase = (it * .6f).coerceIn(2.1f,3.3f))
                    change(d.copy(vehicle=v, targetLength=max(d.targetLength,it+.4f))) }
                Measure(copy, copy.t(T.car_width), d.vehicle.width, 1.5f..2.3f) { change(d.copy(vehicle=d.vehicle.copy(width=it), targetWidth=max(d.targetWidth,it+.3f))) }
                Measure(copy, copy.t(T.wheelbase), d.vehicle.wheelbase, 2.1f..min(3.3f,d.vehicle.length-d.vehicle.rearOverhang-.2f)) { change(d.copy(vehicle=d.vehicle.copy(wheelbase=it))) }
                Measure(copy, copy.t(T.rear_axle_turning_radius), d.vehicle.radius, 3.3f..8f) {
                    change(d.copy(vehicle=d.vehicle.copy(maxRoadWheelAngle=atan(d.vehicle.wheelbase/it)*180f/PI.toFloat()))) }
                Measure(copy, copy.t(T.handwheel_center_to_full_lock), d.vehicle.maxHandwheelAngle, 360f..720f, "°") {
                    change(d.copy(vehicle=d.vehicle.copy(maxHandwheelAngle=it))) }
                Text(copy.t(T.turning_circle_figures_in_car_specifications_may_use_the), fontSize=11.sp,lineHeight=16.sp,color=Muted)
            } else if (selected == -2) {
                Measure(copy, copy.t(T.space_width), d.targetWidth, d.vehicle.width+.1f..5f) { change(d.copy(targetWidth=it)) }
                Measure(copy, copy.t(T.space_length), d.targetLength, d.vehicle.length+.2f..10f) { change(d.copy(targetLength=it)) }
            } else if (b != null) {
                Measure(copy, copy.t(T.object_width), b.width, .2f..5f) { value -> change(d.copy(barriers=d.barriers.mapIndexed { i,x -> if(i==selected)x.copy(width=value) else x })) }
                Measure(copy, copy.t(T.object_length), b.height, .2f..15f) { value -> change(d.copy(barriers=d.barriers.mapIndexed { i,x -> if(i==selected)x.copy(height=value) else x })) }
            }
        } }, confirmButton = { TextButton(onClick=close) { Text(copy.t(T.done)) } })
}
@Composable private fun Measure(copy: Copy, label: String, value: Float, range: ClosedFloatingPointRange<Float>, units: String = copy.t(T.m), update: (Float)->Unit) {
    Text("$label · ${copy.n(value,1)} $units", fontSize=12.sp, fontWeight=FontWeight.Bold)
    Slider(value.coerceIn(range), onValueChange={update((it*10).roundToInt()/10f)}, valueRange=range)
}
