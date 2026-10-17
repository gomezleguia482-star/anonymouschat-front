package com.anonymouschat.app.ui.features.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.ui.theme.AppColors

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModelFactory(LocalContext.current)
    )
) {
    val uiState by viewModel.uiState.collectAsState()

    // Diálogo de confirmación -- SOLO se muestra antes de ACTIVAR (es
    // la acción destructiva). Desactivar no necesita confirmación.
    var showConfirmDialog by remember { mutableStateOf(false) }

    val cardBackground = Color(0xFF1E1E22)
    val dividerColor = Color(0xFF2D2D32)
    val textMutedColor = Color(0xFF8E8E93)
    val dangerColor = Color(0xFFE05555)

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = cardBackground,
            title = {
                Text(
                    text = "¿Activar autodestrucción?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Si fallás 5 intentos de acceso seguidos, tu cuenta se " +
                            "eliminará de forma PERMANENTE en el servidor. No hay " +
                            "forma de recuperarla después -- ni nosotros podemos " +
                            "revertirlo.",
                    color = textMutedColor,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmDialog = false
                    viewModel.setSecurityWipe(true)
                }) {
                    Text("Activar", color = dangerColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) {
                    Text("Cancelar", color = textMutedColor)
                }
            }
        )
    }

    uiState.errorMessage?.let { message ->
        LaunchedEffect(message) {
            // El snackbar/host se resuelve solo mostrando el texto acá
            // abajo por simplicidad; si tenés un SnackbarHost global en
            // el Scaffold padre, este bloque se puede reemplazar por
            // esa llamada en su lugar.
        }
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        containerColor = AppColors.Background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            SettingsSection(title = "Security & Privacy", backgroundColor = cardBackground, textColor = textMutedColor) {

                if (uiState.isLoading) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    }
                } else {
                    SettingsSwitchRow(
                        title = "Auto-Self Destruct (5 Failures)",
                        subtitle = "Wipe your account permanently after 5 wrong seed phrase attempts",
                        checked = uiState.securityWipeEnabled,
                        enabled = !uiState.isSaving,
                        textColor = textMutedColor,
                        onCheckedChange = { newValue ->
                            if (newValue) {
                                // Activar es destructivo -- pide confirmación primero.
                                showConfirmDialog = true
                            } else {
                                // Desactivar no necesita confirmación.
                                viewModel.setSecurityWipe(false)
                            }
                        }
                    )

                    uiState.errorMessage?.let { message ->
                        Text(
                            text = message,
                            color = dangerColor,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    backgroundColor: Color,
    textColor: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Text(
            text = title.uppercase(),
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(backgroundColor)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    textColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = textColor,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF4A4A50),
                uncheckedThumbColor = textColor,
                uncheckedTrackColor = Color(0xFF121214)
            )
        )
    }
}