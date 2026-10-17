package com.anonymouschat.app.ui.features.chat

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.data.local.db.entity.DecryptedMessageEntity
import com.anonymouschat.app.ui.components.FloatingNotification
import com.anonymouschat.app.ui.theme.AppColors

@Composable
fun ChatScreen(
    peerSessionId: String,
    targetMessageId: String? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ChatViewModel = viewModel(
        factory = ChatViewModelFactory(context, peerSessionId)
    )

    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val reversedMessages = remember(messages) { messages.reversed() }

    // 🎯 Control del ID que se está animando
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }
    val highlightAnimatable = remember { Animatable(0f) }

    // 🎯 Efecto de Scroll + Animación
    LaunchedEffect(targetMessageId, reversedMessages) {
        if (!targetMessageId.isNullOrBlank() && reversedMessages.isNotEmpty()) {
            val targetIndex = reversedMessages.indexOfFirst { it.id.toString() == targetMessageId }

            if (targetIndex != -1) {
                listState.animateScrollToItem(targetIndex)
                highlightedMessageId = targetMessageId
                highlightAnimatable.snapTo(0f)
                highlightAnimatable.animateTo(0.6f, animationSpec = tween(300))
                highlightAnimatable.animateTo(0f, animationSpec = tween(1200))
                highlightedMessageId = null
            }
        } else if (targetMessageId == null && messages.isNotEmpty()) {
            listState.animateScrollToItem(0)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {

        if (errorMessage != null) {
            FloatingNotification(
                message = errorMessage!!,
                onDismiss = { viewModel.clearError() },
                modifier = Modifier
                    .zIndex(1f)
                    .align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Text("← Back", color = AppColors.TextMuted, fontSize = 14.sp)
                }
            }

            // Lista de mensajes
            if (messages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No messages yet. Say hi!",
                        color = AppColors.TextMuted,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom)
                ) {
                    items(
                        items = reversedMessages,
                        key = { message -> message.id },
                        contentType = { message -> message.isOutgoing } // ⚡ Mejora la reutilización de la lista
                    ) { message ->
                        val isHighlighted = message.id.toString() == highlightedMessageId

                        MessageBubble(
                            message = message,
                            highlightAlpha = if (isHighlighted) highlightAnimatable.value else 0f
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 0.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        modifier = Modifier.weight(1f),
                        placeholder = {
                            Text("Message", color = AppColors.TextMuted.copy(alpha = 0.5f), fontSize = 15.sp)
                        },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 6,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            disabledBorderColor = Color.Transparent,
                            focusedContainerColor = AppColors.Surface,
                            unfocusedContainerColor = AppColors.Surface
                        )
                    )

                    Spacer(Modifier.width(6.dp))

                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() && !isSending) {
                                viewModel.sendMessage(inputText)
                                inputText = ""
                            }
                        },
                        enabled = !isSending,
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                color = if (inputText.isNotBlank() && !isSending)
                                    AppColors.ElectricBlue
                                else
                                    AppColors.Surface,
                                shape = RoundedCornerShape(50)
                            )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = if (inputText.isNotBlank() && !isSending) Color.White else AppColors.TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

private val timeFormatter = SimpleDateFormat("hh:mm a", Locale.getDefault())

fun formatMessageTime(timestamp: Long): String {
    return timeFormatter.format(Date(timestamp))
}

@Composable
fun MessageBubble(
    message: DecryptedMessageEntity,
    highlightAlpha: Float = 0f,
    maxLinesCollapsed: Int = 5
) {
    var isExpanded by remember { mutableStateOf(false) }
    var isOverflowing by remember { mutableStateOf(false) }

    val baseColor = if (message.isOutgoing) AppColors.ElectricBlue else Color.White.copy(0.2f)

    val finalBackgroundColor = if (highlightAlpha > 0f) {
        val overlayColor = Color(0xFFFFD700)
        lerp(baseColor, overlayColor, highlightAlpha)
    } else {
        baseColor
    }

    // ⚡ Memorizamos la hora formateada
    val formattedTime = remember(message.timestamp) { formatMessageTime(message.timestamp) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isOutgoing) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = finalBackgroundColor,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)
                .widthIn(max = 260.dp)
        ) {
            Column {
                Text(
                    text = message.content,
                    color = Color.White,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    maxLines = if (isExpanded) Int.MAX_VALUE else maxLinesCollapsed,
                    onTextLayout = { textLayoutResult ->
                        // ⚡ Solo actualizamos si realmente cambió el desbordamiento sin bucles
                        if (!isExpanded && textLayoutResult.hasVisualOverflow != isOverflowing) {
                            isOverflowing = textLayoutResult.hasVisualOverflow
                        }
                    }
                )

                if (isOverflowing || isExpanded) {
                    Text(
                        text = if (isExpanded) "See less" else "See more...",
                        color = if (message.isOutgoing) Color.White.copy(alpha = 0.85f) else AppColors.ElectricBlue,
                        fontSize = 11.sp,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 2.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                isExpanded = !isExpanded
                            }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                MessageTime(
                    formattedTime = formattedTime,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
fun MessageTime(
    formattedTime: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = formattedTime,
        fontSize = 8.5.sp,
        color = Color.White.copy(alpha = 0.65f),
        lineHeight = 9.sp,
        modifier = modifier
    )
}