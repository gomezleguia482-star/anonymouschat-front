package com.anonymouschat.app.ui.features.auth.register

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.anonymouschat.app.AnonymousChatApplication
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import  androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.text.font.FontStyle

import com.anonymouschat.app.ui.components.*
import com.anonymouschat.app.ui.navigation.AppViewModel
import com.anonymouschat.app.ui.theme.AppColors
import com.anonymouschat.app.ui.theme.ParticleSystem


@Composable
fun RegisterScreen(
    appViewModel: AppViewModel = viewModel(),
    onSuccess: (String) -> Unit = {},
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current

    val registerViewModel: RegisterViewModel = viewModel(
        factory = remember(context, appViewModel) {
            val app = context.applicationContext as AnonymousChatApplication
            RegisterViewModelFactory(
                context = app,
                appViewModel = appViewModel,
                authModule = app.authModule
            )
        }
    )

    val uiState by registerViewModel.uiState.collectAsStateWithLifecycle()
    val isLoading = uiState is RegisterUiState.Loading

    var currentStep by remember { mutableStateOf(1) }
    var username by remember { mutableStateOf("") }
    var seedPhrase by remember { mutableStateOf("") }
    var confirmedSeed by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val validation = remember(seedPhrase) { SeedPhraseValidator.validate(seedPhrase) }

    LaunchedEffect(uiState) {
        if (uiState is RegisterUiState.Success) {
            onSuccess("")
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {
        ParticleSystem(modifier = Modifier.fillMaxSize())

        val errorMessage = (uiState as? RegisterUiState.Error)?.message ?: localError
        if (errorMessage != null) {
            FloatingNotification(
                message = errorMessage,
                onDismiss = {
                    registerViewModel.clearError()
                    localError = null
                },
                modifier = Modifier.zIndex(1f).align(Alignment.Center)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(52.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                TextButton(onClick = { if (currentStep > 1) currentStep-- else onBack() }) {
                    Text(text = "← Back", color = AppColors.TextMuted, fontSize = 14.sp)
                }
            }

            Spacer(Modifier.height(8.dp))

            StepIndicator(
                steps = listOf("Username", "Seed phrase", "Confirm"),
                currentStep = currentStep
            )

            Spacer(Modifier.height(36.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                when (currentStep) {
                    1 -> UsernameStep(
                        username = username,
                        onUsernameChange = { if (it.length <= 30) username = it }
                    )

                    2 -> SeedPhraseStep(
                        seedPhrase = seedPhrase,
                        onSeedPhraseChange = { seedPhrase = it },
                        validation = validation
                    )

                    3 -> ConfirmSeedPhraseStep(
                        confirmedSeed = confirmedSeed,
                        onConfirmedSeedChange = { confirmedSeed = it }
                    )
                }
            }

            AuthBotton(
                text = if (currentStep == 3) "Register" else "Next →",
                bgColor = if (isLoading) AppColors.Surface else AppColors.ElectricBlue,
                textColor = if (isLoading) AppColors.TextMuted else Color.White,
                onClick = {
                    if (isLoading) return@AuthBotton

                    localError = null
                    registerViewModel.clearError()
                    when (currentStep) {
                        1 -> if (username.trim().length >= 3) {
                            currentStep = 2
                        } else {
                            localError = "Min 3 characters"
                        }

                        2 -> if (validation.isAllValid) {
                            currentStep = 3
                        } else {
                            localError = "Your seed phrase doesn't meet all requirements yet"
                        }

                        3 -> if (seedPhrase.trim() == confirmedSeed.trim()) {
                            registerViewModel.register(username.trim(), seedPhrase.trim())
                        } else {
                            localError = "Seed phrases don't match"
                        }
                    }
                }
            )

            if (currentStep == 3) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AppColors.Surface, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        "⚠ If you forget this seed phrase, your account cannot be recovered. There is no \"reset seed phrase\" option.",
                        color = AppColors.SubtitleMuted,
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
        Loading(visible = uiState is RegisterUiState.Loading)
    }
}

@Composable
fun StepIndicator(steps: List<String>, currentStep: Int) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        steps.forEachIndexed { i, label ->
            val step = i + 1
            val isDone = currentStep > step
            val isCurrent = currentStep == step

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (currentStep >= step) AppColors.PurplePrimary else AppColors.Surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isDone) "✓" else "$step",
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    fontStyle = FontStyle.Italic,
                    color = if (isCurrent) Color.White else AppColors.SubtitleMuted,
                    fontSize = 10.5.sp
                )
            }
            if (i < steps.lastIndex) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .padding(top = 13.dp)
                        .height(2.dp)
                        .width(28.dp)
                        .background(if (currentStep > step) AppColors.PurplePrimary else AppColors.Surface)
                )
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
fun FieldHeading(text: String) {
    Text(
        text = text,
        color = Color.White.copy(0.9f),
        fontSize = 11.5.sp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun UsernameStep(username: String, onUsernameChange: (String) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Create username",
            color = Color.White,
            fontSize = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Choose your anonymous username",
            color = AppColors.SubtitleMuted,
            fontSize = 11.5.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(36.dp))

        FieldHeading("Username")
        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("ghost_zero", color = Color.White.copy(0.1f), fontSize = 13.sp) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = textFieldColors()
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "This information is 100% local; we do not collect personal data.",
            color =Color.White.copy(0.35f),
            fontSize = 10.sp,
            lineHeight = 11.sp,
            fontStyle = FontStyle.Italic,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )
    }
}

@Composable
fun SeedPhraseStep(
    seedPhrase: String,
    onSeedPhraseChange: (String) -> Unit,
    validation: SeedPhraseValidation
) {
    var isPasswordVisible by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Create your seed phrase", color = Color.White, fontSize = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Only you will know this. No one else, not even us.",
            color = AppColors.SubtitleMuted,
            fontSize = 11.5.sp,
            lineHeight = 11.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))

        FieldHeading("Seed phrase")
        OutlinedTextField(
            value = seedPhrase,
            onValueChange = onSeedPhraseChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Enter a strong seed phrase", color = Color.White.copy(0.1f), fontSize = 13.sp) },
            singleLine = true,
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                    Icon(
                        imageVector = if (isPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (isPasswordVisible) "Hide seed phrase" else "Show seed phrase",
                        tint = Color.White.copy(0.2f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = textFieldColors()
        )

        Spacer(Modifier.height(20.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                ValidationRequirement("10+ characters", validation.isLengthValid)
                ValidationRequirement("Uppercase letter", validation.hasUppercase)
                ValidationRequirement("Numbers included", validation.hasNumbers)
                ValidationRequirement("No spaces", validation.hasNoSpaces)
            }
            Spacer(Modifier.width(5.dp))
            Column(Modifier.weight(1f)) {
                ValidationRequirement("Special symbol", validation.hasSymbols)
                ValidationRequirement("No simple patterns", validation.isNotSimplePattern)
                ValidationRequirement("No long repeats", validation.hasNoLongRepetitiveRuns)
            }
        }
    }
}

@Composable
fun ConfirmSeedPhraseStep(
    confirmedSeed: String,
    onConfirmedSeedChange: (String) -> Unit
) {
    var isPasswordVisible by remember { mutableStateOf(false) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Confirm your seed phrase", color = Color.White, fontSize = 20.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "Re-enter it to make sure you typed it correctly",
            color = AppColors.SubtitleMuted,
            fontSize = 11.5.sp,
            lineHeight = 11.sp,
            fontStyle = FontStyle.Italic,
            textAlign = TextAlign.Center

        )
        Spacer(Modifier.height(36.dp))

        FieldHeading("Confirm seed phrase")
        OutlinedTextField(
            value = confirmedSeed,
            onValueChange = onConfirmedSeedChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Re-enter your seed phrase", color = Color.White.copy(0.1f), fontSize = 13.sp) },
            singleLine = true,
            visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                    Icon(
                        imageVector = if (isPasswordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (isPasswordVisible) "Hide seed phrase" else "Show seed phrase",
                        tint = Color.White.copy(0.2f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            shape = RoundedCornerShape(14.dp),
            colors = textFieldColors()
        )
    }
}

@Composable
fun ValidationRequirement(text: String, isValid: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(if (isValid) AppColors.PurplePrimary else AppColors.Surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isValid) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                tint = if (isValid) Color.White else AppColors.TextMuted,
                modifier = Modifier.size(12.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(text,
            color = if (isValid) Color.White.copy(0.75f) else Color.White.copy(0.35f),
            fontSize = 11.sp,
            lineHeight = 11.sp,
            fontStyle = FontStyle.Italic
        )
    }
}

@Composable
fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    focusedBorderColor = Color.White.copy(alpha = 0.05f),
    unfocusedBorderColor = Color.White.copy(alpha = 0.04f),
    focusedContainerColor = Color.White.copy(0.06f),
    unfocusedContainerColor = Color.White.copy(0.06f),
    cursorColor = Color.White,
)