package com.example.calculator

import android.location.Location
import com.example.model.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

object GpsSurveyCalculator {

    private const val WGS84_A = 6378137.0 // semi-major axis in meters
    private const val WGS84_E2 = 0.00669437999014 // first eccentricity squared
    private const val METERS_TO_FEET = 3.280839895
    private const val FEET_TO_METERS = 0.3048

    /**
     * Projects GPS (latitude, longitude) coordinates onto a local metric/feet Cartesian plane
     * centered at the centroid of the survey polygon.
     */
    fun projectGpsPointsToCartesian(points: List<GpsSurveyPoint>): List<Point2D> {
        if (points.isEmpty()) return emptyList()

        val centerLat = points.map { it.latitude }.average()
        val centerLon = points.map { it.longitude }.average()

        val phi0 = Math.toRadians(centerLat)
        val sinPhi0 = sin(phi0)
        val cosPhi0 = cos(phi0)

        // Radii of curvature at centroid latitude
        val rn = WGS84_A / sqrt(1.0 - WGS84_E2 * sinPhi0 * sinPhi0)
        val rm = WGS84_A * (1.0 - WGS84_E2) / (1.0 - WGS84_E2 * sinPhi0 * sinPhi0).pow(1.5)

        return points.map { pt ->
            val dLatRad = Math.toRadians(pt.latitude - centerLat)
            val dLonRad = Math.toRadians(pt.longitude - centerLon)

            val xMeters = dLonRad * rn * cosPhi0
            val yMeters = dLatRad * rm

            Point2D(
                x = xMeters * METERS_TO_FEET,
                y = yMeters * METERS_TO_FEET,
                latitude = pt.latitude,
                longitude = pt.longitude
            )
        }
    }

    /**
     * Calculates the polygon area, perimeter, and segment measurements from GPS survey points.
     */
    fun calculateGpsSurvey(
        points: List<GpsSurveyPoint>,
        parcelName: String = "",
        lang: AppLanguage = AppLanguage.BENGALI
    ): CalculationResult {
        val n = points.size
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        if (n < 3) {
            val msg = if (lang == AppLanguage.BENGALI)
                "জমি পরিমাপ করতে কমপক্ষে ৩টি সীমানা কোণ রেকর্ড করতে হবে।"
            else
                "At least 3 boundary corners are required to calculate land area."
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.GPS_WALK,
                sidesCount = n,
                errors = listOf(msg),
                gpsPoints = points
            )
        }

        if (n > 100) {
            val msg = if (lang == AppLanguage.BENGALI)
                "সর্বোচ্চ ১০০টি সীমানা কোণ পরিমাপ করা যাবে।"
            else
                "A maximum of 100 boundary corners are supported."
            errors.add(msg)
        }

        // Project to local Cartesian coordinates
        val cartesianPts = projectGpsPointsToCartesian(points)

        // Check self-intersection
        if (PolygonCalculator.isPolygonSelfIntersecting(cartesianPts)) {
            val msg = if (lang == AppLanguage.BENGALI)
                "সতর্কতা: সীমানা রেখাগুলো একে অপরকে ক্রস করেছে! কোণগুলোর ক্রম পরীক্ষা করুন।"
            else
                "Boundary lines self-intersect! Please check corner sequence."
            warnings.add(msg)
        }

        // Calculate Shoelace area
        var sum = 0.0
        for (i in 0 until n) {
            val curr = cartesianPts[i]
            val next = cartesianPts[(i + 1) % n]
            sum += (curr.x * next.y) - (next.x * curr.y)
        }
        val areaSqFt = abs(sum) / 2.0

        // Calculate boundary segment lengths
        val rawSides = mutableListOf<Double>()
        var perimeter = 0.0
        for (i in 0 until n) {
            val p1 = cartesianPts[i]
            val p2 = cartesianPts[(i + 1) % n]
            val dx = p2.x - p1.x
            val dy = p2.y - p1.y
            val dist = sqrt(dx * dx + dy * dy)
            rawSides.add(dist)
            perimeter += dist
        }

        // Average accuracy of the survey points
        val avgAccuracy = points.map { it.accuracyMeters }.average()
        if (avgAccuracy > 8.0) {
            val accMsg = if (lang == AppLanguage.BENGALI)
                "জিপিএস গড় যথার্থতা ছিল ±${String.format(Locale.US, "%.1f", avgAccuracy)} মিটার। খোলা আকাশের নিচে পুনরায় পরিমাপ নিখুঁত ফলাফল দেবে।"
            else
                "Average GPS accuracy was ±${String.format(Locale.US, "%.1f", avgAccuracy)}m. Open sky measurements offer higher precision."
            warnings.add(accMsg)
        }

        // Calculate segment compass directions
        val polyCx = cartesianPts.map { it.x }.average()
        val polyCy = cartesianPts.map { it.y }.average()
        val sideDirs = (0 until n).map { i ->
            val p1 = cartesianPts[i]
            val p2 = cartesianPts[(i + 1) % n]
            val dir = calculateEdgeDirection(p1, p2, polyCx, polyCy)
            if (lang == AppLanguage.BENGALI) dir.labelBn else dir.labelEn
        }

        return CalculationResult(
            areaSqFt = areaSqFt,
            perimeterFt = perimeter,
            isExact = true,
            method = CalculationMethod.GPS_WALK,
            sidesCount = n,
            vertices = cartesianPts,
            errors = errors,
            warnings = warnings,
            isValid = errors.isEmpty(),
            rawSidesFeet = rawSides,
            sideDirections = sideDirs,
            gpsPoints = points
        )
    }

    /**
     * Averages multiple GPS location readings with inverse-variance accuracy weighting and outlier filtering.
     */
    fun averageGpsReadings(
        readings: List<Location>,
        pointIndex: Int
    ): GpsSurveyPoint {
        if (readings.isEmpty()) {
            return GpsSurveyPoint(
                pointIndex = pointIndex,
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 10f
            )
        }

        // Sort by accuracy (best first)
        val sorted = readings.sortedBy { it.accuracy }
        // Take top 80% to filter extreme outliers if we have enough samples
        val filtered = if (sorted.size >= 4) sorted.take((sorted.size * 0.8).toInt().coerceAtLeast(3)) else sorted

        var totalWeight = 0.0
        var weightedLat = 0.0
        var weightedLon = 0.0
        var weightedAlt = 0.0
        var minAcc = Float.MAX_VALUE

        filtered.forEach { loc ->
            val acc = loc.accuracy.coerceAtLeast(1.0f)
            val weight = 1.0 / (acc * acc)
            totalWeight += weight
            weightedLat += loc.latitude * weight
            weightedLon += loc.longitude * weight
            weightedAlt += loc.altitude * weight
            if (loc.accuracy < minAcc) minAcc = loc.accuracy
        }

        val finalLat = if (totalWeight > 0.0) weightedLat / totalWeight else filtered[0].latitude
        val finalLon = if (totalWeight > 0.0) weightedLon / totalWeight else filtered[0].longitude
        val finalAlt = if (totalWeight > 0.0) weightedAlt / totalWeight else filtered[0].altitude

        return GpsSurveyPoint(
            pointIndex = pointIndex,
            latitude = finalLat,
            longitude = finalLon,
            accuracyMeters = minAcc,
            altitudeMeters = finalAlt,
            timestamp = System.currentTimeMillis()
        )
    }

    /**
     * Great-circle distance between two GPS coordinates using the Haversine formula in meters.
     */
    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return WGS84_A * c
    }

    fun haversineDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        return distanceMeters(lat1, lon1, lat2, lon2)
    }

    fun distanceFeet(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        return distanceMeters(lat1, lon1, lat2, lon2) * METERS_TO_FEET
    }

    /**
     * Exports GPS corner points as standard CSV format
     */
    fun exportToCsv(points: List<GpsSurveyPoint>, parcelName: String, areaSqFt: Double): String {
        val sb = StringBuilder()
        sb.appendLine("Corner,Latitude,Longitude,Accuracy(m),Altitude(m),Timestamp")
        points.forEach { p ->
            val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(p.timestamp))
            sb.appendLine("P${p.pointIndex},${p.latitude},${p.longitude},${String.format(Locale.US, "%.2f", p.accuracyMeters)},${String.format(Locale.US, "%.1f", p.altitudeMeters)},\"$dateStr\"")
        }
        return sb.toString()
    }

    /**
     * Exports GPS corner points as GeoJSON Polygon
     */
    fun exportToGeoJson(points: List<GpsSurveyPoint>, parcelName: String): String {
        if (points.size < 3) return "{}"
        val coords = points.map { "[${it.longitude}, ${it.latitude}]" }.toMutableList()
        // Close polygon
        coords.add("[${points[0].longitude}, ${points[0].latitude}]")

        return """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "properties": {
                "name": "${parcelName.ifBlank { "GPS Land Survey" }}",
                "surveyor": "JomiPorimap Walk & Measure",
                "timestamp": ${System.currentTimeMillis()}
              },
              "geometry": {
                "type": "Polygon",
                "coordinates": [
                  [
                    ${coords.joinToString(",\n                    ")}
                  ]
                ]
              }
            }
          ]
        }
        """.trimIndent()
    }

    /**
     * Generates simulated field coordinates around a base location for indoor/emulator testing
     */
    fun getSimulatedPoint(
        cornerIndex: Int,
        baseLat: Double = 22.5726, // Kolkata approx center
        baseLon: Double = 88.3639
    ): GpsSurveyPoint {
        // Generates an irregular 4 or 5 sided agricultural plot of ~10-15 Katha
        val offsets = listOf(
            Pair(0.00000, 0.00000),    // P1 (Corner 1)
            Pair(0.00028, 0.00010),    // P2 (~32m East, ~11m North)
            Pair(0.00030, -0.00022),   // P3 (~24m South)
            Pair(0.00008, -0.00028),   // P4 (~22m West)
            Pair(-0.00005, -0.00012)   // P5 (~13m North-West)
        )
        val offset = offsets[cornerIndex % offsets.size]
        return GpsSurveyPoint(
            pointIndex = cornerIndex + 1,
            latitude = baseLat + offset.second,
            longitude = baseLon + offset.first,
            accuracyMeters = (1.5f + (cornerIndex * 0.3f)),
            altitudeMeters = 12.0 + cornerIndex * 0.5,
            timestamp = System.currentTimeMillis()
        )
    }
}
