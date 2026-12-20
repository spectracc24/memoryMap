package com.memorymap.app.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.memorymap.app.R
import com.memorymap.app.map.GeoMath
import com.memorymap.app.map.MapStyles
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationScreen(onBack: () -> Unit, onDone: (String, Boolean) -> Unit) {
    val vm: LocationViewModel = viewModel()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var rationale by remember { mutableStateOf(false) }
    var coordsDialog by remember { mutableStateOf(false) }
    val defName = stringResource(R.string.default_name)
    val defTitle = stringResource(R.string.default_title)

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) vm.useGps() else vm.messageRes = R.string.loc_denied
    }
    fun hasPermission() =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.loc_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) } }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(
                value = vm.query, onValueChange = { vm.query = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.loc_search_hint)) },
                trailingIcon = { IconButton(onClick = { vm.search() }) { Icon(Icons.Outlined.Search, stringResource(R.string.loc_search)) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.search() })
            )
            if (vm.busy) CircularProgressIndicator(Modifier.padding(top = 10.dp).size(24.dp), strokeWidth = 2.dp)
            vm.results.forEach { r ->
                Row(Modifier.fillMaxWidth().clickable { vm.choose(r) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Place, null, tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(r.name, style = MaterialTheme.typography.titleMedium)
                        Text(r.display, style = MaterialTheme.typography.bodyMedium, maxLines = 2, color = MaterialTheme.colorScheme.outline)
                    }
                }
            }
            vm.messageRes?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { if (hasPermission()) vm.useGps() else rationale = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.MyLocation, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.loc_use_gps), Modifier.padding(start = 6.dp))
                }
                OutlinedButton(onClick = { coordsDialog = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Edit, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.loc_enter_coords), Modifier.padding(start = 6.dp))
                }
            }
            Spacer(Modifier.height(16.dp))

            if (!vm.hasSelection) {
                Text(stringResource(R.string.loc_prompt), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(vm.placeName.ifBlank { stringResource(R.string.loc_selected_point) }, style = MaterialTheme.typography.titleLarge)
                Text(GeoMath.formatCoords(vm.lat, vm.lon), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.height(10.dp))
                MapPreview(
                    data = vm.mapData, lat = vm.lat, lon = vm.lon, radiusM = vm.radius,
                    style = MapStyles.get("minimal"), markerColor = 0xFFC85A32.toInt(),
                    onPan = { e, n -> vm.pan(e, n) }, modifier = Modifier.fillMaxWidth()
                )
                Text(stringResource(R.string.loc_drag_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(top = 6.dp))
                MapStatusBanner(vm.mapState, onRetry = { vm.retryMap() })
                LabeledSlider(
                    label = stringResource(R.string.map_zoom), value = Zoom.toSlider(vm.radius), range = 0f..1f,
                    valueText = Zoom.label(vm.radius)
                ) { vm.radius = Zoom.toRadius(it); vm.zoomChanged() }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { scope.launch { val id = vm.confirm(defName, defTitle); onDone(id, vm.pid == null) } },
                    modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(12.dp)
                ) { Text(stringResource(R.string.action_continue)) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (rationale) {
        AlertDialog(
            onDismissRequest = { rationale = false },
            title = { Text(stringResource(R.string.perm_loc_title)) },
            text = { Text(stringResource(R.string.perm_loc_body)) },
            confirmButton = {
                TextButton(onClick = {
                    rationale = false
                    permLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION))
                }) { Text(stringResource(R.string.action_allow)) }
            },
            dismissButton = { TextButton(onClick = { rationale = false }) { Text(stringResource(R.string.action_not_now)) } }
        )
    }
    if (coordsDialog) {
        var la by remember { mutableStateOf("") }
        var lo by remember { mutableStateOf("") }
        val la1 = la.replace(',', '.').trim().toDoubleOrNull()
        val lo1 = lo.replace(',', '.').trim().toDoubleOrNull()
        val valid = la1 != null && lo1 != null && la1 in -85.0..85.0 && lo1 in -180.0..180.0
        AlertDialog(
            onDismissRequest = { coordsDialog = false },
            title = { Text(stringResource(R.string.loc_enter_coords)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(la, { la = it }, singleLine = true, label = { Text(stringResource(R.string.loc_lat)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(lo, { lo = it }, singleLine = true, label = { Text(stringResource(R.string.loc_lon)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    if (!valid && (la.isNotEmpty() || lo.isNotEmpty())) Text(stringResource(R.string.loc_coords_invalid), color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = { coordsDialog = false; vm.setPointAndName(la1!!, lo1!!) }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { coordsDialog = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}
