package com.example.model

enum class CalculationMethod {
    TRIANGULATION,   // Method C: Side lengths + diagonals
    COORDINATES,     // Method A: X, Y coordinates
    ANGLES,          // Method B: Side lengths + interior angles
    AVERAGE_APPROX,  // Fallback average method with prominent warning badge
    GPS_WALK         // Real-time GPS Walk & Measure
}

enum class SurveyMode {
    MANUAL,          // 1. Manual Land Measurement (3-100 sides, Triangulation, Gawd, Angles)
    GPS_WALK,        // 2. GPS Walk & Measure (Live field boundary walking)
    COORDINATE       // 3. Coordinate-Based Measurement (Manual Lat/Lon, X/Y, or imported points)
}

enum class CompassDirection(
    val code: String,
    val labelEn: String,
    val labelBn: String,
    val shortEn: String,
    val shortBn: String
) {
    NORTH("N", "North Side", "উত্তর বাহু", "N", "উত্তর"),
    EAST("E", "East Side", "পূর্ব বাহু", "E", "পূর্ব"),
    SOUTH("S", "South Side", "দক্ষিণ বাহু", "S", "দক্ষিণ"),
    WEST("W", "West Side", "পশ্চিম বাহু", "W", "পশ্চিম"),
    NORTH_EAST("NE", "North-East", "উত্তর-পূর্ব বাহু", "NE", "উত্তর-পূর্ব"),
    SOUTH_EAST("SE", "South-East", "দক্ষিণ-পূর্ব বাহু", "SE", "দক্ষিণ-পূর্ব"),
    SOUTH_WEST("SW", "South-West", "দক্ষিণ-পশ্চিম বাহু", "SW", "দক্ষিণ-পশ্চিম"),
    NORTH_WEST("NW", "North-West", "উত্তর-পশ্চিম বাহু", "NW", "উত্তর-পশ্চিম");

    companion object {
        fun fromHeading(headingDeg: Double): CompassDirection {
            val h = (headingDeg % 360.0 + 360.0) % 360.0
            return when {
                h >= 337.5 || h < 22.5 -> NORTH
                h in 22.5..67.5 -> NORTH_EAST
                h in 67.5..112.5 -> EAST
                h in 112.5..157.5 -> SOUTH_EAST
                h in 157.5..202.5 -> SOUTH
                h in 202.5..247.5 -> SOUTH_WEST
                h in 247.5..292.5 -> WEST
                else -> NORTH_WEST
            }
        }

        fun defaultForIndex(index: Int, totalSides: Int): CompassDirection {
            return if (totalSides == 4) {
                when (index) {
                    0 -> NORTH
                    1 -> EAST
                    2 -> SOUTH
                    3 -> WEST
                    else -> NORTH
                }
            } else if (totalSides == 3) {
                when (index) {
                    0 -> NORTH
                    1 -> SOUTH_EAST
                    2 -> SOUTH_WEST
                    else -> NORTH
                }
            } else {
                val base = listOf(NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST)
                base[index % base.size]
            }
        }
    }
}

fun calculateEdgeDirection(
    p1: Point2D,
    p2: Point2D,
    centroidX: Double,
    centroidY: Double
): CompassDirection {
    val midX = (p1.x + p2.x) / 2.0
    val midY = (p1.y + p2.y) / 2.0
    val dx = midX - centroidX
    val dy = midY - centroidY
    val headingDeg = (Math.atan2(dx, dy) * 180.0 / Math.PI + 360.0) % 360.0
    return CompassDirection.fromHeading(headingDeg)
}

data class Point2D(
    val x: Double,
    val y: Double,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class SideMeasurement(
    val index: Int,
    val lengthText: String = "",
    val unit: LengthUnit = LengthUnit.FEET,
    val direction: CompassDirection = CompassDirection.NORTH,
    val customDirectionLabel: String = ""
) {
    val lengthInFeet: Double
        get() = LanguageManager.parseLocalDouble(lengthText)?.let { unit.toFeet(it) } ?: 0.0
    val isValid: Boolean
        get() = (LanguageManager.parseLocalDouble(lengthText) ?: 0.0) > 0.0

    fun getDisplayName(lang: AppLanguage): String {
        return if (customDirectionLabel.isNotBlank()) {
            customDirectionLabel
        } else {
            if (lang == AppLanguage.BENGALI) direction.labelBn else direction.labelEn
        }
    }

    fun getShortDirection(lang: AppLanguage): String {
        return if (customDirectionLabel.isNotBlank()) {
            customDirectionLabel
        } else {
            if (lang == AppLanguage.BENGALI) direction.shortBn else direction.shortEn
        }
    }
}

data class DiagonalMeasurement(
    val fromVertex: Int,
    val toVertex: Int,
    val lengthText: String = "",
    val unit: LengthUnit = LengthUnit.FEET
) {
    val lengthInFeet: Double
        get() = LanguageManager.parseLocalDouble(lengthText)?.let { unit.toFeet(it) } ?: 0.0
    val isValid: Boolean
        get() = (LanguageManager.parseLocalDouble(lengthText) ?: 0.0) > 0.0
}

data class CoordinateInput(
    val index: Int,
    val xText: String = "",
    val yText: String = "",
    val unit: LengthUnit = LengthUnit.FEET,
    val latText: String = "",
    val lonText: String = "",
    val isGpsBased: Boolean = false
) {
    val xInFeet: Double
        get() = LanguageManager.parseLocalDouble(xText)?.let { unit.toFeet(it) } ?: 0.0
    val yInFeet: Double
        get() = LanguageManager.parseLocalDouble(yText)?.let { unit.toFeet(it) } ?: 0.0
    val isValid: Boolean
        get() = LanguageManager.parseLocalDouble(xText) != null && LanguageManager.parseLocalDouble(yText) != null
}

data class AngleInput(
    val index: Int,
    val angleDegreesText: String = ""
) {
    val angleDegrees: Double
        get() = LanguageManager.parseLocalDouble(angleDegreesText) ?: 0.0
    val isValid: Boolean
        get() = (LanguageManager.parseLocalDouble(angleDegreesText) ?: 0.0) > 0.0
}

data class TriangleCalculation(
    val triangleIndex: Int,
    val vertexIndices: Triple<Int, Int, Int>,
    val sideA: Double, // in feet
    val sideB: Double,
    val sideC: Double,
    val areaSqFt: Double,
    val isValid: Boolean,
    val errorMessage: String? = null
)

data class GpsSurveyPoint(
    val pointIndex: Int,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = ""
)

data class GpsSurveySession(
    val points: List<GpsSurveyPoint> = emptyList(),
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val startTime: Long = System.currentTimeMillis(),
    val parcelName: String = ""
)

data class CalculationResult(
    val areaSqFt: Double = 0.0,
    val perimeterFt: Double = 0.0,
    val isExact: Boolean = true,
    val method: CalculationMethod = CalculationMethod.TRIANGULATION,
    val sidesCount: Int = 4,
    val vertices: List<Point2D> = emptyList(),
    val triangles: List<TriangleCalculation> = emptyList(),
    val warnings: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val isValid: Boolean = true,
    val rawSidesFeet: List<Double> = emptyList(),
    val rawDiagonalsFeet: List<Double> = emptyList(),
    val sideDirections: List<String> = emptyList(),
    val gpsPoints: List<GpsSurveyPoint> = emptyList()
)
