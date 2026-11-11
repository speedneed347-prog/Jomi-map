package com.example.calculator

import com.example.model.CalculationMethod
import com.example.model.CalculationResult
import com.example.model.Point2D
import com.example.model.TriangleCalculation
import java.util.Locale
import kotlin.math.*

object PolygonCalculator {

    private const val EPSILON = 1e-6
    private const val EARTH_RADIUS_METERS = 6371000.0
    private const val METERS_TO_FEET = 3.280839895

    /**
     * Convert GPS (Latitude, Longitude) to local Cartesian (X, Y) in feet
     */
    fun gpsToLocalFeet(points: List<Pair<Double, Double>>): List<Point2D> {
        if (points.isEmpty()) return emptyList()
        val lat0 = points[0].first * PI / 180.0
        val lon0 = points[0].second * PI / 180.0

        return points.map { (latDeg, lonDeg) ->
            val lat = latDeg * PI / 180.0
            val lon = lonDeg * PI / 180.0
            val xMeters = (lon - lon0) * cos(lat0) * EARTH_RADIUS_METERS
            val yMeters = (lat - lat0) * EARTH_RADIUS_METERS
            Point2D(
                x = xMeters * METERS_TO_FEET,
                y = yMeters * METERS_TO_FEET,
                latitude = latDeg,
                longitude = lonDeg
            )
        }
    }

    /**
     * Method A: Shoelace Formula for Polygon from Coordinates
     */
    fun calculateByCoordinates(vertices: List<Point2D>): CalculationResult {
        val n = vertices.size
        if (n < 3) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.COORDINATES,
                errors = listOf("At least 3 vertices are required.")
            )
        }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // Check for any NaN or infinite values
        if (vertices.any { it.x.isNaN() || it.y.isNaN() || it.x.isInfinite() || it.y.isInfinite() }) {
            errors.add("Coordinates contain invalid numeric values.")
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.COORDINATES,
                sidesCount = n,
                errors = errors
            )
        }

        // Check self-intersection
        if (isPolygonSelfIntersecting(vertices)) {
            errors.add("Boundary lines intersect each other! Polygon vertices must form a simple non-self-intersecting boundary in clockwise or counter-clockwise order.")
        }

        // Perimeter
        var perimeter = 0.0
        for (i in 0 until n) {
            val next = (i + 1) % n
            perimeter += distance(vertices[i], vertices[next])
        }

        // Shoelace area
        var sum = 0.0
        for (i in 0 until n) {
            val current = vertices[i]
            val next = vertices[(i + 1) % n]
            sum += (current.x * next.y) - (next.x * current.y)
        }
        val area = abs(sum) / 2.0

        if (area < EPSILON) {
            errors.add("Calculated area is 0. Please verify vertex coordinates.")
        }

        val rawSides = (0 until n).map { i ->
            distance(vertices[i], vertices[(i + 1) % n])
        }

        return CalculationResult(
            areaSqFt = area,
            perimeterFt = perimeter,
            isExact = true,
            method = CalculationMethod.COORDINATES,
            sidesCount = n,
            vertices = vertices,
            errors = errors,
            warnings = warnings,
            isValid = errors.isEmpty(),
            rawSidesFeet = rawSides
        )
    }

    /**
     * Method C: Triangulation via Diagonals and Heron's Formula
     * Partitions N-sided polygon into N-2 triangles from vertex 0.
     * Requires N-3 diagonals: d_0 (V0-V2), d_1 (V0-V3), ..., d_{N-4} (V0-V_{N-2}).
     */
    fun calculateByTriangulation(
        sidesFeet: List<Double>,
        diagonalsFeet: List<Double>
    ): CalculationResult {
        val n = sidesFeet.size
        if (n < 3) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.TRIANGULATION,
                errors = listOf("At least 3 sides are required.")
            )
        }

        val perimeter = sidesFeet.sum()
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // Check negative or zero sides
        sidesFeet.forEachIndexed { idx, s ->
            if (s <= 0.0 || s.isNaN()) errors.add("Side ${idx + 1} must be a positive number greater than zero.")
        }

        val neededDiagonals = n - 3
        if (diagonalsFeet.size < neededDiagonals) {
            errors.add("$neededDiagonals diagonal(s) required to triangulate a $n-sided polygon.")
        }

        diagonalsFeet.forEachIndexed { idx, d ->
            if (d <= 0.0 || d.isNaN()) errors.add("Diagonal ${idx + 1} must be a positive number greater than zero.")
        }

        if (errors.isNotEmpty()) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.TRIANGULATION,
                sidesCount = n,
                perimeterFt = perimeter,
                errors = errors,
                rawSidesFeet = sidesFeet,
                rawDiagonalsFeet = diagonalsFeet
            )
        }

        val triangles = mutableListOf<TriangleCalculation>()
        var totalArea = 0.0

        if (n == 3) {
            val a = sidesFeet[0]
            val b = sidesFeet[1]
            val c = sidesFeet[2]
            val tri = calculateHeron(0, Triple(0, 1, 2), a, b, c)
            triangles.add(tri)
            if (!tri.isValid) {
                errors.add(tri.errorMessage ?: "Triangle inequality violated in 3-sided triangle.")
            } else {
                totalArea += tri.areaSqFt
            }
        } else {
            // Triangle 0: sides[0], sides[1], diagonals[0] (Vertices: 0, 1, 2)
            val t0 = calculateHeron(0, Triple(0, 1, 2), sidesFeet[0], sidesFeet[1], diagonalsFeet[0])
            triangles.add(t0)
            if (!t0.isValid) errors.add("Triangle 1 (Side 1, Side 2, Diagonal 1): ${t0.errorMessage}")
            else totalArea += t0.areaSqFt

            // Intermediate triangles
            for (k in 1 until neededDiagonals) {
                val dPrev = diagonalsFeet[k - 1]
                val side = sidesFeet[k + 1]
                val dNext = diagonalsFeet[k]
                val tk = calculateHeron(k, Triple(0, k + 1, k + 2), dPrev, side, dNext)
                triangles.add(tk)
                if (!tk.isValid) errors.add("Triangle ${k + 1}: ${tk.errorMessage}")
                else totalArea += tk.areaSqFt
            }

            // Last triangle: diagonals[last], sides[n-2], sides[n-1] (Vertices: 0, n-2, n-1)
            val lastD = diagonalsFeet[neededDiagonals - 1]
            val tLast = calculateHeron(
                neededDiagonals,
                Triple(0, n - 2, n - 1),
                lastD,
                sidesFeet[n - 2],
                sidesFeet[n - 1]
            )
            triangles.add(tLast)
            if (!tLast.isValid) errors.add("Triangle ${neededDiagonals + 1}: ${tLast.errorMessage}")
            else totalArea += tLast.areaSqFt
        }

        // Reconstruct vertices for 2D visualization
        val reconstructedVertices = if (errors.isEmpty()) {
            reconstructVerticesFromTriangulation(sidesFeet, diagonalsFeet)
        } else {
            generateRegularPolygonVertices(n, perimeter / n)
        }

        return CalculationResult(
            areaSqFt = totalArea,
            perimeterFt = perimeter,
            isExact = true,
            method = CalculationMethod.TRIANGULATION,
            sidesCount = n,
            vertices = reconstructedVertices,
            triangles = triangles,
            errors = errors,
            warnings = warnings,
            isValid = errors.isEmpty(),
            rawSidesFeet = sidesFeet,
            rawDiagonalsFeet = diagonalsFeet
        )
    }

    /**
     * Method B: Reconstruct Polygon from Sides and Interior Angles
     */
    fun calculateByAngles(
        sidesFeet: List<Double>,
        interiorAnglesDeg: List<Double>
    ): CalculationResult {
        val n = sidesFeet.size
        if (n < 3) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.ANGLES,
                errors = listOf("At least 3 sides are required.")
            )
        }

        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val perimeter = sidesFeet.sum()

        sidesFeet.forEachIndexed { idx, s ->
            if (s <= 0.0 || s.isNaN()) errors.add("Side ${idx + 1} must be positive.")
        }

        if (interiorAnglesDeg.size < n) {
            errors.add("All $n interior angles must be provided.")
        }

        interiorAnglesDeg.forEachIndexed { idx, ang ->
            if (ang <= 0.0 || ang >= 360.0 || ang.isNaN()) {
                errors.add("Interior Angle ${idx + 1} must be between 0° and 360°.")
            }
        }

        val theoreticalSum = (n - 2) * 180.0
        val actualSum = interiorAnglesDeg.sum()
        val angleSumDiff = abs(actualSum - theoreticalSum)

        if (angleSumDiff > 5.0) {
            warnings.add("Sum of interior angles is ${String.format(Locale.US, "%.1f", actualSum)}°. Ideal sum is ${String.format(Locale.US, "%.0f", theoreticalSum)}° (discrepancy: ${String.format(Locale.US, "%.1f", angleSumDiff)}°).")
        }

        if (errors.isNotEmpty()) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.ANGLES,
                sidesCount = n,
                perimeterFt = perimeter,
                errors = errors,
                rawSidesFeet = sidesFeet
            )
        }

        // Reconstruct vertices:
        // V0 = (0, 0)
        // V1 = (s0, 0)
        // At vertex i, edge direction turns by (180 - angle_i)
        val vertices = mutableListOf<Point2D>()
        vertices.add(Point2D(0.0, 0.0))

        var currentX = sidesFeet[0]
        var currentY = 0.0
        vertices.add(Point2D(currentX, currentY))

        var heading = 0.0 // in radians

        for (i in 1 until n - 1) {
            val angleDeg = interiorAnglesDeg[i]
            val turn = (180.0 - angleDeg) * PI / 180.0
            heading += turn
            val s = sidesFeet[i]
            currentX += s * cos(heading)
            currentY += s * sin(heading)
            vertices.add(Point2D(currentX, currentY))
        }

        // Check closure to V0
        val lastSide = sidesFeet[n - 1]
        val closingDist = sqrt(currentX * currentX + currentY * currentY)
        val closureError = abs(closingDist - lastSide)

        if (closureError > 0.05 * perimeter) {
            warnings.add("Polygon does not close perfectly. Boundary closure gap is ${String.format(Locale.US, "%.2f", closureError)} ft.")
        }

        // Calculate Shoelace area
        var sum = 0.0
        for (i in 0 until vertices.size) {
            val curr = vertices[i]
            val next = vertices[(i + 1) % vertices.size]
            sum += (curr.x * next.y) - (next.x * curr.y)
        }
        val area = abs(sum) / 2.0

        if (isPolygonSelfIntersecting(vertices)) {
            errors.add("Polygon boundary self-intersects with given angles and sides.")
        }

        return CalculationResult(
            areaSqFt = area,
            perimeterFt = perimeter,
            isExact = true,
            method = CalculationMethod.ANGLES,
            sidesCount = n,
            vertices = vertices,
            errors = errors,
            warnings = warnings,
            isValid = errors.isEmpty(),
            rawSidesFeet = sidesFeet
        )
    }

    /**
     * Fallback Average (Gawd) Method for 4-sided plots when no diagonal is known.
     * Strictly marked as approximate.
     */
    fun calculateAverageMethod4Sides(sidesFeet: List<Double>): CalculationResult {
        if (sidesFeet.size != 4) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.AVERAGE_APPROX,
                errors = listOf("Average method is only applicable for 4-sided plots.")
            )
        }

        val s0 = sidesFeet[0]
        val s1 = sidesFeet[1]
        val s2 = sidesFeet[2]
        val s3 = sidesFeet[3]

        if (sidesFeet.any { it <= 0.0 || it.isNaN() }) {
            return CalculationResult(
                isValid = false,
                method = CalculationMethod.AVERAGE_APPROX,
                errors = listOf("All 4 sides must be greater than zero.")
            )
        }

        val avgLength = (s0 + s2) / 2.0
        val avgWidth = (s1 + s3) / 2.0
        val approxArea = avgLength * avgWidth
        val perimeter = sidesFeet.sum()

        val warnings = listOf(
            "Approximate calculation: Side lengths alone cannot give exact land area for a 4-sided parcel.",
            "In West Bengal land surveys, measuring at least one diagonal is strongly recommended for exact legal verification."
        )

        // Orient polygon with North (Side 1) at TOP, East (Side 2) on RIGHT, South (Side 3) at BOTTOM, West (Side 4) on LEFT
        val vertices = listOf(
            Point2D(0.0, s3),         // V0: Top-Left
            Point2D(s0, s1),         // V1: Top-Right
            Point2D(s2, 0.0),        // V2: Bottom-Right
            Point2D(0.0, 0.0)        // V3: Bottom-Left
        )

        return CalculationResult(
            areaSqFt = approxArea,
            perimeterFt = perimeter,
            isExact = false,
            method = CalculationMethod.AVERAGE_APPROX,
            sidesCount = 4,
            vertices = vertices,
            warnings = warnings,
            isValid = true,
            rawSidesFeet = sidesFeet
        )
    }

    /**
     * Heron's formula for a single triangle with strict validation
     */
    private fun calculateHeron(
        index: Int,
        vertexIndices: Triple<Int, Int, Int>,
        a: Double,
        b: Double,
        c: Double
    ): TriangleCalculation {
        if (a <= 0.0 || b <= 0.0 || c <= 0.0 || a.isNaN() || b.isNaN() || c.isNaN()) {
            return TriangleCalculation(
                triangleIndex = index,
                vertexIndices = vertexIndices,
                sideA = a, sideB = b, sideC = c,
                areaSqFt = 0.0,
                isValid = false,
                errorMessage = "All sides of triangle ${index + 1} must be positive numbers greater than zero."
            )
        }

        // Triangle inequality check
        if (a + b <= c + EPSILON || a + c <= b + EPSILON || b + c <= a + EPSILON) {
            return TriangleCalculation(
                triangleIndex = index,
                vertexIndices = vertexIndices,
                sideA = a,
                sideB = b,
                sideC = c,
                areaSqFt = 0.0,
                isValid = false,
                errorMessage = "Sides (${String.format(Locale.US, "%.1f", a)}, ${String.format(Locale.US, "%.1f", b)}, ${String.format(Locale.US, "%.1f", c)}) cannot form a triangle. The sum of any two sides must be strictly greater than the third side."
            )
        }

        val s = (a + b + c) / 2.0
        val radicand = maxOf(0.0, s * (s - a) * (s - b) * (s - c))
        val area = sqrt(radicand)

        return TriangleCalculation(
            triangleIndex = index,
            vertexIndices = vertexIndices,
            sideA = a,
            sideB = b,
            sideC = c,
            areaSqFt = area,
            isValid = true
        )
    }

    /**
     * Reconstruct 2D vertex positions from triangulation for Canvas visual preview
     */
    fun reconstructVerticesFromTriangulation(
        sidesFeet: List<Double>,
        diagonalsFeet: List<Double>
    ): List<Point2D> {
        val n = sidesFeet.size
        val vertices = ArrayList<Point2D>(n)

        try {
            // V0 at origin (0, 0)
            vertices.add(Point2D(0.0, 0.0))

            if (n == 3) {
                val s0 = sidesFeet[0]
                val s1 = sidesFeet[1]
                val s2 = sidesFeet[2]
                vertices.add(Point2D(s0, 0.0))

                val denom = 2.0 * s0 * s2
                val cosA = if (denom > EPSILON) {
                    ((s0 * s0 + s2 * s2 - s1 * s1) / denom).coerceIn(-1.0, 1.0)
                } else 0.0
                val sinA = sqrt(maxOf(0.0, 1.0 - cosA * cosA))
                val v2X = s2 * cosA
                val v2Y = s2 * sinA
                vertices.add(Point2D(v2X, v2Y))
                // Invert Y so Edge 0 (Side 1) sits at the TOP (North)
                val oriented = vertices.map { Point2D(it.x, -it.y) }
                return checkAndSanitizeVertices(oriented, n, sidesFeet.sum())
            }

            // For n >= 4:
            val s0 = sidesFeet[0]
            vertices.add(Point2D(s0, 0.0))

            val s1 = sidesFeet[1]
            val d0 = diagonalsFeet[0]
            val denom1 = 2.0 * s0 * s1
            val cosV1 = if (denom1 > EPSILON) {
                ((s0 * s0 + s1 * s1 - d0 * d0) / denom1).coerceIn(-1.0, 1.0)
            } else 0.0
            val sinV1 = sqrt(maxOf(0.0, 1.0 - cosV1 * cosV1))
            val v2X = s0 - s1 * cosV1
            val v2Y = s1 * sinV1
            vertices.add(Point2D(v2X, v2Y))

            var curDiagAngle = atan2(v2Y, v2X)

            for (k in 1 until n - 3) {
                val dPrev = diagonalsFeet[k - 1]
                val sideK = sidesFeet[k + 1]
                val dNext = diagonalsFeet[k]

                val denomK = 2.0 * dPrev * dNext
                val cosAtV0 = if (denomK > EPSILON) {
                    ((dPrev * dPrev + dNext * dNext - sideK * sideK) / denomK).coerceIn(-1.0, 1.0)
                } else 0.0
                val angleAtV0 = acos(cosAtV0)
                curDiagAngle += angleAtV0

                val vkX = dNext * cos(curDiagAngle)
                val vkY = dNext * sin(curDiagAngle)
                vertices.add(Point2D(vkX, vkY))
            }

            // Final vertex V_{n-1}
            val dLast = diagonalsFeet[n - 4]
            val sPrev = sidesFeet[n - 2]
            val sLast = sidesFeet[n - 1]

            val denomLast = 2.0 * dLast * sLast
            val cosAtV0Last = if (denomLast > EPSILON) {
                ((dLast * dLast + sLast * sLast - sPrev * sPrev) / denomLast).coerceIn(-1.0, 1.0)
            } else 0.0
            val angleAtV0Last = acos(cosAtV0Last)
            val finalAngle = curDiagAngle + angleAtV0Last

            val vFinalX = sLast * cos(finalAngle)
            val vFinalY = sLast * sin(finalAngle)
            vertices.add(Point2D(vFinalX, vFinalY))

            // Invert Y so Edge 0 (Side 1) sits at the TOP (North) with subsequent vertices extending downwards to South
            val oriented = vertices.map { Point2D(it.x, -it.y) }
            return checkAndSanitizeVertices(oriented, n, sidesFeet.sum())
        } catch (e: Exception) {
            return generateRegularPolygonVertices(n, sidesFeet.sum() / n)
        }
    }

    private fun checkAndSanitizeVertices(vertices: List<Point2D>, n: Int, perimeter: Double): List<Point2D> {
        val hasInvalid = vertices.any { it.x.isNaN() || it.y.isNaN() || it.x.isInfinite() || it.y.isInfinite() }
        return if (hasInvalid || vertices.size != n) {
            generateRegularPolygonVertices(n, perimeter / n)
        } else {
            vertices
        }
    }

    /**
     * Generate fallback regular polygon vertices if triangulation is incomplete
     */
    fun generateRegularPolygonVertices(n: Int, sideLength: Double): List<Point2D> {
        val safeSide = if (sideLength <= 0.0 || sideLength.isNaN()) 100.0 else sideLength
        val safeN = n.coerceAtLeast(3)
        val r = safeSide / (2.0 * sin(PI / safeN))
        // Start with Edge 0 (V0 -> V1) horizontal at the TOP (North)
        val startAngle = PI / 2.0 + PI / safeN
        val step = 2.0 * PI / safeN
        return (0 until safeN).map { i ->
            val angle = startAngle - i * step
            Point2D(r * cos(angle), r * sin(angle))
        }
    }

    private fun distance(p1: Point2D, p2: Point2D): Double {
        val dx = p1.x - p2.x
        val dy = p1.y - p2.y
        return sqrt(dx * dx + dy * dy)
    }

    /**
     * Check if any non-adjacent edges of the polygon intersect
     */
    fun isPolygonSelfIntersecting(pts: List<Point2D>): Boolean {
        val n = pts.size
        if (n < 4) return false

        for (i in 0 until n) {
            val a1 = pts[i]
            val a2 = pts[(i + 1) % n]

            for (j in i + 1 until n) {
                // Skip adjacent edges
                if (abs(i - j) <= 1 || (i == 0 && j == n - 1)) continue

                val b1 = pts[j]
                val b2 = pts[(j + 1) % n]

                if (segmentsIntersect(a1, a2, b1, b2)) {
                    return true
                }
            }
        }
        return false
    }

    private fun segmentsIntersect(p1: Point2D, p2: Point2D, p3: Point2D, p4: Point2D): Boolean {
        fun ccw(a: Point2D, b: Point2D, c: Point2D): Double {
            return (c.y - a.y) * (b.x - a.x) - (b.y - a.y) * (c.x - a.x)
        }

        val d1 = ccw(p3, p4, p1)
        val d2 = ccw(p3, p4, p2)
        val d3 = ccw(p1, p2, p3)
        val d4 = ccw(p1, p2, p4)

        if (((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) &&
            ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))
        ) {
            return true
        }

        return false
    }
}
