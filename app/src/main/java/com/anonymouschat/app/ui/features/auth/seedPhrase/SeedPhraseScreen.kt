package com.anonymouschat.app.ui.features.auth.seedPhraseScreen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymouschat.app.AnonymousChatApplication
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.anonymouschat.app.ui.features.auth.register.FieldHeading

import com.anonymouschat.app.ui.components.*
import com.anonymouschat.app.ui.theme.AppColors
import com.anonymouschat.app.ui.features.auth.seedPhrase.SeedPhraseViewModel
import com.anonymouschat.app.ui.features.auth.seedPhrase.SeedPhraseViewModelFactory
import com.anonymouschat.app.ui.features.auth.seedPhrase.SeedPhraseUiState
import com.anonymouschat.app.ui.navigation.AppViewModel
import com.anonymouschat.app.ui.features.auth.register.textFieldColors
import com.anonymouschat.app.ui.theme.ParticleSystem

@Composable
fun SeedPhraseScreen(
    appViewModel: AppViewModel,
    onSuccess: () -> Unit,
    onLogout: () -> Unit,
    onAccountWiped: () -> Unit,
) {
    val context = LocalContext.current

    val viewModel: SeedPhraseViewModel = viewModel(
        factory = remember(context, appViewModel) {
            val app = context.applicationContext as AnonymousChatApplication
            SeedPhraseViewModelFactory(
                context = app,
                appViewModel = appViewModel,
                authModule = app.authModule,
                messagesModule = app.messagesModule
            )
        }
    )

    val seedPhrase by viewModel.seedPhrase.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val username by viewModel.username.collectAsStateWithLifecycle()
    val id = viewModel.id

    var isPasswordVisible by remember { mutableStateOf(false) }
    var isLoggingOut by remember { mutableStateOf(false) }
    val isLoginLoading = uiState is SeedPhraseUiState.Loading && !isLoggingOut

    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {

        ParticleSystem(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f)) // Resorte superior

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(390.dp),
                shape = RoundedCornerShape(32.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFF16151A)
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = Color.White.copy(0.04f)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            name = username,
                            size = 48.dp,
                            fontSize = 18.sp,
                            id = id,
                            modifier = Modifier.background(Color.White.copy(0.06f), CircleShape)
                        )

                        Spacer(Modifier.width(16.dp))

                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = username,
                                color = Color.White,
                                lineHeight = 1.sp,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "id: ${id.take(8)}...",
                                color = Color.White.copy(0.25f),
                                lineHeight = 16.sp,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(color = Color.White.copy(0.04f), thickness = 1.dp)
                    Spacer(Modifier.height(24.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        FieldHeading("Seed phrase")
                        OutlinedTextField(
                            value = seedPhrase,
                            onValueChange = { viewModel.onSeedPhraseChange(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("ghost_zero", color = Color.White.copy(0.15f), fontSize = 13.sp) },
                            singleLine = true,
                            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                    Icon(
                                        imageVector = if (isPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = null,
                                        tint = Color.White.copy(0.3f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = textFieldColors()
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Don't forget",
                            color = Color.White.copy(0.35f),
                            fontSize = 12.sp,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    AuthBotton(
                        text = "Access",
                        bgColor = if (isLoginLoading) AppColors.Surface else Color.White,
                        textColor = if (isLoginLoading) AppColors.TextMuted else AppColors.ElectricBlue,
                        modifier = Modifier
                            .height(46.dp)
                        ,
                        onClick = {
                            if (uiState is SeedPhraseUiState.Loading) return@AuthBotton
                            viewModel.login(onSuccess, onAccountWiped)
                        }
                    )
                }
            }

            Spacer(Modifier.weight(1f))
        }

        TextButton(
            onClick = {
                if (uiState is SeedPhraseUiState.Loading) return@TextButton
                isLoggingOut = true
                viewModel.logout {
                    isLoggingOut = false
                    onLogout()
                }
            },
            colors = ButtonDefaults.textButtonColors(
                contentColor = Color.White.copy(0.4f)
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Color.White.copy(0.4f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Logout",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Loading(visible = isLoginLoading)
        Loading(visible = isLoggingOut)

        val errorMessage = (uiState as? SeedPhraseUiState.Error)?.message
        if (errorMessage != null) {
            FloatingNotification(
                message = errorMessage,
                onDismiss = { viewModel.clearError() },
                modifier = Modifier
                    .zIndex(10f)
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        }
    }
}