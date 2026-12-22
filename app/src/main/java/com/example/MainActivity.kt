package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.firebase.configureAppCheck
import com.example.core.navigation.NavRoute
import com.example.data.local.preferences.SettingsDataStore
import com.example.domain.model.ThemeMode
import com.example.ui.chat.ChatRoute
import com.example.ui.settings.SettingsRoute
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.LumenTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

/**
 * Uygulamanın tek aktivite (single-activity) giriş noktası.
 * DataStore üzerinden tema, yazı boyutu ve dili reaktif uygular;
 * tip güvenli Navigation Compose ile Splash → Chat → Settings geçişlerini yönetir.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsDataStore: SettingsDataStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val scope = rememberCoroutineScope()
            val themeMode by settingsDataStore.themeModeFlow
                .collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            val fontScale by settingsDataStore.fontScaleFlow
                .collectAsStateWithLifecycle(initialValue = 1.0f)
            val languageCode by settingsDataStore.languageCodeFlow
                .collectAsStateWithLifecycle(initialValue = "system")

            val systemDark = isSystemInDarkTheme()
            val isDark = when (themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            val baseContext = LocalContext.current
            val localizedContext = remember(baseContext, languageCode) {
                if (languageCode == "system") baseContext
                else baseContext.createLocalizedContext(languageCode)
            }

            CompositionLocalProvider(LocalContext provides localizedContext) {
                LumenTheme(themeMode = themeMode, fontScale = fontScale) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = NavRoute.Splash,
                        enterTransition = { fadeIn(tween(260)) },
                        exitTransition = { fadeOut(tween(220)) }
                    ) {
                        composable<NavRoute.Splash> {
                            SplashScreen(
                                onFinished = {
                                    navController.navigate(NavRoute.Chat()) {
                                        popUpTo<NavRoute.Splash> { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<NavRoute.Chat> {
                            ChatRoute(
                                isDarkTheme = isDark,
                                onToggleTheme = {
                                    val next = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK
                                    scope.launch { settingsDataStore.saveThemeMode(next) }
                                },
                                onOpenSettings = {
                                    navController.navigate(NavRoute.Settings) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<NavRoute.Settings>(
                            enterTransition = {
                                slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(220))
                            },
                            exitTransition = {
                                slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(180))
                            },
                            popEnterTransition = { fadeIn(tween(220)) },
                            popExitTransition = {
                                slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(200))
                            }
                        ) {
                            SettingsRoute(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun Context.createLocalizedContext(langCode: String): Context {
        val locale = Locale.forLanguageTag(langCode)
        val config = Configuration(resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return createConfigurationContext(config)
    }
}
