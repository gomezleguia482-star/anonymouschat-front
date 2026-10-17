package com.anonymouschat.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FloatingNotification(
    message: String?,
    onDismiss: () -> Unit,
    onConfirm: (() -> Unit)? = null,
    confirmText: String = "CONFIRM",
    cancelText: String = "CANCEL",
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = Color.White
            ) {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = "AnonymousChat",
                        color = Color.Black,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Text(
                        text = message ?: "Error",
                        color = Color.DarkGray,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (onConfirm != null) {
                            Text(
                                text = cancelText,
                                fontSize = 13.sp,
                                color = Color.DarkGray,
                                modifier = Modifier
                                    .clickable { onDismiss() }
                                    .padding(8.dp)
                            )

                            Spacer(modifier = Modifier.width(4.dp))

                            val isDestructive = confirmText.contains("DELETE", ignoreCase = true) ||
                                    confirmText.contains("BLOCK", ignoreCase = true) ||
                                    confirmText.contains("CLEAR", ignoreCase = true)

                            Text(
                                text = confirmText,
                                color = if (isDestructive) Color(0xFFD32F2F) else Color.Black,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clickable { onConfirm() }
                                    .padding(8.dp)
                            )
                        } else {
                            Text(
                                text = "OK",
                                color = Color.Black,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clickable { onDismiss() }
                                    .padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}