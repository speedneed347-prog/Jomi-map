package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import android.net.Uri
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.GpsSurveyCalculator
import com.example.calculator.PdfExporter
import com.example.model.*
import com.example.ui.components.GpsSurveyMapView
import com.example.ui.components.PolygonCanvasView
import com.example.viewmodel.LandCalculatorViewModel
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultsView(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    onBackToInputs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = AppStrings(lang)

    val result by viewModel.calculationResult.collectAsState()
    val settings by viewModel.conversionSettings.collectAsState()
    val primaryUnit by viewModel.primaryOutputUnit.collectAsState()
    val sidesCount by viewModel.sidesCount.collectAsState()
    val sides by viewModel.sides.collectAsState()
    val method by viewModel.method.collectAsState()

    val plotName by viewModel.plotName.collectAsState()
    val ownerName by viewModel.ownerName.collectAsState()
    val mouzaOrKhatian by viewModel.mouzaOrKhatian.collectAsState()
    val surveyNotes by viewModel.surveyNotes.collectAsState()
    val savedSuccessMessage by viewModel.savedSuccessMessage.collectAsState()

    var showSaveDialog by remember { mutableStateOf(false) }
    var showSatelliteProof by remember(result.gpsPoints.size) { mutableStateOf(result.gpsPoints.isNotEmpty()) }
    var isSatelliteModeInResults by remember { mutableStateOf(true) }

    LaunchedEffect(savedSuccessMessage) {
        if (savedSuccessMessage != null) {
            Toast.makeText(context, if (lang == AppLanguage.BENGALI) "হিসাবটি সফলভাবে সংরক্ষিত হয়েছে!" else "Saved to history successfully!", Toast.LENGTH_SHORT).show()
            viewModel.clearSavedSuccessMessage()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // ERROR STATE: When the calculation failed or is invalid
        if (!result.isValid || result.errors.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().testTag("calculation_error_card")
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) "জ্যামিতিক পরিমাপ ত্রুটি!" else "Geometric Calculation Error!",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) "দেওয়া মাপ অনুযায়ী জমিটির বৈধ বহুভুজ গঠন সম্ভব নয়" else "Given measurements cannot form a valid geometric polygon",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = if (lang == AppLanguage.BENGALI) "ত্রুটির বিবরণ:" else "Reason(s):",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        result.errors.forEach { err ->
                            Row(
                                modifier = Modifier.padding(vertical = 3.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "• ",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Practical surveyor hint
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) "💡 অমিন টিপস (সমাধান):" else "💡 Surveyor Tip (Solution):",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (lang == AppLanguage.BENGALI)
                                        "কর্ণের মাপ অবশ্যই সংশ্লিষ্ট দুই বাহুর বিয়োগফলের চেয়ে বড় এবং যোগফলের চেয়ে ছোট হতে হবে (ত্রিভুজ অসমতা নিয়ম)। মাপগুলো পুনরায় পরীক্ষা করুন।"
                                    else
                                        "A diagonal length must be strictly greater than the difference and less than the sum of its adjacent sides (triangle inequality). Check your field tape measurements.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onBackToInputs,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().testTag("fix_measurements_error_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (lang == AppLanguage.BENGALI) "মাপ সংশোধন করুন (ফিরে যান)" else "Fix Measurements (Go Back)",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // VALID CALCULATION STATE: Display Full Dashboard
        if (result.isValid && result.errors.isEmpty()) {
            // 1. Exact vs Approximate Header Badge
            item {
                val isExact = result.isExact
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isExact) Color(0xFFE8F5E9) else Color(0xFFFFF3E0),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isExact) Color(0xFF2E7D32) else Color(0xFFEF6C00)
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("accuracy_badge_card")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isExact) Icons.Default.Verified else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (isExact) Color(0xFF2E7D32) else Color(0xFFEF6C00),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isExact) strings.exactBadge else strings.approxBadge,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isExact) Color(0xFF1B5E20) else Color(0xFFE65100)
                            )
                            Text(
                                text = when (result.method) {
                                    CalculationMethod.TRIANGULATION -> if (lang == AppLanguage.BENGALI) "কর্ণ দিয়ে ত্রিভুজায়ন (হেরন সূত্র)" else "Triangulated with diagonals (Heron's Formula)"
                                    CalculationMethod.COORDINATES -> if (lang == AppLanguage.BENGALI) "স্থানাঙ্ক ও সুলেস সূত্র" else "Shoelace formula from vertex coordinates"
                                    CalculationMethod.ANGLES -> if (lang == AppLanguage.BENGALI) "বাহু ও কোণ দিয়ে জ্যামিতিক পুনর্গঠন" else "Polygon reconstruction from angles and side lengths"
                                    CalculationMethod.AVERAGE_APPROX -> strings.methodAverageNotice
                                    CalculationMethod.GPS_WALK -> if (lang == AppLanguage.BENGALI) "হেঁটে GPS সীমানা জরিপ (WGS84 Geodesic)" else "GPS Walk & Measure (WGS84 Geodesic)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isExact) Color(0xFF2E7D32) else Color(0xFFBF360C)
                            )
                        }
                    }
                }
            }

            // Warnings
            if (result.warnings.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            result.warnings.forEach { w ->
                                Text(
                                    text = "⚠️ $w",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }

            // 2. Primary Prominent Result Card
            item {
                val primaryVal = settings.convertFromSqFt(result.areaSqFt, primaryUnit)
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth().testTag("primary_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.totalArea,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        val formattedVal = LanguageManager.formatNumber(primaryVal, 4, lang)
                        val unitLabel = if (lang == AppLanguage.BENGALI) primaryUnit.symbolBn else primaryUnit.symbolEn

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formattedVal,
                                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = unitLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                        Spacer(modifier = Modifier.height(10.dp))

                        // West Bengal Traditional Katha/Bigha/Chatak Form
                        val breakdown = settings.toBighaKathaChatak(result.areaSqFt)
                        Text(
                            text = if (lang == AppLanguage.BENGALI) "সনাতন রূপ: ${breakdown.formatBn()}" else "WB Form: ${breakdown.formatEn()}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            // Output Unit Selector Chips
            item {
                Text(
                    text = strings.selectOutputUnit,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AreaUnit.values().forEach { u ->
                        val isSelected = u == primaryUnit
                        FilterChip(
                            selected = isSelected,
                            onClick = { viewModel.setPrimaryOutputUnit(u) },
                            label = {
                                Text(if (lang == AppLanguage.BENGALI) u.labelBn else u.labelEn)
                            },
                            modifier = Modifier.testTag("output_unit_chip_${u.name}")
                        )
                    }
                }
            }

            // 3. Interactive Visual Polygon Canvas
            item {
                Text(
                    text = strings.polygonVisual,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                val sideLabels = result.rawSidesFeet.mapIndexed { idx, s ->
                    val v = viewModel.defaultUnit.value.fromFeet(s)
                    val dirTag = if (idx < sides.size) {
                        val d = sides[idx].getShortDirection(lang)
                        " ($d)"
                    } else ""
                    val sNum = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((idx + 1).toString()) else "${idx + 1}"
                    "S$sNum$dirTag: ${LanguageManager.formatNumber(v, 1, lang)} ${viewModel.defaultUnit.value.symbol}"
                }
                PolygonCanvasView(
                    vertices = result.vertices,
                    sidesCount = sidesCount,
                    sideLabels = sideLabels,
                    diagonalsCount = if (method == CalculationMethod.TRIANGULATION) maxOf(0, sidesCount - 3) else 0,
                    lang = lang
                )
            }

            // 4. Perimeter & Basic Metrics Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Perimeter Card
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = strings.perimeter,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val perimInDefault = viewModel.defaultUnit.value.fromFeet(result.perimeterFt)
                            Text(
                                text = "${LanguageManager.formatNumber(perimInDefault, 2, lang)} ${viewModel.defaultUnit.value.symbol}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            val perimMeters = result.perimeterFt / 3.280839895
                            Text(
                                text = "(${LanguageManager.formatNumber(perimMeters, 2, lang)} m)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    // Sides Count Card
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 1.dp
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = strings.sidesCount,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val sidesStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits(sidesCount.toString()) else "$sidesCount"
                            Text(
                                text = "$sidesStr ${if (lang == AppLanguage.BENGALI) "টি বাহু" else "Sides"}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (result.isExact) "100% Closed" else "Approximate",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (result.isExact) Color(0xFF2E7D32) else Color(0xFFE65100)
                            )
                        }
                    }
                }
            }

            // Directional Boundaries (চৌহদ্দি) Details Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("directional_boundaries_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) "চৌহদ্দি ও বাহুর দিক বিবরণী" else "Directional Boundaries & Sides (Chouhaddi)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) "জমির প্রতিটি দিকের বাহুর সুনির্দিষ্ট পরিমাপ" else "Exact measurement specified for each compass boundary",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(modifier = Modifier.height(6.dp))

                        sides.forEachIndexed { idx, side ->
                            val feetVal = if (idx < result.rawSidesFeet.size) result.rawSidesFeet[idx] else side.lengthInFeet
                            val userUnitVal = viewModel.defaultUnit.value.fromFeet(feetVal)
                            val metersVal = feetVal / 3.280839895
                            val sNum = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((idx + 1).toString()) else "${idx + 1}"
                            val dirName = side.getDisplayName(lang)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.padding(end = 10.dp)
                                    ) {
                                        Text(
                                            text = "S$sNum",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = dirName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${LanguageManager.formatNumber(metersVal, 2, lang)} m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.outline
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = androidx.compose.foundation.BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = "${LanguageManager.formatNumber(userUnitVal, 2, lang)} ${viewModel.defaultUnit.value.symbol}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            if (idx != sides.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                            }
                        }
                    }
                }
            }

            // GPS Corner Waypoints Card (if GPS survey mode used)
            if (result.gpsPoints.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth().testTag("gps_waypoints_card")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GpsFixed,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (lang == AppLanguage.BENGALI) "GPS শীর্ষবিন্দু ও স্থানাঙ্ক বিবরণী" else "GPS Boundary Corners (WGS84)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val avgAcc = result.gpsPoints.map { it.accuracyMeters }.average()
                                    Text(
                                        text = if (lang == AppLanguage.BENGALI)
                                            "গড় স্যাটেলাইট যথার্থতা: ±${String.format(Locale.US, "%.1f", avgAcc)} মিটার"
                                        else
                                            "Average Satellite Accuracy: ±${String.format(Locale.US, "%.1f", avgAcc)}m",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(8.dp))

                            result.gpsPoints.forEachIndexed { idx, pt ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (idx == 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "P${pt.pointIndex}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (idx == 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Lat: ${String.format(Locale.US, "%.6f", pt.latitude)}, Lon: ${String.format(Locale.US, "%.6f", pt.longitude)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "±${String.format(Locale.US, "%.1f", pt.accuracyMeters)}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Multi-Unit All Values Card Grid
            item {
                Text(
                    text = strings.otherUnitsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val unitsToShow = listOf(
                            AreaUnit.DECIMAL,
                            AreaUnit.KATHA,
                            AreaUnit.BIGHA,
                            AreaUnit.CHATAK,
                            AreaUnit.ACRE,
                            AreaUnit.HECTARE,
                            AreaUnit.SQUARE_FEET,
                            AreaUnit.SQUARE_METERS,
                            AreaUnit.SQUARE_YARDS
                        )

                        unitsToShow.forEach { unit ->
                            val value = settings.convertFromSqFt(result.areaSqFt, unit)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (lang == AppLanguage.BENGALI) unit.labelBn else unit.labelEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val valStr = LanguageManager.formatNumber(value, 4, lang)
                                val symStr = if (lang == AppLanguage.BENGALI) unit.symbolBn else unit.symbolEn
                                Text(
                                    text = "$valStr $symStr",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (unit != unitsToShow.last()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }

            // 6. Action Buttons: Save, Copy, Share, PDF Export
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    // Save and PDF Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_survey_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.save)
                        }

                        Button(
                            onClick = {
                                val pdfFile = PdfExporter.generateAndSharePdf(
                                    context = context,
                                    plotName = plotName,
                                    ownerName = ownerName,
                                    mouzaOrKhatian = mouzaOrKhatian,
                                    result = result,
                                    settings = settings,
                                    primaryUnit = primaryUnit,
                                    lang = lang
                                )
                                if (pdfFile != null) {
                                    PdfExporter.sharePdf(context, pdfFile)
                                } else {
                                    Toast.makeText(context, "Could not generate PDF", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_pdf_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.exportPdf)
                        }
                    }

                    // Copy & Share Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val breakdown = settings.toBighaKathaChatak(result.areaSqFt)
                                val copyText = buildResultShareText(result, settings, primaryUnit, breakdown, plotName, ownerName, mouzaOrKhatian, lang, sides)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("Land Area", copyText))
                                Toast.makeText(context, if (lang == AppLanguage.BENGALI) "ফলাফল কপি হয়েছে!" else "Copied to clipboard!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).height(46.dp).testTag("copy_result_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.copy)
                        }

                        OutlinedButton(
                            onClick = {
                                val breakdown = settings.toBighaKathaChatak(result.areaSqFt)
                                val shareText = buildResultShareText(result, settings, primaryUnit, breakdown, plotName, ownerName, mouzaOrKhatian, lang, sides)
                                val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, shareText)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Land Survey"))
                        },
                        modifier = Modifier.weight(1f).height(46.dp).testTag("share_result_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.share)
                    }
                }

                    // GPS Export Row (CSV & GeoJSON for GIS)
                    if (result.gpsPoints.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val csvContent = GpsSurveyCalculator.exportToCsv(result.gpsPoints, plotName, result.areaSqFt)
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, csvContent)
                                        type = "text/csv"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share GPS Waypoints CSV"))
                                },
                                modifier = Modifier.weight(1f).height(44.dp).testTag("export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (lang == AppLanguage.BENGALI) "CSV রপ্তানি" else "Export CSV", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = {
                                    val geoJsonContent = GpsSurveyCalculator.exportToGeoJson(result.gpsPoints, plotName)
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, geoJsonContent)
                                        type = "application/geo+json"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share GeoJSON Polygon"))
                                },
                                modifier = Modifier.weight(1f).height(44.dp).testTag("export_geojson_button")
                            ) {
                                Icon(Icons.Default.ShareLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (lang == AppLanguage.BENGALI) "GeoJSON শেয়ার" else "GeoJSON GIS", fontSize = 12.sp)
                            }
                        }
                    }

                TextButton(
                    onClick = onBackToInputs,
                    modifier = Modifier.fillMaxWidth().testTag("edit_measurements_button")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (lang == AppLanguage.BENGALI) "মাপ পরিবর্তন / সম্পাদনা করুন" else "Edit Measurements")
                }
            }
        }
    }
}

    // Save Dialog
    if (showSaveDialog) {
        var localPlotName by remember { mutableStateOf(plotName) }
        var localOwnerName by remember { mutableStateOf(ownerName) }
        var localMouza by remember { mutableStateOf(mouzaOrKhatian) }
        var localNotes by remember { mutableStateOf(surveyNotes) }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = {
                Text(
                    text = if (lang == AppLanguage.BENGALI) "জমির হিসাব সংরক্ষণ করুন" else "Save Land Survey",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = localPlotName,
                        onValueChange = { localPlotName = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "জমির নাম / দাগ নং" else "Plot Name / Dag No") },
                        modifier = Modifier.fillMaxWidth().testTag("save_plot_name_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = localOwnerName,
                        onValueChange = { localOwnerName = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "মালিকের নাম" else "Owner Name") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = localMouza,
                        onValueChange = { localMouza = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "মৌজা / খতিয়ান" else "Mouza / Khatian") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = localNotes,
                        onValueChange = { localNotes = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "মন্তব্য / নোট" else "Survey Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setPlotMetadata(localPlotName, localOwnerName, localMouza, localNotes)
                        viewModel.saveCalculation()
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("confirm_save_button")
                ) {
                    Text(if (lang == AppLanguage.BENGALI) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(if (lang == AppLanguage.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

private fun buildResultShareText(
    result: CalculationResult,
    settings: ConversionSettings,
    primaryUnit: AreaUnit,
    breakdown: TraditionalWbBreakdown,
    plotName: String,
    owner: String,
    mouza: String,
    lang: AppLanguage,
    sides: List<SideMeasurement> = emptyList()
): String {
    val sb = StringBuilder()
    sb.appendLine("📐 JomiPorimap - Land Survey Report")
    if (plotName.isNotBlank()) sb.appendLine("Plot: $plotName")
    if (owner.isNotBlank()) sb.appendLine("Owner: $owner")
    if (mouza.isNotBlank()) sb.appendLine("Mouza/Khatian: $mouza")
    sb.appendLine("------------------------------")
    val pVal = settings.convertFromSqFt(result.areaSqFt, primaryUnit)
    sb.appendLine("Total Area: ${String.format(Locale.US, "%,.4f %s", pVal, primaryUnit.symbolEn)}")
    sb.appendLine("WB Traditional: ${breakdown.formatBn()} (${breakdown.formatEn()})")
    sb.appendLine("Decimal: ${String.format(Locale.US, "%,.3f", settings.convertFromSqFt(result.areaSqFt, AreaUnit.DECIMAL))} শতক")
    sb.appendLine("Katha: ${String.format(Locale.US, "%,.3f", settings.convertFromSqFt(result.areaSqFt, AreaUnit.KATHA))} কাঠা")
    sb.appendLine("Bigha: ${String.format(Locale.US, "%,.3f", settings.convertFromSqFt(result.areaSqFt, AreaUnit.BIGHA))} বিঘা")
    sb.appendLine("Sq Ft: ${String.format(Locale.US, "%,.2f", result.areaSqFt)} sq ft")
    sb.appendLine("Sq Meters: ${String.format(Locale.US, "%,.2f", settings.convertFromSqFt(result.areaSqFt, AreaUnit.SQUARE_METERS))} sq m")
    sb.appendLine("Perimeter: ${String.format(Locale.US, "%,.2f ft", result.perimeterFt)}")
    sb.appendLine("Sides: ${result.sidesCount} | Exact: ${result.isExact}")
    if (sides.isNotEmpty()) {
        sb.appendLine("\n--- চৌহদ্দি ও বাহুর মাপ (Boundaries) ---")
        sides.forEachIndexed { idx, side ->
            val num = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((idx + 1).toString()) else "${idx + 1}"
            val dir = side.getDisplayName(lang)
            val len = side.lengthText
            val unit = side.unit.symbol
            sb.appendLine("$num. $dir: $len $unit")
        }
    }
    sb.appendLine("------------------------------")
    sb.appendLine("Generated by JomiPorimap")
    return sb.toString()
}
