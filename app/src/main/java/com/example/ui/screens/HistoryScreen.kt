package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.PdfExporter
import com.example.calculator.PolygonCalculator
import com.example.data.LandCalculationEntity
import com.example.model.*
import com.example.viewmodel.LandCalculatorViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun HistoryScreen(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = AppStrings(lang)
    val historyList by viewModel.history.collectAsState()
    val settings by viewModel.conversionSettings.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var renameEntity by remember { mutableStateOf<LandCalculationEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filteredList = remember(historyList, searchQuery) {
        if (searchQuery.isBlank()) historyList
        else {
            val q = searchQuery.lowercase(Locale.getDefault())
            historyList.filter {
                it.plotName.lowercase(Locale.getDefault()).contains(q) ||
                        it.ownerName.lowercase(Locale.getDefault()).contains(q) ||
                        it.mouzaOrKhatian.lowercase(Locale.getDefault()).contains(q)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Header & Clear All Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.tabHistory,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            if (historyList.isNotEmpty()) {
                TextButton(
                    onClick = { showClearConfirm = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(strings.clearHistory)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text(if (lang == AppLanguage.BENGALI) "প্লট, মালিক বা মৌজা খুঁজুন..." else "Search by plot, owner, or mouza...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (searchQuery.isNotBlank()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("history_search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = strings.noHistory,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredList, key = { it.id }) { item ->
                    HistoryItemCard(
                        entity = item,
                        settings = settings,
                        lang = lang,
                        onLoad = { viewModel.loadCalculation(item) },
                        onRename = { renameEntity = item },
                        onDelete = { viewModel.deleteCalculation(item.id) },
                        onSharePdf = {
                            val breakdown = settings.toBighaKathaChatak(item.areaSqFt)
                            val dummyResult = CalculationResult(
                                areaSqFt = item.areaSqFt,
                                perimeterFt = item.perimeterFt,
                                sidesCount = item.sidesCount,
                                isExact = item.isExact,
                                method = try { CalculationMethod.valueOf(item.method) } catch (e: Exception) { CalculationMethod.TRIANGULATION },
                                vertices = PolygonCalculator.generateRegularPolygonVertices(item.sidesCount, item.perimeterFt / item.sidesCount)
                            )
                            val file = PdfExporter.generateAndSharePdf(
                                context = context,
                                plotName = item.plotName,
                                ownerName = item.ownerName,
                                mouzaOrKhatian = item.mouzaOrKhatian,
                                result = dummyResult,
                                settings = settings,
                                primaryUnit = AreaUnit.DECIMAL,
                                lang = lang
                            )
                            if (file != null) {
                                PdfExporter.sharePdf(context, file)
                            } else {
                                Toast.makeText(context, "Could not export PDF", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    // Rename Dialog
    if (renameEntity != null) {
        var newNameText by remember { mutableStateOf(renameEntity!!.plotName) }
        AlertDialog(
            onDismissRequest = { renameEntity = null },
            title = { Text(strings.rename) },
            text = {
                OutlinedTextField(
                    value = newNameText,
                    onValueChange = { newNameText = it },
                    label = { Text(if (lang == AppLanguage.BENGALI) "নতুন নাম" else "New Plot Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_text_field")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newNameText.isNotBlank()) {
                            viewModel.renameCalculation(renameEntity!!.id, newNameText)
                        }
                        renameEntity = null
                    },
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text(if (lang == AppLanguage.BENGALI) "সংরক্ষণ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameEntity = null }) {
                    Text(if (lang == AppLanguage.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }

    // Clear All Confirm
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(strings.clearHistory) },
            text = {
                Text(if (lang == AppLanguage.BENGALI) "আপনি কি নিশ্চিত যে সমস্ত সংরক্ষিত জমির হিসাব মুছে ফেলতে চান?" else "Are you sure you want to delete all saved calculation history?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (lang == AppLanguage.BENGALI) "সব মুছুন" else "Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(if (lang == AppLanguage.BENGALI) "বাতিল" else "Cancel")
                }
            }
        )
    }
}

@Composable
private fun HistoryItemCard(
    entity: LandCalculationEntity,
    settings: ConversionSettings,
    lang: AppLanguage,
    onLoad: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onSharePdf: () -> Unit
) {
    val strings = AppStrings(lang)
    val dateStr = remember(entity.surveyDate) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(entity.surveyDate))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("history_item_${entity.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entity.plotName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (entity.ownerName.isNotBlank() || entity.mouzaOrKhatian.isNotBlank()) {
                        Text(
                            text = listOf(entity.ownerName, entity.mouzaOrKhatian).filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Precision Badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (entity.isExact) Color(0xFFE8F5E9) else Color(0xFFFFF3E0)
                ) {
                    Text(
                        text = if (entity.isExact) (if (lang == AppLanguage.BENGALI) "নিখুঁত" else "Exact") else (if (lang == AppLanguage.BENGALI) "আনুমানিক" else "Approx"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (entity.isExact) Color(0xFF2E7D32) else Color(0xFFE65100),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Area Metrics Highlight
            val decimalVal = settings.convertFromSqFt(entity.areaSqFt, AreaUnit.DECIMAL)
            val breakdown = settings.toBighaKathaChatak(entity.areaSqFt)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${LanguageManager.formatNumber(decimalVal, 3, lang)} ${if (lang == AppLanguage.BENGALI) "শতক" else "Decimal"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (lang == AppLanguage.BENGALI) breakdown.formatBn() else breakdown.formatEn(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${LanguageManager.formatNumber(entity.areaSqFt, 1, lang)} sq ft",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val sCount = if (lang == AppLanguage.BENGALI) LanguageManager.toBengaliDigits(entity.sidesCount.toString()) else "${entity.sidesCount}"
                    Text(
                        text = "$sCount ${if (lang == AppLanguage.BENGALI) "বাহু" else "sides"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = dateStr,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.outline
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onSharePdf, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF", tint = Color(0xFF2E7D32), modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRename, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                }

                Spacer(modifier = Modifier.width(6.dp))

                Button(
                    onClick = onLoad,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (lang == AppLanguage.BENGALI) "লোড / দেখুন" else "Load / Edit", fontSize = 12.sp)
                }
            }
        }
    }
}
