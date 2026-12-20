package com.memorymap.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.memorymap.app.R
import com.memorymap.app.data.MarkerType
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapStyle
import com.memorymap.app.render.MapRenderer
import com.memorymap.app.render.MarkerRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
}

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, valueText: String = "", onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            if (valueText.isNotEmpty()) Text(valueText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.outline)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChoiceChips(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

val SwatchPalette: List<Int> = listOf(
    0xFFFAF7F2, 0xFFFFFFFF, 0xFFC85A32, 0xFF24475A, 0xFFE09F3E, 0xFFE6E0D6, 0xFFFBF3E4, 0xFFE8D9C0, 0xFFF6D5DA, 0xFFD1566E, 0xFFC0392B, 0xFFE67E22, 0xFFE8B04B, 0xFFF2D96B,
    0xFFA9C5A0, 0xFF3F7D58, 0xFF2A7F86, 0xFF9CC8E3, 0xFF2F5D9E, 0xFF14233F, 0xFF6B4C93, 0xFF6B4A2F, 0xFF2B2B2B, 0xFF000000
).map { it.toInt() }

/** A row of colour dots plus a "default" chip. onPick(null) restores the template/style default. */
@Composable
fun ColorSwatches(selected: Int?, defaultLabel: String, onPick: (Int?) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(vertical = 4.dp)) {
        item {
            FilterChip(selected = selected == null, onClick = { onPick(null) }, label = { Text(defaultLabel) })
        }
        items(SwatchPalette) { c ->
            val sel = selected == c
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                    .border(if (sel) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)), CircleShape)
                    .clickable { onPick(c) }
            )
        }
    }
}

@Composable
fun MapStatusBanner(state: MapState, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        is MapState.Loading -> Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(stringResource(R.string.map_loading), Modifier.padding(start = 10.dp), style = MaterialTheme.typography.bodyMedium)
        }
        is MapState.Error -> Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(errorRes(state.kind)), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }
        else -> {}
    }
}

/** Square map preview used when choosing a location. Drag to move the map. */
@Composable
fun MapPreview(
    data: MapData?, lat: Double, lon: Double, radiusM: Double, style: MapStyle, markerColor: Int,
    onPan: (Double, Double) -> Unit, modifier: Modifier = Modifier
) {
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(data, lat, lon, radiusM, style) {
        img = withContext(Dispatchers.Default) {
            val s = 900
            val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val r = RectF(0f, 0f, s.toFloat(), s.toFloat())
            MapRenderer.draw(c, r, r, data, style, lat, lon, radiusM)
            MarkerRenderer.draw(c, MarkerType.PIN, s / 2f, s / 2f, s * 0.075f, markerColor, 0xFFFFFFFF.toInt())
            bmp.asImageBitmap()
        }
    }
    val pan by rememberUpdatedState(onPan)
    val radius by rememberUpdatedState(radiusM)
    Box(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    val mpp = 2.0 * radius / size.width
                    pan(-drag.x * mpp, drag.y * mpp)
                }
            }
    ) {
        img?.let { Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth()) }
    }
}

/** Radius slider mapping: 0..1 <-> 200 m .. 15 km on a log scale. */
object Zoom {
    private const val MIN = 200.0
    private const val MAX = 15000.0
    fun toRadius(s: Float): Double = MIN * Math.pow(MAX / MIN, s.toDouble())
    fun toSlider(r: Double): Float = (Math.log(r.coerceIn(MIN, MAX) / MIN) / Math.log(MAX / MIN)).toFloat()
    fun label(r: Double): String = if (r < 1000) "${r.toInt()} m" else String.format(java.util.Locale.US, "%.1f km", r / 1000)
}
