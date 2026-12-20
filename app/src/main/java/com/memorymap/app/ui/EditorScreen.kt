package com.memorymap.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.lifecycle.viewmodel.compose.viewModel
import com.memorymap.app.R
import com.memorymap.app.Services
import com.memorymap.app.data.Decor
import com.memorymap.app.data.Frame
import com.memorymap.app.data.MarkerType
import com.memorymap.app.data.PhotoItem
import com.memorymap.app.data.Project
import com.memorymap.app.data.Shape
import com.memorymap.app.export.Presets
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapStyles
import com.memorymap.app.render.Fonts
import com.memorymap.app.render.Look
import com.memorymap.app.render.PhotoCache
import com.memorymap.app.render.Templates
import com.memorymap.app.render.renderToBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.min

private enum class EditorTab(val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: Int) {
    TEMPLATE(Icons.Outlined.Dashboard, R.string.tab_template),
    MAP(Icons.Outlined.Map, R.string.tab_map),
    TEXT(Icons.Outlined.TextFields, R.string.tab_text),
    PHOTOS(Icons.Outlined.PhotoLibrary, R.string.tab_photos),
    STYLE(Icons.Outlined.Palette, R.string.tab_style)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(onBack: () -> Unit, onExport: (String) -> Unit, onChangeLocation: (String) -> Unit) {
    val vm: EditorViewModel = viewModel()
    val p = vm.project
    var tab by remember { mutableStateOf(EditorTab.TEMPLATE) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val savedMsg = stringResource(R.string.draft_saved)
    var showPhotoImportOptions by remember { mutableStateOf(false) }
    var harmonizeNewPhotos by remember { mutableStateOf(true) }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris ->
        vm.addPhotos(uris, harmonizeNewPhotos)
    }

    fun leave() { vm.saveNow(); onBack() }
    BackHandler { leave() }

    if (p == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (!vm.loaded) CircularProgressIndicator()
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.project_missing))
                TextButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
            }
        }
        return
    }

    if (showPhotoImportOptions) {
        AlertDialog(
            onDismissRequest = { showPhotoImportOptions = false },
            title = { Text(stringResource(R.string.photos_import_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.photos_import_note), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    SwitchRow(stringResource(R.string.photos_harmonize), harmonizeNewPhotos) { harmonizeNewPhotos = it }
                    Text(stringResource(R.string.photos_harmonize_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showPhotoImportOptions = false
                    photoPicker.launch(imageOnly)
                }, shape = RoundedCornerShape(12.dp)) { Text(stringResource(R.string.photos_choose)) }
            },
            dismissButton = { TextButton(onClick = { showPhotoImportOptions = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(p.name.ifBlank { stringResource(R.string.untitled) }, maxLines = 1) },
                navigationIcon = { IconButton(onClick = { leave() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } },
                actions = {
                    IconButton(onClick = { vm.undo() }, enabled = vm.canUndo) { Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.action_undo)) }
                    IconButton(onClick = { vm.redo() }, enabled = vm.canRedo) { Icon(Icons.AutoMirrored.Filled.Redo, stringResource(R.string.action_redo)) }
                    IconButton(onClick = { vm.saveNow(); scope.launch { snack.showSnackbar(savedMsg) } }) { Icon(Icons.Default.Save, stringResource(R.string.action_save_draft)) }
                    Button(onClick = { vm.saveNow(); onExport(p.id) }, modifier = Modifier.padding(end = 8.dp), shape = RoundedCornerShape(12.dp)) { Text(stringResource(R.string.action_export)) }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            ArtworkPreview(
                p = p, map = vm.mapData, panEnabled = tab == EditorTab.MAP, onPan = { e, n -> vm.pan(e, n) },
                photoPanEnabled = tab == EditorTab.PHOTOS, selectedPhoto = vm.selectedPhoto,
                onPhotoPan = { dx, dy -> vm.panPhoto(vm.selectedPhoto, dx, dy) },
                modifier = Modifier.weight(1f).fillMaxWidth().padding(12.dp)
            )
            Surface(tonalElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)) {
                Column {
                    ScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 8.dp, containerColor = androidx.compose.ui.graphics.Color.Transparent) {
                        EditorTab.values().forEach { t ->
                            androidx.compose.material3.Tab(
                                selected = tab == t, onClick = { tab = t },
                                icon = { Icon(t.icon, null, Modifier.size(20.dp)) },
                                text = { Text(stringResource(t.label), maxLines = 1) }
                            )
                        }
                    }
                    Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
                        when (tab) {
                            EditorTab.TEMPLATE -> TemplateTab(p, vm.mapData) { vm.applyTemplate(it) }
                            EditorTab.MAP -> MapTab(vm, p, onChangeLocation) { showPhotoImportOptions = true }
                            EditorTab.TEXT -> TextTab(vm, p)
                            EditorTab.PHOTOS -> PhotosTab(vm, p) { showPhotoImportOptions = true }
                            EditorTab.STYLE -> StyleTab(vm, p)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ preview

@Composable
private fun ArtworkPreview(p: Project, map: MapData?, panEnabled: Boolean, onPan: (Double, Double) -> Unit, photoPanEnabled: Boolean, selectedPhoto: Int, onPhotoPan: (Float, Float) -> Unit, modifier: Modifier) {
    val preset = Presets.get(p.presetId, p.customW, p.customH)
    val aspect = preset.w.toFloat() / preset.h
    val bw = if (aspect >= 1f) 1100 else (1100 * aspect).toInt().coerceAtLeast(200)
    val bh = if (aspect >= 1f) (1100 / aspect).toInt().coerceAtLeast(200) else 1100
    val source = remember(p.id) { Services.repo.photoSource(p.id) }
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(p, map) {
        delay(30)
        img = withContext(Dispatchers.Default) { renderToBitmap(p, map, source, bw, bh).asImageBitmap() }
    }
    val latest by rememberUpdatedState(p)
    val panCb by rememberUpdatedState(onPan)
    val photoPanCb by rememberUpdatedState(onPhotoPan)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val scale = min(constraints.maxWidth.toFloat() / bw, constraints.maxHeight.toFloat() / bh)
        val wDp = with(LocalDensity.current) { (bw * scale).toDp() }
        val hDp = with(LocalDensity.current) { (bh * scale).toDp() }
        val dragMod = if (panEnabled || photoPanEnabled) Modifier.pointerInput(scale, panEnabled, photoPanEnabled, selectedPhoto) {
            detectDragGestures { change, drag ->
                change.consume()
                if (photoPanEnabled) {
                    photoPanCb((drag.x / size.width.toFloat()) * 2f, (drag.y / size.height.toFloat()) * 2f)
                } else {
                    val cur = latest
                    val side = Look(cur, bw.toFloat(), bh.toFloat()).mapSide
                    if (side > 1f) {
                        val mpp = 2.0 * cur.radiusM / side
                        panCb(-(drag.x / scale) * mpp, (drag.y / scale) * mpp)
                    }
                }
            }
        } else Modifier
        Box(Modifier.size(wDp, hDp).shadow(1.dp, RoundedCornerShape(2.dp)).then(dragMod)) {
            val b = img
            if (b != null) Image(b, stringResource(R.string.preview_desc), Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            else CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

// ------------------------------------------------------------------ small helpers

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, value: String, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    val shown = if (value.isBlank()) label else Look.formatDates(value, "", java.util.Locale.getDefault())
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { show = true }) { Text(shown) }
        if (value.isNotBlank()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Close, stringResource(R.string.action_clear)) }
    }
    if (show) {
        val initial = runCatching { LocalDate.parse(value).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() }.getOrNull()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString()) }
                    show = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.action_cancel)) } }
        ) { DatePicker(state = state) }
    }
}

// ------------------------------------------------------------------ tabs

@Composable
private fun TemplateTab(p: Project, map: MapData?, onPick: (String) -> Unit) {
    val preset = Presets.get(p.presetId, p.customW, p.customH)
    val aspect = preset.w.toFloat() / preset.h
    val source = remember(p.id) { Services.repo.photoSource(p.id) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
        items(Templates.all, key = { it.id }) { t ->
            val tp = remember(p, t.id) { p.forTemplate(t.id) }
            val tw = 260
            val th = (tw / aspect).toInt().coerceIn(120, 520)
            val img by produceState<ImageBitmap?>(null, tp, map) {
                value = withContext(Dispatchers.Default) { renderToBitmap(tp, map, source, tw, th).asImageBitmap() }
            }
            val selected = p.templateId == t.id
            Column(Modifier.width(112.dp).clickable { onPick(t.id) }) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(aspect).clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) { img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
                Text(stringResource(t.nameRes), style = MaterialTheme.typography.bodyMedium, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun MapTab(vm: EditorViewModel, p: Project, onChangeLocation: (String) -> Unit, onAddPhotos: () -> Unit) {
    val t = Templates.get(p.templateId)
    MapStatusBanner(vm.mapState, onRetry = { vm.retryMap() })
    Text(stringResource(R.string.map_drag_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        OutlinedButton(onClick = { onChangeLocation(p.id) }) { Text(stringResource(R.string.map_change_location)) }
        OutlinedButton(onClick = onAddPhotos, enabled = p.photos.size < 6) { Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp)); Text(stringResource(R.string.photos_add), Modifier.padding(start = 6.dp)) }
    }
    LabeledSlider(stringResource(R.string.map_zoom), Zoom.toSlider(p.radiusM), 0f..1f, Zoom.label(p.radiusM)) { s -> vm.update("zoom") { it.copy(radiusM = Zoom.toRadius(s)) } }

    SectionLabel(stringResource(R.string.map_style))
    ChoiceChips(MapStyles.all.map { it.id to stringResource(it.nameRes) }, p.mapStyleId ?: t.mapStyle) { id ->
        vm.update { it.copy(mapStyleId = id, mapBg = null, mapWater = null, mapPark = null, mapRoad = null) }
    }
    SectionLabel(stringResource(R.string.map_colors))
    Text(stringResource(R.string.map_color_bg), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.mapBg, stringResource(R.string.color_default)) { c -> vm.update { it.copy(mapBg = c) } }
    Text(stringResource(R.string.map_color_water), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.mapWater, stringResource(R.string.color_default)) { c -> vm.update { it.copy(mapWater = c) } }
    Text(stringResource(R.string.map_color_parks), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.mapPark, stringResource(R.string.color_default)) { c -> vm.update { it.copy(mapPark = c) } }
    Text(stringResource(R.string.map_color_roads), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.mapRoad, stringResource(R.string.color_default)) { c -> vm.update { it.copy(mapRoad = c) } }

    SectionLabel(stringResource(R.string.map_marker))
    SwitchRow(stringResource(R.string.map_show_marker), p.showMarker) { v -> vm.update { it.copy(showMarker = v) } }
    if (p.showMarker) {
        ChoiceChips(
            listOf(MarkerType.PIN to stringResource(R.string.marker_pin), MarkerType.HEART to stringResource(R.string.marker_heart),
                MarkerType.DOT to stringResource(R.string.marker_dot), MarkerType.STAR to stringResource(R.string.marker_star)),
            p.marker
        ) { m -> vm.update { it.copy(marker = m) } }
    }
    SwitchRow(stringResource(R.string.map_show_credit), p.showCredit) { v -> vm.update { it.copy(showCredit = v) } }
    Text(stringResource(R.string.map_credit_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
}

@Composable
private fun TextTab(vm: EditorViewModel, p: Project) {
    OutlinedTextField(p.title, { v -> vm.update("title") { it.copy(title = v.take(80)) } }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.text_title)) }, maxLines = 2)
    val suggestions = listOf(R.string.sug1, R.string.sug2, R.string.sug3, R.string.sug4, R.string.sug5).map { stringResource(it) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
        items(suggestions) { s -> SuggestionChip(onClick = { vm.update { it.copy(title = s) } }, label = { Text(s) }) }
    }
    OutlinedTextField(p.placeName, { v -> vm.update("place") { it.copy(placeName = v.take(80)) } }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.text_place)) })
    SwitchRow(stringResource(R.string.text_show_place), p.showPlace) { v -> vm.update { it.copy(showPlace = v) } }
    SectionLabel(stringResource(R.string.text_dates))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DateField(stringResource(R.string.text_date_start), p.dateStart) { v -> vm.update { it.copy(dateStart = v) } }
        DateField(stringResource(R.string.text_date_end), p.dateEnd) { v -> vm.update { it.copy(dateEnd = v) } }
    }
    OutlinedTextField(p.story, { v -> vm.update("story") { it.copy(story = v.take(600)) } }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(stringResource(R.string.text_story)) }, minLines = 3, maxLines = 6)
    OutlinedTextField(p.quote, { v -> vm.update("quote") { it.copy(quote = v.take(160)) } }, Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text(stringResource(R.string.text_quote)) }, maxLines = 3)
    OutlinedTextField(p.extra, { v -> vm.update("extra") { it.copy(extra = v.take(80)) } }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true, label = { Text(stringResource(R.string.text_extra)) })
    SwitchRow(stringResource(R.string.text_show_coords), p.showCoords) { v -> vm.update { it.copy(showCoords = v) } }
}

@Composable
private fun PhotosTab(vm: EditorViewModel, p: Project, onAddPhotos: () -> Unit) {
    val single = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) vm.replacePhoto(vm.selectedPhoto, uri) }
    val idx = vm.selectedPhoto.coerceIn(0, (p.photos.size - 1).coerceAtLeast(0))

    Row(verticalAlignment = Alignment.CenterVertically) {
        Button(onClick = onAddPhotos, enabled = p.photos.size < 6 && !vm.importing) {
            Icon(Icons.Default.AddPhotoAlternate, null, Modifier.size(18.dp))
            Text(stringResource(R.string.photos_add), Modifier.padding(start = 6.dp))
        }
        if (vm.importing) CircularProgressIndicator(Modifier.padding(start = 12.dp).size(22.dp), strokeWidth = 2.dp)
    }
    Text(stringResource(R.string.photos_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 4.dp))
    if (p.photos.isEmpty()) {
        Text(stringResource(R.string.photos_empty), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyLarge)
    } else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
            items(p.photos.size) { i ->
                val file = p.photos[i].file
                val thumb by produceState<ImageBitmap?>(null, file) {
                    value = withContext(Dispatchers.IO) { PhotoCache.get(File(Services.repo.photosDir(p.id), file), 240)?.asImageBitmap() }
                }
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(BorderStroke(if (i == idx) 2.dp else 1.dp, if (i == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp))
                        .clickable { vm.selectedPhoto = i }
                ) { thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } }
            }
        }
        val photo: PhotoItem = p.photos[idx]
        fun upd(key: String, f: (PhotoItem) -> PhotoItem) = vm.update("photo$idx$key") { pr ->
            pr.copy(photos = pr.photos.mapIndexed { i, ph -> if (i == idx) f(ph) else ph })
        }
        OutlinedTextField(photo.caption, { v -> upd("cap") { it.copy(caption = v.take(60)) } }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.photos_caption)) })
        Text(stringResource(R.string.photos_drag_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(top = 4.dp))
        LabeledSlider(stringResource(R.string.photos_zoom), photo.zoom, 0.65f..3f) { v -> upd("z") { it.copy(zoom = v) } }
        SwitchRow(stringResource(R.string.photos_harmonize), photo.harmonize) { v -> upd("harmonize") { it.copy(harmonize = v) } }
        LabeledSlider(stringResource(R.string.photos_move_x), photo.offsetX, -1f..1f) { v -> upd("x") { it.copy(offsetX = v) } }
        LabeledSlider(stringResource(R.string.photos_move_y), photo.offsetY, -1f..1f) { v -> upd("y") { it.copy(offsetY = v) } }
        LabeledSlider(stringResource(R.string.photos_rotate), photo.rotation, -45f..45f) { v -> upd("r") { it.copy(rotation = v) } }
        LabeledSlider(stringResource(R.string.photos_brightness), photo.brightness, -1f..1f) { v -> upd("b") { it.copy(brightness = v) } }
        SectionLabel(stringResource(R.string.photos_filter))
        ChoiceChips(
            listOf("none" to stringResource(R.string.filter_none), "mono" to stringResource(R.string.filter_mono), "warm" to stringResource(R.string.filter_warm),
                "fade" to stringResource(R.string.filter_fade), "vivid" to stringResource(R.string.filter_vivid)),
            photo.filter
        ) { f -> upd("f") { it.copy(filter = f) } }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
            TextButton(enabled = idx > 0, onClick = {
                vm.update { pr -> pr.copy(photos = pr.photos.toMutableList().also { l -> val t = l[idx]; l[idx] = l[idx - 1]; l[idx - 1] = t }) }
                vm.selectedPhoto = idx - 1
            }) { Text(stringResource(R.string.photos_move_left)) }
            TextButton(enabled = idx < p.photos.size - 1, onClick = {
                vm.update { pr -> pr.copy(photos = pr.photos.toMutableList().also { l -> val t = l[idx]; l[idx] = l[idx + 1]; l[idx + 1] = t }) }
                vm.selectedPhoto = idx + 1
            }) { Text(stringResource(R.string.photos_move_right)) }
            TextButton(onClick = { single.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text(stringResource(R.string.photos_replace)) }
            TextButton(onClick = { upd("reset") { it.copy(zoom = 1f, offsetX = 0f, offsetY = 0f, rotation = 0f) } }) { Text(stringResource(R.string.photos_reset)) }
            OutlinedButton(onClick = { vm.deletePhoto(idx) }) { Text(stringResource(R.string.photos_remove)) }
        }
    }
    SectionLabel(stringResource(R.string.photos_shape))
    ChoiceChips(shapeOptions(), p.photoShape ?: Templates.get(p.templateId).photoShape) { s -> vm.update { it.copy(photoShape = s) } }
}

@Composable
private fun shapeOptions(): List<Pair<Shape, String>> = listOf(
    Shape.RECT to stringResource(R.string.shape_rect), Shape.ROUNDED to stringResource(R.string.shape_rounded),
    Shape.CIRCLE to stringResource(R.string.shape_circle), Shape.ARCH to stringResource(R.string.shape_arch),
    Shape.HEART to stringResource(R.string.shape_heart), Shape.POLAROID to stringResource(R.string.shape_polaroid)
)

@Composable
private fun StyleTab(vm: EditorViewModel, p: Project) {
    val t = Templates.get(p.templateId)
    SectionLabel(stringResource(R.string.style_format))
    ChoiceChips(Presets.all.map { it.id to stringResource(it.nameRes) }, p.presetId) { id -> vm.update { it.copy(presetId = id) } }
    Text(stringResource(R.string.style_format_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)

    SectionLabel(stringResource(R.string.style_title_font))
    ChoiceChips(Fonts.all.map { it.id to stringResource(it.nameRes) }, p.titleFont ?: t.titleFont) { f -> vm.update { it.copy(titleFont = f) } }
    SectionLabel(stringResource(R.string.style_body_font))
    ChoiceChips(Fonts.all.map { it.id to stringResource(it.nameRes) }, p.bodyFont ?: t.bodyFont) { f -> vm.update { it.copy(bodyFont = f) } }
    SectionLabel(stringResource(R.string.style_align))
    ChoiceChips(
        listOf(0 to stringResource(R.string.align_left), 1 to stringResource(R.string.align_center), 2 to stringResource(R.string.align_right)),
        p.align ?: t.align
    ) { a -> vm.update { it.copy(align = a) } }

    SectionLabel(stringResource(R.string.style_colors))
    Text(stringResource(R.string.color_text), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.textColor, stringResource(R.string.color_default)) { c -> vm.update { it.copy(textColor = c) } }
    Text(stringResource(R.string.color_accent), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.accentColor, stringResource(R.string.color_default)) { c -> vm.update { it.copy(accentColor = c) } }
    Text(stringResource(R.string.color_background), style = MaterialTheme.typography.bodyMedium)
    ColorSwatches(p.bgColor, stringResource(R.string.color_default)) { c -> vm.update { it.copy(bgColor = c) } }

    SectionLabel(stringResource(R.string.style_frame))
    ChoiceChips(
        listOf(Frame.NONE to stringResource(R.string.frame_none), Frame.THIN to stringResource(R.string.frame_thin),
            Frame.DOUBLE to stringResource(R.string.frame_double), Frame.THICK to stringResource(R.string.frame_thick)),
        p.frame ?: t.frame
    ) { f -> vm.update { it.copy(frame = f) } }
    LabeledSlider(stringResource(R.string.style_border_width), p.borderWidth, 0.5f..1.8f) { v -> vm.update("border") { it.copy(borderWidth = v) } }

    SectionLabel(stringResource(R.string.style_decor))
    ChoiceChips(
        listOf(Decor.NONE to stringResource(R.string.decor_none), Decor.CORNERS to stringResource(R.string.decor_corners),
            Decor.STARS to stringResource(R.string.decor_stars), Decor.LEAVES to stringResource(R.string.decor_leaves),
            Decor.TAPE to stringResource(R.string.decor_tape), Decor.STAMP to stringResource(R.string.decor_stamp),
            Decor.BARS to stringResource(R.string.decor_bars)),
        p.decor ?: t.decor
    ) { d -> vm.update { it.copy(decor = d) } }

    SectionLabel(stringResource(R.string.style_map_shape))
    ChoiceChips(shapeOptions(), p.mapShape ?: t.mapShape) { s -> vm.update { it.copy(mapShape = s) } }
    LabeledSlider(stringResource(R.string.style_spacing), p.spacing, 0.6f..1.6f) { v -> vm.update("spacing") { it.copy(spacing = v) } }
}
