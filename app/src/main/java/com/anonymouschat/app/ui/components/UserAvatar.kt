package com.anonymouschat.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import kotlin.math.abs

@Composable
fun UserAvatar(
    name: String,
    id: String,
    size: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val initials = name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

    val avatarColors = listOf(
        Color(0xFF8B5CF6),
        Color(0xFF3B82F6),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFFEF4444),
        Color(0xFFEC4899),
        Color(0xFF06B6D4),
        Color(0xFF84CC16)
    )

    val colorIndex = abs(id.hashCode()) % avatarColors.size
    val backgroundColor = avatarColors[colorIndex]

    Box(
        modifier = modifier
            .size(size)
            .background(
                color = backgroundColor.copy(alpha = 0.13f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text       = initials,
            color      = backgroundColor,
            fontSize   = fontSize,
            fontWeight = FontWeight.SemiBold
        )
    }
}