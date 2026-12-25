package com.studynookbible.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch

/** The app's motion: one gentle spring, shared by tabs, screens and popups so they all move alike. */
object Motion {
    fun <T> spring() = spring<T>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
}

/** Grows a popup into place from slightly smaller and transparent when it first appears. */
@Composable
fun Modifier.popIn(): Modifier {
    val scale = remember { Animatable(0.9f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, Motion.spring()) }
        alpha.animateTo(1f, Motion.spring())
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        this.alpha = alpha.value
    }
}
