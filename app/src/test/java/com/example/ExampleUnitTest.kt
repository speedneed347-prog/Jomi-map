package com.example

import com.example.calculator.PolygonCalculator
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testWestBengalConversions() {
        val settings = ConversionSettings()

        // 1 Decimal = 435.6 sq ft
        val decimalVal = settings.convertFromSqFt(435.6, AreaUnit.DECIMAL)
        assertEquals(1.0, decimalVal, 0.0001)

        // 1 Katha = 720 sq ft
        val kathaVal = settings.convertFromSqFt(720.0, AreaUnit.KATHA)
        assertEquals(1.0, kathaVal, 0.0001)

        // 1 Bigha = 14,400 sq ft = 20 Katha
        val bighaVal = settings.convertFromSqFt(14400.0, AreaUnit.BIGHA)
        assertEquals(1.0, bighaVal, 0.0001)

        // 1 Acre = 43,560 sq ft
        val acreVal = settings.convertFromSqFt(43560.0, AreaUnit.ACRE)
        assertEquals(1.0, acreVal, 0.0001)

        // 1 Chatak = 45 sq ft
        val chatakVal = settings.convertFromSqFt(45.0, AreaUnit.CHATAK)
        assertEquals(1.0, chatakVal, 0.0001)

        // Traditional breakdown of 15,165 sq ft:
        // 1 Bigha (14400) + 1 Katha (720) + 1 Chatak (45) = 15,165 sq ft
        val breakdown = settings.toBighaKathaChatak(15165.0)
        assertEquals(1, breakdown.bigha)
        assertEquals(1, breakdown.katha)
        assertEquals(1, breakdown.chatak)
        assertEquals(0.0, breakdown.remainderSqFt, 0.01)
    }

    @Test
    fun testShoelaceCoordinates() {
        // Square 100ft x 100ft
        val square = listOf(
            Point2D(0.0, 0.0),
            Point2D(100.0, 0.0),
            Point2D(100.0, 100.0),
            Point2D(0.0, 100.0)
        )
        val res = PolygonCalculator.calculateByCoordinates(square)
        assertTrue(res.isValid)
        assertTrue(res.isExact)
        assertEquals(10000.0, res.areaSqFt, 0.001)
        assertEquals(400.0, res.perimeterFt, 0.001)
    }

    @Test
    fun testHeronTriangulationRectangle() {
        // 30 x 40 rectangle, split by diagonal of 50
        // Tri 1: 30, 40, 50 (area = 600)
        // Tri 2: 30, 40, 50 (area = 600)
        // Total area = 1200
        val sides = listOf(30.0, 40.0, 30.0, 40.0)
        val diags = listOf(50.0)

        val res = PolygonCalculator.calculateByTriangulation(sides, diags)
        assertTrue(res.isValid)
        assertTrue(res.isExact)
        assertEquals(1200.0, res.areaSqFt, 0.01)
        assertEquals(140.0, res.perimeterFt, 0.01)
    }

    @Test
    fun testTriangleInequalityRejection() {
        // Impossible triangle: 10, 10, 50
        val sides = listOf(10.0, 10.0, 50.0)
        val res = PolygonCalculator.calculateByTriangulation(sides, emptyList())
        assertFalse(res.isValid)
        assertTrue(res.errors.isNotEmpty())
    }

    @Test
    fun testSelfIntersectingPolygonDetection() {
        // Figure 8 polygon (self-intersecting)
        val bowtie = listOf(
            Point2D(0.0, 0.0),
            Point2D(100.0, 100.0),
            Point2D(100.0, 0.0),
            Point2D(0.0, 100.0)
        )
        val isSelf = PolygonCalculator.isPolygonSelfIntersecting(bowtie)
        assertTrue(isSelf)
    }

    @Test
    fun testBengaliNumeralParsing() {
        val parsed = LanguageManager.parseLocalDouble("৫০.৫")
        assertNotNull(parsed)
        assertEquals(50.5, parsed!!, 0.001)

        val side = SideMeasurement(index = 0, lengthText = "১০০", unit = LengthUnit.FEET)
        assertTrue(side.isValid)
        assertEquals(100.0, side.lengthInFeet, 0.001)
    }

    @Test
    fun testGpsSurveyCalculation() {
        val simPts = listOf(
            com.example.calculator.GpsSurveyCalculator.getSimulatedPoint(0),
            com.example.calculator.GpsSurveyCalculator.getSimulatedPoint(1),
            com.example.calculator.GpsSurveyCalculator.getSimulatedPoint(2),
            com.example.calculator.GpsSurveyCalculator.getSimulatedPoint(3)
        )
        val res = com.example.calculator.GpsSurveyCalculator.calculateGpsSurvey(
            simPts,
            "Test Plot",
            AppLanguage.BENGALI
        )
        assertTrue(res.isValid)
        assertEquals(4, res.sidesCount)
        assertTrue(res.areaSqFt > 0.0)
        assertTrue(res.perimeterFt > 0.0)
        assertEquals(CalculationMethod.GPS_WALK, res.method)

        val csv = com.example.calculator.GpsSurveyCalculator.exportToCsv(simPts, "Test Plot", res.areaSqFt)
        assertTrue(csv.contains("Latitude"))
        assertTrue(csv.contains("P1"))

        val geoJson = com.example.calculator.GpsSurveyCalculator.exportToGeoJson(simPts, "Test Plot")
        assertTrue(geoJson.contains("FeatureCollection"))
        assertTrue(geoJson.contains("Polygon"))
    }
}
