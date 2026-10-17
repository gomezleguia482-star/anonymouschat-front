package com.anonymouschat.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.anonymouschat.app.ui.theme.AppColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AliasDialogSheet(
    show: Boolean,
    onDismiss: (defaultName: String) -> Unit,
    onConfirm: (alias: String) -> Unit,
) {
    if (show) {
        var aliasInput by remember { mutableStateOf("") }

        ModalBottomSheet(
            onDismissRequest = {
                val defaultName = aliasInput.trim().ifBlank { "New contact" }
                onDismiss(defaultName)
            },
            containerColor = AppColors.Background,
            contentColor = Color.White,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            dragHandle = null
        ){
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
                    .padding(start = 40.dp, end = 40.dp, bottom = 15.dp, top = 10.dp)
            ){
                Text(
                    text = "Set local alias",
                    color = Color.White,
                    fontSize = 18.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "This information is 100% local and only you can see it.",
                    color = AppColors.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                OutlinedTextField(
                    value = aliasInput,
                    onValueChange = { aliasInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("ghost_zero", color = Color.White.copy(0.1f), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.05f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.04f),
                        focusedContainerColor = Color.White.copy(0.06f),
                        unfocusedContainerColor = Color.White.copy(0.06f),
                        cursorColor = Color.White,
                    )
                )

                Spacer(Modifier.height(15.dp))

                Button(
                    onClick = {
                        onConfirm(aliasInput.trim())
                    },
                    modifier = Modifier
                        .width(170.dp)
                        .height(44.dp)
                        .align(Alignment.CenterHorizontally),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.ElectricBlue
                    )
                ) {
                    Text("Accept", fontSize = 14.sp, color = Color.White)
                }
            }
        }
    }
}