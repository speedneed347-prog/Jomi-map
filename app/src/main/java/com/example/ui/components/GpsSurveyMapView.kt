package com.example.ui.components

import android.location.Location
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.GpsSurveyCalculator
import com.example.model.AppLanguage
import com.example.model.GpsSurveyPoint
import com.example.model.LanguageManager
import java.util.Locale
import kotlin.math.*

@Composable
fun GpsSurveyMapView(
    points: List<GpsSurveyPoint>,
    currentLocation: Location?,
    isSatelliteMode: Boolean,
    onToggleMapMode: () -> Unit,
    lang: AppLanguage,
    modifier: Modifier = Modifier,
    isCompleted: Boolean = false,
    onPointClicked: ((GpsSurveyPoint) -> Unit)? = null
) {
    var scaleMultiplier by remember { mutableStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Auto-fit whenever points change
    LaunchedEffect(points.size, isCompleted) {
        scaleMultiplier = 1.0f
        panOffset = Offset.Zero
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSatelliteMode) Color(0xFF1E2621) else Color(0xFFF4F7F2))
            .border(
                1.5.dp,
                if (isSatelliteMode) Color(0xFF334B35) else Color(0xFFC8D6C5),
                RoundedCornerShape(16.dp)
            )
            .testTag("gps_survey_map_view")
    ) {
        // Transform gestures: Pan and pinch-to-zoom
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points.size, isSatelliteMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scaleMultiplier = (scaleMultiplier * zoom).coerceIn(0.4f, 8.0f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-400f * scaleMultiplier, 400f * scaleMultiplier),
                            y = (panOffset.y + pan.y).coerceIn(-400f * scaleMultiplier, 400f * scaleMultiplier)
                        )
                    }
                }
        ) {
            drawGpsMapScene(
                points = points,
                currentLocation = currentLocation,
                isSatelliteMode = isSatelliteMode,
                scaleMultiplier = scaleMultiplier,
                panOffset = panOffset,
                isCompleted = isCompleted,
                lang = lang
            )
        }

        // Top-left: Map Mode Toggle Button (Satellite vs Cadastral)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (isSatelliteMode) Color(0xDD233027) else Color(0xEEFFFFFF),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isSatelliteMode) Color(0xFF4A6B4E) else Color(0xFFB0C4AE)
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .clickable { onToggleMapMode() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSatelliteMode) Icons.Default.SatelliteAlt else Icons.Default.Map,
                    contentDescription = null,
                    tint = if (isSatelliteMode) Color(0xFF81C784) else Color(0xFF2E7D32),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSatelliteMode) {
                        if (lang == AppLanguage.BENGALI) "স্যাটেলাইট ভিউ" else "Satellite View"
                    } else {
                        if (lang == AppLanguage.BENGALI) "ক্যাডাস্ট্রাল ম্যাপ" else "Normal Map"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSatelliteMode) Color.White else Color(0xFF1B5E20)
                )
            }
        }

        // Top-right: Compass Rose (North Arrow)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSatelliteMode) Color(0xDD1B241D) else Color(0xEEFFFFFF),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF81C784)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFD32F2F),
                    modifier = Modifier.size(16.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (lang == AppLanguage.BENGALI) "উ" else "N",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (lang == AppLanguage.BENGALI) "উত্তর দিক ↑" else "North ↑",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSatelliteMode) Color.White else Color(0xFF1B5E20)
                )
            }
        }

        // Bottom-right: Zoom controls, Recenter, and Fit buttons
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Zoom In (+)
            SmallFloatingActionButton(
                onClick = { scaleMultiplier = (scaleMultiplier * 1.35f).coerceAtMost(8.0f) },
                containerColor = if (isSatelliteMode) Color(0xFF2C3E2E) else MaterialTheme.colorScheme.surface,
                contentColor = if (isSatelliteMode) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
            }

            // Zoom Out (-)
            SmallFloatingActionButton(
                onClick = { scaleMultiplier = (scaleMultiplier / 1.35f).coerceAtLeast(0.4f) },
                containerColor = if (isSatelliteMode) Color(0xFF2C3E2E) else MaterialTheme.colorScheme.surface,
                contentColor = if (isSatelliteMode) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp))
            }

            // Recenter / Fit (🎯)
            SmallFloatingActionButton(
                onClick = {
                    scaleMultiplier = 1.0f
                    panOffset = Offset.Zero
                },
                containerColor = Color(0xFF2E7D32),
                contentColor = Color.White,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Fit to Screen", modifier = Modifier.size(18.dp))
            }
        }

        // Bottom-left: Corner points counter badge
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isSatelliteMode) Color(0xCC1A231C) else Color(0xDDFFFFFF),
            border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF81C784)),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            val countStr = if (lang == AppLanguage.BENGALI)
                "${LanguageManager.toBengaliDigits(points.size.toString())} টি কোণ"
            else
                "${points.size} Corners"
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.PinDrop,
                    contentDescription = null,
                    tint = Color(0xFF2E7D32),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = countStr,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isSatelliteMode) Color.White else Color(0xFF1B5E20)
                )
            }
        }
    }
}

private fun DrawScope.drawGpsMapScene(
    points: List<GpsSurveyPoint>,
    currentLocation: Location?,
    isSatelliteMode: Boolean,
    scaleMultiplier: Float,
    panOffset: Offset,
    isCompleted: Boolean,
    lang: AppLanguage
) {
    val canvasWidth = size.width
    val canvasHeight = size.height

    // 1. Draw Map Background Texture / Cadastral Grid
    if (isSatelliteMode) {
        // Satellite dark aerial grid
        val gridColor = Color(0x1881C784)
        val step = 32.dp.toPx()
        var gx = 0f
        while (gx < canvasWidth) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, canvasHeight), 1f)
            gx += step
        }
        var gy = 0f
        while (gy < canvasHeight) {
            drawLine(gridColor, Offset(0f, gy), Offset(canvasWidth, gy), 1f)
            gy += step
        }
    } else {
        // Cadastral parchment grid
        val gridColor = Color(0x14000000)
        val step = 36.dp.toPx()
        var gx = 0f
        while (gx < canvasWidth) {
            drawLine(gridColor, Offset(gx, 0f), Offset(gx, canvasHeight), 1f)
            gx += step
        }
        var gy = 0f
        while (gy < canvasHeight) {
            drawLine(gridColor, Offset(0f, gy), Offset(canvasWidth, gy), 1f)
            gy += step
        }
    }

    // Collect all lat/lon points including current location to establish bounding box
    val allLats = points.map { it.latitude }.toMutableList()
    val allLons = points.map { it.longitude }.toMutableList()

    if (currentLocation != null) {
        allLats.add(currentLocation.latitude)
        allLons.add(currentLocation.longitude)
    }

    if (allLats.isEmpty()) {
        // Empty state: draw a center surveyor radar pulse
        drawCircle(
            color = if (isSatelliteMode) Color(0x3081C784) else Color(0x302E7D32),
            radius = 48.dp.toPx(),
            center = Offset(canvasWidth / 2f, canvasHeight / 2f)
        )
        return
    }

    val minLat = allLats.minOrNull() ?: 0.0
    val maxLat = allLats.maxOrNull() ?: 0.0
    val minLon = allLons.minOrNull() ?: 0.0
    val maxLon = allLons.maxOrNull() ?: 0.0

    val centerLat = (minLat + maxLat) / 2.0
    val centerLon = (minLon + maxLon) / 2.0

    // Metric scaling: 1 deg lat ~ 111,320m, 1 deg lon ~ 111,320 * cos(lat)
    val metersPerLat = 111320.0
    val metersPerLon = 111320.0 * cos(Math.toRadians(centerLat))

    val rangeLatMeters = max(15.0, (maxLat - minLat) * metersPerLat)
    val rangeLonMeters = max(15.0, (maxLon - minLon) * metersPerLon)

    // Base scale in pixels per meter
    val safeWidth = canvasWidth - 110f
    val safeHeight = canvasHeight - 110f
    val baseScale = min(safeWidth / rangeLonMeters, safeHeight / rangeLatMeters).toFloat()
    val finalScale = baseScale * scaleMultiplier

    val cx = canvasWidth / 2f + panOffset.x
    val cy = canvasHeight / 2f + panOffset.y

    fun toScreen(lat: Double, lon: Double): Offset {
        val dxMeters = (lon - centerLon) * metersPerLon
        val dyMeters = (lat - centerLat) * metersPerLat // +Lat is North (UP)
        val sx = cx + (dxMeters * finalScale).toFloat()
        val sy = cy - (dyMeters * finalScale).toFloat() // Invert Y for screen
        return Offset(sx, sy)
    }

    val screenPoints = points.map { toScreen(it.latitude, it.longitude) }

    // 2. Closed Polygon Fill (if completed or >= 3 points)
    if (points.size >= 3) {
        val polyPath = Path().apply {
            moveTo(screenPoints[0].x, screenPoints[0].y)
            for (i in 1 until screenPoints.size) {
                lineTo(screenPoints[i].x, screenPoints[i].y)
            }
            if (isCompleted) close()
        }

        // Cadastral translucent green area fill
        drawPath(
            path = polyPath,
            color = if (isSatelliteMode) Color(0x3581C784) else Color(0x352E7D32)
        )

        // Bold boundary line
        drawPath(
            path = polyPath,
            color = if (isSatelliteMode) Color(0xFF81C784) else Color(0xFF1B5E20),
            style = Stroke(width = 3.5f)
        )
    }

    // 3. Draw lines between points with length tags
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val edgeTextPaint = android.graphics.Paint().apply {
        color = if (isSatelliteMode) android.graphics.Color.WHITE else android.graphics.Color.rgb(33, 33, 33)
        textSize = 24f
        isAntiAlias = true
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
    }

    val edgeBgPaint = android.graphics.Paint().apply {
        color = if (isSatelliteMode) android.graphics.Color.argb(220, 27, 36, 29) else android.graphics.Color.argb(235, 255, 255, 255)
        style = android.graphics.Paint.Style.FILL
        isAntiAlias = true
    }

    val edgeBorderPaint = android.graphics.Paint().apply {
        color = if (isSatelliteMode) android.graphics.Color.rgb(129, 199, 132) else android.graphics.Color.rgb(46, 125, 50)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.5f
        isAntiAlias = true
    }

    val vertexTextPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 20f
        isAntiAlias = true
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
    }

    val numSegments = if (isCompleted && points.size >= 3) points.size else points.size - 1
    for (i in 0 until max(0, numSegments)) {
        val p1 = screenPoints[i]
        val p2 = screenPoints[(i + 1) % screenPoints.size]

        // Boundary stroke
        drawLine(
            color = if (isSatelliteMode) Color(0xFF81C784) else Color(0xFF1B5E20),
            start = p1,
            end = p2,
            strokeWidth = 3.5f
        )

        // Midpoint length pill
        val pt1 = points[i]
        val pt2 = points[(i + 1) % points.size]
        val distM = GpsSurveyCalculator.distanceMeters(pt1.latitude, pt1.longitude, pt2.latitude, pt2.longitude)
        val distFt = distM * 3.280839895

        val midX = (p1.x + p2.x) / 2f
        val midY = (p1.y + p2.y) / 2f

        val labelStr = if (lang == AppLanguage.BENGALI)
            "${LanguageManager.formatNumber(distFt, 1, lang)} ফু (${LanguageManager.formatNumber(distM, 1, lang)} মি)"
        else
            "${String.format(Locale.US, "%.1fft", distFt)} (${String.format(Locale.US, "%.1fm", distM)})"

        val textWidth = edgeTextPaint.measureText(labelStr)
        val rect = android.graphics.RectF(
            midX - textWidth / 2f - 6f,
            midY - 18f,
            midX + textWidth / 2f + 6f,
            midY + 8f
        )
        nativeCanvas.drawRoundRect(rect, 6f, 6f, edgeBgPaint)
        nativeCanvas.drawRoundRect(rect, 6f, 6f, edgeBorderPaint)
        nativeCanvas.drawText(labelStr, midX, midY + 1f, edgeTextPaint)
    }

    // 4. Live walking dashed trail from last point to current GPS location
    if (!isCompleted && points.isNotEmpty() && currentLocation != null) {
        val lastScreenPt = screenPoints.last()
        val currScreenPt = toScreen(currentLocation.latitude, currentLocation.longitude)

        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
        drawLine(
            color = Color(0xFFFF9800), // Amber walking trace
            start = lastScreenPt,
            end = currScreenPt,
            strokeWidth = 2.5f,
            pathEffect = dashEffect
        )

        // Live distance from last point
        val lastGps = points.last()
        val liveDistM = GpsSurveyCalculator.distanceMeters(lastGps.latitude, lastGps.longitude, currentLocation.latitude, currentLocation.longitude)
        val liveDistFt = liveDistM * 3.280839895

        val midX = (lastScreenPt.x + currScreenPt.x) / 2f
        val midY = (lastScreenPt.y + currScreenPt.y) / 2f

        val liveLabel = if (lang == AppLanguage.BENGALI)
            "দূরত্ব: ${LanguageManager.formatNumber(liveDistFt, 1, lang)} ফুট"
        else
            "Walk: ${String.format(Locale.US, "%.1fft", liveDistFt)}"

        val tw = edgeTextPaint.measureText(liveLabel)
        val r = android.graphics.RectF(midX - tw / 2f - 6f, midY - 18f, midX + tw / 2f + 6f, midY + 8f)
        nativeCanvas.drawRoundRect(r, 6f, 6f, edgeBgPaint)
        nativeCanvas.drawRoundRect(r, 6f, 6f, edgeBorderPaint)
        nativeCanvas.drawText(liveLabel, midX, midY + 1f, edgeTextPaint)
    }

    // 5. Draw Corner Pins (P1, P2...)
    screenPoints.forEachIndexed { idx, pt ->
        // Ring
        drawCircle(
            color = Color.White,
            radius = 14f,
            center = pt
        )
        // Red for P1 (Starting boundary corner), Teal for subsequent corners
        drawCircle(
            color = if (idx == 0) Color(0xFFD32F2F) else Color(0xFF00796B),
            radius = 11.5f,
            center = pt
        )

        val pNumStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((idx + 1).toString()) else "${idx + 1}"
        nativeCanvas.drawText(pNumStr, pt.x, pt.y + 6.5f, vertexTextPaint)
    }

    // 6. Draw Current Real-Time GPS User Pin
    if (currentLocation != null) {
        val userPt = toScreen(currentLocation.latitude, currentLocation.longitude)

        // Accuracy radius halo
        val accuracyPx = (currentLocation.accuracy * finalScale).coerceIn(12f, 90f)
        drawCircle(
            color = Color(0x302196F3),
            radius = accuracyPx,
            center = userPt
        )
        drawCircle(
            color = Color(0x802196F3),
            radius = accuracyPx,
            center = userPt,
            style = Stroke(width = 1.5f)
        )

        // Blue position dot with white ring
        drawCircle(
            color = Color.White,
            radius = 11f,
            center = userPt
        )
        drawCircle(
            color = Color(0xFF1976D2), // Blue surveyor pin
            radius = 8.5f,
            center = userPt
        )
    }
}
