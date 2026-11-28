package com.truetank.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.truetank.app.data.local.DatabaseSeeder
import com.truetank.app.data.local.OnboardingPreferences
import com.truetank.app.ui.navigation.TrueTankAppShell
import com.truetank.app.ui.theme.TrueTankTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var databaseSeeder: DatabaseSeeder
    @Inject lateinit var onboardingPreferences: OnboardingPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isSeeded by databaseSeeder.isSeeded.collectAsStateWithLifecycle()
            val onboardingDone by onboardingPreferences.completed.collectAsStateWithLifecycle()
            val isDarkTheme by onboardingPreferences.isDarkTheme.collectAsStateWithLifecycle()

            LaunchedEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDarkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }

            TrueTankTheme(darkTheme = isDarkTheme) {
                TrueTankAppShell(
                    isSeeded = isSeeded,
                    onboardingCompleted = onboardingDone,
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = onboardingPreferences::setDarkTheme
                )
            }
        }
    }
}
