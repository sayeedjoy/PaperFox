package com.debugly.paperfox

import android.os.Build
import android.os.Bundle
import android.view.WindowInsetsController
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.rememberNavBackStack
import com.debugly.paperfox.ui.MainUiState
import com.debugly.paperfox.ui.MainViewModel
import com.debugly.paperfox.ui.navigation.HomeRoute
import com.debugly.paperfox.ui.navigation.PaperFoxNavigation
import com.debugly.paperfox.ui.onboarding.OnboardingScreen
import com.debugly.paperfox.ui.theme.PaperFoxTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { viewModel.uiState.value is MainUiState.Loading }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            window.insetsController?.setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND,
                WindowInsetsController.APPEARANCE_TRANSPARENT_CAPTION_BAR_BACKGROUND,
            )
        }
        setContent {
            val windowSize = calculateWindowSizeClass(this)
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            (state as? MainUiState.Ready)?.let { ready ->
                PaperFoxTheme(themeMode = ready.prefs.themeMode, dynamicColor = ready.prefs.dynamicColor) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        PaperFoxRoot(
                            onboardingComplete = ready.prefs.onboardingComplete,
                            isExpanded = windowSize.widthSizeClass == WindowWidthSizeClass.Expanded,
                            onFinishOnboarding = viewModel::completeOnboarding,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperFoxRoot(
    onboardingComplete: Boolean,
    isExpanded: Boolean,
    onFinishOnboarding: (String) -> Unit,
) {
    if (!onboardingComplete) {
        OnboardingScreen(onFinish = onFinishOnboarding)
    } else {
        val backStack = rememberNavBackStack(HomeRoute)
        PaperFoxNavigation(backStack = backStack, isExpanded = isExpanded)
    }
}
