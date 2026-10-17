package com.anonymouschat.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun LogoAnonymousChat(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 680f
        val sy = h / 680f
        drawLogo(sx, sy)
    }
}

private fun DrawScope.drawLogo(sx: Float, sy: Float) {

    // ── CUERPO SOMBRA BASE ────────────────────────────────────────────────
    val bodyPath = Path().apply {
        moveTo(180f * sx, 640f * sy)
        cubicTo(180f * sx, 495f * sy, 222f * sx, 445f * sy, 272f * sx, 412f * sy)
        cubicTo(296f * sx, 397f * sy, 317f * sx, 390f * sy, 340f * sx, 389f * sy)
        cubicTo(363f * sx, 390f * sy, 384f * sx, 397f * sy, 408f * sx, 412f * sy)
        cubicTo(458f * sx, 445f * sy, 500f * sx, 495f * sy, 500f * sx, 640f * sy)
        close()
    }
    drawPath(bodyPath, color = Color(0xFF120420))

    // ── CAPA ──────────────────────────────────────────────────────────────
    val capePath = Path().apply {
        moveTo(192f * sx, 640f * sy)
        cubicTo(194f * sx, 500f * sy, 232f * sx, 448f * sy, 277f * sx, 419f * sy)
        cubicTo(299f * sx, 403f * sy, 319f * sx, 396f * sy, 340f * sx, 395f * sy)
        cubicTo(361f * sx, 396f * sy, 381f * sx, 403f * sy, 403f * sx, 419f * sy)
        cubicTo(448f * sx, 448f * sy, 486f * sx, 500f * sy, 488f * sx, 640f * sy)
        close()
    }
    drawPath(
        capePath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFA78BFA),
                Color(0xFF6D28D9),
                Color(0xFF1E0A40)
            ),
            start = Offset(340f * sx, 395f * sy),
            end = Offset(340f * sx, 640f * sy)
        )
    )

    // Brillo lateral en la capa
    val capeHighlight = Path().apply {
        moveTo(260f * sx, 460f * sy)
        cubicTo(255f * sx, 520f * sy, 250f * sx, 580f * sy, 250f * sx, 630f * sy)
    }
    drawPath(
        capeHighlight,
        color = Color(0xFFD8B4FE).copy(alpha = 0.35f),
        style = Stroke(width = 3f * sx)
    )

    // ── PLIEGUES ─────────────────────────────────────────────────────────
    val strokeLeft = Path().apply {
        moveTo(228f * sx, 630f * sy)
        cubicTo(226f * sx, 530f * sy, 240f * sx, 478f * sy, 262f * sx, 446f * sy)
    }
    drawPath(strokeLeft, color = Color(0xFF4C1D95).copy(alpha = 0.6f),
        style = Stroke(width = 1.5f * sx))

    val strokeRight = Path().apply {
        moveTo(452f * sx, 630f * sy)
        cubicTo(454f * sx, 530f * sy, 440f * sx, 478f * sy, 418f * sx, 446f * sy)
    }
    drawPath(strokeRight, color = Color(0xFF4C1D95).copy(alpha = 0.6f),
        style = Stroke(width = 1.5f * sx))

    // ── SOMBRA EXTERIOR CAPUCHA ──────────────────────────────────────────
    drawOval(
        color = Color(0xFF080210),
        topLeft = Offset((340f - 128f) * sx, (288f - 118f) * sy),
        size = Size(256f * sx, 236f * sy)
    )

    // ── CAPUCHA PRINCIPAL ────────────────────────────────────────────────
    val hoodPath = Path().apply {
        moveTo(222f * sx, 318f * sy)
        cubicTo(220f * sx, 228f * sy, 266f * sx, 168f * sy, 340f * sx, 160f * sy)
        cubicTo(414f * sx, 168f * sy, 460f * sx, 228f * sy, 458f * sx, 318f * sy)
        cubicTo(452f * sx, 360f * sy, 424f * sx, 386f * sy, 392f * sx, 398f * sy)
        cubicTo(376f * sx, 404f * sy, 358f * sx, 408f * sy, 340f * sx, 408f * sy)
        cubicTo(322f * sx, 408f * sy, 304f * sx, 404f * sy, 288f * sx, 398f * sy)
        cubicTo(256f * sx, 386f * sy, 228f * sx, 360f * sy, 222f * sx, 318f * sy)
        close()
    }
    drawPath(
        hoodPath,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFC4B5FD),
                Color(0xFF7C3AED),
                Color(0xFF2E1065)
            ),
            start = Offset(260f * sx, 170f * sy),
            end = Offset(420f * sx, 408f * sy)
        )
    )

    // Filo de luz superior
    val hoodRim = Path().apply {
        moveTo(238f * sx, 230f * sy)
        cubicTo(260f * sx, 190f * sy, 300f * sx, 166f * sy, 340f * sx, 162f * sy)
        cubicTo(380f * sx, 166f * sy, 420f * sx, 190f * sy, 442f * sx, 230f * sy)
    }
    drawPath(
        hoodRim,
        color = Color(0xFFE9D5FF).copy(alpha = 0.55f),
        style = Stroke(width = 3f * sx)
    )

    // Borde inferior capucha oscuro
    val hoodBottomPath = Path().apply {
        moveTo(233f * sx, 348f * sy)
        cubicTo(234f * sx, 382f * sy, 264f * sx, 402f * sy, 308f * sx, 407f * sy)
        cubicTo(322f * sx, 409f * sy, 331f * sx, 410f * sy, 340f * sx, 410f * sy)
        cubicTo(349f * sx, 410f * sy, 358f * sx, 409f * sy, 372f * sx, 407f * sy)
        cubicTo(416f * sx, 402f * sy, 446f * sx, 382f * sy, 447f * sx, 348f * sy)
        close()
    }
    drawPath(hoodBottomPath, color = Color(0xFF080210).copy(alpha = 0.6f))

    // ── ROSTRO OSCURO ────────────────────────────────────────────────────
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1a0a2e), Color(0xFF020005)),
            center = Offset(340f * sx, 308f * sy),
            radius = 76f * sx
        ),
        topLeft = Offset((340f - 76f) * sx, (308f - 72f) * sy),
        size = Size(152f * sx, 144f * sy)
    )
    drawOval(
        color = Color(0xFF020005).copy(alpha = 0.95f),
        topLeft = Offset((340f - 64f) * sx, (316f - 60f) * sy),
        size = Size(128f * sx, 120f * sy)
    )

    // ── OJOS ─────────────────────────────────────────────────────────────
    listOf(316f, 364f).forEach { eyeX ->
        // Glow
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFC084FC).copy(alpha = 0.6f),
                    Color.Transparent
                ),
                center = Offset(eyeX * sx, 304f * sy),
                radius = 24f * sx
            ),
            topLeft = Offset((eyeX - 24f) * sx, (304f - 12f) * sy),
            size = Size(48f * sx, 24f * sy)
        )
        // Iris
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFF3E8FF),
                    Color(0xFFA855F7),
                    Color(0xFF7C3AED)
                ),
                center = Offset(eyeX * sx, 304f * sy),
                radius = 8f * sx
            ),
            topLeft = Offset((eyeX - 7.5f) * sx, (304f - 5f) * sy),
            size = Size(15f * sx, 10f * sy)
        )
        // Brillo
        drawOval(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset((eyeX + 2f - 2.4f) * sx, (302f - 1.8f) * sy),
            size = Size(4.8f * sx, 3.6f * sy)
        )
    }
}