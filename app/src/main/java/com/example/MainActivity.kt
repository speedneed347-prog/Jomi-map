package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.components.AppBottomNavigation
import com.example.ui.components.TopSurveyorBar
import com.example.ui.screens.CalculatorScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.JomiPorimapTheme
import com.example.viewmodel.LandCalculatorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: LandCalculatorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isDarkMode by viewModel.isDarkMode.collectAsState()
            val language by viewModel.language.collectAsState()
            val activeTab by viewModel.activeTab.collectAsState()
            val currentStep by viewModel.currentStep.collectAsState()

            // Handle system back navigation
            BackHandler {
                if (activeTab != 0) {
                    viewModel.setActiveTab(0)
                } else if (currentStep > 1) {
                    viewModel.setStep(currentStep - 1)
                } else {
                    finish()
                }
            }

            JomiPorimapTheme(darkTheme = isDarkMode) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopSurveyorBar(
                            lang = language,
                            isDarkMode = isDarkMode,
                            onToggleLang = { viewModel.toggleLanguage() },
                            onToggleTheme = { viewModel.toggleDarkMode() }
                        )
                    },
                    bottomBar = {
                        AppBottomNavigation(
                            activeTab = activeTab,
                            lang = language,
                            onTabSelected = { viewModel.setActiveTab(it) }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (activeTab) {
                            0 -> CalculatorScreen(
                                viewModel = viewModel,
                                lang = language
                            )
                            1 -> HistoryScreen(
                                viewModel = viewModel,
                                lang = language
                            )
                            2 -> SettingsScreen(
                                viewModel = viewModel,
                                lang = language
                            )
                        }
                    }
                }
            }
        }
    }
}
