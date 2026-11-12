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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.calculator.GpsSurveyCalculator
import com.example.model.AppLanguage
import com.example.model.GpsSurveyPoint
import com.example.model.LanguageManager
import com.example.util.SatelliteSource
import com.example.util.SatelliteTileHelper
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
    var scaleMultiplier by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var satelliteSource by remember { mutableStateOf(SatelliteSource.GOOGLE_HYBRID) }
    var polygonOpacity by remember { mutableFloatStateOf(0.40f) }

    // Auto-fit whenever points change
    LaunchedEffect(points.size, isCompleted) {
        scaleMultiplier = 1.0f
        panOffset = Offset.Zero
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(350.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSatelliteMode) Color(0xFF0F1511) else Color(0xFFF4F7F2))
            .border(
                1.5.dp,
                if (isSatelliteMode) Color(0xFF2E7D32) else Color(0xFFC8D6C5),
                RoundedCornerShape(16.dp)
            )
            .testTag("gps_survey_map_view")
    ) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }

        // 1. Establish Map Center & Base Zoom Level
        val allLats = points.map { it.latitude }.toMutableList()
        val allLons = points.map { it.longitude }.toMutableList()
        if (currentLocation != null) {
            allLats.add(currentLocation.latitude)
            allLons.add(currentLocation.longitude)
        }

        // Default to Kolkata / WB center if no GPS readings yet
        val centerLat = if (allLats.isNotEmpty()) allLats.average() else 22.5726
        val centerLon = if (allLons.isNotEmpty()) allLons.average() else 88.3639

        val minLat = allLats.minOrNull() ?: centerLat
        val maxLat = allLats.maxOrNull() ?: centerLat
        val minLon = allLons.minOrNull() ?: centerLon
        val maxLon = allLons.maxOrNull() ?: centerLon

        val baseZoom = remember(points.size, minLat, maxLat, minLon, maxLon, widthPx, heightPx) {
            SatelliteTileHelper.computeOptimalZoom(minLat, maxLat, minLon, maxLon, widthPx, heightPx)
        }

        // 2. Real Live Satellite Aerial Imagery Tiles Layer
        if (isSatelliteMode) {
            val visibleTiles = remember(
                centerLat, centerLon, baseZoom, scaleMultiplier,
                panOffset, widthPx, heightPx, satelliteSource
            ) {
                SatelliteTileHelper.getVisibleTiles(
                    centerLat = centerLat,
                    centerLon = centerLon,
                    baseZoom = baseZoom,
                    scaleMultiplier = scaleMultiplier,
                    panX = panOffset.x,
                    panY = panOffset.y,
                    viewWidthPx = widthPx,
                    viewHeightPx = heightPx,
                    source = satelliteSource
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds()
            ) {
                visibleTiles.forEach { tile ->
                    key("${tile.zoom}_${tile.tileX}_${tile.tileY}_${satelliteSource.name}") {
                        AsyncImage(
                            model = tile.url,
                            contentDescription = "Satellite Tile ${tile.tileX},${tile.tileY}",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .offset { IntOffset(tile.screenX.roundToInt(), tile.screenY.roundToInt()) }
                                .size(with(density) { tile.sizePx.toDp() })
                        )
                    }
                }

                // Subtle vignette for surveyor clarity
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.08f))
                )
            }
        }

        // 3. Interactive Vector Surveyor Layer (Boundary, Pins, Accuracy Halo, Breadcrumbs)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points.size, isSatelliteMode) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scaleMultiplier = (scaleMultiplier * zoom).coerceIn(0.5f, 5.0f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-600f, 600f),
                            y = (panOffset.y + pan.y).coerceIn(-600f, 600f)
                        )
                    }
                }
        ) {
            drawGpsMapScene(
                points = points,
                currentLocation = currentLocation,
                isSatelliteMode = isSatelliteMode,
                centerLat = centerLat,
                centerLon = centerLon,
                baseZoom = baseZoom,
                scaleMultiplier = scaleMultiplier,
                panOffset = panOffset,
                isCompleted = isCompleted,
                polygonOpacity = polygonOpacity,
                lang = lang
            )
        }

        // 4. Top-Left Map Controls: Satellite Mode & Source Switcher
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Main Map Mode Toggle (Satellite vs Cadastral)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSatelliteMode) Color(0xDD1B2E1F) else Color(0xEEFFFFFF),
                border = androidx.compose.foundation.BorderStroke(
                    1.2.dp,
                    if (isSatelliteMode) Color(0xFF66BB6A) else Color(0xFF2E7D32)
                ),
                shadowElevation = 3.dp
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
                        tint = if (isSatelliteMode) Color(0xFF69F0AE) else Color(0xFF2E7D32),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSatelliteMode) {
                            if (lang == AppLanguage.BENGALI) "লাইভ স্যাটেলাইট ফটো" else "Live Satellite Photo"
                        } else {
                            if (lang == AppLanguage.BENGALI) "ক্যাডাস্ট্রাল ম্যাপ" else "Normal Map"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isSatelliteMode) Color.White else Color(0xFF1B5E20)
                    )
                }
            }

            // Satellite Provider Quick Toggle (Google vs ESRI) when in Satellite mode
            if (isSatelliteMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD121C14),
                    border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF4CAF50)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .clickable {
                                satelliteSource = if (satelliteSource == SatelliteSource.GOOGLE_HYBRID) {
                                    SatelliteSource.ESRI_IMAGERY
                                } else {
                                    SatelliteSource.GOOGLE_HYBRID
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (satelliteSource == SatelliteSource.GOOGLE_HYBRID) {
                                if (lang == AppLanguage.BENGALI) "Google ম্যাপস এরিয়াল" else "Google Satellite"
                            } else {
                                if (lang == AppLanguage.BENGALI) "ESRI অর্থোফটো" else "ESRI Aerial"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // 5. Top-Right: Compass Rose (North Arrow)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isSatelliteMode) Color(0xDD1A271C) else Color(0xEEFFFFFF),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF81C784)),
            shadowElevation = 3.dp,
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

        // 6. Bottom-Right Controls: Zoom Controls and Fit to Plot
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Zoom In (+)
            SmallFloatingActionButton(
                onClick = { scaleMultiplier = (scaleMultiplier * 1.30f).coerceAtMost(5.0f) },
                containerColor = if (isSatelliteMode) Color(0xFF2C3E2E) else MaterialTheme.colorScheme.surface,
                contentColor = if (isSatelliteMode) Color.White else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp))
            }

            // Zoom Out (-)
            SmallFloatingActionButton(
                onClick = { scaleMultiplier = (scaleMultiplier / 1.30f).coerceAtLeast(0.5f) },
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

        // 7. Bottom-Left: Live Satellite Status / Corners Count Badge
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isSatelliteMode) Color(0xDD112014) else Color(0xDDFFFFFF),
            border = androidx.compose.foundation.BorderStroke(0.8.dp, Color(0xFF66BB6A)),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        ) {
            val countStr = if (lang == AppLanguage.BENGALI)
                "${LanguageManager.toBengaliDigits(points.size.toString())} টি কোণ চিহ্নিত"
            else
                "${points.size} Corners Marked"
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isSatelliteMode) Color(0xFF00E676) else Color(0xFF2E7D32))
                )
                Spacer(modifier = Modifier.width(6.dp))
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
    centerLat: Double,
    centerLon: Double,
    baseZoom: Int,
    scaleMultiplier: Float,
    panOffset: Offset,
    isCompleted: Boolean,
    polygonOpacity: Float,
    lang: AppLanguage
) {
    val canvasWidth = size.width
    val canvasHeight = size.height

    // Draw background texture only when not in real satellite mode
    if (!isSatelliteMode) {
        val gridColor = Color(0x18000000)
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
    }

    val (centerX, centerY) = SatelliteTileHelper.latLonToWorld(centerLat, centerLon, baseZoom)
    val halfW = canvasWidth / 2f
    val halfH = canvasHeight / 2f

    fun toScreen(lat: Double, lon: Double): Offset {
        val (wx, wy) = SatelliteTileHelper.latLonToWorld(lat, lon, baseZoom)
        val sx = halfW + panOffset.x + ((wx - centerX) * scaleMultiplier).toFloat()
        val sy = halfH + panOffset.y + ((wy - centerY) * scaleMultiplier).toFloat()
        return Offset(sx, sy)
    }

    val screenPoints = points.map { toScreen(it.latitude, it.longitude) }

    // 1. Draw Closed Polygon Fill (Translucent Neon Emerald over Satellite Image)
    if (points.size >= 3) {
        val polyPath = Path().apply {
            moveTo(screenPoints[0].x, screenPoints[0].y)
            for (i in 1 until screenPoints.size) {
                lineTo(screenPoints[i].x, screenPoints[i].y)
            }
            if (isCompleted) close()
        }

        // Fill polygon
        drawPath(
            path = polyPath,
            color = if (isSatelliteMode) {
                Color(0xFF00E676).copy(alpha = polygonOpacity) // High-visibility translucent lime
            } else {
                Color(0xFF2E7D32).copy(alpha = 0.25f)
            }
        )

        // Glow stroke under boundary
        drawPath(
            path = polyPath,
            color = if (isSatelliteMode) Color(0xFF00E676).copy(alpha = 0.5f) else Color(0x401B5E20),
            style = Stroke(width = 8.dp.toPx())
        )

        // Sharp boundary stroke
        drawPath(
            path = polyPath,
            color = if (isSatelliteMode) Color(0xFFFFFFFF) else Color(0xFF1B5E20),
            style = Stroke(width = 3.dp.toPx())
        )
    } else if (points.size == 2) {
        // Line between first two corners
        drawLine(
            color = if (isSatelliteMode) Color.White else Color(0xFF1B5E20),
            start = screenPoints[0],
            end = screenPoints[1],
            strokeWidth = 3.dp.toPx()
        )
    }

    // 2. Segment Distance Labels (Ft & M) with High-Contrast Pill Badges
    if (points.size >= 2) {
        val totalSegments = if (isCompleted && points.size >= 3) points.size else points.size - 1
        for (i in 0 until totalSegments) {
            val p1 = points[i]
            val p2 = points[(i + 1) % points.size]
            val sp1 = screenPoints[i]
            val sp2 = screenPoints[(i + 1) % points.size]

            val distMeters = GpsSurveyCalculator.haversineDistance(p1.latitude, p1.longitude, p2.latitude, p2.longitude)
            val distFeet = distMeters * 3.280839895

            val midX = (sp1.x + sp2.x) / 2f
            val midY = (sp1.y + sp2.y) / 2f

            val labelText = "${String.format(Locale.US, "%.1f", distFeet)}ft (${String.format(Locale.US, "%.1f", distMeters)}m)"

            drawContext.canvas.nativeCanvas.apply {
                val textPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = 26f
                    typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                    isAntiAlias = true
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                val bgPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.argb(220, 20, 30, 22)
                    style = android.graphics.Paint.Style.FILL
                    isAntiAlias = true
                }
                val borderPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.rgb(105, 240, 174)
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 2f
                    isAntiAlias = true
                }

                val textW = textPaint.measureText(labelText)
                val padX = 14f
                val padY = 8f
                val rectF = android.graphics.RectF(
                    midX - textW / 2f - padX,
                    midY - 18f - padY,
                    midX + textW / 2f + padX,
                    midY + 8f + padY
                )
                drawRoundRect(rectF, 12f, 12f, bgPaint)
                drawRoundRect(rectF, 12f, 12f, borderPaint)
                drawText(labelText, midX, midY, textPaint)
            }
        }
    }

    // 3. Dynamic Walking Breadcrumb from last marked corner to user's live GPS position
    if (points.isNotEmpty() && currentLocation != null && !isCompleted) {
        val lastCorner = screenPoints.last()
        val userScreen = toScreen(currentLocation.latitude, currentLocation.longitude)

        // Animated dashed walking trace line
        drawLine(
            color = Color(0xFFFFD54F),
            start = lastCorner,
            end = userScreen,
            strokeWidth = 3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 14f), 0f)
        )
    }

    // 4. Draw Corner Pins (P1 Crimson Red, P2+ Teal/Emerald) with High-Contrast Rings
    screenPoints.forEachIndexed { index, sp ->
        val isFirst = index == 0
        val pinColor = if (isFirst) Color(0xFFD32F2F) else Color(0xFF00C853)

        // Outer white ring
        drawCircle(
            color = Color.White,
            radius = 11.dp.toPx(),
            center = sp
        )
        // Filled pin circle
        drawCircle(
            color = pinColor,
            radius = 9.dp.toPx(),
            center = sp
        )

        // Pin Number Label
        drawContext.canvas.nativeCanvas.apply {
            val label = "P${index + 1}"
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 28f
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                isAntiAlias = true
                textAlign = android.graphics.Paint.Align.LEFT
            }
            val bgPaint = android.graphics.Paint().apply {
                color = android.graphics.Color.argb(230, 10, 15, 10)
                style = android.graphics.Paint.Style.FILL
                isAntiAlias = true
            }

            val tWidth = paint.measureText(label)
            val pill = android.graphics.RectF(sp.x + 12f, sp.y - 28f, sp.x + 24f + tWidth, sp.y + 6f)
            drawRoundRect(pill, 8f, 8f, bgPaint)
            drawText(label, sp.x + 18f, sp.y - 8f, paint)
        }
    }

    // 5. Draw Live User Location Marker with Pulsating Accuracy Halo
    if (currentLocation != null) {
        val userPos = toScreen(currentLocation.latitude, currentLocation.longitude)
        val accMeters = currentLocation.accuracy.coerceAtLeast(1.0f)
        // Convert accuracy meters to screen pixels
        val (wx1, _) = SatelliteTileHelper.latLonToWorld(currentLocation.latitude, currentLocation.longitude, baseZoom)
        val (wx2, _) = SatelliteTileHelper.latLonToWorld(currentLocation.latitude, currentLocation.longitude + (accMeters / 111320.0), baseZoom)
        val haloRadius = max(18.dp.toPx(), abs(wx2 - wx1).toFloat() * scaleMultiplier)

        // Accuracy Halo
        drawCircle(
            color = Color(0x352196F3),
            radius = haloRadius,
            center = userPos
        )
        drawCircle(
            color = Color(0x802196F3),
            radius = haloRadius,
            center = userPos,
            style = Stroke(width = 1.5.dp.toPx())
        )

        // Live User Position Dot
        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = userPos
        )
        drawCircle(
            color = Color(0xFF1976D2),
            radius = 6.dp.toPx(),
            center = userPos
        )
    }
}
