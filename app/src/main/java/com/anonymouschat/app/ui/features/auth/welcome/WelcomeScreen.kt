package com.anonymouschat.app.ui.features.auth.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.anonymouschat.app.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.fragment.app.FragmentActivity
import com.anonymouschat.app.data.local.BiometricAuthManager
import com.anonymouschat.app.ui.components.AuthBotton
import com.anonymouschat.app.ui.components.FloatingNotification
import com.anonymouschat.app.ui.theme.AppColors
import com.anonymouschat.app.ui.theme.ParticleSystem

@Composable
fun WelcomeScreen(
    onCreateAccount: () -> Unit = {},
    onLogin: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as FragmentActivity

    // Privacy notice -- shown once, the very first time the app is
    // opened after install. Re-checked from storage on every entry to
    // this screen rather than cached, so it always reflects the real
    // persisted flag.
    var showPrivacyNotice by remember {
        mutableStateOf(!BiometricAuthManager.hasSeenPrivacyNotice(context))
    }

    // Biometric notice -- shown once, the very first time "Access" is
    // pressed on this device. Tracked separately from the flag above.
    var showBiometricNotice by remember { mutableStateOf(false) }

    // Holds what should happen once the biometric notice (if shown) is
    // dismissed -- we still need to run the actual prompt/navigation
    // after the user acknowledges the explanation.
    var pendingAccessAction by remember { mutableStateOf(false) }

    // Surface a message only for errors the user should actually know
    // about. User-initiated cancellation is not an error from their
    // perspective -- showing a notification for it would feel like
    // the app is scolding them for changing their mind.
    var biometricErrorMessage by remember { mutableStateOf<String?>(null) }

    fun proceedToAccess() {
        if (BiometricAuthManager.isBiometricAvailable(context)) {
            BiometricAuthManager.authenticate(
                activity = activity,
                title = "Unlock your accounts",
                subtitle = "Use your fingerprint, face, or device PIN to continue",
                onSuccess = { onLogin() },
                onError = { errorCode, errString ->
                    when (errorCode) {
                        androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED,
                        androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        androidx.biometric.BiometricPrompt.ERROR_CANCELED -> {
                            // User backed out on purpose -- no message needed.
                        }
                        androidx.biometric.BiometricPrompt.ERROR_LOCKOUT -> {
                            biometricErrorMessage = "Too many failed attempts. Try again in a moment."
                        }
                        androidx.biometric.BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            biometricErrorMessage = "Biometric authentication is locked. Unlock your device with its PIN, pattern, or password first."
                        }
                        else -> {
                            biometricErrorMessage = errString
                        }
                    }
                }
            )
        } else {
            onLogin()
        }
    }

    fun handleAccessPressed() {
        if (!BiometricAuthManager.hasSeenBiometricNotice(context)) {
            pendingAccessAction = true
            showBiometricNotice = true
        } else {
            proceedToAccess()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(AppColors.Background)) {

        ParticleSystem(modifier = Modifier.fillMaxSize())

        if (showPrivacyNotice) {
            FloatingNotification(
                message = "AnonymousChat never collects personal data. Your identity lives only on this device and cannot be recovered if lost.",
                onDismiss = {
                    BiometricAuthManager.markPrivacyNoticeSeen(context)
                    showPrivacyNotice = false
                },
                modifier = Modifier.zIndex(2f).align(Alignment.Center)
            )
        }

        if (showBiometricNotice) {
            FloatingNotification(
                message = "We use your device's biometrics to protect local access to your accounts. AnonymousChat never processes or stores biometric data.",
                onDismiss = {
                    BiometricAuthManager.markBiometricNoticeSeen(context)
                    showBiometricNotice = false
                    if (pendingAccessAction) {
                        pendingAccessAction = false
                        proceedToAccess()
                    }
                },
                modifier = Modifier.zIndex(2f).align(Alignment.Center)
            )
        }

        if (biometricErrorMessage != null) {
            FloatingNotification(
                message = biometricErrorMessage!!,
                onDismiss = { biometricErrorMessage = null },
                modifier = Modifier.zIndex(2f).align(Alignment.Center)
            )
        }

        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 30.dp), horizontalAlignment = Alignment.CenterHorizontally) {

            Column(modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 100.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_anonymous_chat1),
                        contentDescription = "Logo de la app",
                        modifier = Modifier.size(130.dp) // o Modifier.fillMaxSize() para que llene el Box
                    )
                }
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "AnonymousChat",
                    style = LocalTextStyle.current.copy(
                        color = Color.White.copy(0.7f),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Light,
                        letterSpacing = (-1.5).sp
                    )
                )
                Text(
                    text = "end-to-end encryption",
                    color = AppColors.SubtitleMuted,
                    fontSize = 11.5.sp,
                    fontStyle = FontStyle.Italic
                )
            }

            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Without personal data",
                    color = AppColors.SubtitleMuted,
                    fontSize = 11.5.sp,
                    fontStyle = FontStyle.Italic
                )
                AuthBotton(
                    text = "Create account",
                    bgColor = AppColors.ElectricBlue,
                    textColor = Color.White,

                    onClick = { onCreateAccount() }
                )

                Spacer(Modifier.height(20.dp))

                Text(
                    "Do you already have an account?",
                    color = AppColors.SubtitleMuted,
                    fontSize = 11.5.sp,
                    fontStyle = FontStyle.Italic
                )
                AuthBotton(
                    text = "Access",
                    bgColor = Color.White,
                    textColor = AppColors.ElectricBlue,
                    onClick = { handleAccessPressed() }
                )
            }
        }
    }
}