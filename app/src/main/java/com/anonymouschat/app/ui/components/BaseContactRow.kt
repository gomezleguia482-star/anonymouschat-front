package com.anonymouschat.app.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymouschat.app.ui.theme.AppColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BaseContactRow(
    title: String,
    subtitle: String,
    contactId: String,
    modifier: Modifier = Modifier,
    unreadCount: Int? = null,
    isFavorite: Boolean = false,
    isBlocked: Boolean = false,
    isSelected: Boolean = false,
    onAvatarClick: (() -> Unit)? = null,
    onRowClick: (() -> Unit)? = null,
    onRowLongClick: (() -> Unit)? = null,
    endContent: @Composable (RowScope.() -> Unit)? = null
) {
    val backgroundColor = if (isSelected) {
        Color.White.copy(0.2f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .then(
                if (onRowClick != null || onRowLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = { onRowClick?.invoke() },
                        onLongClick = { onRowLongClick?.invoke() }
                    )
                } else {
                    Modifier
                }
            )
            .padding(vertical = 12.dp, horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            UserAvatar(
                name = title,
                size = 48.dp,
                fontSize = 18.sp,
                id = contactId,
                modifier = Modifier
                    .then(if (onAvatarClick != null && !isSelected) Modifier.clickable(onClick = onAvatarClick) else Modifier)
            )

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(50)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = if (isBlocked) Color.White.copy(alpha = 0.5f) else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )

                if (isFavorite && !isBlocked) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Favorite",
                        tint = Color(0xFFFFC107),
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isBlocked) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = "Blocked",
                        tint = Color.Red.copy(alpha = 0.4f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Text(
                text = if (isBlocked) "Blocked contact" else subtitle,
                color = Color.White.copy(0.4f),
                fontSize = 12.sp
            )
        }

        if (!isSelected && !isBlocked && unreadCount != null && unreadCount > 0) {
            Box(
                modifier = Modifier
                    .background(AppColors.ElectricBlue, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    color = Color.White,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.width(12.dp))
        }

        endContent?.invoke(this)
    }
}