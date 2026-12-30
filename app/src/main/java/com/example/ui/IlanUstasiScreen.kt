package com.example.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.getAppCheckDebugToken
import com.example.model.ListingResult
import com.example.model.ListingUiState
import com.example.model.ProductCondition
import com.example.ui.theme.ConditionAmberBg
import com.example.ui.theme.ConditionAmberText
import com.example.ui.theme.ConditionCoralBg
import com.example.ui.theme.ConditionCoralText
import com.example.ui.theme.ConditionMintBg
import com.example.ui.theme.ConditionMintText
import com.example.ui.theme.OrangeDeep
import com.example.ui.theme.OrangePrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private enum class CopyTarget {
    TITLE,
    DESCRIPTION,
    CONDITION,
    PRICE,
    ALL,
}

@Composable
fun IlanUstasiScreen(
    viewModel: ListingViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var recentlyCopied by remember { mutableStateOf<CopyTarget?>(null) }

    LaunchedEffect(recentlyCopied) {
        if (recentlyCopied != null) {
            delay(2000L)
            recentlyCopied = null
        }
    }

    // Return to sample showcase on back press when viewing a custom photo/result
    BackHandler(enabled = uiState !is ListingUiState.Sample) {
        viewModel.resetToSample()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.analyzePhoto(context, uri)
            }
        }
    )

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            val capturedUri = pendingCameraUri
            if (success && capturedUri != null) {
                viewModel.analyzePhoto(context, capturedUri)
            }
        }
    )

    fun launchCamera() {
        try {
            val photoDir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
            val tempFile = File.createTempFile("ilan_foto_", ".jpg", photoDir)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.error_no_camera))
            }
        } catch (_: Exception) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(context.getString(R.string.error_no_camera))
            }
        }
    }

    fun copyToClipboard(target: CopyTarget, text: String, snackbarMessage: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("İlan Ustası", text))
        recentlyCopied = target
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(snackbarMessage)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrandHeader(uiState = uiState)

                PhotoShowcaseCard(
                    uiState = uiState,
                    onResetToSample = { viewModel.resetToSample() },
                )

                LargeCaptureActionButtons(
                    isLoading = uiState is ListingUiState.Loading,
                    onCameraClick = { launchCamera() },
                    onGalleryClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                )

                AnimatedContent(
                    targetState = uiState,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "listing_state_transition",
                ) { state ->
                    when (state) {
                        is ListingUiState.Sample -> {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                SampleInfoBanner()
                                ListingResultSection(
                                    listing = state.listing,
                                    recentlyCopied = recentlyCopied,
                                    onCopy = { target, value, msg ->
                                        copyToClipboard(target, value, msg)
                                    },
                                )
                            }
                        }

                        is ListingUiState.Loading -> {
                            LoadingAnalysisCard()
                        }

                        is ListingUiState.Error -> {
                            ErrorAnalysisCard(
                                message = state.message,
                                canRetry = state.imageUri != null,
                                onRetry = { viewModel.retryLastPhoto(context) },
                                onBackToSample = { viewModel.resetToSample() },
                                onCopyDebugToken = { token ->
                                    copyToClipboard(
                                        CopyTarget.ALL,
                                        token,
                                        context.getString(R.string.snackbar_debug_token_copied)
                                    )
                                },
                            )
                        }

                        is ListingUiState.Success -> {
                            ListingResultSection(
                                listing = state.listing,
                                recentlyCopied = recentlyCopied,
                                onCopy = { target, value, msg ->
                                    copyToClipboard(target, value, msg)
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BrandHeader(uiState: ListingUiState) {
    val badgeText = when (uiState) {
        is ListingUiState.Sample -> stringResource(R.string.badge_sample_mode)
        is ListingUiState.Success -> stringResource(R.string.badge_ai_done)
        else -> stringResource(R.string.badge_ai_ready)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(OrangePrimary, OrangeDeep)
                )
            )
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sell,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .padding(9.dp)
                                .size(22.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        maxLines = 1,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    color = Color.White,
                    shape = CircleShape,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = OrangePrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = OrangeDeep,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.94f),
            )
        }
    }
}

@Composable
private fun PhotoShowcaseCard(
    uiState: ListingUiState,
    onResetToSample: () -> Unit,
) {
    val selectedUri: Uri? = when (uiState) {
        is ListingUiState.Loading -> uiState.imageUri
        is ListingUiState.Success -> uiState.imageUri
        is ListingUiState.Error -> uiState.imageUri
        is ListingUiState.Sample -> null
    }
    val isSample = selectedUri == null
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sample_headphones_1798571240220)
    } else {
        null
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isSample) {
                AsyncImage(
                    model = R.drawable.img_sample_headphones_1798571240220,
                    contentDescription = stringResource(R.string.cd_sample_photo),
                    placeholder = previewPainter,
                    error = previewPainter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f),
                    contentScale = ContentScale.Crop,
                )
            } else {
                AsyncImage(
                    model = selectedUri,
                    contentDescription = stringResource(R.string.cd_product_photo),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f),
                    contentScale = ContentScale.Crop,
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = if (isSample) OrangePrimary else Color(0xFF1F1A17).copy(alpha = 0.85f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = if (isSample) {
                            stringResource(R.string.sample_chip_label)
                        } else {
                            stringResource(R.string.user_photo_chip_label)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                if (!isSample) {
                    Surface(
                        color = Color.White.copy(alpha = 0.96f),
                        shape = CircleShape,
                    ) {
                        TextButton(
                            onClick = onResetToSample,
                            modifier = Modifier.testTag("back_to_sample_button"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = OrangePrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.btn_back_to_sample),
                                style = MaterialTheme.typography.labelMedium,
                                color = OrangeDeep,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LargeCaptureActionButtons(
    isLoading: Boolean,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val useColumn = maxWidth < 340.dp
        if (useColumn) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CameraPrimaryButton(
                    enabled = !isLoading,
                    onClick = onCameraClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                GallerySecondaryButton(
                    enabled = !isLoading,
                    onClick = onGalleryClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CameraPrimaryButton(
                    enabled = !isLoading,
                    onClick = onCameraClick,
                    modifier = Modifier.weight(1f),
                )
                GallerySecondaryButton(
                    enabled = !isLoading,
                    onClick = onGalleryClick,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CameraPrimaryButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 80.dp)
            .testTag("camera_button"),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = stringResource(R.string.cd_camera_icon),
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = stringResource(R.string.btn_camera),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun GallerySecondaryButton(
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 80.dp)
            .testTag("upload_button"),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = stringResource(R.string.cd_gallery_icon),
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = stringResource(R.string.btn_gallery),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SampleInfoBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(22.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.sample_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.sample_banner_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f),
                )
            }
        }
    }
}

@Composable
private fun LoadingAnalysisCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("loading_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 4.dp,
                modifier = Modifier.size(44.dp),
            )
            Text(
                text = stringResource(R.string.loading_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.loading_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorAnalysisCard(
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onBackToSample: () -> Unit,
    onCopyDebugToken: (String) -> Unit,
) {
    val context = LocalContext.current
    val isAppCheckError = "app check" in message.lowercase()
    val debugToken = remember(message) {
        if (isAppCheckError) getAppCheckDebugToken(context) else null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            if (debugToken != null) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.error_app_check_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = debugToken,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        OutlinedButton(
                            onClick = { onCopyDebugToken(debugToken) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("copy_debug_token_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_icon),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_copy_debug_token),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            } else if (isAppCheckError) {
                Text(
                    text = stringResource(R.string.error_app_check_release_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (canRetry) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("retry_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.btn_retry),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                OutlinedButton(
                    onClick = onBackToSample,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onErrorContainer),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.btn_back_to_sample),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun ListingResultSection(
    listing: ListingResult,
    recentlyCopied: CopyTarget?,
    onCopy: (CopyTarget, String, String) -> Unit,
) {
    val copiedSnackbar = stringResource(R.string.snackbar_copied)
    val copiedAllSnackbar = stringResource(R.string.snackbar_copied_all)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Detected Product pill
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "${stringResource(R.string.detected_product_prefix)} ${listing.detectedProduct}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // 1. Dikkat Çekici İlan Başlığı
        ResultCard(
            sectionTitle = stringResource(R.string.section_title_label),
            icon = Icons.Rounded.Title,
            isCopied = recentlyCopied == CopyTarget.TITLE,
            copyButtonTag = "copy_title_button",
            onCopyClick = {
                onCopy(CopyTarget.TITLE, listing.title, copiedSnackbar)
            },
        ) {
            Text(
                text = listing.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // 2. Sahibinden Tarzı Samimi Açıklama
        ResultCard(
            sectionTitle = stringResource(R.string.section_desc_label),
            icon = Icons.Rounded.Description,
            isCopied = recentlyCopied == CopyTarget.DESCRIPTION,
            copyButtonTag = "copy_description_button",
            onCopyClick = {
                onCopy(CopyTarget.DESCRIPTION, listing.description, copiedSnackbar)
            },
        ) {
            Text(
                text = listing.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // 3. Ürün Durumu Tahmini
        ResultCard(
            sectionTitle = stringResource(R.string.section_condition_label),
            icon = Icons.Rounded.Verified,
            isCopied = recentlyCopied == CopyTarget.CONDITION,
            copyButtonTag = "copy_condition_button",
            onCopyClick = {
                val conditionText = if (listing.conditionReason.isNotBlank()) {
                    "${listing.condition.label} - ${listing.conditionReason}"
                } else {
                    listing.condition.label
                }
                onCopy(CopyTarget.CONDITION, conditionText, copiedSnackbar)
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConditionBadge(condition = listing.condition)
                if (listing.conditionReason.isNotBlank()) {
                    Text(
                        text = listing.conditionReason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 4. Türkiye Piyasasına Göre İkinci El Fiyat Aralığı (TL)
        ResultCard(
            sectionTitle = stringResource(R.string.section_price_label),
            icon = Icons.Rounded.Sell,
            isCopied = recentlyCopied == CopyTarget.PRICE,
            copyButtonTag = "copy_price_button",
            onCopyClick = {
                onCopy(CopyTarget.PRICE, listing.formattedPriceRange, copiedSnackbar)
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = listing.formattedPriceRange,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (listing.priceNote.isNotBlank()) {
                    Text(
                        text = listing.priceNote,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Bonus: Copy All Button
        Button(
            onClick = {
                onCopy(CopyTarget.ALL, listing.fullShareableText, copiedAllSnackbar)
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .testTag("copy_all_button"),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
            ),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        ) {
            Icon(
                imageVector = if (recentlyCopied == CopyTarget.ALL) {
                    Icons.Rounded.Check
                } else {
                    Icons.Rounded.ContentCopy
                },
                contentDescription = stringResource(R.string.cd_copy_icon),
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (recentlyCopied == CopyTarget.ALL) {
                    stringResource(R.string.btn_copied)
                } else {
                    stringResource(R.string.btn_copy_all)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun ResultCard(
    sectionTitle: String,
    icon: ImageVector,
    isCopied: Boolean,
    copyButtonTag: String,
    onCopyClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(18.dp),
                        )
                    }
                    Text(
                        text = sectionTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                CopyPillButton(
                    isCopied = isCopied,
                    testTag = copyButtonTag,
                    onClick = onCopyClick,
                )
            }

            content()
        }
    }
}

@Composable
private fun CopyPillButton(
    isCopied: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    val containerColor = if (isCopied) {
        ConditionMintBg
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isCopied) {
        ConditionMintText
    } else {
        MaterialTheme.colorScheme.primary
    }

    Button(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        AnimatedVisibility(visible = isCopied) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = stringResource(R.string.cd_copy_icon),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
        }
        if (!isCopied) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.cd_copy_icon),
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = if (isCopied) {
                stringResource(R.string.btn_copied)
            } else {
                stringResource(R.string.btn_copy)
            },
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun ConditionBadge(condition: ProductCondition) {
    val (bg, fg) = when (condition) {
        ProductCondition.SIFIR_GIBI -> ConditionMintBg to ConditionMintText
        ProductCondition.AZ_KULLANILMIS -> ConditionAmberBg to ConditionAmberText
        ProductCondition.YIPRANMIS -> ConditionCoralBg to ConditionCoralText
    }

    Surface(
        color = bg,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = condition.label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
        }
    }
}
