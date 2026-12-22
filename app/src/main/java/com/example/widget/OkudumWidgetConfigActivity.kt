package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.data.local.ThemePreferencesRepository
import com.example.data.local.ThemeSettings
import com.example.ui.components.WidgetSettingsContent
import com.example.ui.theme.LocalOkudumColors
import com.example.ui.theme.OkudumTheme
import kotlinx.coroutines.launch

/**
 * Native AppWidget Settings Activity launched when the user long-presses the home screen widget
 * and selects "Ayarlar" (Settings) on One UI / Android launchers.
 */
class OkudumWidgetConfigActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(
                RESULT_OK,
                Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            )
        }

        val themePrefs = ThemePreferencesRepository(applicationContext)

        setContent {
            val themeSettings by themePrefs.themeSettingsFlow.collectAsStateWithLifecycle(
                initialValue = ThemeSettings()
            )
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (themeSettings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            OkudumTheme(
                darkTheme = effectiveDark,
                secondaryTone = themeSettings.secondaryTone,
                gradientEnabled = themeSettings.gradientEnabled,
                uiCustomization = themeSettings.customizationFor(effectiveDark)
            ) {
                val colors = LocalOkudumColors.current
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.canvasBackground)
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    WidgetSettingsContent(
                        themeSettings = themeSettings,
                        initialDarkMode = effectiveDark,
                        onUpdateUiCustomization = { isDarkTarget, updatedCustom ->
                            val nextSettings = if (isDarkTarget) {
                                themeSettings.copy(darkUiCustomization = updatedCustom)
                            } else {
                                themeSettings.copy(lightUiCustomization = updatedCustom)
                            }
                            OkudumWidgetStore.syncThemeOnly(applicationContext, nextSettings)
                            scope.launch {
                                themePrefs.setUiCustomization(isDarkTarget, updatedCustom)
                            }
                        },
                        onDone = {
                            OkudumWidgetStore.syncThemeOnly(applicationContext, themeSettings)
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                setResult(
                                    RESULT_OK,
                                    Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                                )
                            }
                            finish()
                        },
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    )
                }
            }
        }
    }
}
