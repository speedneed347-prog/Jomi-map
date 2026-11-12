package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.GpsCaptureDialog
import com.example.viewmodel.LandCalculatorViewModel

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun CalculatorScreen(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val currentStep by viewModel.currentStep.collectAsState()
    val sidesCount by viewModel.sidesCount.collectAsState()
    val defaultUnit by viewModel.defaultUnit.collectAsState()
    val sides by viewModel.sides.collectAsState()
    val method by viewModel.method.collectAsState()
    val diagonals by viewModel.diagonals.collectAsState()
    val coordinates by viewModel.coordinates.collectAsState()
    val angles by viewModel.angles.collectAsState()
    val calculationResult by viewModel.calculationResult.collectAsState()

    val strings = AppStrings(lang)
    var gpsCaptureVertexIndex by remember { mutableStateOf<Int?>(null) }

    val surveyMode by viewModel.surveyMode.collectAsState()
    val isBn = lang == AppLanguage.BENGALI

    Column(modifier = modifier.fillMaxSize()) {
        // Mode Selector: Manual | GPS Walk & Measure | Coordinate
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            PrimaryTabRow(
                selectedTabIndex = when (surveyMode) {
                    SurveyMode.MANUAL -> 0
                    SurveyMode.GPS_WALK -> 1
                    SurveyMode.COORDINATE -> 2
                },
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = surveyMode == SurveyMode.MANUAL,
                    onClick = {
                        viewModel.setSurveyMode(SurveyMode.MANUAL)
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Straighten, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "হাতে বাহু পরিমাপ" else "Manual", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("survey_mode_manual_tab")
                )
                Tab(
                    selected = surveyMode == SurveyMode.GPS_WALK,
                    onClick = {
                        viewModel.setSurveyMode(SurveyMode.GPS_WALK)
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DirectionsWalk, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "হেঁটে GPS" else "GPS Walk", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("survey_mode_gps_walk_tab")
                )
                Tab(
                    selected = surveyMode == SurveyMode.COORDINATE,
                    onClick = {
                        viewModel.setSurveyMode(SurveyMode.COORDINATE)
                    },
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "স্থানাঙ্ক / দাগ" else "Coordinates", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    },
                    modifier = Modifier.testTag("survey_mode_coordinate_tab")
                )
            }
        }

        when (surveyMode) {
            SurveyMode.GPS_WALK -> {
                if (currentStep == 5) {
                    ResultsView(
                        viewModel = viewModel,
                        lang = lang,
                        onBackToInputs = { viewModel.setStep(1) }
                    )
                } else {
                    GpsWalkMeasureScreen(
                        viewModel = viewModel,
                        lang = lang,
                        onViewFullResults = { viewModel.setStep(5) }
                    )
                }
            }
            SurveyMode.COORDINATE -> {
                if (currentStep == 5) {
                    ResultsView(
                        viewModel = viewModel,
                        lang = lang,
                        onBackToInputs = { viewModel.setStep(1) }
                    )
                } else {
                    CoordinateMeasureScreen(
                        viewModel = viewModel,
                        lang = lang,
                        onCalculate = { viewModel.setStep(5) }
                    )
                }
            }
            SurveyMode.MANUAL -> {
                // Step progress header
                StepProgressIndicator(
                    currentStep = currentStep,
                    lang = lang,
                    onStepClicked = { step -> viewModel.setStep(step) }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Box(modifier = Modifier.weight(1f)) {
                    when (currentStep) {
                        1 -> Step1SidesCount(
                            sidesCount = sidesCount,
                            lang = lang,
                            onSidesCountChange = { viewModel.setSidesCount(it) },
                            onNext = { viewModel.setStep(2) }
                        )
                        2 -> Step2SideLengths(
                            sides = sides,
                            defaultUnit = defaultUnit,
                            lang = lang,
                            onUpdateSide = { idx, text, u -> viewModel.updateSide(idx, text, u) },
                            onUpdateSideDirection = { idx, dir -> viewModel.updateSideDirection(idx, dir) },
                            onSetDefaultUnit = { viewModel.setDefaultUnit(it) },
                            onAddSide = { viewModel.addSide() },
                            onRemoveSide = { viewModel.removeSide() },
                            onNext = { viewModel.setStep(3) },
                            onBack = { viewModel.setStep(1) }
                        )
                        3 -> Step3SelectMethod(
                            selectedMethod = method,
                            sidesCount = sidesCount,
                            lang = lang,
                            onSelectMethod = { viewModel.setCalculationMethod(it) },
                            onNext = {
                                if (method == CalculationMethod.AVERAGE_APPROX) {
                                    viewModel.setStep(5) // Direct to results for Gawd method
                                } else {
                                    viewModel.setStep(4)
                                }
                            },
                            onBack = { viewModel.setStep(2) }
                        )
                        4 -> Step4GeometryDetails(
                            method = method,
                            sidesCount = sidesCount,
                            diagonals = diagonals,
                            coordinates = coordinates,
                            angles = angles,
                            defaultUnit = defaultUnit,
                            lang = lang,
                            onUpdateDiagonal = { idx, text, u -> viewModel.updateDiagonal(idx, text, u) },
                            onUpdateCoordinate = { idx, x, y, u -> viewModel.updateCoordinate(idx, x, y, u) },
                            onUpdateAngle = { idx, text -> viewModel.updateAngle(idx, text) },
                            onRequestGps = { idx -> gpsCaptureVertexIndex = idx },
                            onNext = { viewModel.setStep(5) },
                            onBack = { viewModel.setStep(3) }
                        )
                        5 -> ResultsView(
                            viewModel = viewModel,
                            lang = lang,
                            onBackToInputs = { viewModel.setStep(2) }
                        )
                    }
                }
            }
        }
    }

    if (gpsCaptureVertexIndex != null) {
        GpsCaptureDialog(
            vertexIndex = gpsCaptureVertexIndex!!,
            lang = lang,
            onDismiss = { gpsCaptureVertexIndex = null },
            onLocationCaptured = { lat, lon ->
                viewModel.updateCoordinateGps(gpsCaptureVertexIndex!!, lat, lon)
                gpsCaptureVertexIndex = null
            }
        )
    }
}

@Composable
private fun StepProgressIndicator(
    currentStep: Int,
    lang: AppLanguage,
    onStepClicked: (Int) -> Unit
) {
    val stepLabels = listOf(
        if (lang == AppLanguage.BENGALI) "বাহু" else "Sides",
        if (lang == AppLanguage.BENGALI) "দৈর্ঘ্য" else "Lengths",
        if (lang == AppLanguage.BENGALI) "পদ্ধতি" else "Method",
        if (lang == AppLanguage.BENGALI) "জ্যামিতি" else "Geometry",
        if (lang == AppLanguage.BENGALI) "ফলাফল" else "Results"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        (1..5).forEach { step ->
            val isActive = step == currentStep
            val isDone = step < currentStep

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onStepClicked(step) }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("step_indicator_$step")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isActive -> MaterialTheme.colorScheme.primary
                                isDone -> Color(0xFF2E7D32)
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        val numStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits(step.toString()) else "$step"
                        Text(
                            text = numStr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stepLabels[step - 1],
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (step < 5) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(2.dp)
                        .padding(horizontal = 2.dp)
                        .background(
                            if (step < currentStep) Color(0xFF2E7D32) else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }
    }
}

// ----------------------------------------------------
// Step 1: Number of Sides
// ----------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step1SidesCount(
    sidesCount: Int,
    lang: AppLanguage,
    onSidesCountChange: (Int) -> Unit,
    onNext: () -> Unit
) {
    val strings = AppStrings(lang)
    var customInput by remember { mutableStateOf(sidesCount.toString()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = strings.sidesQuestion,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (lang == AppLanguage.BENGALI) "জমির আকৃতি ত্রিভুজ, চতুর্ভুজ বা যে কোনো বহুভুজ (৩ থেকে ১০০ বাহু) হতে পারে।" else "Your land plot can be a triangle, quad, or any irregular polygon (3 to 100 sides).",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Stepper Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "বাহুর সংখ্যা নির্ধারণ করুন" else "Selected Side Count",
                        style = MaterialTheme.typography.labelMedium
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconButton(
                            onClick = {
                                if (sidesCount > 3) {
                                    val newCount = sidesCount - 1
                                    customInput = newCount.toString()
                                    onSidesCountChange(newCount)
                                }
                            },
                            enabled = sidesCount > 3,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .testTag("decrease_sides_button")
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Decrease Sides")
                        }

                        Spacer(modifier = Modifier.width(24.dp))

                        val displayNum = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits(sidesCount.toString()) else "$sidesCount"
                        Text(
                            text = displayNum,
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Spacer(modifier = Modifier.width(24.dp))

                        IconButton(
                            onClick = {
                                if (sidesCount < 100) {
                                    val newCount = sidesCount + 1
                                    customInput = newCount.toString()
                                    onSidesCountChange(newCount)
                                }
                            },
                            enabled = sidesCount < 100,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .testTag("increase_sides_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Increase Sides")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Direct integer entry for large N
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = { input ->
                            customInput = input
                            val v = input.toIntOrNull()
                            if (v != null && v in 3..100) {
                                onSidesCountChange(v)
                            }
                        },
                        label = { Text(strings.sidesPromptRange) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(220.dp).testTag("direct_sides_input"),
                        singleLine = true
                    )
                }
            }
        }

        // Quick Shape Presets
        item {
            Text(
                text = strings.shapePresets,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val presets = listOf(
                    3 to strings.triangle,
                    4 to strings.quadrilateral,
                    5 to strings.pentagon,
                    6 to strings.hexagon,
                    7 to strings.heptagon,
                    8 to strings.octagon
                )

                presets.forEach { (count, label) ->
                    val isSelected = sidesCount == count
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            customInput = count.toString()
                            onSidesCountChange(count)
                        },
                        label = { Text(label) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("preset_chip_$count")
                    )
                }
            }
        }

        item {
            Button(
                onClick = onNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("step1_next_button")
            ) {
                Text(strings.next, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.Default.ArrowForward, contentDescription = null)
            }
        }
    }
}

// ----------------------------------------------------
// Step 2: Side Lengths & Units
// ----------------------------------------------------
@Composable
private fun Step2SideLengths(
    sides: List<SideMeasurement>,
    defaultUnit: LengthUnit,
    lang: AppLanguage,
    onUpdateSide: (Int, String, LengthUnit?) -> Unit,
    onUpdateSideDirection: (Int, CompassDirection) -> Unit,
    onSetDefaultUnit: (LengthUnit) -> Unit,
    onAddSide: () -> Unit,
    onRemoveSide: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val strings = AppStrings(lang)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.step2Title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (lang == AppLanguage.BENGALI) "প্রতিটি বাহুর দিক (উত্তর, দক্ষিণ, পূর্ব, পশ্চিম) ও দৈর্ঘ্য লিখুন।" else "Enter length and boundary direction (North, South, East, West) for every side.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Global Default Unit Selector
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.defaultUnit,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    var expanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { expanded = true },
                            modifier = Modifier.testTag("default_unit_dropdown_button")
                        ) {
                            Text(if (lang == AppLanguage.BENGALI) defaultUnit.labelBn else defaultUnit.labelEn)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }

                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            LengthUnit.values().forEach { u ->
                                DropdownMenuItem(
                                    text = { Text("${if (lang == AppLanguage.BENGALI) u.labelBn else u.labelEn} (${u.symbol})") },
                                    onClick = {
                                        onSetDefaultUnit(u)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Input Fields for All Sides with Direction Mention
        itemsIndexed(sides) { idx, side ->
            SideInputCard(
                side = side,
                index = idx,
                lang = lang,
                onUpdate = { text, u -> onUpdateSide(idx, text, u) },
                onUpdateDirection = { dir -> onUpdateSideDirection(idx, dir) }
            )
        }

        // Add / Remove Side Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onAddSide,
                    modifier = Modifier.weight(1f).testTag("add_side_step2_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.addSide)
                }

                if (sides.size > 3) {
                    OutlinedButton(
                        onClick = onRemoveSide,
                        modifier = Modifier.weight(1f).testTag("remove_side_step2_button")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.removeSide)
                    }
                }
            }
        }

        val hasMissingSides = sides.any { !it.isValid }
        if (hasMissingSides) {
            item {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (lang == AppLanguage.BENGALI)
                                "সব বাহুর মাপ পূরণ করুন (ফলাফল পেতে প্রতিটি মাপ প্রয়োজন)।"
                            else
                                "Enter lengths for all sides to ensure complete area calculations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Navigation Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(strings.back)
                }

                Button(
                    onClick = onNext,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("step2_next_button")
                ) {
                    Text(strings.next)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun SideInputCard(
    side: SideMeasurement,
    index: Int,
    lang: AppLanguage,
    onUpdate: (String, LengthUnit?) -> Unit,
    onUpdateDirection: (CompassDirection) -> Unit
) {
    val strings = AppStrings(lang)
    var unitMenuExpanded by remember { mutableStateOf(false) }
    var directionMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("side_card_$index")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            // Header: Side # and Direction Selector Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        val num = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((index + 1).toString()) else "${index + 1}"
                        Text(
                            text = "S$num",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = strings.sideLabel(index),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Direction Selector Badge (North, South, East, West, etc.)
                Box {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { directionMenuExpanded = true }
                            .testTag("direction_selector_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🧭 ${side.getDisplayName(lang)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = "Change Direction",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = directionMenuExpanded,
                        onDismissRequest = { directionMenuExpanded = false }
                    ) {
                        CompassDirection.values().forEach { dir ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (lang == AppLanguage.BENGALI) dir.labelBn else dir.labelEn,
                                        fontWeight = if (dir == side.direction) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onUpdateDirection(dir)
                                    directionMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Measurement Input Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = side.lengthText,
                    onValueChange = { onUpdate(it, null) },
                    label = {
                        val dirText = side.getShortDirection(lang)
                        Text(if (lang == AppLanguage.BENGALI) "$dirText এর মাপ (দৈর্ঘ্য)" else "$dirText Length")
                    },
                    placeholder = { Text("0.0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("side_input_$index")
                )

                Spacer(modifier = Modifier.width(8.dp))

                // Per-side unit selector
                Box {
                    OutlinedButton(
                        onClick = { unitMenuExpanded = true },
                        modifier = Modifier.testTag("side_unit_btn_$index")
                    ) {
                        Text(
                            text = side.unit.symbol,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }

                    DropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        LengthUnit.values().forEach { u ->
                            DropdownMenuItem(
                                text = { Text("${if (lang == AppLanguage.BENGALI) u.labelBn else u.labelEn} (${u.symbol})") },
                                onClick = {
                                    onUpdate(side.lengthText, u)
                                    unitMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// Step 3: Geometry Calculation Method
// ----------------------------------------------------
@Composable
private fun Step3SelectMethod(
    selectedMethod: CalculationMethod,
    sidesCount: Int,
    lang: AppLanguage,
    onSelectMethod: (CalculationMethod) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val strings = AppStrings(lang)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.step3Title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFFFF8E1),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFB300)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFF57F17))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.methodAverageWarning,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF5D4037)
                    )
                }
            }
        }

        // Method C: Triangulation / Diagonals (Recommended)
        item {
            MethodSelectionCard(
                title = strings.methodTriangulation,
                description = strings.methodTriangulationDesc,
                badge = if (lang == AppLanguage.BENGALI) "অমিনদের প্রস্তাবিত (নিখুঁত)" else "Recommended (Surveyor Standard)",
                isSelected = selectedMethod == CalculationMethod.TRIANGULATION,
                onClick = { onSelectMethod(CalculationMethod.TRIANGULATION) },
                icon = Icons.Default.Category,
                testTag = "method_triangulation_card"
            )
        }

        // Method A: Coordinates / GPS
        item {
            MethodSelectionCard(
                title = strings.methodCoordinates,
                description = strings.methodCoordinatesDesc,
                badge = if (lang == AppLanguage.BENGALI) "ডিজিটাল ও জিপিএস" else "GPS & Digital Map",
                isSelected = selectedMethod == CalculationMethod.COORDINATES,
                onClick = { onSelectMethod(CalculationMethod.COORDINATES) },
                icon = Icons.Default.GpsFixed,
                testTag = "method_coordinates_card"
            )
        }

        // Method B: Sides + Angles
        item {
            MethodSelectionCard(
                title = strings.methodAngles,
                description = strings.methodAnglesDesc,
                badge = if (lang == AppLanguage.BENGALI) "থিওডোলাইট জরিপ" else "Theodolite / Compass",
                isSelected = selectedMethod == CalculationMethod.ANGLES,
                onClick = { onSelectMethod(CalculationMethod.ANGLES) },
                icon = Icons.Default.SquareFoot,
                testTag = "method_angles_card"
            )
        }

        // Optional Average Method for 4 sides
        if (sidesCount == 4) {
            item {
                MethodSelectionCard(
                    title = strings.methodAverageTitle,
                    description = strings.methodAverageNotice,
                    badge = if (lang == AppLanguage.BENGALI) "আনুমানিক (সতর্কতা)" else "Approximate Only",
                    badgeColor = Color(0xFFEF6C00),
                    isSelected = selectedMethod == CalculationMethod.AVERAGE_APPROX,
                    onClick = { onSelectMethod(CalculationMethod.AVERAGE_APPROX) },
                    icon = Icons.Default.Warning,
                    testTag = "method_average_card"
                )
            }
        }

        // Navigation Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(strings.back)
                }

                Button(
                    onClick = onNext,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("step3_next_button")
                ) {
                    Text(strings.next)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.ArrowForward, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun MethodSelectionCard(
    title: String,
    description: String,
    badge: String,
    badgeColor: Color = MaterialTheme.colorScheme.primary,
    isSelected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            if (isSelected) 2.dp else 1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            RadioButton(
                selected = isSelected,
                onClick = onClick
            )

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeColor.copy(alpha = 0.15f),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ----------------------------------------------------
// Step 4: Geometry Details (Diagonals, Coords, Angles)
// ----------------------------------------------------
@Composable
private fun Step4GeometryDetails(
    method: CalculationMethod,
    sidesCount: Int,
    diagonals: List<DiagonalMeasurement>,
    coordinates: List<CoordinateInput>,
    angles: List<AngleInput>,
    defaultUnit: LengthUnit,
    lang: AppLanguage,
    onUpdateDiagonal: (Int, String, LengthUnit?) -> Unit,
    onUpdateCoordinate: (Int, String, String, LengthUnit?) -> Unit,
    onUpdateAngle: (Int, String) -> Unit,
    onRequestGps: (Int) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val strings = AppStrings(lang)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = strings.step4Title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        when (method) {
            CalculationMethod.TRIANGULATION -> {
                item {
                    val diagsNeeded = maxOf(0, sidesCount - 3)
                    Text(
                        text = if (sidesCount == 3) {
                            if (lang == AppLanguage.BENGALI) "৩ বাহুর ত্রিভুজের জন্য কোনো কর্ণের প্রয়োজন নেই। ৩ বাহুর দৈর্ঘ্য দিয়ে সরাসরি ক্ষেত্রফল হিসাব হবে।" else "No diagonal needed for a 3-sided triangle. Heron's formula calculates exact area directly."
                        } else {
                            if (lang == AppLanguage.BENGALI) "$sidesCount বাহুর জমি ত্রিভুজায়ন করতে $diagsNeeded টি অভ্যন্তরীণ কর্ণ মাপুন।" else "Enter $diagsNeeded diagonal(s) from Vertex 1 to triangulate this $sidesCount-sided polygon."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                itemsIndexed(diagonals) { idx, diag ->
                    DiagonalInputCard(
                        diagonal = diag,
                        index = idx,
                        lang = lang,
                        onUpdate = { text, u -> onUpdateDiagonal(idx, text, u) }
                    )
                }
            }

            CalculationMethod.COORDINATES -> {
                item {
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "প্রতিটি শীর্ষবিন্দুর X, Y স্থানাঙ্ক লিখুন অথবা জিপিএস বোতাম চেপে বর্তমান মাঠের কোণা চিহ্নিত করুন।" else "Enter (X, Y) coordinates or tap GPS to capture current plot corner with high accuracy.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                itemsIndexed(coordinates) { idx, coord ->
                    CoordinateInputCard(
                        coord = coord,
                        index = idx,
                        lang = lang,
                        onUpdate = { x, y, u -> onUpdateCoordinate(idx, x, y, u) },
                        onGpsClick = { onRequestGps(idx) }
                    )
                }
            }

            CalculationMethod.ANGLES -> {
                item {
                    val idealSum = (sidesCount - 2) * 180
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "প্রতিটি কোণ ডিগ্রিতে (°) লিখুন। $sidesCount বাহুর বহুভুজের অভ্যন্তরীণ কোণের আদর্শ যোগফল $idealSum°।" else "Enter interior angles in degrees (°). Ideal sum of interior angles for $sidesCount sides is $idealSum°.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                itemsIndexed(angles) { idx, angle ->
                    AngleInputCard(
                        angle = angle,
                        index = idx,
                        lang = lang,
                        onUpdate = { onUpdateAngle(idx, it) }
                    )
                }
            }

            CalculationMethod.AVERAGE_APPROX -> {
                item {
                    Text(
                        text = strings.methodAverageNotice,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            CalculationMethod.GPS_WALK -> {
                item {
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "হেঁটে GPS সীমানা পরিমাপ মোড সক্রিয়।" else "GPS Walk & Measure mode active.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Navigation Buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(strings.back)
                }

                Button(
                    onClick = onNext,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("step4_calculate_button")
                ) {
                    Text(strings.calculate)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.Default.Calculate, contentDescription = null)
                }
            }
        }
    }
}

@Composable
private fun DiagonalInputCard(
    diagonal: DiagonalMeasurement,
    index: Int,
    lang: AppLanguage,
    onUpdate: (String, LengthUnit?) -> Unit
) {
    val strings = AppStrings(lang)
    var unitMenuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dNum = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((index + 1).toString()) else "${index + 1}"
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFF3E0)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "D$dNum",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE65100)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            OutlinedTextField(
                value = diagonal.lengthText,
                onValueChange = { onUpdate(it, null) },
                label = {
                    val target = index + 3
                    val targetStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits(target.toString()) else "$target"
                    Text("${strings.diagonalLabel(index)} (V1 → V$targetStr)")
                },
                placeholder = { Text("0.0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("diagonal_input_$index")
            )

            Spacer(modifier = Modifier.width(8.dp))

            Box {
                TextButton(onClick = { unitMenuExpanded = true }) {
                    Text(diagonal.unit.symbol, fontWeight = FontWeight.Bold)
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }

                DropdownMenu(
                    expanded = unitMenuExpanded,
                    onDismissRequest = { unitMenuExpanded = false }
                ) {
                    LengthUnit.values().forEach { u ->
                        DropdownMenuItem(
                            text = { Text("${if (lang == AppLanguage.BENGALI) u.labelBn else u.labelEn} (${u.symbol})") },
                            onClick = {
                                onUpdate(diagonal.lengthText, u)
                                unitMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinateInputCard(
    coord: CoordinateInput,
    index: Int,
    lang: AppLanguage,
    onUpdate: (String, String, LengthUnit?) -> Unit,
    onGpsClick: () -> Unit
) {
    val strings = AppStrings(lang)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.vertexLabel(index),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                OutlinedButton(
                    onClick = onGpsClick,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp).testTag("gps_vertex_btn_$index")
                ) {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (lang == AppLanguage.BENGALI) "GPS পয়েন্ট" else "GPS Point", fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = coord.xText,
                    onValueChange = { onUpdate(it, coord.yText, null) },
                    label = { Text("X (${coord.unit.symbol})") },
                    placeholder = { Text("0.0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("coord_x_$index"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = coord.yText,
                    onValueChange = { onUpdate(coord.xText, it, null) },
                    label = { Text("Y (${coord.unit.symbol})") },
                    placeholder = { Text("0.0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("coord_y_$index"),
                    singleLine = true
                )
            }

            if (coord.isGpsBased && coord.latText.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "GPS: Lat ${coord.latText}°, Lon ${coord.lonText}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AngleInputCard(
    angle: AngleInput,
    index: Int,
    lang: AppLanguage,
    onUpdate: (String) -> Unit
) {
    val strings = AppStrings(lang)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.angleLabel(index),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            OutlinedTextField(
                value = angle.angleDegreesText,
                onValueChange = onUpdate,
                label = { Text("Degrees (°)") },
                placeholder = { Text("90.0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.width(130.dp).testTag("angle_input_$index")
            )
        }
    }
}
