package com.anonymouschat.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.animation.core.tween
import  androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.text.BasicTextField
import com.anonymouschat.app.ui.theme.AppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewHeader(
    username: String,
    accountId: String,
    currentSectionTitle: String,
    isSocketConnected: Boolean = false,
    showSearch: Boolean = false,
    onSearchClick: () -> Unit = {},
    onLogout: () -> Unit,
    onShowQr: () -> Unit,
    onScanQr: () -> Unit,
) {
    var showBottomSheet by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(1f)
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(0.dp),
                clip = false
            )
            .background(AppColors.Background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val strokeWidth = 0.5.dp.toPx()
                    val y = size.height - strokeWidth / 2

                    drawLine(
                        color = Color.White.copy(alpha = 0.15f),
                        start = androidx.compose.ui.geometry.Offset(0f, y),
                        end = androidx.compose.ui.geometry.Offset(size.width, y),
                        strokeWidth = strokeWidth
                    )
                }
                .padding(vertical = 4.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Row(
                modifier = Modifier
                    .weight(1.3f)
                    .clickable(
                        onClick = { menuExpanded = true },
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    UserAvatar(
                        name = username,
                        size = 30.dp,
                        id = accountId,
                        fontSize = 15.sp,
                        modifier = Modifier.background(Color.White.copy(0.12f), CircleShape)
                    )

                    SocketPulseIndicator(isConnected = isSocketConnected,)
                }

                Column(
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Text(
                        text = username,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        lineHeight = 1.sp,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "id: ${accountId}",
                        color = Color.White.copy(0.5f),
                        fontSize = 8.sp,
                        lineHeight = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Open account options",
                    tint = Color.White.copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
            }

            Text(
                text = currentSectionTitle,
                color = Color.White,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1.5f)
                    .padding(horizontal = 4.dp)
            )

            Box(
                modifier = Modifier.weight(0.8f),
                contentAlignment = Alignment.CenterEnd
            ) {
                IconButton(
                    onClick = { showBottomSheet = true },
                    modifier = Modifier.size(25.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = "Add Contact Options",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                offset = DpOffset(x = 8.dp, y = 0.dp),
                containerColor = Color(0xFF16161A),
                modifier = Modifier.border(
                    width = 0.5.dp,
                    color = Color.White.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                )
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "Log out",
                            color = Color(0xFFFF5252),
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Logout,
                            contentDescription = "Logout icon",
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onLogout()
                    }
                )
            }
        }

        if (showSearch) {
            Spacer(Modifier.height(12.dp))

            Surface(
                onClick = onSearchClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .padding(horizontal = 10.dp),
                shape = RoundedCornerShape(24),
                color = Color.White.copy(alpha = 0.15f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search Icon",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        text = "Search contacts or messages...",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (showBottomSheet) {
            ModalBottomSheet(
                onDismissRequest = { showBottomSheet = false },
                sheetState = sheetState,
                containerColor = AppColors.Background,
                contentColor = Color.White,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                dragHandle = null
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawWithContent {
                            drawContent()

                            val strokeWidth = 1.5.dp.toPx()
                            val cornerRadius = 24.dp.toPx()
                            val color = Color.White.copy(0.12f)

                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(0f, cornerRadius)
                                arcTo(
                                    rect = androidx.compose.ui.geometry.Rect(0f, 0f, cornerRadius * 2, cornerRadius * 2),
                                    startAngleDegrees = 180f,
                                    sweepAngleDegrees = 90f,
                                    forceMoveTo = false
                                )
                                lineTo(size.width - cornerRadius, 0f)
                                arcTo(
                                    rect = androidx.compose.ui.geometry.Rect(size.width - (cornerRadius * 2), 0f, size.width, cornerRadius * 2),
                                    startAngleDegrees = 270f,
                                    sweepAngleDegrees = 90f,
                                    forceMoveTo = false
                                )
                            }

                            drawPath(
                                path = path,
                                color = color,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokeWidth)
                            )
                        }
                        .padding(start = 16.dp, end = 16.dp, bottom = 5.dp, top = 8.dp)
                ) {
                    Spacer(Modifier.height(5.dp))

                    Text(
                        text = "Add contact",
                        textAlign = TextAlign.Center,
                        fontSize = 18.sp,
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    BottomSheetActionItem(
                        icon = Icons.Filled.QrCodeScanner,
                        title = "Scan QR Code",
                        subtitle = "Scan another user's code to add them",
                        iconContainerColor = AppColors.ElectricBlue,
                        onClick = {
                            showBottomSheet = false
                            onScanQr()
                        }
                    )

                    BottomSheetActionItem(
                        icon = Icons.Filled.QrCode,
                        title = "Show My QR",
                        subtitle = "Let someone scan your code to chat",
                        iconContainerColor = Color.White.copy(alpha = 0.1f),
                        onClick = {
                            showBottomSheet = false
                            onShowQr()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun BottomSheetActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconContainerColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconContainerColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 12.sp,
                )
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = AppColors.TextMuted
                )
            }
        }
    }
}

@Composable
fun SocketPulseIndicator(
    isConnected: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )

    val activeColor = Color(0xFF4EBA6F)
    val inactiveColor = Color(0xFF6E7179)

    val baseColor = if (isConnected) activeColor else inactiveColor
    val currentAlpha = if (isConnected) alpha else 1.0f

    Box(
        modifier = modifier
            .size(9.dp)
            .background(AppColors.Background, CircleShape)
            .padding(1.5.dp)
            .background(
                color = baseColor.copy(alpha = currentAlpha),
                shape = CircleShape
            )
    )
}