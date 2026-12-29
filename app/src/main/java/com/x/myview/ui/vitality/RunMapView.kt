package com.x.myview.ui.vitality

import android.content.Context
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.x.myview.BuildConfig
import com.x.myview.run.RunPoint
import com.x.myview.ui.components.bounceClick
import com.x.myview.ui.theme.LocalIsDark
import com.x.myview.ui.theme.VitalityGreen
import com.x.myview.ui.theme.VitalityOrange
import com.x.myview.ui.theme.VitalityRed
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What the run map shows: real photos, photos with roads and names, or the plain offline drawing. */
enum class MapStyle(val label: String) { SATELLITE("Satellite"), HYBRID("Hybrid"), SIMPLE("Simple") }

private object MapPrefs {
    fun load(ctx: Context): MapStyle =
        MapStyle.values().getOrElse(ctx.getSharedPreferences("myview_map", Context.MODE_PRIVATE).getInt("style", 0)) { MapStyle.SATELLITE }

    fun save(ctx: Context, s: MapStyle) {
        ctx.getSharedPreferences("myview_map", Context.MODE_PRIVATE).edit().putInt("style", s.ordinal).apply()
    }
}

/** Buttons on the map call these; the active map engine fills them in. */
private class MapActions {
    var zoomIn: () -> Unit = {}
    var zoomOut: () -> Unit = {}
    var fit: () -> Unit = {}
}

/** The real Google map is used only when a key was built into the app and the phone has Google Play services. */
private fun googleMapsReady(ctx: Context): Boolean =
    BuildConfig.MAPS_API_KEY.isNotBlank() &&
        try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) == ConnectionResult.SUCCESS
        } catch (_: Throwable) {
            false
        }

// ---------------------------------------------------------------------------------------------
// Tiles: download, keep in memory and on disk
// ---------------------------------------------------------------------------------------------

private object TileCache {
    private val mem = LruCache<String, ImageBitmap>(180)
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val failedAt = ConcurrentHashMap<String, Long>()
    private val shownAt = ConcurrentHashMap<String, Long>()
    private val gate = Semaphore(8)

    fun get(key: String): ImageBitmap? = mem.get(key)

    fun put(key: String, bmp: ImageBitmap) {
        mem.put(key, bmp)
        shownAt[key] = SystemClock.uptimeMillis()
    }

    fun age(key: String): Long = SystemClock.uptimeMillis() - (shownAt[key] ?: 0L)

    /** True if the caller should start the download (nobody else is, and it did not just fail). */
    fun begin(key: String): Boolean {
        val f = failedAt[key]
        if (f != null && SystemClock.uptimeMillis() - f < 15_000) return false
        return loading.add(key)
    }

    fun end(key: String, ok: Boolean) {
        loading.remove(key)
        if (ok) failedAt.remove(key) else failedAt[key] = SystemClock.uptimeMillis()
    }

    private fun path(layer: String): String = when (layer) {
        "sat" -> "World_Imagery"
        "road" -> "Reference/World_Transportation"
        else -> "Reference/World_Boundaries_and_Places"
    }

    private fun decode(bytes: ByteArray): ImageBitmap? =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()

    suspend fun fetch(ctx: Context, layer: String, z: Int, x: Int, y: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "maptiles")
        val file = File(dir, "${layer}_${z}_${x}_$y")
        if (file.exists()) {
            val b = try { decode(file.readBytes()) } catch (_: Exception) { null }
            if (b != null) return@withContext b
            file.delete()
        }
        gate.withPermit {
            try {
                val url = URL("https://server.arcgisonline.com/ArcGIS/rest/services/${path(layer)}/MapServer/tile/$z/$y/$x")
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "MyView/1.13 (Android)")
                try {
                    if (conn.responseCode != 200) return@withPermit null
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val bmp = decode(bytes) ?: return@withPermit null
                    try {
                        dir.mkdirs()
                        file.writeBytes(bytes)
                    } catch (_: Exception) {
                    }
                    bmp
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Keeps the saved tiles under about 70 MB by removing the oldest first. */
    fun trim(ctx: Context) {
        val files = File(ctx.cacheDir, "maptiles").listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total < 100L * 1024 * 1024) return
        for (f in files.sortedBy { it.lastModified() }) {
            if (total < 70L * 1024 * 1024) break
            total -= f.length()
            f.delete()
        }
    }
}

private fun layersFor(style: MapStyle): List<String> = when (style) {
    MapStyle.SATELLITE -> listOf("sat")
    MapStyle.HYBRID -> listOf("sat", "road", "lab")
    MapStyle.SIMPLE -> emptyList()
}

// ---------------------------------------------------------------------------------------------
// Web Mercator helpers: a point on Earth becomes x, y in 0..1
// ---------------------------------------------------------------------------------------------

private fun mercX(lon: Double): Double = (lon + 180.0) / 360.0

private fun mercY(lat: Double): Double {
    val s = sin(Math.toRadians(lat.coerceIn(-85.05, 85.05)))
    return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI)
}

private const val MIN_ZOOM = 3.0
private const val MAX_ZOOM = 19.5

/**
 * The map on the run details screen. Satellite photos come from Esri's free world imagery; when the app was
 * built with a Google Maps key (and the phone has Google Play services) the real Google map is used instead.
 * Two fingers zoom, one finger moves, a double tap zooms in, and the path draws itself on open.
 */
@Composable
fun RunMapView(points: List<RunPoint>, modifier: Modifier = Modifier, bottomPad: Dp = 250.dp) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var style by remember { mutableStateOf(MapPrefs.load(ctx)) }
    val actions = remember { MapActions() }
    val google = remember { googleMapsReady(ctx) }
    var offline by remember { mutableStateOf(false) }

    Box(modifier) {
        if (google && style != MapStyle.SIMPLE) {
            GoogleEngine(points, style == MapStyle.HYBRID, bottomPad, actions, Modifier.fillMaxSize())
        } else {
            TileEngine(points, style, bottomPad, actions, { offline = it }, Modifier.fillMaxSize())
        }

        // Style switch (top right)
        Row(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 12.dp)
                .shadow(6.dp, RoundedCornerShape(50))
                .background(scheme.surfaceContainerHigh.copy(alpha = 0.94f), RoundedCornerShape(50))
                .padding(4.dp),
        ) {
            MapStyle.values().forEach { s ->
                val on = s == style
                val bg by animateColorAsState(if (on) scheme.primary else Color.Transparent, tween(220), label = "mapstyle")
                val fg by animateColorAsState(if (on) scheme.onPrimary else scheme.onSurface, tween(220), label = "mapstylefg")
                Text(
                    s.label,
                    color = fg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .bounceClick {
                            style = s
                            MapPrefs.save(ctx, s)
                        }
                        .background(bg, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }

        // Where the pictures come from (required by the provider)
        if (style != MapStyle.SIMPLE) {
            Text(
                if (google) "Google Maps" else "Imagery © Esri, Maxar, Earthstar Geographics",
                color = Color.White,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 14.dp, start = 12.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        if (offline && style != MapStyle.SIMPLE && !google) {
            Text(
                "No internet: satellite photos need a connection. Try the Simple map.",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 58.dp, start = 24.dp, end = 24.dp)
                    .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }

        // Zoom buttons (right side, above the stats card)
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = bottomPad + 10.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        ) {
            MapButton(Icons.Rounded.Add, "Zoom in") { actions.zoomIn() }
            MapButton(Icons.Rounded.Remove, "Zoom out") { actions.zoomOut() }
            MapButton(Icons.Rounded.CenterFocusStrong, "Show the whole path") { actions.fit() }
        }
    }
}

@Composable
private fun MapButton(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(42.dp)
            .shadow(6.dp, CircleShape)
            .bounceClick(onClick)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.96f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = scheme.onSurface, modifier = Modifier.size(22.dp)) }
}

// ---------------------------------------------------------------------------------------------
// Our own tile map (Esri photos, or the plain drawing)
// ---------------------------------------------------------------------------------------------

@Composable
private fun TileEngine(
    points: List<RunPoint>,
    style: MapStyle,
    bottomPad: Dp,
    actions: MapActions,
    onOffline: (Boolean) -> Unit,
    modifier: Modifier,
) {
    val ctx = LocalContext.current
    val dark = LocalIsDark.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val tileBase = 256.0 * density * 0.75

    var vw by remember { mutableIntStateOf(0) }
    var vh by remember { mutableIntStateOf(0) }
    var cx by remember { mutableDoubleStateOf(0.5) }
    var cy by remember { mutableDoubleStateOf(0.5) }
    var zoom by remember { mutableDoubleStateOf(10.0) }
    var version by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    var okTiles by remember { mutableIntStateOf(0) }
    var badTiles by remember { mutableIntStateOf(0) }
    val holder = remember { object { var cam: Job? = null; var fling: Job? = null; var fading = false } }

    val xs = remember(points) { DoubleArray(points.size) { mercX(points[it].lon) } }
    val ys = remember(points) { DoubleArray(points.size) { mercY(points[it].lat) } }

    val routeFrac = remember { Animatable(0f) }
    val drop = remember { Animatable(1f) }
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1700, easing = LinearEasing), RepeatMode.Restart), label = "pulseValue",
    )

    // The camera that shows the whole path above the stats card.
    fun fitTarget(): DoubleArray? {
        if (xs.size < 2 || vw == 0 || vh == 0) return null
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val spanX = max(maxX - minX, 1e-7)
        val spanY = max(maxY - minY, 1e-7)
        val padH = 40.0 * density
        val padTop = 70.0 * density
        val bottomPx = min(bottomPad.value * density.toDouble() + 16.0 * density, vh * 0.6)
        val availW = max(vw - 2 * padH, 100.0)
        val availH = max(vh - padTop - bottomPx, 100.0)
        val z = min(log2(availW / (spanX * tileBase)), log2(availH / (spanY * tileBase))).coerceIn(MIN_ZOOM, 18.5)
        val ws = tileBase * 2.0.pow(z)
        val centreY = padTop + availH / 2
        return doubleArrayOf((minX + maxX) / 2, (minY + maxY) / 2 - (centreY - vh / 2.0) / ws, z)
    }

    suspend fun flyTo(tx: Double, ty: Double, tz: Double, ms: Int) {
        val sx = cx; val sy = cy; val sz = zoom
        Animatable(0f).animateTo(1f, tween(ms, easing = FastOutSlowInEasing)) {
            cx = sx + (tx - sx) * value
            cy = sy + (ty - sy) * value
            zoom = sz + (tz - sz) * value
        }
    }

    fun fly(tx: Double, ty: Double, tz: Double, ms: Int) {
        holder.fling?.cancel()
        holder.cam?.cancel()
        holder.cam = scope.launch { flyTo(tx, ty, tz.coerceIn(MIN_ZOOM, MAX_ZOOM), ms) }
    }

    SideEffectActions(actions) {
        actions.zoomIn = { fly(cx, cy, (zoom + 1.0), 320) }
        actions.zoomOut = { fly(cx, cy, (zoom - 1.0), 320) }
        actions.fit = { fitTarget()?.let { fly(it[0], it[1], it[2], 900) } }
    }

    // Pinch / drag / fling. cen is the point the fingers are around; the map point under it stays under it.
    fun gesture(cen: Offset, pan: Offset, zc: Float) {
        val wsOld = tileBase * 2.0.pow(zoom)
        val wx = cx + (cen.x - vw / 2.0) / wsOld
        val wy = cy + (cen.y - vh / 2.0) / wsOld
        val nz = (zoom + log2(zc.toDouble())).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val wsNew = tileBase * 2.0.pow(nz)
        zoom = nz
        cx = (wx - (cen.x + pan.x - vw / 2.0) / wsNew).coerceIn(0.0, 1.0)
        cy = (wy - (cen.y + pan.y - vh / 2.0) / wsNew).coerceIn(0.0, 1.0)
    }

    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { TileCache.trim(ctx) } }

    // First open: fly in from far away, then the path draws itself, then the flag drops.
    LaunchedEffect(vw > 0 && vh > 0, points) {
        val f = fitTarget() ?: return@LaunchedEffect
        routeFrac.snapTo(0f)
        drop.snapTo(1f)
        cx = f[0]; cy = f[1]; zoom = (f[2] - 2.4).coerceAtLeast(MIN_ZOOM)
        flyTo(f[0], f[1], f[2], 1500)
        delay(150)
        routeFrac.animateTo(1f, tween(2400, easing = LinearOutSlowInEasing))
        drop.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }

    // Keeps redrawing for a moment after a tile arrives so it fades in.
    LaunchedEffect(version) {
        val end = SystemClock.uptimeMillis() + 320
        while (SystemClock.uptimeMillis() < end) {
            androidx.compose.runtime.withFrameNanos { }
            tick++
        }
    }
    LaunchedEffect(okTiles, badTiles) { onOffline(okTiles == 0 && badTiles >= 3) }

    fun request(layer: String, z: Int, x: Int, y: Int) {
        val key = "$layer/$z/$x/$y"
        if (TileCache.get(key) != null || !TileCache.begin(key)) return
        scope.launch(Dispatchers.IO) {
            val bmp = TileCache.fetch(ctx, layer, z, x, y)
            if (bmp != null) {
                TileCache.put(key, bmp)
                TileCache.end(key, true)
                okTiles++
            } else {
                TileCache.end(key, false)
                badTiles++
            }
            version++
        }
    }

    val bgColor = if (style == MapStyle.SIMPLE) (if (dark) Color(0xFF1E2227) else Color(0xFFEAEEE9)) else Color(0xFF14181B)

    Canvas(
        modifier
            .onSizeChanged { vw = it.width; vh = it.height }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { p ->
                    // Zoom in around the tapped point.
                    val ws = tileBase * 2.0.pow(zoom)
                    val tz = (zoom + 1.0).coerceAtMost(MAX_ZOOM)
                    val wsT = tileBase * 2.0.pow(tz)
                    val wx = cx + (p.x - vw / 2.0) / ws
                    val wy = cy + (p.y - vh / 2.0) / ws
                    fly(wx - (p.x - vw / 2.0) / wsT, wy - (p.y - vh / 2.0) / wsT, tz, 380)
                })
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    holder.cam?.cancel()
                    holder.fling?.cancel()
                    val tracker = VelocityTracker()
                    var moved = false
                    do {
                        val ev = awaitPointerEvent()
                        val zc = ev.calculateZoom()
                        val pan = ev.calculatePan()
                        val cen = ev.calculateCentroid(useCurrent = true)
                        if ((zc != 1f || pan != Offset.Zero) && cen != Offset.Unspecified) {
                            gesture(cen, pan, zc)
                            moved = true
                            ev.changes.forEach { if (it.positionChanged()) it.consume() }
                            tracker.addPosition(ev.changes[0].uptimeMillis, cen)
                        }
                    } while (ev.changes.any { it.pressed })
                    if (moved) {
                        val v = tracker.calculateVelocity()
                        val speed = hypot(v.x, v.y)
                        if (speed > 350f) {
                            val dx = v.x / speed
                            val dy = v.y / speed
                            holder.fling = scope.launch {
                                var last = 0f
                                animateDecay(0f, speed, FloatExponentialDecaySpec(frictionMultiplier = 1.6f)) { value, _ ->
                                    val d = value - last
                                    last = value
                                    gesture(Offset(vw / 2f, vh / 2f), Offset(dx * d, dy * d), 1f)
                                }
                            }
                        }
                    }
                }
            },
    ) {
        @Suppress("UNUSED_VARIABLE") val redraw = version + tick
        val w = size.width
        val h = size.height
        drawRect(bgColor)
        val ws = tileBase * 2.0.pow(zoom)
        fun sx(nx: Double): Float = ((nx - cx) * ws + w / 2.0).toFloat()
        fun sy(ny: Double): Float = ((ny - cy) * ws + h / 2.0).toFloat()

        if (style == MapStyle.SIMPLE) {
            // Streets that move with the map, so zooming and dragging feel real even without photos.
            val k = log2(ws / (110.0 * density)).roundToInt().coerceIn(1, 22)
            val cells = 2.0.pow(k)
            val street = if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.9f)
            val x0 = kotlin.math.floor((cx - w / 2.0 / ws) * cells).toInt()
            val x1 = kotlin.math.ceil((cx + w / 2.0 / ws) * cells).toInt()
            val y0 = kotlin.math.floor((cy - h / 2.0 / ws) * cells).toInt()
            val y1 = kotlin.math.ceil((cy + h / 2.0 / ws) * cells).toInt()
            for (i in x0..x1) {
                val skew = ((i * 7) % 5 - 2) * 6f * density
                val px = sx(i / cells)
                drawLine(street, Offset(px - skew, 0f), Offset(px + skew, h), if (i % 3 == 0) 9f * density else 5f * density)
            }
            for (j in y0..y1) {
                val skew = ((j * 5) % 5 - 2) * 5f * density
                val py = sy(j / cells)
                drawLine(street, Offset(0f, py - skew), Offset(w, py + skew), if (j % 4 == 0) 8f * density else 4f * density)
            }
        } else {
            val tz = zoom.roundToInt().coerceIn(2, 19)
            val n = 1 shl tz
            val tilePx = ws / n
            val left = (cx - w / 2.0 / ws) * n
            val right = (cx + w / 2.0 / ws) * n
            val top = (cy - h / 2.0 / ws) * n
            val bottom = (cy + h / 2.0 / ws) * n
            val tx0 = kotlin.math.floor(left).toInt().coerceAtLeast(0)
            val tx1 = kotlin.math.floor(right).toInt().coerceAtMost(n - 1)
            val ty0 = kotlin.math.floor(top).toInt().coerceAtLeast(0)
            val ty1 = kotlin.math.floor(bottom).toInt().coerceAtMost(n - 1)
            var fading = false
            for (layer in layersFor(style)) {
                for (ty in ty0..ty1) for (tx in tx0..tx1) {
                    val dx0 = sx(tx.toDouble() / n).roundToInt()
                    val dy0 = sy(ty.toDouble() / n).roundToInt()
                    val dx1 = sx((tx + 1).toDouble() / n).roundToInt()
                    val dy1 = sy((ty + 1).toDouble() / n).roundToInt()
                    val dst = IntOffset(dx0, dy0)
                    val dsz = IntSize(max(dx1 - dx0, 1), max(dy1 - dy0, 1))
                    val key = "$layer/$tz/$tx/$ty"
                    val bmp = TileCache.get(key)
                    val age = if (bmp != null) TileCache.age(key) else 0L
                    val a = if (bmp == null) 0f else (age / 280f).coerceIn(0f, 1f)
                    if (bmp == null) request(layer, tz, tx, ty)
                    if (a < 1f) {
                        // While the sharp tile is on its way, show the blurry parent tile so there are no holes.
                        for (d in 1..4) {
                            val pz = tz - d
                            if (pz < 0) break
                            val parent = TileCache.get("$layer/$pz/${tx shr d}/${ty shr d}") ?: continue
                            val cell = parent.width shr d
                            if (cell < 8) break
                            val m = (1 shl d) - 1
                            drawImage(
                                parent,
                                srcOffset = IntOffset((tx and m) * cell, (ty and m) * cell),
                                srcSize = IntSize(cell, cell),
                                dstOffset = dst,
                                dstSize = dsz,
                            )
                            break
                        }
                    }
                    if (bmp != null) {
                        drawImage(bmp, dstOffset = dst, dstSize = dsz, alpha = a)
                        if (a < 1f) fading = true
                    }
                }
            }
            holder.fading = fading
            if (tilePx < 1.0) return@Canvas
        }

        // The path, drawn progressively.
        val total = xs.size
        if (total >= 2) {
            val frac = routeFrac.value
            val count = (total * frac).toInt().coerceIn(1, total)
            val path = Path()
            for (i in 0 until count) {
                val px = sx(xs[i]); val py = sy(ys[i])
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            val casing = if (style == MapStyle.SIMPLE) Color.White else Color.Black.copy(alpha = 0.55f)
            drawPath(path, casing, style = Stroke(11f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, VitalityOrange, style = Stroke(6f * density, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val head = Offset(sx(xs[count - 1]), sy(ys[count - 1]))
            if (frac < 1f) {
                drawCircle(Color.White.copy(alpha = 0.35f), 15f * density, head)
                drawCircle(Color.White, 6f * density, head)
            }

            // Start: green dot with a soft pulse.
            val s = Offset(sx(xs[0]), sy(ys[0]))
            drawCircle(VitalityGreen.copy(alpha = 0.35f * (1f - pulse)), (10f + 22f * pulse) * density, s)
            drawCircle(Color.White, 12f * density, s)
            drawCircle(VitalityGreen, 8.5f * density, s)
            drawCircle(Color.White, 3.5f * density, s)

            // End: a flag that drops in with a bounce when the path is finished.
            if (frac >= 1f) {
                val e = Offset(sx(xs[total - 1]), sy(ys[total - 1]))
                val lift = drop.value * 70f * density
                drawCircle(Color.Black.copy(alpha = 0.25f * (1f - drop.value)), 7f * density, e)
                val pole = Offset(e.x, e.y - lift)
                drawLine(Color(0xFF2B2B2B), pole, Offset(pole.x, pole.y - 30f * density), 3f * density, StrokeCap.Round)
                val flag = Path().apply {
                    moveTo(pole.x, pole.y - 30f * density)
                    lineTo(pole.x + 22f * density, pole.y - 23f * density)
                    lineTo(pole.x, pole.y - 16f * density)
                    close()
                }
                drawPath(flag, VitalityRed)
                drawCircle(Color.White, 6f * density, Offset(e.x, e.y - lift))
                drawCircle(VitalityRed, 4f * density, Offset(e.x, e.y - lift))
            }
        }
    }
}

/** Runs [block] once per composition so the zoom buttons always call the newest camera code. */
@Composable
private fun SideEffectActions(actions: MapActions, block: () -> Unit) {
    androidx.compose.runtime.SideEffect { block() }
}

// ---------------------------------------------------------------------------------------------
// Real Google map (only when a key was built in)
// ---------------------------------------------------------------------------------------------

@Composable
private fun GoogleEngine(points: List<RunPoint>, hybrid: Boolean, bottomPad: Dp, actions: MapActions, modifier: Modifier) {
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val camera = rememberCameraPositionState()
    val latLngs = remember(points) { points.map { LatLng(it.lat, it.lon) } }
    var loaded by remember { mutableStateOf(false) }
    val frac = remember { Animatable(0f) }

    fun fitUpdate() = CameraUpdateFactory.newLatLngBounds(
        LatLngBounds.Builder().also { b -> latLngs.forEach { b.include(it) } }.build(),
        (48 * density).toInt(),
    )

    androidx.compose.runtime.SideEffect {
        actions.zoomIn = { scope.launch { camera.animate(CameraUpdateFactory.zoomIn(), 300) } }
        actions.zoomOut = { scope.launch { camera.animate(CameraUpdateFactory.zoomOut(), 300) } }
        actions.fit = { if (latLngs.size >= 2) scope.launch { camera.animate(fitUpdate(), 900) } }
    }

    LaunchedEffect(loaded) {
        if (!loaded || latLngs.size < 2) return@LaunchedEffect
        val mid = latLngs[latLngs.size / 2]
        camera.move(CameraUpdateFactory.newLatLngZoom(mid, 8f))
        camera.animate(fitUpdate(), 1600)
        frac.snapTo(0f)
        frac.animateTo(1f, tween(2400, easing = LinearOutSlowInEasing))
    }

    GoogleMap(
        modifier = modifier,
        cameraPositionState = camera,
        properties = MapProperties(mapType = if (hybrid) MapType.HYBRID else MapType.SATELLITE),
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            zoomGesturesEnabled = true,
            scrollGesturesEnabled = true,
            rotationGesturesEnabled = false,
            tiltGesturesEnabled = false,
            compassEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
        ),
        contentPadding = PaddingValues(top = 56.dp, bottom = bottomPad + 8.dp),
        onMapLoaded = { loaded = true },
    ) {
        if (latLngs.size >= 2) {
            val n = (latLngs.size * frac.value).toInt()
            if (n >= 2) Polyline(points = latLngs.subList(0, n), color = VitalityOrange, width = 14f)
            Marker(
                state = rememberMarkerState(position = latLngs.first()),
                title = "Start",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
            )
            if (frac.value >= 1f) {
                Marker(
                    state = rememberMarkerState(position = latLngs.last()),
                    title = "Finish",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
                )
            }
        }
    }
}
