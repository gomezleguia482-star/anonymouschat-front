package com.anonymouschat.app.ui.features.invite

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonymouschat.app.R
import com.anonymouschat.app.data.local.crypto.InvitePayload
import com.anonymouschat.app.data.local.crypto.KeyManager
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class InviteViewModel(
    private val context: Context,
    private val accountId: String
) : ViewModel() {

    private val keyManager = KeyManager(context)

    private val _uiState = MutableStateFlow<InviteUiState>(InviteUiState.Idle)
    val uiState: StateFlow<InviteUiState> = _uiState.asStateFlow()

    fun generateInvite() {
        if (_uiState.value is InviteUiState.Loading) return
        _uiState.value = InviteUiState.Loading

        viewModelScope.launch {
            try {
                val payload = keyManager.createInvitePayload(accountId)
                    ?: throw IllegalStateException("Keys not initialized for this account -- register again or wait for key generation")

                val bitmap = withContext(Dispatchers.Default) {
                    renderQrBitmapWithCleanCenter(payload.toJson())
                }

                _uiState.value = InviteUiState.ShowingQr(bitmap, payload)
            } catch (e: Exception) {
                _uiState.value = InviteUiState.Error(e.message ?: "Failed to generate invite")
            }
        }
    }

    fun processIncomingInvite(qrJsonInput: String, alias: String) {
        if (_uiState.value is InviteUiState.Loading) return
        _uiState.value = InviteUiState.Loading

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val payload = InvitePayload.fromJson(qrJsonInput)
                    ?: throw IllegalArgumentException("Invalid invite -- not a valid AnonymousChat payload")

                val isMyOwnOpk = keyManager.isMyOwnOpk(accountId, payload.oneTimePrekeyPublic)

                if (isMyOwnOpk) {
                    throw IllegalArgumentException("You cannot add yourself as a contact")
                }

                val fallbackAlias = "Anonymous #${payload.pendingOpkAddress.take(6)}"
                val blankAlias = alias.ifBlank { fallbackAlias }

                val result = keyManager.consumeInvitePayload(
                    myAccountId = accountId,
                    payload = payload,
                    alias = blankAlias
                )

                withContext(Dispatchers.Main) {
                    result.fold(
                        onSuccess = { peerSessionId ->
                            _uiState.value = InviteUiState.ScanSuccess(
                                peerSessionId = peerSessionId,
                                alias = blankAlias
                            )
                        },
                        onFailure = { e ->
                            _uiState.value = InviteUiState.Error(e.message ?: "Failed to process invite")
                        }
                    )
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.value = InviteUiState.Error(e.message ?: "Failed to process invite")
                }
            }
        }
    }

    fun clearError() {
        _uiState.value = InviteUiState.Idle
    }

    /**
     * Genera el QR reservando el espacio central completamente limpio en blanco
     * para incrustar el logo sin encimar puntos negros.
     */
    private fun renderQrBitmapWithCleanCenter(content: String, size: Int = 512): Bitmap {
        // 1. Configuramos el nivel de corrección al máximo (Nivel H)
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H
        )

        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)

        // Definimos el área central limpia (20% del tamaño del QR)
        val centerSize = (size * 0.20f).toInt()
        val startX = (size - centerSize) / 2
        val endX = startX + centerSize
        val startY = (size - centerSize) / 2
        val endY = startY + centerSize

        // 2. Dibujamos el QR dejando el centro 100% libre (blanco)
        for (x in 0 until size) {
            for (y in 0 until size) {
                if (x in startX..endX && y in startY..endY) {
                    bitmap.setPixel(x, y, Color.WHITE) // Zona limpia reservada
                } else {
                    bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
        }

        // 3. Colocamos la imagen en esa zona blanca reservada
        val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.logo_anonymous_chat1)
        if (logoBitmap != null) {
            val canvas = Canvas(bitmap)
            val scaledLogo = Bitmap.createScaledBitmap(logoBitmap, centerSize, centerSize, true)
            canvas.drawBitmap(scaledLogo, startX.toFloat(), startY.toFloat(), null)
        }

        return bitmap
    }
}