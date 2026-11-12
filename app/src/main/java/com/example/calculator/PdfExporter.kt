package com.example.calculator

import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.*
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import kotlin.math.min

object PdfExporter {

    fun generateAndSharePdf(
        context: Context,
        plotName: String,
        ownerName: String,
        mouzaOrKhatian: String,
        result: CalculationResult,
        settings: ConversionSettings,
        primaryUnit: AreaUnit,
        lang: AppLanguage
    ): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // Standard A4 (72 dpi)
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val paint = Paint()
        paint.isAntiAlias = true

        val margin = 36f
        var y = margin

        // 1. Header Banner
        paint.color = Color.rgb(27, 94, 32) // Forest Green #1B5E20
        canvas.drawRect(margin, y, 595f - margin, y + 54f, paint)

        paint.color = Color.WHITE
        paint.textSize = 18f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("JOMIPORIMAP - LAND SURVEY REPORT", 595f / 2f, y + 25f, paint)

        paint.textSize = 10f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        canvas.drawText("WEST BENGAL IRREGULAR LAND AREA CERTIFICATE", 595f / 2f, y + 42f, paint)

        y += 68f
        paint.textAlign = Paint.Align.LEFT

        // 2. Meta Info Box
        paint.color = Color.rgb(245, 245, 245)
        canvas.drawRect(margin, y, 595f - margin, y + 70f, paint)
        paint.color = Color.rgb(200, 200, 200)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1f
        canvas.drawRect(margin, y, 595f - margin, y + 70f, paint)
        paint.style = Paint.Style.FILL

        paint.color = Color.DKGRAY
        paint.textSize = 10f
        val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

        canvas.drawText("Plot / Land Name: ${if (plotName.isNotBlank()) plotName else "N/A"}", margin + 12f, y + 20f, paint)
        canvas.drawText("Owner / Client: ${if (ownerName.isNotBlank()) ownerName else "N/A"}", margin + 12f, y + 40f, paint)
        canvas.drawText("Mouza / Khatian / Dag: ${if (mouzaOrKhatian.isNotBlank()) mouzaOrKhatian else "N/A"}", margin + 12f, y + 60f, paint)

        canvas.drawText("Date: $dateStr", 350f, y + 20f, paint)
        val methodLabel = when (result.method) {
            CalculationMethod.TRIANGULATION -> "Triangulation (Diagonals)"
            CalculationMethod.COORDINATES -> "Coordinates (Shoelace / GPS)"
            CalculationMethod.ANGLES -> "Side Lengths + Angles"
            CalculationMethod.AVERAGE_APPROX -> "Surveyor Average (Gawd Approx)"
            CalculationMethod.GPS_WALK -> "GPS Walk & Measure (WGS84 Geodesic)"
        }
        canvas.drawText("Method: $methodLabel", 350f, y + 40f, paint)
        val accuracyLabel = if (result.isExact) "EXACT GEOMETRIC" else "APPROXIMATE"
        paint.color = if (result.isExact) Color.rgb(27, 94, 32) else Color.rgb(180, 100, 0)
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("Precision: $accuracyLabel", 350f, y + 60f, paint)

        y += 85f

        // 3. Polygon Diagram Preview
        if (result.vertices.isNotEmpty()) {
            paint.color = Color.rgb(240, 247, 240)
            val diagHeight = 160f
            canvas.drawRect(margin, y, 595f - margin, y + diagHeight, paint)
            paint.color = Color.rgb(180, 210, 180)
            paint.style = Paint.Style.STROKE
            canvas.drawRect(margin, y, 595f - margin, y + diagHeight, paint)

            drawPolygonOnPdfCanvas(canvas, result.vertices, margin + 10f, y + 10f, 595f - 2 * margin - 20f, diagHeight - 20f)
            paint.style = Paint.Style.FILL

            y += diagHeight + 15f
        }

        // 4. Primary Area Highlight Card
        val primaryVal = settings.convertFromSqFt(result.areaSqFt, primaryUnit)
        paint.color = Color.rgb(232, 245, 233)
        canvas.drawRect(margin, y, 595f - margin, y + 55f, paint)
        paint.color = Color.rgb(46, 125, 50)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        canvas.drawRect(margin, y, 595f - margin, y + 55f, paint)
        paint.style = Paint.Style.FILL

        paint.color = Color.rgb(27, 94, 32)
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("TOTAL LAND AREA (${primaryUnit.labelEn.uppercase()}):", margin + 14f, y + 22f, paint)

        paint.textSize = 18f
        paint.color = Color.rgb(27, 94, 32)
        val formattedVal = String.format(Locale.US, "%,.3f %s", primaryVal, primaryUnit.symbolEn)
        canvas.drawText(formattedVal, margin + 14f, y + 46f, paint)

        // West Bengal Traditional breakdown
        val breakdown = settings.toBighaKathaChatak(result.areaSqFt)
        paint.textSize = 12f
        paint.color = Color.rgb(33, 33, 33)
        canvas.drawText("WB Form: ${breakdown.formatBn()} (${breakdown.formatEn()})", 300f, y + 46f, paint)

        y += 70f

        // 5. Multi-Unit Conversion Table
        paint.color = Color.BLACK
        paint.textSize = 12f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("LAND MEASUREMENT BREAKDOWN (WEST BENGAL & STANDARD):", margin, y, paint)
        y += 16f

        val tableUnits = listOf(
            AreaUnit.DECIMAL to "1 Decimal = 435.6 sq ft",
            AreaUnit.KATHA to "1 Katha = ${settings.sqFtPerKatha.toInt()} sq ft",
            AreaUnit.BIGHA to "1 Bigha = 20 Katha = ${settings.sqFtPerBigha.toInt()} sq ft",
            AreaUnit.CHATAK to "1 Chatak = 1/16 Katha = ${String.format("%.1f", settings.sqFtPerChatak)} sq ft",
            AreaUnit.ACRE to "1 Acre = 43,560 sq ft",
            AreaUnit.HECTARE to "1 Hectare = 10,000 sq m",
            AreaUnit.SQUARE_FEET to "Standard Square Feet",
            AreaUnit.SQUARE_METERS to "Standard Square Meters"
        )

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 10f

        var col = 0
        var rowY = y
        tableUnits.forEach { (unit, note) ->
            val v = settings.convertFromSqFt(result.areaSqFt, unit)
            val textCol = if (col == 0) margin + 10f else 310f

            paint.color = Color.rgb(248, 248, 248)
            canvas.drawRect(textCol - 5f, rowY - 10f, textCol + 245f, rowY + 12f, paint)

            paint.color = Color.BLACK
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("${unit.labelEn}:", textCol, rowY + 4f, paint)

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            val valStr = String.format(Locale.US, "%,.4f %s", v, unit.symbolEn)
            canvas.drawText(valStr, textCol + 110f, rowY + 4f, paint)

            if (col == 1) {
                rowY += 24f
                col = 0
            } else {
                col = 1
            }
        }

        y = rowY + 30f

        // 6. Perimeter & Boundary Details
        paint.color = Color.BLACK
        paint.textSize = 11f
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        canvas.drawText("BOUNDARY & DIRECTIONAL SIDES (CHOUHADDI / চৌহদ্দি):", margin, y, paint)
        y += 16f

        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 10f
        val perimMeters = result.perimeterFt / 3.280839895
        canvas.drawText("Total Boundary Length (Perimeter): ${String.format(Locale.US, "%,.2f ft", result.perimeterFt)} (${String.format(Locale.US, "%,.2f meters", perimMeters)})", margin, y, paint)
        y += 14f
        canvas.drawText("Number of Sides: ${result.sidesCount}", margin, y, paint)
        y += 14f

        if (result.rawSidesFeet.isNotEmpty()) {
            val sidesSummary = result.rawSidesFeet.mapIndexed { idx, s ->
                val dirTag = if (idx < result.sideDirections.size && result.sideDirections[idx].isNotBlank()) " [${result.sideDirections[idx]}]" else ""
                val mVal = s / 3.280839895
                "S${idx + 1}$dirTag: ${String.format(Locale.US, "%.1fft (%.2fm)", s, mVal)}"
            }

            var sideCol = 0
            var sideY = y
            sidesSummary.forEach { sideText ->
                if (sideY < 750f) {
                    val sColX = if (sideCol == 0) margin else 310f
                    canvas.drawText(sideText, sColX, sideY, paint)
                    if (sideCol == 1) {
                        sideY += 13f
                        sideCol = 0
                    } else {
                        sideCol = 1
                    }
                }
            }
            if (sideCol == 1) sideY += 13f
            y = max(y + 14f, sideY + 6f)
        }

        if (result.gpsPoints.isNotEmpty() && y < 730f) {
            paint.color = Color.BLACK
            paint.textSize = 10f
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            canvas.drawText("GPS CORNER WAYPOINTS (WGS84 FIELD READINGS):", margin, y, paint)
            y += 13f

            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            paint.textSize = 8.5f
            result.gpsPoints.take(8).forEach { pt ->
                if (y < 740f) {
                    val acc = String.format(Locale.US, "±%.1fm", pt.accuracyMeters)
                    val ptStr = "P${pt.pointIndex}: Lat ${String.format(Locale.US, "%.6f", pt.latitude)}, Lon ${String.format(Locale.US, "%.6f", pt.longitude)} ($acc)"
                    canvas.drawText(ptStr, margin, y, paint)
                    y += 11f
                }
            }
            if (result.gpsPoints.size > 8) {
                canvas.drawText("... and ${result.gpsPoints.size - 8} more GPS corners recorded.", margin, y, paint)
                y += 11f
            }
            val centerLat = result.gpsPoints.map { it.latitude }.average()
            val centerLon = result.gpsPoints.map { it.longitude }.average()
            val satProofUrl = "https://maps.google.com/?q=${String.format(Locale.US, "%.6f", centerLat)},${String.format(Locale.US, "%.6f", centerLon)}"
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.color = Color.rgb(27, 94, 32)
            canvas.drawText("Satellite Cadastral Proof: $satProofUrl", margin, y, paint)
            y += 13f
            y += 4f
        }

        y += 10f

        // 7. Footer / Surveyor Sign off
        paint.color = Color.LTGRAY
        canvas.drawLine(margin, y, 595f - margin, y, paint)
        y += 18f

        paint.color = Color.GRAY
        paint.textSize = 8.5f
        canvas.drawText("Generated by JomiPorimap Land Calculator. Offline verified geometry. Standard West Bengal Land Survey Norms apply.", margin, y, paint)
        y += 25f

        paint.color = Color.DKGRAY
        canvas.drawText("Surveyor Signature / Amin Stamp: ________________________", margin, y, paint)
        canvas.drawText("Land Owner Signature: ________________________", 330f, y, paint)

        pdfDocument.finishPage(page)

        // Save PDF to cache and return
        return try {
            val outputDir = File(context.cacheDir, "reports")
            if (!outputDir.exists()) outputDir.mkdirs()
            val fileName = "Land_Survey_${System.currentTimeMillis()}.pdf"
            val file = File(outputDir, fileName)
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDocument.close()
            file
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }

    private fun drawPolygonOnPdfCanvas(
        canvas: Canvas,
        vertices: List<Point2D>,
        left: Float,
        top: Float,
        width: Float,
        height: Float
    ) {
        if (vertices.size < 3) return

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
        val scale = min((width - 40f) / rangeX, (height - 40f) / rangeY).toFloat()

        val cx = left + width / 2f
        val cy = top + height / 2f
        val polyMidX = ((minX + maxX) / 2.0).toFloat()
        val polyMidY = ((minY + maxY) / 2.0).toFloat()

        fun mapPoint(p: Point2D): Pair<Float, Float> {
            val px = cx + (p.x.toFloat() - polyMidX) * scale
            val py = cy - (p.y.toFloat() - polyMidY) * scale // invert Y for canvas
            return Pair(px, py)
        }

        val path = Path()
        val (startX, startY) = mapPoint(vertices[0])
        path.moveTo(startX, startY)

        for (i in 1 until vertices.size) {
            val (px, py) = mapPoint(vertices[i])
            path.lineTo(px, py)
        }
        path.close()

        val fillPaint = Paint().apply {
            color = Color.argb(40, 46, 125, 50)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawPath(path, fillPaint)

        val strokePaint = Paint().apply {
            color = Color.rgb(27, 94, 32)
            style = Paint.Style.STROKE
            strokeWidth = 2f
            isAntiAlias = true
        }
        canvas.drawPath(path, strokePaint)

        // Draw vertices and labels
        val dotPaint = Paint().apply {
            color = Color.rgb(211, 47, 47)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        vertices.forEachIndexed { idx, v ->
            val (px, py) = mapPoint(v)
            canvas.drawCircle(px, py, 3.5f, dotPaint)
            canvas.drawText("V${idx + 1}", px + 5f, py - 3f, textPaint)
        }
    }

    fun sharePdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Land Survey Report")
            putExtra(Intent.EXTRA_TEXT, "Attached Land Survey Report generated by JomiPorimap.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Survey PDF"))
    }
}
