package com.anonymouschat.app.ui.features.auth.accountSelector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anonymouschat.app.ui.navigation.AppViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.ui.components.*
import com.anonymouschat.app.ui.theme.AppColors
import com.anonymouschat.app.ui.theme.ParticleSystem
import android.app.Application
import androidx.compose.runtime.remember

import com.anonymouschat.app.ui.components.AuthBotton

@Composable
fun AccountSelectorScreen(
    appViewModel: AppViewModel = viewModel(),
    onAccountSelected: (String) -> Unit,
    onBack: () -> Unit,
    onRegister: () -> Unit = {}
) {
    val appContext = LocalContext.current.applicationContext as Application

    val accountSelectorFactory = remember(appContext, appViewModel) {
        AccountSelectorViewModelFactory(appContext, appViewModel)
    }

    val accountSelectorViewModel: AccountSelectorViewModel = viewModel(factory = accountSelectorFactory)

    // Todo el diseño visual ahora vive DENTRO del Composable de manera correcta:
    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {

        // El fondo de partículas se dibuja primero para quedar detrás de todo
        ParticleSystem(modifier = Modifier.fillMaxSize())

        // Botón superior de retroceso
        TextButton(
            onClick = onBack,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 17.dp, top = 48.dp)
        ) {
            Text(text = "← Back", color = AppColors.TextMuted, fontSize = 14.sp)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.28f))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // Usamos 'accountSelectorViewModel' en lugar de 'viewModel'
                if (accountSelectorViewModel.identities.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "No accounts found",
                            color = Color.White.copy(0.7f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "This device has no registered accounts yet.",
                            color = AppColors.TextMuted,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        // Cambiado a 'accountSelectorViewModel'
                        items(accountSelectorViewModel.identities) { identity ->
                            AccountCard(
                                username = identity.username,
                                id = identity.id,
                                isSelecting = accountSelectorViewModel.isSelecting,
                                onClick = {
                                    accountSelectorViewModel.selectAccount(identity) {
                                        onAccountSelected(identity.id)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 15.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Need a new account?",
                    color = AppColors.SubtitleMuted,
                    fontStyle = FontStyle.Italic,
                    fontSize = 11.5.sp,
                )
                Spacer(Modifier.height(8.dp))
                AuthBotton(
                    text = "Create account",
                    bgColor = AppColors.ElectricBlue,
                    textColor = Color.White,
                    modifier = Modifier.height(46.dp),
                    onClick = onRegister
                )
            }
        }
    }
}

@Composable
fun AccountCard(
    username: String,
    id: String,
    isSelecting: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        enabled = !isSelecting,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isSelecting) 0.5f else 1f),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(0.02f)
        ),
        border = BorderStroke(
            width = 1.dp,
            color = Color.White.copy(0.08f)
        )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                name = username,
                size = 44.dp,
                fontSize = 18.sp,
                id = id,
                modifier = Modifier
                    .background(Color.White.copy(0.08f), CircleShape)
            )

            Spacer(Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = username,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "id: ${id.take(8)}...",
                    color = Color.White.copy(0.3f),
                    fontSize = 11.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }
}