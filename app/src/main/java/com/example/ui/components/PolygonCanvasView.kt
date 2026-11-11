package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Remove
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
import com.example.model.AppLanguage
import com.example.model.LanguageManager
import com.example.model.Point2D
import kotlin.math.*

@Composable
fun PolygonCanvasView(
    vertices: List<Point2D>,
    sidesCount: Int,
    sideLabels: List<String> = emptyList(),
    diagonalsCount: Int = 0,
    lang: AppLanguage = AppLanguage.ENGLISH,
    modifier: Modifier = Modifier
) {
    var scaleMultiplier by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Whenever vertices change or recalculation happens, reset position and scale immediately
    // to guarantee the land diagram is always perfectly centered and NEVER drifts off-screen.
    LaunchedEffect(vertices) {
        scaleMultiplier = 1.0f
        panOffset = Offset.Zero
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .testTag("polygon_canvas_container")
    ) {
        val validVertices = remember(vertices) {
            vertices.filter { !it.x.isNaN() && !it.y.isNaN() && !it.x.isInfinite() && !it.y.isInfinite() }
        }

        if (validVertices.size < 3) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (lang == AppLanguage.BENGALI) "পর্যাপ্ত জ্যামিতিক তথ্য দিন (নকশা তৈরি হবে)" else "Enter geometry details to see plot preview",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(vertices) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scaleMultiplier * zoom).coerceIn(0.7f, 3.5f)
                            scaleMultiplier = newScale
                            // Bound panOffset strictly so the polygon CANNOT drift or be dragged out of view
                            val maxPanX = size.width * 0.30f * newScale
                            val maxPanY = size.height * 0.30f * newScale
                            panOffset = Offset(
                                (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                            )
                        }
                    }
                    .testTag("polygon_canvas")
            ) {
                drawPolygonScene(
                    vertices = validVertices,
                    sideLabels = sideLabels,
                    diagonalsCount = diagonalsCount,
                    scaleMultiplier = scaleMultiplier,
                    panOffset = panOffset,
                    lang = lang
                )
            }

            // Interactive View Controls Overlay (Zoom In, Zoom Out, Recenter/Fit)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Zoom In
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    IconButton(
                        onClick = { scaleMultiplier = (scaleMultiplier * 1.25f).coerceAtMost(3.5f) },
                        modifier = Modifier.fillMaxSize().testTag("zoom_in_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Zoom In", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Zoom Out
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    IconButton(
                        onClick = { scaleMultiplier = (scaleMultiplier / 1.25f).coerceAtLeast(0.7f) },
                        modifier = Modifier.fillMaxSize().testTag("zoom_out_button")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Zoom Out", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }

                // Fit / Center (Recenter)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(34.dp)
                ) {
                    IconButton(
                        onClick = {
                            scaleMultiplier = 1.0f
                            panOffset = Offset.Zero
                        },
                        modifier = Modifier.fillMaxSize().testTag("reset_canvas_zoom")
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "Fit to Screen", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Enhanced Surveyor Compass Rose Badge (North / South / East / West)
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                shadowElevation = 3.dp,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == AppLanguage.BENGALI) "উ" else "N",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "উত্তর দিক (North ↑)" else "North ↑ (উ)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawPolygonScene(
    vertices: List<Point2D>,
    sideLabels: List<String>,
    diagonalsCount: Int,
    scaleMultiplier: Float,
    panOffset: Offset,
    lang: AppLanguage
) {
    if (vertices.size < 3) return

    val canvasWidth = size.width
    val canvasHeight = size.height

    var minX = Double.MAX_VALUE
    var maxX = Double.MIN_VALUE
    var minY = Double.MAX_VALUE
    var maxY = Double.MIN_VALUE

    for (v in vertices) {
        minX = min(minX, v.x)
        maxX = max(maxX, v.x)
        minY = min(minY, v.y)
        maxY = max(maxY, v.y)
    }

    val rangeX = max(1.0, maxX - minX)
    val rangeY = max(1.0, maxY - minY)

    // Generous safe padding (110f) so side labels and vertices never get cut off
    val baseScale = min((canvasWidth - 110f) / rangeX, (canvasHeight - 110f) / rangeY).toFloat()
    val finalScale = baseScale * scaleMultiplier

    val polyCenterX = ((minX + maxX) / 2.0).toFloat()
    val polyCenterY = ((minY + maxY) / 2.0).toFloat()

    val cx = canvasWidth / 2f + panOffset.x
    val cy = canvasHeight / 2f + panOffset.y

    fun toScreen(p: Point2D): Offset {
        val sx = cx + (p.x.toFloat() - polyCenterX) * finalScale
        val sy = cy - (p.y.toFloat() - polyCenterY) * finalScale // Invert Y for screen coordinates
        return Offset(sx, sy)
    }

    val screenPoints = vertices.map { toScreen(it) }

    // 1. Draw light surveyor grid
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

    // 2. Interior Triangulation Diagonals (dashed amber lines)
    if (diagonalsCount > 0 && screenPoints.size >= 4) {
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
        for (k in 0 until min(diagonalsCount, screenPoints.size - 3)) {
            val targetIdx = k + 2
            if (targetIdx < screenPoints.size) {
                drawLine(
                    color = Color(0xFFE65100),
                    start = screenPoints[0],
                    end = screenPoints[targetIdx],
                    strokeWidth = 2.5f,
                    pathEffect = dashEffect
                )
            }
        }
    }

    // 3. Fill Polygon
    val polyPath = Path().apply {
        moveTo(screenPoints[0].x, screenPoints[0].y)
        for (i in 1 until screenPoints.size) {
            lineTo(screenPoints[i].x, screenPoints[i].y)
        }
        close()
    }

    drawPath(
        path = polyPath,
        color = Color(0x2E2E7D32) // Translucent surveyor green
    )

    // 4. Bold Boundary Stroke
    drawPath(
        path = polyPath,
        color = Color(0xFF1B5E20),
        style = Stroke(width = 3.5f)
    )

    // 5. Draw Edge Labels with Side & Direction Mention
    val nativeCanvas = drawContext.canvas.nativeCanvas
    val edgeTextPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.rgb(33, 33, 33)
        textSize = 26f
        isAntiAlias = true
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
    }

    val labelBgPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.argb(230, 255, 255, 255)
        style = android.graphics.Paint.Style.FILL
        isAntiAlias = true
    }

    val labelBorderPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.rgb(180, 200, 180)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 1.5f
        isAntiAlias = true
    }

    val vertexTextPaint = android.graphics.Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = 22f
        isAntiAlias = true
        isFakeBoldText = true
        textAlign = android.graphics.Paint.Align.CENTER
    }

    for (i in screenPoints.indices) {
        val p1 = screenPoints[i]
        val p2 = screenPoints[(i + 1) % screenPoints.size]

        val midX = (p1.x + p2.x) / 2f
        val midY = (p1.y + p2.y) / 2f

        // Outward vector pointing away from centroid so labels are never drawn inside the polygon
        val toMidX = midX - cx
        val toMidY = midY - cy
        val toMidDist = max(1f, sqrt(toMidX * toMidX + toMidY * toMidY))
        val outX = toMidX / toMidDist
        val outY = toMidY / toMidDist

        val labelX = midX + outX * 28f
        val labelY = midY + outY * 28f

        val fullText = if (i < sideLabels.size && sideLabels[i].isNotBlank()) {
            sideLabels[i]
        } else {
            val numStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((i + 1).toString()) else "${i + 1}"
            "S$numStr"
        }

        // Draw pill background behind text for crisp contrast
        val textWidth = edgeTextPaint.measureText(fullText)
        val pillRect = android.graphics.RectF(
            labelX - textWidth / 2f - 8f,
            labelY - 20f,
            labelX + textWidth / 2f + 8f,
            labelY + 10f
        )
        nativeCanvas.drawRoundRect(pillRect, 8f, 8f, labelBgPaint)
        nativeCanvas.drawRoundRect(pillRect, 8f, 8f, labelBorderPaint)
        nativeCanvas.drawText(fullText, labelX, labelY + 2f, edgeTextPaint)
    }

    // 6. Draw Vertex Pins
    for (i in screenPoints.indices) {
        val pt = screenPoints[i]
        // White border ring
        drawCircle(
            color = Color.White,
            radius = 15f,
            center = pt
        )
        // Red primary anchor pin for V1, deep blue for others
        drawCircle(
            color = if (i == 0) Color(0xFFD32F2F) else Color(0xFF0277BD),
            radius = 12f,
            center = pt
        )

        val vNumStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((i + 1).toString()) else "${i + 1}"
        nativeCanvas.drawText(vNumStr, pt.x, pt.y + 7f, vertexTextPaint)
    }
}
