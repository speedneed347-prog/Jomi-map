package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.calculator.GpsSurveyCalculator
import com.example.model.*
import com.example.ui.components.GpsSurveyMapView
import com.example.viewmodel.LandCalculatorViewModel
import com.google.android.gms.location.*
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GpsWalkMeasureScreen(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    onViewFullResults: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isBn = lang == AppLanguage.BENGALI

    val gpsPoints by viewModel.gpsPoints.collectAsState()
    val currentLocation by viewModel.currentGpsLocation.collectAsState()
    val isSatelliteMode by viewModel.isGpsSatelliteMode.collectAsState()
    val isSurveyCompleted by viewModel.isGpsSurveyCompleted.collectAsState()
    val isSimulating by viewModel.isSimulatingGps.collectAsState()
    val isAveraging by viewModel.isAveragingSamples.collectAsState()
    val averagingProgress by viewModel.sampleAveragingProgress.collectAsState()
    val calculationResult by viewModel.calculationResult.collectAsState()
    val settings by viewModel.conversionSettings.collectAsState()
    val primaryUnit by viewModel.primaryOutputUnit.collectAsState()

    var showPointsListDialog by remember { mutableStateOf(false) }
    var editingPointIndex by remember { mutableStateOf<Int?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    // Runtime Permission Handling
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = fineGranted || coarseGranted
        if (!hasLocationPermission) {
            Toast.makeText(
                context,
                if (isBn) "GPS পরিমাপের জন্য লোকেশন অনুমতি প্রয়োজন" else "Location permission is required for GPS Survey",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Location Updates Listener using Google Play Services FusedLocationProviderClient
    DisposableEffect(hasLocationPermission, isSimulating) {
        if (!hasLocationPermission || isSimulating) {
            return@DisposableEffect onDispose { }
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
            .setMinUpdateIntervalMillis(500L)
            .setMinUpdateDistanceMeters(0.5f)
            .build()

        val locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    viewModel.updateCurrentLocation(loc)
                }
            }
        }

        try {
            fusedClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            e.printStackTrace()
        }

        onDispose {
            fusedClient.removeLocationUpdates(locationCallback)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            // Mode Header & GPS Accuracy Banner
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.DirectionsWalk,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isBn) "হেঁটে GPS সীমানা পরিমাপ" else "GPS Walk & Measure",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isBn) "জমিটির সীমানা বরাবর হেঁটে কোণ চিহ্নিত করুন" else "Walk the boundary and mark corner waypoints",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Top Controls: Simulation & Satellite mode
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.toggleGpsSatelliteMode() },
                                modifier = Modifier.testTag("toggle_satellite_mode_button")
                            ) {
                                Icon(
                                    imageVector = if (isSatelliteMode) Icons.Default.Layers else Icons.Default.Map,
                                    contentDescription = "Toggle Satellite",
                                    tint = if (isSatelliteMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleGpsSimulation() },
                                modifier = Modifier.testTag("toggle_simulation_mode_button")
                            ) {
                                Icon(
                                    imageVector = if (isSimulating) Icons.Default.PlayCircleFilled else Icons.Default.GpsFixed,
                                    contentDescription = "Toggle Simulation",
                                    tint = if (isSimulating) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Accuracy & Satellite Status Badge
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val acc = currentLocation?.accuracy ?: 0f
                        val (accColor, accTextBn, accTextEn) = when {
                            isSimulating -> Triple(MaterialTheme.colorScheme.tertiary, "সিমুলেশন মোড সক্রিয় (Demo)", "Simulation Mode Active (Demo)")
                            currentLocation == null -> Triple(MaterialTheme.colorScheme.error, "GPS সিগন্যাল অনুসন্ধান করা হচ্ছে...", "Acquiring GPS Signal...")
                            acc <= 3.5f -> Triple(Color(0xFF2E7D32), "উচ্চ নির্ভুলতা (±${String.format(Locale.US, "%.1f", acc)}m)", "High Accuracy (±${String.format(Locale.US, "%.1f", acc)}m)")
                            acc <= 8.0f -> Triple(Color(0xFFE65100), "মাঝারি নির্ভুলতা (±${String.format(Locale.US, "%.1f", acc)}m)", "Fair Accuracy (±${String.format(Locale.US, "%.1f", acc)}m)")
                            else -> Triple(MaterialTheme.colorScheme.error, "দুর্বল সিগন্যাল (±${String.format(Locale.US, "%.1f", acc)}m)", "Weak Signal (±${String.format(Locale.US, "%.1f", acc)}m)")
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accColor.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, accColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isBn) accTextBn else accTextEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accColor
                                )
                            }
                        }

                        Text(
                            text = if (isBn) "${gpsPoints.size}টি কোণ চিহ্নিত" else "${gpsPoints.size} Corners Marked",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Permission Banner (if not granted)
            if (!hasLocationPermission && !isSimulating) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isBn) "GPS লোকেশন অনুমতি প্রয়োজন" else "Location Permission Needed",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = if (isBn) "জমি পরিমাপের জন্য ডিভাইসের GPS অন করুন" else "Enable GPS to trace plot boundaries accurately",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text(if (isBn) "অনুমতি দিন" else "Grant")
                        }
                    }
                }
            }

            // Interactive Surveyor Canvas Map
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(if (isSatelliteMode) Color(0xFF0D1B1E) else Color(0xFFF9FAF8))
            ) {
                GpsSurveyMapView(
                    points = gpsPoints,
                    currentLocation = currentLocation,
                    isSatelliteMode = isSatelliteMode,
                    onToggleMapMode = { viewModel.toggleGpsSatelliteMode() },
                    lang = lang,
                    isCompleted = isSurveyCompleted,
                    onPointClicked = { clickedPt ->
                        editingPointIndex = clickedPt.pointIndex - 1
                        showPointsListDialog = true
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Real-time walking distance indicator chip
                if (gpsPoints.isNotEmpty() && currentLocation != null) {
                    val lastPt = gpsPoints.last()
                    val distMeters = GpsSurveyCalculator.haversineDistance(
                        lastPt.latitude, lastPt.longitude,
                        currentLocation!!.latitude, currentLocation!!.longitude
                    )
                    val distFeet = distMeters * 3.280839895

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Straighten,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBn)
                                    "P${lastPt.pointIndex} থেকে দূরত্ব: ${String.format(Locale.US, "%.1f", distFeet)} ফুট (${String.format(Locale.US, "%.1f", distMeters)} মি)"
                                else
                                    "Dist from P${lastPt.pointIndex}: ${String.format(Locale.US, "%.1f", distFeet)} ft (${String.format(Locale.US, "%.1f", distMeters)} m)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Sample averaging overlay progress ring
                if (isAveraging) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator(
                                    progress = { averagingProgress },
                                    modifier = Modifier.size(56.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = if (isBn) "GPS স্যাটেলাইট নমুনা সংগ্রহ ও ফিল্টারিং চলছে..." else "Filtering & Averaging GPS Samples...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = if (isBn) "কোণে স্থিরভাবে দাঁড়িয়ে থাকুন" else "Stand still at the plot corner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.LightGray
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Survey Control Panel
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    // Quick Action Row (Undo, Redo, Points List, Reset)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.undoGpsPoint() },
                            enabled = gpsPoints.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("undo_gps_point_button")
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = "Undo", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "পূর্বের কোণ" else "Undo")
                        }

                        OutlinedButton(
                            onClick = { showPointsListDialog = true },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("view_gps_points_list_button")
                        ) {
                            Icon(Icons.Default.FormatListNumbered, contentDescription = "Points", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isBn) "কোণের তালিকা (${gpsPoints.size})" else "Points (${gpsPoints.size})")
                        }

                        IconButton(
                            onClick = {
                                if (gpsPoints.isNotEmpty()) {
                                    showResetConfirmDialog = true
                                }
                            },
                            modifier = Modifier.testTag("reset_gps_survey_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Survey", tint = MaterialTheme.colorScheme.error)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Primary Action Button: "Mark First Corner" or "Mark Corner"
                    Button(
                        onClick = {
                            viewModel.markCornerPoint {
                                Toast.makeText(
                                    context,
                                    if (isBn) "কোণ P${gpsPoints.size} রেকর্ড করা হয়েছে!" else "Corner P${gpsPoints.size} recorded!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        enabled = !isAveraging,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("mark_corner_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (gpsPoints.isEmpty()) MaterialTheme.colorScheme.primary else Color(0xFF1B5E20)
                        )
                    ) {
                        Icon(
                            imageVector = if (gpsPoints.isEmpty()) Icons.Default.AddLocation else Icons.Default.PinDrop,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (gpsPoints.isEmpty()) {
                                if (isBn) "১ম কোণ চিহ্নিত করুন (Mark First Corner)" else "Mark First Corner (P1)"
                            } else {
                                if (isBn) "পরের কোণ চিহ্নিত করুন (Mark P${gpsPoints.size + 1})" else "Mark Next Corner (P${gpsPoints.size + 1})"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Complete Survey Button (Visible when >= 3 points)
                    AnimatedVisibility(visible = gpsPoints.size >= 3) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    viewModel.completeGpsSurvey()
                                    onViewFullResults()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("complete_gps_survey_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isBn) "সীমানা সম্পূর্ণ করুন ও ক্ষেত্রফল দেখুন" else "Complete Boundary & View Area",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Legal & GPS Accuracy Advice Note
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isBn)
                            "সতর্কতা: স্মার্টফোনের GPS মাঠের প্রাথমিক অনুমানের জন্য। আইনি দলিল বা সরকারি রেকর্ডের জন্য লাইসেন্সপ্রাপ্ত আমিন/DGPS আবশ্যক।"
                        else
                            "Notice: Smartphone GPS accuracy is for field estimations. Certified cadastral boundaries require licensed surveyor Total Station / DGPS.",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }

    // Reset Survey Confirmation Dialog
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text(if (isBn) "সার্ভে রিসেট করবেন?" else "Reset Survey?") },
            text = {
                Text(
                    if (isBn)
                        "সমস্ত চিহ্নিত GPS কোণ মুছে ফেলা হবে। আপনি কি নিশ্চিত?"
                    else
                        "All recorded GPS corners will be cleared. Are you sure?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetGpsSurvey()
                        showResetConfirmDialog = false
                    }
                ) {
                    Text(if (isBn) "হ্যাঁ, মুছে ফেলুন" else "Yes, Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text(if (isBn) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Points List & Editor Dialog
    if (showPointsListDialog) {
        AlertDialog(
            onDismissRequest = {
                showPointsListDialog = false
                editingPointIndex = null
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isBn) "চিহ্নিত GPS কোণসমূহ (${gpsPoints.size})" else "Recorded GPS Corners (${gpsPoints.size})")
                }
            },
            text = {
                if (gpsPoints.isEmpty()) {
                    Text(if (isBn) "এখনও কোনো কোণ চিহ্নিত করা হয়নি।" else "No corners marked yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(gpsPoints) { index, pt ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "P${pt.pointIndex} ${if (pt.notes.isNotBlank()) "(${pt.notes})" else ""}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "Lat: ${String.format(Locale.US, "%.6f", pt.latitude)}, Lon: ${String.format(Locale.US, "%.6f", pt.longitude)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            text = "নির্ভুলতা (Accuracy): ±${String.format(Locale.US, "%.1f", pt.accuracyMeters)}m",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = { viewModel.deleteGpsPoint(index) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPointsListDialog = false }) {
                    Text(if (isBn) "ঠিক আছে" else "Close")
                }
            }
        )
    }
}
