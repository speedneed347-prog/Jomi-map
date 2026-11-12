package com.example.ui.screens

import android.location.Location
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.ui.components.PolygonCanvasView
import com.example.viewmodel.LandCalculatorViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoordinateMeasureScreen(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    onCalculate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isBn = lang == AppLanguage.BENGALI
    val coordinates by viewModel.coordinates.collectAsState()
    val defaultUnit by viewModel.defaultUnit.collectAsState()
    val calculationResult by viewModel.calculationResult.collectAsState()

    var gpsCaptureIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Place,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isBn) "স্থানাঙ্ক বা দাগ পরিমাপ (Coordinate Survey)" else "Coordinate-Based Measurement",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isBn) "প্রতিটি শীর্ষবিন্দুর (X, Y) বা জিপিএস মান লিখুন" else "Enter X, Y Cartesian or GPS coordinates for each vertex",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Visual polygon preview if vertices >= 3
        if (calculationResult.vertices.size >= 3) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                PolygonCanvasView(
                    vertices = calculationResult.vertices,
                    sidesCount = calculationResult.sidesCount,
                    lang = lang,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Coordinate inputs list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(coordinates) { idx, coord ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isBn) "শীর্ষবিন্দু ${idx + 1} (Vertex ${idx + 1})" else "Vertex ${idx + 1}",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            // Quick GPS Capture Button
                            IconButton(
                                onClick = { gpsCaptureIndex = idx },
                                modifier = Modifier.size(32.dp).testTag("gps_capture_vertex_${idx + 1}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MyLocation,
                                    contentDescription = "Capture GPS",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = coord.xText,
                                onValueChange = { viewModel.updateCoordinate(idx, it, coord.yText, coord.unit) },
                                label = { Text("X (${coord.unit.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("coord_x_${idx + 1}")
                            )

                            OutlinedTextField(
                                value = coord.yText,
                                onValueChange = { viewModel.updateCoordinate(idx, coord.xText, it, coord.unit) },
                                label = { Text("Y (${coord.unit.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("coord_y_${idx + 1}")
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.addSide() },
                        modifier = Modifier.weight(1f).testTag("add_vertex_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isBn) "বিন্দু যোগ করুন (+)" else "Add Vertex (+)")
                    }

                    if (coordinates.size > 3) {
                        OutlinedButton(
                            onClick = { viewModel.removeSide() },
                            modifier = Modifier.weight(1f).testTag("remove_vertex_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "বিন্দু মুছুন (-)" else "Remove Vertex (-)")
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Calculate Button
        Button(
            onClick = {
                viewModel.calculateNow()
                onCalculate()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("calculate_coordinates_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Calculate, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isBn) "Shoelace পদ্ধতিতে ক্ষেত্রফল দেখুন" else "Calculate Area (Shoelace Formula)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (gpsCaptureIndex != null) {
        GpsCaptureDialog(
            vertexIndex = gpsCaptureIndex!!,
            lang = lang,
            onDismiss = { gpsCaptureIndex = null },
            onLocationCaptured = { lat, lon ->
                // Center relative to first vertex or scale as local coordinates
                val scale = 364000.0 // approx feet per degree latitude in WB
                val xFt = String.format(java.util.Locale.US, "%.2f", (lon - 88.0) * scale)
                val yFt = String.format(java.util.Locale.US, "%.2f", (lat - 22.0) * scale)
                viewModel.updateCoordinate(gpsCaptureIndex!!, xFt, yFt, defaultUnit)
                gpsCaptureIndex = null
            }
        )
    }
}
