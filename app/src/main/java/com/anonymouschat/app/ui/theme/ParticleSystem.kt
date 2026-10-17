package com.anonymouschat.app.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Star(
    val id: Int,
    val xFraction: Float, // Posición base horizontal fija (0.0 a 1.0)
    val yFraction: Float, // Posición base vertical fija (0.0 a 1.0)
    val maxSize: Float,   // Tamaño máximo de la estrella
    val durationMs: Int,  // Duración de un ciclo completo de parpadeo
    val delayMs: Int,     // Retraso para que no todas parpadeen al mismo tiempo
    val driftRadius: Float // Qué tanto puede "orbitar" de su centro (movimiento sutil)
)

@Composable
fun ParticleSystem(modifier: Modifier = Modifier) {
    // Incrementamos un poco la cantidad de partículas (ej: de 12 a 24) porque las estrellas
    // al ser estáticas y más sutiles lucen mejor con un poco más de densidad en pantalla.
    val stars = remember {
        List(25) { i ->
            Star(
                id = i,
                xFraction = Random.nextFloat(),
                yFraction = Random.nextFloat(), // Distribuidas por toda la pantalla
                maxSize = Random.nextFloat() * 3.5f + 1.5f, // Tamaños de estrellas pequeños y realistas
                durationMs = Random.nextInt(3000, 5500),
                delayMs = Random.nextInt(0, 3000),
                driftRadius = Random.nextFloat() * 12f + 4f // Rango de movimiento sutil (en píxeles)
            )
        }
    }

    val progresses = stars.map { star ->
        val anim = remember { Animatable(0f) }
        LaunchedEffect(star.id) {
            delay(star.delayMs.toLong())
            while (true) {
                anim.snapTo(0f)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = star.durationMs,
                        easing = LinearEasing
                    )
                )
            }
        }
        anim.value
    }

    // 🌟 Aplicamos zIndex(10f) directamente al modificador del Canvas para superponerlo
    Canvas(modifier = modifier.zIndex(10f)) {
        val w = size.width
        val h = size.height

        stars.forEachIndexed { i, star ->
            val progress = progresses[i]

            // 1. Efecto de parpadeo (Twinkle) usando una curva sinusoidal.
            // Sube suavemente, brilla al máximo, y decae suavemente.
            val rawAlpha = sin(progress * Math.PI).toFloat()
            val alpha = rawAlpha * 0.7f // Opacidad máxima controlada

            // 2. El tamaño varía junto con el brillo para dar volumen
            val currentScale = 0.4f + (rawAlpha * 0.6f)

            // 3. Movimiento sutil en su propio eje (Drift)
            // Usamos seno y coseno sobre el progreso para que describa una pequeña órbita elíptica
            val angle = progress * 2 * Math.PI
            val driftX = cos(angle).toFloat() * star.driftRadius
            val driftY = sin(angle).toFloat() * star.driftRadius

            // Posición final: Centro de la estrella + su pequeño vaivén orbital
            val x = (star.xFraction * w) + driftX
            val y = (star.yFraction * h) + driftY

            if (alpha > 0f) {
                drawCircle(
                    color = Color(0xFFA240FF).copy(alpha = alpha), // Mantiene tu elegante púrpura
                    radius = star.maxSize * currentScale,
                    center = Offset(x, y)
                )
            }
        }
    }
}