package com.anonymouschat.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.anonymouschat.app.ui.navigation.NavGraph
import com.anonymouschat.app.ui.theme.WorldChatTheme
import com.anonymouschat.app.ui.utils.RootChecker
import androidx.fragment.app.FragmentActivity

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()

        super.onCreate(savedInstanceState)

//         window.setFlags(
//            WindowManager.LayoutParams.FLAG_SECURE,
//            WindowManager.LayoutParams.FLAG_SECURE
//        )

        enableEdgeToEdge()

        setContent {
            WorldChatTheme {
                NavGraph()
            }
        }
    }
}

// TODO: Implementar 'Certificate Pinning' (Network Security Configuration) antes de ir a Producción.
// Actualmente la app confía en certificados del sistema. Debemos fijar (pin) el hash del certificado
// real del servidor para prevenir ataques Man-in-the-Middle (MitM) en entorno real.

// TODO: Migrar la lógica de 'RootChecker' a 'Google Play Integrity API' antes de subir a Producción.
// La comprobación actual con RootChecker y UUID local es solo una capa básica de desarrollo.
// En producción, Play Integrity emitirá un token firmado por Google que se enviará únicamente
// en la petición de registro (Header: X-Device-Integrity). Esto permite al backend verificar
// de forma criptográfica la autenticidad del hardware/app y aplicar el límite estricto de 3 cuentas
// por dispositivo real, evitando desbordamientos por reinstalación, borrado de caché o emuladores.