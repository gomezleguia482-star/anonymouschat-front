package com.anonymouschat.app.ui.features.invite

import android.graphics.Bitmap
import com.anonymouschat.app.data.local.crypto.InvitePayload

sealed class InviteUiState {
    object Idle : InviteUiState()
    object Loading : InviteUiState()
    data class ShowingQr(val bitmap: Bitmap, val payload: InvitePayload) : InviteUiState()

    data class ScanSuccess(val peerSessionId: String, val alias: String) : InviteUiState()

    data class Error(val message: String) : InviteUiState()
}