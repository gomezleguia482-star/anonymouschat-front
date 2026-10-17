package com.anonymouschat.app.ui.features.invite

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.ui.components.FloatingNotification
import com.anonymouschat.app.ui.theme.AppColors

@Composable
fun ShowQrScreen(
    accountId: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: InviteViewModel = viewModel(
        factory = InviteViewModelFactory(context, accountId)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.generateInvite()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0A0A0C), Color.Black)
                )
            )
    ) {

        if (uiState is InviteUiState.Error) {
            FloatingNotification(
                message = (uiState as InviteUiState.Error).message,
                onDismiss = { viewModel.clearError() },
                modifier = Modifier.zIndex(5f).align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Go back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    "Invitation code",
                    color = Color.White,
                    fontSize = 18.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Show this QR code to be added.",
                    color = AppColors.TextMuted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                when (val state = uiState) {
                    is InviteUiState.ShowingQr -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // 📦 Contenedor del QR (180.dp)
                            Box(
                                modifier = Modifier
                                    .size(180.dp)
                                    .background(Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = state.bitmap.asImageBitmap(),
                                    contentDescription = "Your invitation QR code.",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Spacer(Modifier.height(20.dp))

                            // 🔘 Row fijada a exactamente 180.dp de ancho (igual que el QR)
                            Row(
                                modifier = Modifier.width(180.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp), // 👈 Mantiene la separación limpia entre botones
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { viewModel.generateInvite() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp), // 👈 Muestra altura fija de 40.dp
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AppColors.ElectricBlue,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = "Generate new QR",
                                        fontSize = 11.5.sp, // Ajustado ligeramente para asegurar que no se corte en pantallas pequeñas
                                        maxLines = 1
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        val success = saveQrToGallery(context, state.bitmap)
                                        if (success) {
                                            Toast.makeText(context, "QR saved to gallery", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "Failed to save QR", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .size(40.dp) // 👈 Misma altura y ancho (40.dp) que el botón principal
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.15f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Save to gallery",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp) // Ícono centrado dentro del marco de 40.dp
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .size(180.dp)
                                .background(Color.White.copy(0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 1.dp
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Spacer(Modifier.height(24.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.Surface, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Each code generates a unique and ephemeral cryptographic session. " +
                                "If you share this code with two people, the second person will not be able to establish a connection because the encryption keys will not match.",
                        color = AppColors.TextMuted,
                        fontSize = 10.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
private fun saveQrToGallery(context: Context, qrBitmap: Bitmap): Boolean {
    val filename = "anonymouschat_invite_${System.currentTimeMillis()}.png"
    val contentValues = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
        put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AnonymousChat")
    }

    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

    return uri?.let { targetUri ->
        try {
            context.contentResolver.openOutputStream(targetUri)?.use { outputStream ->
                qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
            } ?: false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    } ?: false
}