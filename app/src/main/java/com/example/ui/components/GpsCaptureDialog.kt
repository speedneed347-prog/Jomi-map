package com.example.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.LanguageManager
import com.google.android.gms.location.LocationServices

@Composable
fun GpsCaptureDialog(
    vertexIndex: Int,
    lang: AppLanguage,
    onDismiss: () -> Unit,
    onLocationCaptured: (Double, Double) -> Unit
) {
    val context = LocalContext.current
    val strings = AppStrings(lang)

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var currentLocation by remember { mutableStateOf<Location?>(null) }
    var isLocating by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!hasPermission) {
            statusMessage = if (lang == AppLanguage.BENGALI) "জিপিএস পারমিশন প্রয়োজন" else "Location permission is required"
        }
    }

    fun requestGpsFix() {
        if (!hasPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }

        isLocating = true
        statusMessage = if (lang == AppLanguage.BENGALI) "স্যাটেলাইট থেকে অবস্থান খোঁজা হচ্ছে..." else "Acquiring GPS fix from satellites..."

        try {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLocation = loc
                    isLocating = false
                    statusMessage = if (lang == AppLanguage.BENGALI) "অবস্থান নির্ণয় সফল!" else "Location acquired!"
                } else {
                    // Try fallback with Android LocationManager
                    val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                    val gpsLoc = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                        ?: locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    if (gpsLoc != null) {
                        currentLocation = gpsLoc
                        isLocating = false
                        statusMessage = if (lang == AppLanguage.BENGALI) "অবস্থান পাওয়া গেছে!" else "Location acquired!"
                    } else {
                        isLocating = false
                        statusMessage = if (lang == AppLanguage.BENGALI) "জিপিএস সিগন্যাল দুর্বল, খোলা মাঠে যান" else "GPS signal weak, try in open field"
                    }
                }
            }.addOnFailureListener {
                isLocating = false
                statusMessage = "GPS error: ${it.localizedMessage}"
            }
        } catch (e: SecurityException) {
            isLocating = false
            statusMessage = "Permission error: ${e.message}"
        }
    }

    LaunchedEffect(Unit) {
        if (hasPermission) {
            requestGpsFix()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val vStr = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits((vertexIndex + 1).toString()) else "${vertexIndex + 1}"
                Text(
                    text = if (lang == AppLanguage.BENGALI) "শীর্ষবিন্দু $vStr এর GPS পয়েন্ট" else "Capture GPS for Vertex $vStr",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = strings.gpsAccuracyNotice,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (currentLocation != null) {
                    val loc = currentLocation!!
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Latitude (অক্ষাংশ): ${String.format("%.6f", loc.latitude)}°",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Longitude (দ্রাঘিমাংশ): ${String.format("%.6f", loc.longitude)}°",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Accuracy: ±${String.format("%.1f", loc.accuracy)} meters",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else if (isLocating) {
                    CircularProgressIndicator(modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (statusMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { requestGpsFix() },
                    modifier = Modifier.fillMaxWidth().testTag("refresh_gps_button")
                ) {
                    Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (lang == AppLanguage.BENGALI) "পুনরায় জিপিএস অবস্থান মাপুন" else "Refresh GPS Location")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    currentLocation?.let { loc ->
                        onLocationCaptured(loc.latitude, loc.longitude)
                    }
                    onDismiss()
                },
                enabled = currentLocation != null,
                modifier = Modifier.testTag("apply_gps_point_button")
            ) {
                Text(if (lang == AppLanguage.BENGALI) "এই পয়েন্ট সংরক্ষণ করুন" else "Use This GPS Point")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (lang == AppLanguage.BENGALI) "বাতিল" else "Cancel")
            }
        }
    )
}
