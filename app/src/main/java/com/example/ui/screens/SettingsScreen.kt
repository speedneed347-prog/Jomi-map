package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppLanguage
import com.example.model.AppStrings
import com.example.model.ConversionSettings
import com.example.viewmodel.LandCalculatorViewModel

@Composable
fun SettingsScreen(
    viewModel: LandCalculatorViewModel,
    lang: AppLanguage,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = AppStrings(lang)
    val currentSettings by viewModel.conversionSettings.collectAsState()

    var decimalSqFtText by remember(currentSettings) { mutableStateOf(currentSettings.sqFtPerDecimal.toString()) }
    var kathaSqFtText by remember(currentSettings) { mutableStateOf(currentSettings.sqFtPerKatha.toString()) }
    var bighaKathaText by remember(currentSettings) { mutableStateOf(currentSettings.kathaPerBigha.toString()) }
    var acreSqFtText by remember(currentSettings) { mutableStateOf(currentSettings.sqFtPerAcre.toString()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = if (lang == AppLanguage.BENGALI) "কনভার্সন সেটিংস ও আঞ্চলিক নিয়ম" else "Conversion Settings & WB Rules",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (lang == AppLanguage.BENGALI) "পশ্চিমবঙ্গের আঞ্চলিক হিসাব ভেদে কাঠা ও শতকের মাপ কাস্টমাইজ করুন।" else "Customize West Bengal regional land unit standards if required in your district.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Conversion Inputs Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (lang == AppLanguage.BENGALI) "পশ্চিমবঙ্গ রূপান্তর ফ্যাক্টর (ডিফল্ট মান)" else "Conversion Factors (Defaults)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = decimalSqFtText,
                        onValueChange = { decimalSqFtText = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "১ শতক / ডেসিমেল (বর্গফুট)" else "1 Decimal / Shotok (Square Feet)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("decimal_sqft_setting")
                    )

                    OutlinedTextField(
                        value = kathaSqFtText,
                        onValueChange = { kathaSqFtText = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "১ কাঠা (বর্গফুট) [স্ট্যান্ডার্ড: ৭২০]" else "1 Katha (Square Feet) [Standard: 720]") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("katha_sqft_setting")
                    )

                    OutlinedTextField(
                        value = bighaKathaText,
                        onValueChange = { bighaKathaText = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "১ বিঘা = কত কাঠা? [ডিফল্ট: ২০]" else "1 Bigha (Katha count) [Default: 20]") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bigha_katha_setting")
                    )

                    OutlinedTextField(
                        value = acreSqFtText,
                        onValueChange = { acreSqFtText = it },
                        label = { Text(if (lang == AppLanguage.BENGALI) "১ একর (বর্গফুট) [ডিফল্ট: ৪৩,৫৬০]" else "1 Acre (Square Feet) [Default: 43,560]") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val standard = ConversionSettings()
                                viewModel.setConversionSettings(standard)
                                Toast.makeText(context, if (lang == AppLanguage.BENGALI) "ডিফল্ট মান পুনরুদ্ধার হয়েছে" else "Reset to WB Defaults", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (lang == AppLanguage.BENGALI) "ডিফল্ট মান" else "Reset Defaults")
                        }

                        Button(
                            onClick = {
                                val dec = decimalSqFtText.toDoubleOrNull() ?: 435.6
                                val katha = kathaSqFtText.toDoubleOrNull() ?: 720.0
                                val bigha = bighaKathaText.toDoubleOrNull() ?: 20.0
                                val acre = acreSqFtText.toDoubleOrNull() ?: 43560.0
                                viewModel.setConversionSettings(
                                    ConversionSettings(
                                        sqFtPerDecimal = dec,
                                        sqFtPerKatha = katha,
                                        kathaPerBigha = bigha,
                                        sqFtPerAcre = acre
                                    )
                                )
                                Toast.makeText(context, if (lang == AppLanguage.BENGALI) "সেটিংস সংরক্ষিত হয়েছে" else "Settings saved", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f).testTag("save_settings_btn")
                        ) {
                            Text(if (lang == AppLanguage.BENGALI) "প্রয়োগ করুন" else "Apply Changes")
                        }
                    }
                }
            }
        }

        // 2. Educational Land Surveying Guide
        item {
            Text(
                text = if (lang == AppLanguage.BENGALI) "সার্ভেয়ার নির্দেশিকা ও জ্ঞানকোষ" else "Surveyor Guide & Land Knowledge",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))

            SurveyInfoCard(
                title = if (lang == AppLanguage.BENGALI) "কেন শুধুমাত্র ৪ বাহুর মাপ দিয়ে সঠিক ক্ষেত্রফল নির্ণয় অসম্ভব?" else "Why Side Lengths Alone Cannot Determine Exact Polygon Area",
                body = if (lang == AppLanguage.BENGALI)
                    "ত্রিভুজ ব্যতীত (৩ বাহু) কোনো বহুভুজ অনমনীয় (rigid) নয়। চারটি সমান বাহু দিয়ে যেমন বর্গক্ষেত্র তৈরি করা যায়, তেমনই সেটিকে হেলিয়ে দিলে রম্বস হয়ে যায়—যার ক্ষেত্রফল অনেক কমে যায়, অথচ চার বাহুর মাপ একই থাকে! তাই ৪ বা তার বেশি বাহুর জমির ক্ষেত্রে অন্তত একটি কর্ণ (Diagonal) বা কোণ (Angle) মাপতেই হবে।"
                else
                    "Unlike triangles, polygons with 4 or more sides are flexible hinges. A 4-sided plot with fixed side lengths can deform from a rectangle into an oblique rhomboid with significantly reduced area! Real legal surveys must measure diagonals or coordinates to fix the exact area.",
                icon = Icons.Default.HelpOutline
            )
        }

        item {
            SurveyInfoCard(
                title = if (lang == AppLanguage.BENGALI) "অমিন ও সার্ভেয়ারদের ত্রিভুজায়ন পদ্ধতি" else "Amin & Surveyor Triangulation Method",
                body = if (lang == AppLanguage.BENGALI)
                    "পশ্চিমবঙ্গের মৌজা জরিপ ও সরকারি ল্যান্ড সার্ভেতে বহুভুজ জমিকে অভ্যন্তরীণ কর্ণ টেনে একাধিক ত্রিভুজে ভাগ করা হয়। এরপর হেরন সূত্রের মাধ্যমে s = (a+b+c)/2 এবং ক্ষেত্রফল = √[s(s-a)(s-b)(s-c)] দিয়ে প্রতিটি ত্রিভুজের নিখুঁত মাপ বের করে যোগ করা হয়।"
                else
                    "In West Bengal land surveys, irregular parcels are divided into N-2 triangles by measuring N-3 diagonals. Heron's formula calculates each triangle's exact area without angular distortion.",
                icon = Icons.Default.Category
            )
        }

        item {
            SurveyInfoCard(
                title = if (lang == AppLanguage.BENGALI) "পশ্চিমবঙ্গ জমির মাপ একক অভিধান" else "West Bengal Land Units Dictionary",
                body = if (lang == AppLanguage.BENGALI)
                    "• ১ ডেসিমেল / শতক = ৪৩৫.৬ বর্গফুট (বর্গ গজ ৪৮.৪)\n" +
                            "• ১ কাঠা = ৭২০ বর্গফুট (১৬ ছটাক)\n" +
                            "• ১ ছটাক = ৪৫ বর্গফুট\n" +
                            "• ১ বিঘা = ২০ কাঠা = ১৪,৪০০ বর্গফুট (৩৩.০৫৭৮ শতক)\n" +
                            "• ১ একর = ১০০ শতক = ৩.০২৫ বিঘা = ৪৩,৫৬০ বর্গফুট\n" +
                            "• ১ লিঙ্ক / কড়ি (Gunter's Chain) = ৭.৯২ ইঞ্চি = ০.৬৬ ফুট"
                else
                    "• 1 Decimal / Shotok = 435.6 sq ft\n" +
                            "• 1 Katha = 720 sq ft (16 Chatak)\n" +
                            "• 1 Chatak = 45 sq ft\n" +
                            "• 1 Bigha = 20 Katha = 14,400 sq ft (33.06 Decimal)\n" +
                            "• 1 Acre = 100 Decimal = 3.025 Bigha = 43,560 sq ft\n" +
                            "• 1 Link (Kori) = 7.92 inches = 0.66 feet",
                icon = Icons.Default.MenuBook
            )
        }

        // Offline and App Badge
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = Color(0xFF2E7D32),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (lang == AppLanguage.BENGALI) "১০০% অফলাইন কার্যকরী" else "100% Offline Functionality",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (lang == AppLanguage.BENGALI) "ইন্টারনেট ছাড়া মাঠ পর্যায়ে ব্যবহারের জন্য সম্পূর্ণ প্রস্তুত" else "Ready for field surveying in remote rural locations without internet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SurveyInfoCard(
    title: String,
    body: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }
}
