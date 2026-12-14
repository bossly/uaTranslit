package ua.bossly.tools.translit.ui.components

import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.bossly.tools.translit.R
import ua.bossly.tools.translit.ocr.NormalizedRect
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private enum class DragMode {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    MOVE
}

private const val MAX_PREVIEW_DIMENSION = 2048
private const val MIN_NORMALIZED_SIZE = 0.08f

/**
 * Full-screen dialog allowing the user to highlight/crop the text region on an image before running OCR.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrHighlightDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (NormalizedRect) -> Unit
) {
    val context = LocalContext.current
    var previewBitmap by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    var loadFailed by remember(uri) { mutableStateOf(false) }
    var selectionRect by remember(uri) {
        mutableStateOf(NormalizedRect(left = 0.06f, top = 0.20f, right = 0.94f, bottom = 0.80f))
    }

    LaunchedEffect(uri) {
        loadFailed = false
        previewBitmap = null
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxDim = max(info.size.width, info.size.height)
                    if (maxDim > MAX_PREVIEW_DIMENSION) {
                        val scale = MAX_PREVIEW_DIMENSION.toFloat() / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).roundToInt().coerceAtLeast(1),
                            (info.size.height * scale).roundToInt().coerceAtLeast(1)
                        )
                    }
                }.asImageBitmap()
            }.getOrNull()
        }
        if (decoded == null) {
            loadFailed = true
        } else {
            previewBitmap = decoded
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Scaffold(
            containerColor = Color.Black,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Black.copy(alpha = 0.85f),
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White
                    ),
                    title = { Text(text = stringResource(R.string.ocr_highlight_title)) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.confirm_clear_history_negative)
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { selectionRect = NormalizedRect(0f, 0f, 1f, 1f) },
                            enabled = previewBitmap != null
                        ) {
                            Icon(
                                imageVector = Icons.Default.CropFree,
                                contentDescription = stringResource(R.string.ocr_highlight_reset)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                Surface(
                    color = Color.Black.copy(alpha = 0.85f),
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.ocr_highlight_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        )
                        Button(
                            onClick = { onConfirm(selectionRect) },
                            enabled = previewBitmap != null,
                            modifier = Modifier.testTag("ocr_recognize_confirm")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Text(text = stringResource(R.string.ocr_recognize_action))
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = previewBitmap
                when {
                    loadFailed -> {
                        Text(
                            text = stringResource(R.string.ocr_error_image_decode),
                            color = Color.White,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                    bitmap == null -> {
                        CircularProgressIndicator(color = Color.White)
                    }
                    else -> {
                        HighlightOverlayCanvas(
                            bitmap = bitmap,
                            selectionRect = selectionRect,
                            onSelectionChange = { selectionRect = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HighlightOverlayCanvas(
    bitmap: ImageBitmap,
    selectionRect: NormalizedRect,
    onSelectionChange: (NormalizedRect) -> Unit
) {
    val density = LocalDensity.current
    val handleHitRadiusPx = with(density) { 36.dp.toPx() }
    val handleDrawRadiusPx = with(density) { 9.dp.toPx() }
    val borderStrokePx = with(density) { 2.dp.toPx() }
    val primaryColor = MaterialTheme.colorScheme.primary

    val currentSelection by rememberUpdatedState(selectionRect)
    val currentOnChange by rememberUpdatedState(onSelectionChange)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boxWidth = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxHeight = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val imageAspect = bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f)
        val boxAspect = boxWidth / boxHeight

        val drawnWidth: Float
        val drawnHeight: Float
        val offsetX: Float
        val offsetY: Float
        if (imageAspect > boxAspect) {
            drawnWidth = boxWidth
            drawnHeight = boxWidth / imageAspect
            offsetX = 0f
            offsetY = (boxHeight - drawnHeight) / 2f
        } else {
            drawnHeight = boxHeight
            drawnWidth = boxHeight * imageAspect
            offsetX = (boxWidth - drawnWidth) / 2f
            offsetY = 0f
        }

        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        var activeMode by remember { mutableStateOf(DragMode.NONE) }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(drawnWidth, drawnHeight, offsetX, offsetY) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val rect = currentSelection
                            val leftPx = offsetX + rect.left * drawnWidth
                            val topPx = offsetY + rect.top * drawnHeight
                            val rightPx = offsetX + rect.right * drawnWidth
                            val bottomPx = offsetY + rect.bottom * drawnHeight

                            val corners = listOf(
                                DragMode.TOP_LEFT to Offset(leftPx, topPx),
                                DragMode.TOP_RIGHT to Offset(rightPx, topPx),
                                DragMode.BOTTOM_LEFT to Offset(leftPx, bottomPx),
                                DragMode.BOTTOM_RIGHT to Offset(rightPx, bottomPx)
                            )
                            val nearest = corners.minByOrNull { (_, pt) ->
                                hypot(start.x - pt.x, start.y - pt.y)
                            }
                            activeMode = when {
                                nearest != null &&
                                    hypot(start.x - nearest.second.x, start.y - nearest.second.y) <= handleHitRadiusPx ->
                                    nearest.first
                                start.x in leftPx..rightPx && start.y in topPx..bottomPx ->
                                    DragMode.MOVE
                                else -> DragMode.NONE
                            }
                        },
                        onDragEnd = { activeMode = DragMode.NONE },
                        onDragCancel = { activeMode = DragMode.NONE },
                        onDrag = { change, dragAmount ->
                            if (activeMode == DragMode.NONE) return@detectDragGestures
                            change.consume()
                            val dx = dragAmount.x / drawnWidth
                            val dy = dragAmount.y / drawnHeight
                            val r = currentSelection

                            val updated = when (activeMode) {
                                DragMode.TOP_LEFT -> r.copy(
                                    left = (r.left + dx).coerceIn(0f, r.right - MIN_NORMALIZED_SIZE),
                                    top = (r.top + dy).coerceIn(0f, r.bottom - MIN_NORMALIZED_SIZE)
                                )
                                DragMode.TOP_RIGHT -> r.copy(
                                    right = (r.right + dx).coerceIn(r.left + MIN_NORMALIZED_SIZE, 1f),
                                    top = (r.top + dy).coerceIn(0f, r.bottom - MIN_NORMALIZED_SIZE)
                                )
                                DragMode.BOTTOM_LEFT -> r.copy(
                                    left = (r.left + dx).coerceIn(0f, r.right - MIN_NORMALIZED_SIZE),
                                    bottom = (r.bottom + dy).coerceIn(r.top + MIN_NORMALIZED_SIZE, 1f)
                                )
                                DragMode.BOTTOM_RIGHT -> r.copy(
                                    right = (r.right + dx).coerceIn(r.left + MIN_NORMALIZED_SIZE, 1f),
                                    bottom = (r.bottom + dy).coerceIn(r.top + MIN_NORMALIZED_SIZE, 1f)
                                )
                                DragMode.MOVE -> {
                                    val width = r.right - r.left
                                    val height = r.bottom - r.top
                                    val newLeft = (r.left + dx).coerceIn(0f, 1f - width)
                                    val newTop = (r.top + dy).coerceIn(0f, 1f - height)
                                    NormalizedRect(
                                        left = newLeft,
                                        top = newTop,
                                        right = newLeft + width,
                                        bottom = newTop + height
                                    )
                                }
                                DragMode.NONE -> r
                            }
                            currentOnChange(updated)
                        }
                    )
                }
        ) {
            val leftPx = offsetX + selectionRect.left * drawnWidth
            val topPx = offsetY + selectionRect.top * drawnHeight
            val rightPx = offsetX + selectionRect.right * drawnWidth
            val bottomPx = offsetY + selectionRect.bottom * drawnHeight
            val imgRight = offsetX + drawnWidth
            val imgBottom = offsetY + drawnHeight
            val scrimColor = Color.Black.copy(alpha = 0.55f)

            // Top scrim
            if (topPx > offsetY) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset(offsetX, offsetY),
                    size = Size(drawnWidth, topPx - offsetY)
                )
            }
            // Bottom scrim
            if (bottomPx < imgBottom) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset(offsetX, bottomPx),
                    size = Size(drawnWidth, imgBottom - bottomPx)
                )
            }
            // Left scrim
            if (leftPx > offsetX) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset(offsetX, topPx),
                    size = Size(leftPx - offsetX, bottomPx - topPx)
                )
            }
            // Right scrim
            if (rightPx < imgRight) {
                drawRect(
                    color = scrimColor,
                    topLeft = Offset(rightPx, topPx),
                    size = Size(imgRight - rightPx, bottomPx - topPx)
                )
            }

            // Selection border
            drawRect(
                color = Color.White,
                topLeft = Offset(leftPx, topPx),
                size = Size(rightPx - leftPx, bottomPx - topPx),
                style = Stroke(width = borderStrokePx)
            )

            // Corner drag handles
            val handleOffsets = listOf(
                Offset(leftPx, topPx),
                Offset(rightPx, topPx),
                Offset(leftPx, bottomPx),
                Offset(rightPx, bottomPx)
            )
            handleOffsets.forEach { center ->
                drawCircle(
                    color = primaryColor,
                    radius = handleDrawRadiusPx,
                    center = center
                )
                drawCircle(
                    color = Color.White,
                    radius = handleDrawRadiusPx,
                    center = center,
                    style = Stroke(width = borderStrokePx)
                )
            }
        }
    }
}
