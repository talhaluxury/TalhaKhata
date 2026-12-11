package com.talhaluxury.talhakhata.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.talhaluxury.talhakhata.ui.components.KhataLogo
import com.talhaluxury.talhakhata.ui.theme.Navy
import com.talhaluxury.talhakhata.ui.theme.NavyDeep
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(1_200, easing = FastOutSlowInEasing))
        delay(350)
        finished()
    }

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(NavyDeep, Navy, Color(0xFF065F46)))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        KhataLogo(
            Modifier.size(150.dp).graphicsLayer {
                val scale = 0.85f + 0.15f * progress.value
                scaleX = scale
                scaleY = scale
            },
            progress = progress.value,
        )
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.graphicsLayer {
                alpha = progress.value
                translationY = (1f - progress.value) * 40f
            },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Talha Khata", style = MaterialTheme.typography.headlineLarge, color = Color.White)
            Text(
                "Smart business. Clear hisaab.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.75f),
            )
        }
    }
}
