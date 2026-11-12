package com.example.viewmodel

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.calculator.GpsSurveyCalculator
import com.example.calculator.PolygonCalculator
import com.example.data.AppDatabase
import com.example.data.LandCalculationEntity
import com.example.model.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

class LandCalculatorViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val dao = db.landCalculationDao()

    // 3 Main Survey Modes: Manual, GPS Walk & Measure, Coordinate-Based
    private val _surveyMode = MutableStateFlow(SurveyMode.MANUAL)
    val surveyMode: StateFlow<SurveyMode> = _surveyMode.asStateFlow()

    // UI Navigation State
    private val _currentStep = MutableStateFlow(1) // 1 to 5
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _activeTab = MutableStateFlow(0) // 0: Calculator, 1: History, 2: Settings
    val activeTab: StateFlow<Int> = _activeTab.asStateFlow()

    // GPS Walk & Measure State
    private val _gpsPoints = MutableStateFlow<List<GpsSurveyPoint>>(emptyList())
    val gpsPoints: StateFlow<List<GpsSurveyPoint>> = _gpsPoints.asStateFlow()

    private val _gpsUndoStack = mutableListOf<List<GpsSurveyPoint>>()
    private val _gpsRedoStack = mutableListOf<List<GpsSurveyPoint>>()

    private val _currentGpsLocation = MutableStateFlow<Location?>(null)
    val currentGpsLocation: StateFlow<Location?> = _currentGpsLocation.asStateFlow()

    private val _isGpsSatelliteMode = MutableStateFlow(true)
    val isGpsSatelliteMode: StateFlow<Boolean> = _isGpsSatelliteMode.asStateFlow()

    private val _isGpsSurveyCompleted = MutableStateFlow(false)
    val isGpsSurveyCompleted: StateFlow<Boolean> = _isGpsSurveyCompleted.asStateFlow()

    private val _isSimulatingGps = MutableStateFlow(false)
    val isSimulatingGps: StateFlow<Boolean> = _isSimulatingGps.asStateFlow()

    private val _isAveragingSamples = MutableStateFlow(false)
    val isAveragingSamples: StateFlow<Boolean> = _isAveragingSamples.asStateFlow()

    private val _sampleAveragingProgress = MutableStateFlow(0f)
    val sampleAveragingProgress: StateFlow<Float> = _sampleAveragingProgress.asStateFlow()

    // Language & Theme
    private val _language = MutableStateFlow(AppLanguage.BENGALI) // Default to Bengali for WB users
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _isDarkMode = MutableStateFlow(false)
    val isDarkMode: StateFlow<Boolean> = _isDarkMode.asStateFlow()

    // Land Data
    private val _sidesCount = MutableStateFlow(4)
    val sidesCount: StateFlow<Int> = _sidesCount.asStateFlow()

    private val _defaultUnit = MutableStateFlow(LengthUnit.FEET)
    val defaultUnit: StateFlow<LengthUnit> = _defaultUnit.asStateFlow()

    private val _primaryOutputUnit = MutableStateFlow(AreaUnit.DECIMAL)
    val primaryOutputUnit: StateFlow<AreaUnit> = _primaryOutputUnit.asStateFlow()

    private val _sides = MutableStateFlow<List<SideMeasurement>>(emptyList())
    val sides: StateFlow<List<SideMeasurement>> = _sides.asStateFlow()

    private val _method = MutableStateFlow(CalculationMethod.TRIANGULATION)
    val method: StateFlow<CalculationMethod> = _method.asStateFlow()

    private val _diagonals = MutableStateFlow<List<DiagonalMeasurement>>(emptyList())
    val diagonals: StateFlow<List<DiagonalMeasurement>> = _diagonals.asStateFlow()

    private val _coordinates = MutableStateFlow<List<CoordinateInput>>(emptyList())
    val coordinates: StateFlow<List<CoordinateInput>> = _coordinates.asStateFlow()

    private val _angles = MutableStateFlow<List<AngleInput>>(emptyList())
    val angles: StateFlow<List<AngleInput>> = _angles.asStateFlow()

    private val _calculationResult = MutableStateFlow(CalculationResult())
    val calculationResult: StateFlow<CalculationResult> = _calculationResult.asStateFlow()

    private val _conversionSettings = MutableStateFlow(ConversionSettings())
    val conversionSettings: StateFlow<ConversionSettings> = _conversionSettings.asStateFlow()

    // History Flow
    private val _history = MutableStateFlow<List<LandCalculationEntity>>(emptyList())
    val history: StateFlow<List<LandCalculationEntity>> = _history.asStateFlow()

    // Plot Metadata Form
    private val _plotName = MutableStateFlow("")
    val plotName: StateFlow<String> = _plotName.asStateFlow()

    private val _ownerName = MutableStateFlow("")
    val ownerName: StateFlow<String> = _ownerName.asStateFlow()

    private val _mouzaOrKhatian = MutableStateFlow("")
    val mouzaOrKhatian: StateFlow<String> = _mouzaOrKhatian.asStateFlow()

    private val _surveyNotes = MutableStateFlow("")
    val surveyNotes: StateFlow<String> = _surveyNotes.asStateFlow()

    private val _savedSuccessMessage = MutableStateFlow<String?>(null)
    val savedSuccessMessage: StateFlow<String?> = _savedSuccessMessage.asStateFlow()

    init {
        initSides(4, LengthUnit.FEET)
        viewModelScope.launch {
            dao.getAllCalculations().collectLatest { list ->
                _history.value = list
            }
        }
    }

    fun setStep(step: Int) {
        _currentStep.value = step.coerceIn(1, 5)
        if (step == 5) {
            calculateNow()
        }
    }

    fun setActiveTab(tab: Int) {
        _activeTab.value = tab
    }

    fun toggleLanguage() {
        _language.value = _language.value.toggle()
    }

    fun toggleDarkMode() {
        _isDarkMode.value = !_isDarkMode.value
    }

    fun setPlotMetadata(name: String, owner: String, mouza: String, notes: String) {
        _plotName.value = name
        _ownerName.value = owner
        _mouzaOrKhatian.value = mouza
        _surveyNotes.value = notes
    }

    fun setConversionSettings(newSettings: ConversionSettings) {
        _conversionSettings.value = newSettings
        recalculate()
    }

    fun setPrimaryOutputUnit(unit: AreaUnit) {
        _primaryOutputUnit.value = unit
    }

    fun setCalculationMethod(newMethod: CalculationMethod) {
        _method.value = newMethod
        recalculate()
    }

    fun setDefaultUnit(unit: LengthUnit) {
        _defaultUnit.value = unit
        // update unit for sides that haven't been manually altered
        _sides.value = _sides.value.map { it.copy(unit = unit) }
        _diagonals.value = _diagonals.value.map { it.copy(unit = unit) }
        _coordinates.value = _coordinates.value.map { it.copy(unit = unit) }
        recalculate()
    }

    fun setSidesCount(count: Int) {
        val validCount = count.coerceIn(3, 100)
        _sidesCount.value = validCount
        initSides(validCount, _defaultUnit.value)
        recalculate()
    }

    fun addSide() {
        val current = _sidesCount.value
        if (current < 100) {
            setSidesCount(current + 1)
        }
    }

    fun removeSide() {
        val current = _sidesCount.value
        if (current > 3) {
            setSidesCount(current - 1)
        }
    }

    private fun initSides(count: Int, unit: LengthUnit) {
        val currentSides = _sides.value
        val newSides = (0 until count).map { i ->
            if (i < currentSides.size) currentSides[i]
            else SideMeasurement(
                index = i,
                lengthText = "",
                unit = unit,
                direction = CompassDirection.defaultForIndex(i, count)
            )
        }
        _sides.value = newSides

        // Diagonals: N - 3 diagonals required for triangulation from vertex 0
        val neededDiagonals = maxOf(0, count - 3)
        val currentDiags = _diagonals.value
        val newDiags = (0 until neededDiagonals).map { i ->
            if (i < currentDiags.size) currentDiags[i]
            else DiagonalMeasurement(fromVertex = 0, toVertex = i + 2, lengthText = "", unit = unit)
        }
        _diagonals.value = newDiags

        // Coordinates: N vertices
        val currentCoords = _coordinates.value
        val newCoords = (0 until count).map { i ->
            if (i < currentCoords.size) currentCoords[i]
            else CoordinateInput(index = i, xText = "", yText = "", unit = unit)
        }
        _coordinates.value = newCoords

        // Angles: N angles
        val currentAngles = _angles.value
        val newAngles = (0 until count).map { i ->
            if (i < currentAngles.size) currentAngles[i]
            else AngleInput(index = i, angleDegreesText = "")
        }
        _angles.value = newAngles
    }

    fun updateSide(index: Int, text: String, unit: LengthUnit? = null) {
        val list = _sides.value.toMutableList()
        if (index in list.indices) {
            val current = list[index]
            list[index] = current.copy(
                lengthText = text,
                unit = unit ?: current.unit
            )
            _sides.value = list
            recalculate()
        }
    }

    fun updateSideDirection(index: Int, direction: CompassDirection, customLabel: String = "") {
        val list = _sides.value.toMutableList()
        if (index in list.indices) {
            val current = list[index]
            list[index] = current.copy(
                direction = direction,
                customDirectionLabel = customLabel
            )
            _sides.value = list
            recalculate()
        }
    }

    fun updateDiagonal(index: Int, text: String, unit: LengthUnit? = null) {
        val list = _diagonals.value.toMutableList()
        if (index in list.indices) {
            val current = list[index]
            list[index] = current.copy(
                lengthText = text,
                unit = unit ?: current.unit
            )
            _diagonals.value = list
            recalculate()
        }
    }

    fun updateCoordinate(index: Int, xText: String, yText: String, unit: LengthUnit? = null) {
        val list = _coordinates.value.toMutableList()
        if (index in list.indices) {
            val current = list[index]
            list[index] = current.copy(
                xText = xText,
                yText = yText,
                unit = unit ?: current.unit
            )
            _coordinates.value = list
            recalculate()
        }
    }

    fun updateCoordinateGps(index: Int, lat: Double, lon: Double) {
        val list = _coordinates.value.toMutableList()
        if (index in list.indices) {
            val current = list[index]
            list[index] = current.copy(
                latText = String.format("%.6f", lat),
                lonText = String.format("%.6f", lon),
                isGpsBased = true
            )
            _coordinates.value = list

            // Recompute local X, Y from all GPS-based coordinates
            val gpsPairs = list.mapNotNull {
                val la = LanguageManager.parseLocalDouble(it.latText)
                val lo = LanguageManager.parseLocalDouble(it.lonText)
                if (la != null && lo != null) Pair(la, lo) else null
            }

            if (gpsPairs.size == list.size) {
                val localPts = PolygonCalculator.gpsToLocalFeet(gpsPairs)
                localPts.forEachIndexed { i, pt ->
                    list[i] = list[i].copy(
                        xText = String.format(Locale.US, "%.2f", pt.x),
                        yText = String.format(Locale.US, "%.2f", pt.y),
                        unit = LengthUnit.FEET
                    )
                }
                _coordinates.value = list
            }

            recalculate()
        }
    }

    fun updateAngle(index: Int, text: String) {
        val list = _angles.value.toMutableList()
        if (index in list.indices) {
            list[index] = list[index].copy(angleDegreesText = text)
            _angles.value = list
            recalculate()
        }
    }

    fun calculateNow() {
        recalculate()
    }

    private fun recalculate() {
        val n = _sidesCount.value
        val sidesFeet = _sides.value.map { it.lengthInFeet }
        val isBn = _language.value == AppLanguage.BENGALI

        val sideDirs = _sides.value.map { it.getDisplayName(if (isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH) }

        val res = when (_method.value) {
            CalculationMethod.TRIANGULATION -> {
                val diagsFeet = _diagonals.value.map { it.lengthInFeet }
                val hasAllSides = sidesFeet.all { it > 0.0 }
                val neededDiags = n - 3
                val hasAllDiags = if (neededDiags == 0) true else (diagsFeet.size >= neededDiags && diagsFeet.all { it > 0.0 })

                if (hasAllSides && hasAllDiags) {
                    PolygonCalculator.calculateByTriangulation(sidesFeet, diagsFeet)
                } else if (hasAllSides && n == 4) {
                    // Fallback to average method with warning when 4 sides are filled but no diagonal
                    PolygonCalculator.calculateAverageMethod4Sides(sidesFeet)
                } else {
                    val missingMsg = if (isBn) {
                        if (!hasAllSides) "অনুগ্রহ করে সব বাহুর মাপ পূরণ করুন।"
                        else "ক্ষেত্রফল নিখুঁতভাবে মাপতে প্রয়োজনীয় $neededDiags টি কর্ণের মাপ দিন।"
                    } else {
                        if (!hasAllSides) "Please enter valid lengths for all $n sides."
                        else "Please provide all required $neededDiags diagonal(s) to calculate exact area."
                    }
                    CalculationResult(
                        isValid = false,
                        method = CalculationMethod.TRIANGULATION,
                        sidesCount = n,
                        errors = listOf(missingMsg)
                    )
                }
            }
            CalculationMethod.COORDINATES -> {
                val coordsList = _coordinates.value
                val hasAll = coordsList.all { it.xText.isNotBlank() && it.yText.isNotBlank() && it.isValid }
                if (hasAll && coordsList.size >= 3) {
                    val pts = coordsList.map { Point2D(x = it.xInFeet, y = it.yInFeet) }
                    PolygonCalculator.calculateByCoordinates(pts)
                } else {
                    val msg = if (isBn) "অনুগ্রহ করে সব শীর্ষবিন্দুর X, Y স্থানাঙ্ক বা GPS পয়েন্ট পূরণ করুন।" else "Please fill valid (X, Y) coordinates or GPS points for all $n vertices."
                    CalculationResult(
                        isValid = false,
                        method = CalculationMethod.COORDINATES,
                        sidesCount = n,
                        errors = listOf(msg)
                    )
                }
            }
            CalculationMethod.ANGLES -> {
                val anglesList = _angles.value
                val hasAllSides = sidesFeet.all { it > 0.0 }
                val hasAllAngles = anglesList.all { it.angleDegreesText.isNotBlank() && it.angleDegrees > 0.0 }
                if (hasAllSides && hasAllAngles) {
                    val anglesDeg = anglesList.map { it.angleDegrees }
                    PolygonCalculator.calculateByAngles(sidesFeet, anglesDeg)
                } else {
                    val msg = if (isBn) "অনুগ্রহ করে সব বাহু এবং অভ্যন্তরীণ কোণের মান পূরণ করুন।" else "Please enter valid lengths for all $n sides and all interior angles."
                    CalculationResult(
                        isValid = false,
                        method = CalculationMethod.ANGLES,
                        sidesCount = n,
                        errors = listOf(msg)
                    )
                }
            }
            CalculationMethod.AVERAGE_APPROX -> {
                val hasAllSides = sidesFeet.all { it > 0.0 }
                if (hasAllSides && n == 4) {
                    PolygonCalculator.calculateAverageMethod4Sides(sidesFeet)
                } else {
                    val msg = if (isBn) "গড় (Gawd) পদ্ধতি কেবল ৪ বাহুর জমির জন্য প্রযোজ্য এবং সব বাহুর মাপ আবশ্যক।" else "Gawd average method is only suitable for 4-sided plots with all 4 sides measured."
                    CalculationResult(
                        isValid = false,
                        method = CalculationMethod.AVERAGE_APPROX,
                        sidesCount = n,
                        errors = listOf(msg)
                    )
                }
            }
            CalculationMethod.GPS_WALK -> {
                if (_gpsPoints.value.size >= 3) {
                    GpsSurveyCalculator.calculateGpsSurvey(_gpsPoints.value, _plotName.value, _language.value)
                } else {
                    val msg = if (isBn) "হেঁটে জমি মাপতে কমপক্ষে ৩টি কোণ চিহ্নিত করুন।" else "Mark at least 3 boundary corners."
                    CalculationResult(
                        isValid = false,
                        method = CalculationMethod.GPS_WALK,
                        sidesCount = _gpsPoints.value.size,
                        errors = listOf(msg),
                        gpsPoints = _gpsPoints.value
                    )
                }
            }
        }

        val computedSideDirs = if (res.vertices.size >= 3) {
            val polyCx = res.vertices.map { it.x }.average()
            val polyCy = res.vertices.map { it.y }.average()
            val updatedSides = _sides.value.mapIndexed { idx, side ->
                if (side.customDirectionLabel.isBlank()) {
                    val p1 = res.vertices[idx % res.vertices.size]
                    val p2 = res.vertices[(idx + 1) % res.vertices.size]
                    val dir = calculateEdgeDirection(p1, p2, polyCx, polyCy)
                    side.copy(direction = dir)
                } else {
                    side
                }
            }
            _sides.value = updatedSides

            updatedSides.map { it.getDisplayName(if (isBn) AppLanguage.BENGALI else AppLanguage.ENGLISH) }
        } else {
            sideDirs
        }

        _calculationResult.value = res.copy(sideDirections = computedSideDirs)
    }

    // Save calculation to Room
    fun saveCalculation() {
        val result = _calculationResult.value
        if (!result.isValid) return

        val pName = _plotName.value.ifBlank { "Plot #${(100..999).random()}" }
        val serialized = serializeInputs()

        viewModelScope.launch {
            val entity = LandCalculationEntity(
                plotName = pName,
                ownerName = _ownerName.value,
                mouzaOrKhatian = _mouzaOrKhatian.value,
                sidesCount = _sidesCount.value,
                method = _method.value.name,
                areaSqFt = result.areaSqFt,
                perimeterFt = result.perimeterFt,
                primaryUnit = _primaryOutputUnit.value.name,
                notes = _surveyNotes.value,
                isExact = result.isExact,
                serializedData = serialized
            )
            dao.insertCalculation(entity)
            _savedSuccessMessage.value = "Saved successfully!"
        }
    }

    fun clearSavedSuccessMessage() {
        _savedSuccessMessage.value = null
    }

    fun renameCalculation(id: Long, newName: String) {
        viewModelScope.launch {
            dao.renameCalculation(id, newName)
        }
    }

    fun deleteCalculation(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearAll()
        }
    }

    // Load from history
    fun loadCalculation(entity: LandCalculationEntity) {
        _plotName.value = entity.plotName
        _ownerName.value = entity.ownerName
        _mouzaOrKhatian.value = entity.mouzaOrKhatian
        _surveyNotes.value = entity.notes
        _sidesCount.value = entity.sidesCount

        try {
            _method.value = CalculationMethod.valueOf(entity.method)
        } catch (e: Exception) {
            _method.value = CalculationMethod.TRIANGULATION
        }

        try {
            _primaryOutputUnit.value = AreaUnit.valueOf(entity.primaryUnit)
        } catch (e: Exception) {
            _primaryOutputUnit.value = AreaUnit.DECIMAL
        }

        // Deserialize inputs
        deserializeInputs(entity.serializedData, entity.sidesCount)

        _activeTab.value = 0
        _currentStep.value = 5 // Go to Results directly
        recalculate()
    }

    private fun serializeInputs(): String {
        val obj = JSONObject()
        val sidesArr = JSONArray()
        _sides.value.forEach { s ->
            val sObj = JSONObject()
            sObj.put("index", s.index)
            sObj.put("length", s.lengthText)
            sObj.put("unit", s.unit.name)
            sObj.put("direction", s.direction.name)
            sObj.put("customDir", s.customDirectionLabel)
            sidesArr.put(sObj)
        }
        obj.put("sides", sidesArr)

        val diagsArr = JSONArray()
        _diagonals.value.forEach { d ->
            val dObj = JSONObject()
            dObj.put("from", d.fromVertex)
            dObj.put("to", d.toVertex)
            dObj.put("length", d.lengthText)
            dObj.put("unit", d.unit.name)
            diagsArr.put(dObj)
        }
        obj.put("diagonals", diagsArr)

        val coordsArr = JSONArray()
        _coordinates.value.forEach { c ->
            val cObj = JSONObject()
            cObj.put("index", c.index)
            cObj.put("x", c.xText)
            cObj.put("y", c.yText)
            cObj.put("unit", c.unit.name)
            cObj.put("lat", c.latText)
            cObj.put("lon", c.lonText)
            coordsArr.put(cObj)
        }
        obj.put("coordinates", coordsArr)

        val anglesArr = JSONArray()
        _angles.value.forEach { a ->
            val aObj = JSONObject()
            aObj.put("index", a.index)
            aObj.put("angle", a.angleDegreesText)
            anglesArr.put(aObj)
        }
        obj.put("angles", anglesArr)

        val gpsArr = JSONArray()
        _gpsPoints.value.forEach { p ->
            val pObj = JSONObject()
            pObj.put("idx", p.pointIndex)
            pObj.put("lat", p.latitude)
            pObj.put("lon", p.longitude)
            pObj.put("acc", p.accuracyMeters.toDouble())
            pObj.put("alt", p.altitudeMeters)
            pObj.put("time", p.timestamp)
            pObj.put("notes", p.notes)
            gpsArr.put(pObj)
        }
        obj.put("gpsPoints", gpsArr)
        obj.put("surveyMode", _surveyMode.value.name)

        return obj.toString()
    }

    private fun deserializeInputs(jsonStr: String, count: Int) {
        if (jsonStr.isBlank()) {
            initSides(count, _defaultUnit.value)
            return
        }
        try {
            val obj = JSONObject(jsonStr)

            val modeStr = obj.optString("surveyMode", SurveyMode.MANUAL.name)
            try {
                _surveyMode.value = SurveyMode.valueOf(modeStr)
            } catch (e: Exception) {
                _surveyMode.value = SurveyMode.MANUAL
            }

            val gpsArr = obj.optJSONArray("gpsPoints")
            if (gpsArr != null) {
                val list = mutableListOf<GpsSurveyPoint>()
                for (i in 0 until gpsArr.length()) {
                    val pObj = gpsArr.getJSONObject(i)
                    list.add(
                        GpsSurveyPoint(
                            pointIndex = pObj.optInt("idx", i + 1),
                            latitude = pObj.optDouble("lat", 0.0),
                            longitude = pObj.optDouble("lon", 0.0),
                            accuracyMeters = pObj.optDouble("acc", 2.0).toFloat(),
                            altitudeMeters = pObj.optDouble("alt", 0.0),
                            timestamp = pObj.optLong("time", System.currentTimeMillis()),
                            notes = pObj.optString("notes", "")
                        )
                    )
                }
                _gpsPoints.value = list
                if (list.size >= 3) {
                    _isGpsSurveyCompleted.value = true
                }
            }

            val sidesArr = obj.optJSONArray("sides")
            if (sidesArr != null) {
                val list = mutableListOf<SideMeasurement>()
                for (i in 0 until sidesArr.length()) {
                    val sObj = sidesArr.getJSONObject(i)
                    val dirName = sObj.optString("direction", "")
                    val dirEnum = try { CompassDirection.valueOf(dirName) } catch (e: Exception) { CompassDirection.defaultForIndex(sObj.getInt("index"), count) }
                    list.add(
                        SideMeasurement(
                            index = sObj.getInt("index"),
                            lengthText = sObj.optString("length", ""),
                            unit = LengthUnit.valueOf(sObj.optString("unit", "FEET")),
                            direction = dirEnum,
                            customDirectionLabel = sObj.optString("customDir", "")
                        )
                    )
                }
                _sides.value = list
            }

            val diagsArr = obj.optJSONArray("diagonals")
            if (diagsArr != null) {
                val list = mutableListOf<DiagonalMeasurement>()
                for (i in 0 until diagsArr.length()) {
                    val dObj = diagsArr.getJSONObject(i)
                    list.add(
                        DiagonalMeasurement(
                            fromVertex = dObj.getInt("from"),
                            toVertex = dObj.getInt("to"),
                            lengthText = dObj.optString("length", ""),
                            unit = LengthUnit.valueOf(dObj.optString("unit", "FEET"))
                        )
                    )
                }
                _diagonals.value = list
            }

            val coordsArr = obj.optJSONArray("coordinates")
            if (coordsArr != null) {
                val list = mutableListOf<CoordinateInput>()
                for (i in 0 until coordsArr.length()) {
                    val cObj = coordsArr.getJSONObject(i)
                    list.add(
                        CoordinateInput(
                            index = cObj.getInt("index"),
                            xText = cObj.optString("x", ""),
                            yText = cObj.optString("y", ""),
                            unit = LengthUnit.valueOf(cObj.optString("unit", "FEET")),
                            latText = cObj.optString("lat", ""),
                            lonText = cObj.optString("lon", "")
                        )
                    )
                }
                _coordinates.value = list
            }

            val anglesArr = obj.optJSONArray("angles")
            if (anglesArr != null) {
                val list = mutableListOf<AngleInput>()
                for (i in 0 until anglesArr.length()) {
                    val aObj = anglesArr.getJSONObject(i)
                    list.add(
                        AngleInput(
                            index = aObj.getInt("index"),
                            angleDegreesText = aObj.optString("angle", "")
                        )
                    )
                }
                _angles.value = list
            }
        } catch (e: Exception) {
            e.printStackTrace()
            initSides(count, _defaultUnit.value)
        }
    }

    // ------------------------------------------------------------------------
    // GPS Walk & Measure Survey Methods
    // ------------------------------------------------------------------------

    fun setSurveyMode(mode: SurveyMode) {
        _surveyMode.value = mode
        when (mode) {
            SurveyMode.MANUAL -> {
                if (_method.value == CalculationMethod.GPS_WALK) {
                    _method.value = CalculationMethod.TRIANGULATION
                }
            }
            SurveyMode.GPS_WALK -> {
                _method.value = CalculationMethod.GPS_WALK
            }
            SurveyMode.COORDINATE -> {
                _method.value = CalculationMethod.COORDINATES
            }
        }
    }

    fun updateCurrentLocation(loc: Location) {
        _currentGpsLocation.value = loc
    }

    fun toggleGpsSatelliteMode() {
        _isGpsSatelliteMode.value = !_isGpsSatelliteMode.value
    }

    fun toggleGpsSimulation() {
        _isSimulatingGps.value = !_isSimulatingGps.value
    }

    fun markCornerPoint(loc: Location? = null, onFinish: (() -> Unit)? = null) {
        viewModelScope.launch {
            _isAveragingSamples.value = true
            _sampleAveragingProgress.value = 0.15f

            // Multi-sample averaging simulation/collection for jitter reduction
            for (i in 1..4) {
                delay(180)
                _sampleAveragingProgress.value = 0.2f + (i * 0.2f)
            }

            val targetLoc = loc ?: _currentGpsLocation.value
            val nextIdx = _gpsPoints.value.size + 1

            val newPt = if (_isSimulatingGps.value || targetLoc == null) {
                GpsSurveyCalculator.getSimulatedPoint(nextIdx - 1)
            } else {
                GpsSurveyPoint(
                    pointIndex = nextIdx,
                    latitude = targetLoc.latitude,
                    longitude = targetLoc.longitude,
                    accuracyMeters = targetLoc.accuracy.coerceAtLeast(1.0f),
                    altitudeMeters = targetLoc.altitude,
                    timestamp = System.currentTimeMillis()
                )
            }

            // Save undo state
            _gpsUndoStack.add(_gpsPoints.value.toList())
            _gpsRedoStack.clear()

            _gpsPoints.value = _gpsPoints.value + newPt
            _isAveragingSamples.value = false
            _sampleAveragingProgress.value = 0f
            onFinish?.invoke()
        }
    }

    fun undoGpsPoint() {
        if (_gpsUndoStack.isNotEmpty()) {
            val previous = _gpsUndoStack.removeAt(_gpsUndoStack.lastIndex)
            _gpsRedoStack.add(_gpsPoints.value.toList())
            _gpsPoints.value = previous
            _isGpsSurveyCompleted.value = false
        } else if (_gpsPoints.value.isNotEmpty()) {
            _gpsRedoStack.add(_gpsPoints.value.toList())
            _gpsPoints.value = _gpsPoints.value.dropLast(1)
            _isGpsSurveyCompleted.value = false
        }
    }

    fun redoGpsPoint() {
        if (_gpsRedoStack.isNotEmpty()) {
            val next = _gpsRedoStack.removeAt(_gpsRedoStack.lastIndex)
            _gpsUndoStack.add(_gpsPoints.value.toList())
            _gpsPoints.value = next
        }
    }

    fun deleteGpsPoint(index: Int) {
        if (index in _gpsPoints.value.indices) {
            _gpsUndoStack.add(_gpsPoints.value.toList())
            val updated = _gpsPoints.value.filterIndexed { i, _ -> i != index }
                .mapIndexed { i, pt -> pt.copy(pointIndex = i + 1) }
            _gpsPoints.value = updated
        }
    }

    fun editGpsPoint(index: Int, lat: Double, lon: Double, notes: String = "") {
        if (index in _gpsPoints.value.indices) {
            _gpsUndoStack.add(_gpsPoints.value.toList())
            val updated = _gpsPoints.value.toMutableList()
            updated[index] = updated[index].copy(latitude = lat, longitude = lon, notes = notes)
            _gpsPoints.value = updated
        }
    }

    fun completeGpsSurvey() {
        if (_gpsPoints.value.size >= 3) {
            _isGpsSurveyCompleted.value = true
            _method.value = CalculationMethod.GPS_WALK
            _sidesCount.value = _gpsPoints.value.size
            recalculate()
            _currentStep.value = 5 // Go to Results View
        }
    }

    fun resetGpsSurvey() {
        _gpsUndoStack.add(_gpsPoints.value.toList())
        _gpsPoints.value = emptyList()
        _isGpsSurveyCompleted.value = false
    }

    fun resetCalculator() {
        _currentStep.value = 1
        _sidesCount.value = 4
        _plotName.value = ""
        _ownerName.value = ""
        _mouzaOrKhatian.value = ""
        _surveyNotes.value = ""
        initSides(4, _defaultUnit.value)
        _calculationResult.value = CalculationResult()
        _gpsPoints.value = emptyList()
        _isGpsSurveyCompleted.value = false
    }
}
