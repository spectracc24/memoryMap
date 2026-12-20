package com.memorymap.app.ui

import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.memorymap.app.R
import com.memorymap.app.Services
import com.memorymap.app.data.Project
import com.memorymap.app.export.ExportFormat
import com.memorymap.app.export.Exporter
import com.memorymap.app.export.Preset
import com.memorymap.app.export.PresetGroup
import com.memorymap.app.export.Presets
import com.memorymap.app.map.MapData
import com.memorymap.app.render.renderToBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream

private enum class Action { SAVE, SHARE, WALLPAPER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(projectId: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    var project by remember { mutableStateOf(Services.repo.load(projectId)) }
    val map by produceState<MapData?>(null, projectId) { value = withContext(Dispatchers.IO) { Services.repo.loadMap(projectId) } }
    val source = remember(projectId) { Services.repo.photoSource(projectId) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<((OutputStream) -> Unit)?>(null) }

    val msgSaved = stringResource(R.string.export_saved)
    val msgOpen = stringResource(R.string.action_open)
    val msgFail = stringResource(R.string.export_failed)
    val msgOom = stringResource(R.string.export_oom)
    val msgNoApp = stringResource(R.string.export_no_app)
    val chooser = stringResource(R.string.export_chooser)

    val p: Project = project ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(stringResource(R.string.project_missing)) }
        return
    }
    fun change(np: Project) { project = np; Services.repo.save(np) }

    val format = ExportFormat.fromId(p.exportFormat)
    val preset: Preset = Presets.get(p.presetId, p.customW, p.customH)
    val validSize = Presets.isValidSize(preset.w, preset.h)

    // Android 8-9 only: the system file picker lets the user choose where to save (no storage permission needed).
    val legacySave = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
        val w = pending
        pending = null
        if (uri != null && w != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { Exporter.writeToUri(ctx, uri, w) }
                snack.showSnackbar(msgSaved)
            } catch (e: Throwable) {
                snack.showSnackbar(msgFail)
            }
            busy = false
        }
    }

    val preview by produceState<ImageBitmap?>(null, p.copy(updatedAt = 0), map, preset.w, preset.h) {
        val a = preset.w.toFloat() / preset.h
        val w = if (a >= 1f) 900 else (900 * a).toInt().coerceAtLeast(200)
        val h = if (a >= 1f) (900 / a).toInt().coerceAtLeast(200) else 900
        value = withContext(Dispatchers.Default) { renderToBitmap(p, map, source, w, h).asImageBitmap() }
    }

    fun run(action: Action) {
        if (busy || !validSize) return
        scope.launch {
            busy = true
            try {
                val writer = Exporter.writer(p, map, source, preset, format)
                val name = Exporter.fileName(p, format)
                when (action) {
                    Action.SAVE -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val uri = withContext(Dispatchers.IO) { Exporter.saveToMediaStore(ctx, name, format, writer) }
                        val r = snack.showSnackbar(msgSaved, actionLabel = msgOpen)
                        if (r == SnackbarResult.ActionPerformed) {
                            try { Exporter.open(ctx, uri, format.mime) } catch (e: ActivityNotFoundException) { Toast.makeText(ctx, msgNoApp, Toast.LENGTH_SHORT).show() }
                        }
                    } else {
                        pending = writer
                        legacySave.launch(name)
                    }
                    Action.SHARE -> {
                        val uri = withContext(Dispatchers.IO) { Exporter.cacheUri(ctx, name, writer) }
                        Exporter.shareUri(ctx, uri, format.mime, chooser)
                    }
                    Action.WALLPAPER -> {
                        val uri = withContext(Dispatchers.IO) { Exporter.cacheUri(ctx, name, writer) }
                        try { Exporter.wallpaperUri(ctx, uri, chooser) } catch (e: ActivityNotFoundException) { snack.showSnackbar(msgNoApp) }
                    }
                }
            } catch (e: OutOfMemoryError) {
                snack.showSnackbar(msgOom)
            } catch (e: Throwable) {
                snack.showSnackbar(msgFail)
            }
            busy = false
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.export_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(340.dp).background(MaterialTheme.colorScheme.background, RoundedCornerShape(16.dp)).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)).padding(10.dp), contentAlignment = Alignment.Center) {
                val b = preview
                if (b != null) Image(b, stringResource(R.string.preview_desc), Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else CircularProgressIndicator()
            }
            Text(stringResource(R.string.export_adapt_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 6.dp))

            SectionLabel(stringResource(R.string.export_size))
            PresetGroup.values().forEach { g ->
                val items = if (g == PresetGroup.CUSTOM) listOf(Presets.CUSTOM_ID to stringResource(R.string.preset_custom))
                else Presets.all.filter { it.group == g }.map { it.id to stringResource(it.nameRes) }
                Text(stringResource(g.nameRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 6.dp))
                ChoiceChips(items, p.presetId) { id -> change(p.copy(presetId = id)) }
            }
            if (p.presetId == Presets.CUSTOM_ID) {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(p.customW.toString(), { v -> v.toIntOrNull()?.let { change(p.copy(customW = it.coerceAtMost(99999))) } }, Modifier.weight(1f), singleLine = true,
                        label = { Text(stringResource(R.string.export_width)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(p.customH.toString(), { v -> v.toIntOrNull()?.let { change(p.copy(customH = it.coerceAtMost(99999))) } }, Modifier.weight(1f), singleLine = true,
                        label = { Text(stringResource(R.string.export_height)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            if (validSize) {
                Text(stringResource(R.string.export_dims, preset.w, preset.h), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                Text(stringResource(R.string.export_size_invalid, Presets.MAX_SIDE), Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.error)
            }

            SectionLabel(stringResource(R.string.export_format))
            ChoiceChips(listOf(ExportFormat.PNG to "PNG", ExportFormat.JPEG to "JPEG", ExportFormat.PDF to "PDF"), format) { f -> change(p.copy(exportFormat = f.id)) }
            if (format == ExportFormat.PDF) Text(stringResource(R.string.export_pdf_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 4.dp))

            Spacer(Modifier.height(16.dp))
            Button(onClick = { run(Action.SAVE) }, enabled = !busy && validSize, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Outlined.Download, null, Modifier.size(20.dp))
                Text(stringResource(R.string.export_save), Modifier.padding(start = 8.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { run(Action.SHARE) }, enabled = !busy && validSize, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.export_share), Modifier.padding(start = 6.dp))
                }
                if (format != ExportFormat.PDF) {
                    OutlinedButton(onClick = { run(Action.WALLPAPER) }, enabled = !busy && validSize, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Image, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.export_wallpaper), Modifier.padding(start = 6.dp))
                    }
                }
            }
            if (busy) {
                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.export_working), Modifier.padding(start = 10.dp))
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
