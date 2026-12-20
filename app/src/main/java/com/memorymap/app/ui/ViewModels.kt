package com.memorymap.app.ui

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.memorymap.app.R
import com.memorymap.app.Services
import com.memorymap.app.data.Project
import com.memorymap.app.export.Presets
import com.memorymap.app.map.GeoMath
import com.memorymap.app.map.Geocoder
import com.memorymap.app.map.MapData
import com.memorymap.app.map.MapException
import com.memorymap.app.map.MapService
import com.memorymap.app.map.PlaceResult
import com.memorymap.app.render.renderToBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max

sealed interface MapState {
    object Idle : MapState
    object Loading : MapState
    object Ready : MapState
    class Error(val kind: MapException.Kind) : MapState
}

fun errorRes(kind: MapException.Kind): Int = when (kind) {
    MapException.Kind.OFFLINE -> R.string.err_offline
    MapException.Kind.TIMEOUT -> R.string.err_timeout
    MapException.Kind.BUSY -> R.string.err_busy
    MapException.Kind.SERVER -> R.string.err_server
    MapException.Kind.PARSE -> R.string.err_parse
    MapException.Kind.TOO_BIG -> R.string.err_too_big
    MapException.Kind.NOT_FOUND -> R.string.err_not_found
}

fun langTag(): String = Locale.getDefault().language.let { if (it == "in") "id" else it }

// ------------------------------------------------------------------ Home

class HomeViewModel(app: Application) : AndroidViewModel(app) {
    var projects by mutableStateOf<List<Project>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set

    fun refresh() {
        viewModelScope.launch {
            projects = withContext(Dispatchers.IO) { Services.repo.list() }
            loaded = true
        }
    }

    fun rename(id: String, name: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                Services.repo.load(id)?.let { Services.repo.save(it.copy(name = name.trim(), updatedAt = System.currentTimeMillis())) }
            }
            refresh()
        }
    }

    fun duplicate(id: String, suffix: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Services.repo.duplicate(id, suffix) }
            refresh()
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { Services.repo.delete(id) }
            refresh()
        }
    }
}

// ------------------------------------------------------------------ Editor

class EditorViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = Services.repo
    val id: String = handle.get<String>("id") ?: ""

    var project by mutableStateOf<Project?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set
    var mapData by mutableStateOf<MapData?>(null)
        private set
    var mapState by mutableStateOf<MapState>(MapState.Idle)
        private set
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    var importing by mutableStateOf(false)
        private set
    var selectedPhoto by mutableStateOf(0)

    private val undoStack = ArrayDeque<Project>()
    private val redoStack = ArrayDeque<Project>()
    private var lastKey = ""
    private var lastTime = 0L
    private var saveJob: Job? = null
    private var mapJob: Job? = null

    init {
        viewModelScope.launch {
            val p = withContext(Dispatchers.IO) { repo.load(id) }
            project = p
            if (p != null) mapData = withContext(Dispatchers.IO) { repo.loadMap(id) }
            loaded = true
            if (p != null) ensureMap()
        }
    }

    private fun flags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    /** [key] groups rapid edits of the same control (typing, dragging a slider) into one undo step. */
    fun update(key: String = "", f: (Project) -> Project) {
        val cur = project ?: return
        val now = System.currentTimeMillis()
        val next = f(cur).copy(updatedAt = now)
        if (next == cur.copy(updatedAt = now)) return
        if (key.isEmpty() || key != lastKey || now - lastTime > 1500) {
            undoStack.addLast(cur)
            if (undoStack.size > 60) undoStack.removeFirst()
            redoStack.clear()
        }
        lastKey = key
        lastTime = now
        project = next
        flags()
        scheduleSave()
        scheduleMap()
    }

    fun undo() {
        val cur = project ?: return
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(cur)
        project = prev.copy(updatedAt = System.currentTimeMillis())
        lastKey = ""
        flags(); scheduleSave(); scheduleMap()
    }

    fun redo() {
        val cur = project ?: return
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(cur)
        project = next.copy(updatedAt = System.currentTimeMillis())
        lastKey = ""
        flags(); scheduleSave(); scheduleMap()
    }

    fun applyTemplate(tid: String) = update { it.forTemplate(tid) }

    fun pan(dEast: Double, dNorth: Double) = update("pan") {
        val (la, lo) = GeoMath.move(it.lat, it.lon, dEast, dNorth)
        it.copy(lat = la, lon = lo)
    }

    fun addPhotos(uris: List<Uri>, harmonize: Boolean = false) {
        val cur = project ?: return
        val room = 6 - cur.photos.size
        if (room <= 0 || uris.isEmpty()) return
        viewModelScope.launch {
            importing = true
            val items = withContext(Dispatchers.IO) { uris.take(room).mapNotNull { runCatching { repo.importPhoto(id, it, harmonize) }.getOrNull() } }
            importing = false
            if (items.isNotEmpty()) {
                update { it.copy(photos = it.photos + items) }
                selectedPhoto = (project?.photos?.size ?: 1) - 1
            }
        }
    }

    fun replacePhoto(index: Int, uri: Uri) {
        viewModelScope.launch {
            importing = true
            val item = withContext(Dispatchers.IO) { runCatching { repo.importPhoto(id, uri) }.getOrNull() }
            importing = false
            if (item != null) update { p ->
                p.copy(photos = p.photos.mapIndexed { i, old -> if (i == index) old.copy(file = item.file, zoom = 1f, offsetX = 0f, offsetY = 0f, rotation = 0f) else old })
            }
        }
    }

    fun deletePhoto(index: Int) {
        val cur = project ?: return
        val item = cur.photos.getOrNull(index) ?: return
        update { p -> p.copy(photos = p.photos.filterIndexed { i, _ -> i != index }) }
        if (index < selectedPhoto) selectedPhoto--
        else if (selectedPhoto >= (project?.photos?.size ?: 0)) selectedPhoto = ((project?.photos?.size ?: 1) - 1).coerceAtLeast(0)
        viewModelScope.launch(Dispatchers.IO) { repo.deletePhoto(id, item.file) }
    }

    fun panPhoto(index: Int, dx: Float, dy: Float) {
        update("photo-pan-$index") { p ->
            p.copy(photos = p.photos.mapIndexed { i, photo ->
                if (i == index) photo.copy(offsetX = (photo.offsetX + dx).coerceIn(-1f, 1f), offsetY = (photo.offsetY + dy).coerceIn(-1f, 1f)) else photo
            })
        }
    }

    fun retryMap() { mapJob?.cancel(); mapJob = viewModelScope.launch { ensureMap() } }

    private fun scheduleMap() {
        mapJob?.cancel()
        mapJob = viewModelScope.launch { delay(600); ensureMap() }
    }

    private suspend fun ensureMap() {
        val p = project ?: return
        val cur = mapData
        if (cur != null && cur.satisfies(p.lat, p.lon, p.radiusM)) { mapState = MapState.Ready; return }
        mapState = MapState.Loading
        try {
            val data = MapService.fetch(p.lat, p.lon, p.radiusM)
            withContext(Dispatchers.IO) { repo.saveMap(id, data) }
            mapData = data
            mapState = MapState.Ready
        } catch (e: CancellationException) {
            throw e
        } catch (e: MapException) {
            mapState = MapState.Error(e.kind)
        } catch (e: Exception) {
            mapState = MapState.Error(MapException.Kind.SERVER)
        }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = Services.appScope.launch {
            delay(700)
            persist()
        }
    }

    /** Saves immediately (used by the Save button and when leaving the editor). */
    fun saveNow() {
        saveJob?.cancel()
        val p = project ?: return
        val m = mapData
        runCatching { repo.save(p) }
        Services.appScope.launch { persist(p, m) }
    }

    private fun persist(p: Project? = project, m: MapData? = mapData) {
        if (p == null) return
        runCatching {
            repo.save(p)
            val preset = Presets.get(p.presetId, p.customW, p.customH)
            val a = preset.w.toFloat() / preset.h
            val w = if (a >= 1f) 480 else max(160, (480 * a).toInt())
            val h = if (a >= 1f) max(160, (480 / a).toInt()) else 480
            val bmp = renderToBitmap(p, m, repo.photoSource(p.id), w, h)
            repo.saveThumb(p.id, bmp)
            bmp.recycle()
        }
    }
}

// ------------------------------------------------------------------ Location

class LocationViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    private val repo = Services.repo
    val pid: String? = handle.get<String>("pid")

    var query by mutableStateOf("")
    var results by mutableStateOf<List<PlaceResult>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var messageRes by mutableStateOf<Int?>(null)
    var hasSelection by mutableStateOf(false)
        private set
    var lat by mutableStateOf(0.0)
        private set
    var lon by mutableStateOf(0.0)
        private set
    var radius by mutableStateOf(1500.0)
    var placeName by mutableStateOf("")
    var mapData by mutableStateOf<MapData?>(null)
        private set
    var mapState by mutableStateOf<MapState>(MapState.Idle)
        private set
    private var mapJob: Job? = null

    init {
        if (pid != null) viewModelScope.launch {
            val p = withContext(Dispatchers.IO) { repo.load(pid) }
            if (p != null) {
                lat = p.lat; lon = p.lon; radius = p.radiusM; placeName = p.placeName
                hasSelection = true
                mapData = withContext(Dispatchers.IO) { repo.loadMap(pid) }
                scheduleMap(0)
            }
        }
    }

    fun search() {
        val q = query.trim()
        if (q.isEmpty() || busy) return
        viewModelScope.launch {
            busy = true
            messageRes = null
            try {
                results = Geocoder.search(q, langTag())
                if (results.isEmpty()) messageRes = R.string.loc_no_results
            } catch (e: MapException) {
                messageRes = errorRes(e.kind)
            } catch (e: Exception) {
                messageRes = R.string.err_server
            }
            busy = false
        }
    }

    fun choose(r: PlaceResult) {
        results = emptyList()
        setPoint(r.lat, r.lon, r.name)
    }

    fun setPoint(la: Double, lo: Double, name: String) {
        lat = la; lon = lo; placeName = name; hasSelection = true
        messageRes = null
        scheduleMap(0)
    }

    fun setPointAndName(la: Double, lo: Double) {
        setPoint(la, lo, "")
        viewModelScope.launch {
            val n = Geocoder.reverse(la, lo, langTag())
            if (n != null && placeName.isEmpty()) placeName = n
        }
    }

    fun pan(dE: Double, dN: Double) {
        val (la, lo) = GeoMath.move(lat, lon, dE, dN)
        lat = la; lon = lo
        scheduleMap(500)
    }

    fun zoomChanged() = scheduleMap(500)

    @SuppressLint("MissingPermission")
    fun useGps() {
        viewModelScope.launch {
            busy = true
            messageRes = null
            val loc = withTimeoutOrNull(15000) { currentLocation(getApplication<Application>()) }
            busy = false
            if (loc == null) messageRes = R.string.loc_gps_failed else setPointAndName(loc.latitude, loc.longitude)
        }
    }

    fun retryMap() = scheduleMap(0)

    private fun scheduleMap(delayMs: Long) {
        mapJob?.cancel()
        mapJob = viewModelScope.launch {
            if (delayMs > 0) delay(delayMs)
            if (!hasSelection) return@launch
            val cur = mapData
            if (cur != null && cur.satisfies(lat, lon, radius)) { mapState = MapState.Ready; return@launch }
            mapState = MapState.Loading
            try {
                mapData = MapService.fetch(lat, lon, radius)
                mapState = MapState.Ready
            } catch (e: CancellationException) {
                throw e
            } catch (e: MapException) {
                mapState = MapState.Error(e.kind)
            } catch (e: Exception) {
                mapState = MapState.Error(MapException.Kind.SERVER)
            }
        }
    }

    /** Creates a new project, or updates the location of an existing one. Returns the project id. */
    suspend fun confirm(defaultName: String, defaultTitle: String): String = withContext(Dispatchers.IO) {
        val data = mapData
        if (pid == null) {
            val p = repo.create(lat, lon, radius, placeName, placeName.ifBlank { defaultName }, defaultTitle)
            if (data != null) repo.saveMap(p.id, data)
            p.id
        } else {
            repo.load(pid)?.let { old ->
                repo.save(old.copy(lat = lat, lon = lon, radiusM = radius, placeName = placeName.ifBlank { old.placeName }, updatedAt = System.currentTimeMillis()))
                if (data != null) repo.saveMap(pid, data)
            }
            pid
        }
    }
}

@SuppressLint("MissingPermission")
suspend fun currentLocation(ctx: Context): Location? {
    val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val providers = lm.getProviders(true)
    if (providers.isEmpty()) return null
    val provider = if (providers.contains(LocationManager.NETWORK_PROVIDER)) LocationManager.NETWORK_PROVIDER else providers.first()
    return suspendCancellableCoroutine { cont ->
        if (Build.VERSION.SDK_INT >= 30) {
            val cs = CancellationSignal()
            cont.invokeOnCancellation { cs.cancel() }
            lm.getCurrentLocation(provider, cs, ctx.mainExecutor) { loc -> if (cont.isActive) cont.resume(loc) }
        } else {
            val last = providers.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }
            if (last != null && System.currentTimeMillis() - last.time < 10 * 60 * 1000) {
                cont.resume(last)
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(l: Location) {
                        lm.removeUpdates(this)
                        if (cont.isActive) cont.resume(l)
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                    override fun onProviderEnabled(provider: String) {}
                    override fun onProviderDisabled(provider: String) {}
                }
                cont.invokeOnCancellation { lm.removeUpdates(listener) }
                lm.requestLocationUpdates(provider, 0L, 0f, listener, Looper.getMainLooper())
            }
        }
    }
}
