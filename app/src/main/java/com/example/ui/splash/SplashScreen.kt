package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.LumenBrandEmblem
import com.example.ui.theme.LumenBlue
import com.example.ui.theme.LumenPink
import com.example.ui.theme.LumenTheme
import com.example.ui.theme.LumenViolet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Uygulama açılışında yumuşak parıltılı ve yay animasyonlu Lumen karşılama ekranı.
 */
@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoScale = remember { Animatable(0.6f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val glowScale = remember { Animatable(0.8f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            glowScale.animateTo(1.35f, tween(900, easing = FastOutSlowInEasing))
        }
        delay(280L)
        textAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        delay(480L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        // Arka plan yumuşak parıltı halkası
        Box(
            modifier = Modifier
                .size(180.dp)
                .scale(glowScale.value)
                .alpha(logoAlpha.value * 0.28f)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            LumenViolet.copy(alpha = 0.7f),
                            LumenBlue.copy(alpha = 0.35f),
                            LumenPink.copy(alpha = 0.0f)
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LumenBrandEmblem(
                size = 76.dp,
                isAnimating = true,
                contentDescription = stringResource(id = R.string.app_logo_content_description),
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(
                    brush = LumenTheme.colors.accentBrush
                ),
                modifier = Modifier.alpha(textAlpha.value)
            )
        }
    }
}
