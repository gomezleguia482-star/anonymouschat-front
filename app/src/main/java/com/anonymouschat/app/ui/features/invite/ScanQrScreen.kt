package com.anonymouschat.app.ui.features.invite

import android.Manifest
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anonymouschat.app.ui.components.FloatingNotification
import com.anonymouschat.app.ui.theme.AppColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import java.util.concurrent.Executors
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import androidx.compose.material3.ExperimentalMaterial3Api
import com.anonymouschat.app.ui.components.AliasDialogSheet

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ScanQrScreen(
    accountId: String,
    onContactAdded: (contactId: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val viewModel: InviteViewModel = viewModel(
        factory = InviteViewModelFactory(context, accountId)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var scannedOnce by remember { mutableStateOf(false) }
    var showAliasDialog by remember { mutableStateOf(false) }
    var pendingRawJson by remember { mutableStateOf("") }
    var aliasInput by remember { mutableStateOf("") }

    val cameraPermission = rememberPermissionState(Manifest.permission.CAMERA)

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(context.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source)
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                }

                val image = InputImage.fromBitmap(bitmap, 0)
                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                    .build()
                val scanner = BarcodeScanning.getClient(options)

                scanner.process(image)
                    .addOnSuccessListener { barcodes ->
                        barcodes.firstOrNull()?.rawValue?.let { raw ->
                            scannedOnce = true
                            pendingRawJson = raw
                            aliasInput = ""
                            showAliasDialog = true
                        }
                    }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is InviteUiState.ScanSuccess) {
            val state = uiState as InviteUiState.ScanSuccess
            onContactAdded(state.peerSessionId)
        }
    }

    if (!cameraPermission.status.isGranted) {
        LaunchedEffect(Unit) {
            cameraPermission.launchPermissionRequest()
        }
    }

    AliasDialogSheet(
        show = showAliasDialog,
        onDismiss = { defaultName ->
            showAliasDialog = false
            scannedOnce = false
            viewModel.processIncomingInvite(pendingRawJson, defaultName)
        },
        onConfirm = { alias ->
            showAliasDialog = false
            viewModel.processIncomingInvite(pendingRawJson, alias)
        }
    )

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {

        if (uiState is InviteUiState.Error) {
            FloatingNotification(
                message = (uiState as InviteUiState.Error).message,
                onDismiss = {
                    viewModel.clearError()
                    scannedOnce = false
                },
                modifier = Modifier.zIndex(5f).align(Alignment.Center)
            )
        }

        if (cameraPermission.status.isGranted) {
            val executor = remember { Executors.newSingleThreadExecutor() }

            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                        }
                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            val cameraProvider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            val options = BarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .build()
                            val scanner = BarcodeScanning.getClient(options)

                            val analysis = ImageAnalysis.Builder()
                                .setTargetResolution(Size(1280, 720))
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build()
                                .also { imageAnalysis ->
                                    imageAnalysis.setAnalyzer(executor, object : ImageAnalysis.Analyzer {
                                        @ExperimentalGetImage
                                        override fun analyze(imageProxy: ImageProxy) {
                                            if (!scannedOnce) {
                                                val mediaImage = imageProxy.image
                                                if (mediaImage != null) {
                                                    val image = InputImage.fromMediaImage(
                                                        mediaImage,
                                                        imageProxy.imageInfo.rotationDegrees
                                                    )
                                                    scanner.process(image)
                                                        .addOnSuccessListener { barcodes ->
                                                            barcodes.firstOrNull()?.rawValue?.let { raw ->
                                                                if (!scannedOnce) {
                                                                    scannedOnce = true
                                                                    pendingRawJson = raw
                                                                    aliasInput = ""
                                                                    showAliasDialog = true
                                                                }
                                                            }
                                                        }
                                                        .addOnCompleteListener { imageProxy.close() }
                                                } else {
                                                    imageProxy.close()
                                                }
                                            } else {
                                                imageProxy.close()
                                            }
                                        }
                                    })
                                }

                            try {
                                cameraProvider.unbindAll()
                                cameraProvider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Medida reducida del área de escaneo (220.dp)
        val targetSize = 220.dp

        if (cameraPermission.status.isGranted) {
            QRScannerOverlay(targetSize = targetSize)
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
                // Botón de regreso con flecha blanca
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
                    "Scan invitation",
                    color = Color.White,
                    fontSize = 18.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Point your camera directly at the QR code.",
                    color = AppColors.TextMuted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.size(targetSize))

            Box(
                modifier = Modifier
                    .padding(bottom = 48.dp)
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = "Import from gallery",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun QRScannerOverlay(targetSize: Dp) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val canvasWidth = size.width
        val canvasHeight = size.height
        val boxSizePx = targetSize.toPx()

        val left = (canvasWidth - boxSizePx) / 2
        val top = (canvasHeight - boxSizePx) / 2

        drawRect(
            color = Color.Black.copy(alpha = 0.55f),
            size = this.size
        )

        // Cuadrado con bordes totalmente rectos (CornerRadius.Zero)
        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = androidx.compose.ui.geometry.Size(boxSizePx, boxSizePx),
            cornerRadius = CornerRadius.Zero,
            blendMode = BlendMode.Clear
        )
    }
}