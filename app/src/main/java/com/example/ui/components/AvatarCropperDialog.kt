package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.viewmodel.PhotoUploadState
import com.example.util.ImageCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun AvatarCropperDialog(
    sourceBitmap: Bitmap,
    photoUploadState: PhotoUploadState,
    onDismiss: () -> Unit,
    onConfirmCrop: (ByteArray) -> Unit
) {
    var zoom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var normX by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var normY by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var viewportPx by remember { mutableIntStateOf(0) }
    var isRendering by remember { mutableStateOf(false) }

    val isUploading = photoUploadState is PhotoUploadState.Uploading
    val isBusy = isUploading || isRendering
    val scope = rememberCoroutineScope()
    val imageBitmap = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    val ringColor = MaterialTheme.colorScheme.secondary

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .padding(vertical = 16.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Crop & Position Avatar",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Drag to reposition and pinch or slide to zoom.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            zoom = 1f
                            normX = 0f
                            normY = 0f
                        },
                        enabled = !isBusy
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset crop")
                    }
                }

                // Interactive Square Crop Viewport with Circular Mask
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black)
                        .onSizeChanged { size -> viewportPx = size.width }
                        .pointerInput(sourceBitmap, viewportPx) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                if (viewportPx <= 0) return@detectTransformGestures
                                val oldZoom = zoom
                                val newZoom = (oldZoom * gestureZoom).coerceIn(1f, 4f)

                                val bmpW = sourceBitmap.width.toFloat().coerceAtLeast(1f)
                                val bmpH = sourceBitmap.height.toFloat().coerceAtLeast(1f)
                                val baseScale = maxOf(viewportPx / bmpW, viewportPx / bmpH)

                                val oldDispW = bmpW * baseScale * oldZoom
                                val oldDispH = bmpH * baseScale * oldZoom
                                val oldMaxPanX = maxOf(0f, (oldDispW - viewportPx) / 2f)
                                val oldMaxPanY = maxOf(0f, (oldDispH - viewportPx) / 2f)

                                val newDispW = bmpW * baseScale * newZoom
                                val newDispH = bmpH * baseScale * newZoom
                                val newMaxPanX = maxOf(0f, (newDispW - viewportPx) / 2f)
                                val newMaxPanY = maxOf(0f, (newDispH - viewportPx) / 2f)

                                val curPxX = normX * oldMaxPanX + pan.x
                                val curPxY = normY * oldMaxPanY + pan.y

                                zoom = newZoom
                                normX = if (newMaxPanX > 0.5f) (curPxX / newMaxPanX).coerceIn(-1f, 1f) else 0f
                                normY = if (newMaxPanY > 0.5f) (curPxY / newMaxPanY).coerceIn(-1f, 1f) else 0f
                            }
                        }
                        .testTag("avatar_crop_viewport")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bmpW = sourceBitmap.width.toFloat().coerceAtLeast(1f)
                        val bmpH = sourceBitmap.height.toFloat().coerceAtLeast(1f)
                        val baseScale = maxOf(size.width / bmpW, size.height / bmpH)
                        val totalScale = baseScale * zoom
                        val dispW = bmpW * totalScale
                        val dispH = bmpH * totalScale
                        val maxPanX = maxOf(0f, (dispW - size.width) / 2f)
                        val maxPanY = maxOf(0f, (dispH - size.height) / 2f)
                        val tx = (size.width - dispW) / 2f + normX * maxPanX
                        val ty = (size.height - dispH) / 2f + normY * maxPanY

                        drawImage(
                            image = imageBitmap,
                            dstOffset = IntOffset(tx.roundToInt(), ty.roundToInt()),
                            dstSize = IntSize(dispW.roundToInt(), dispH.roundToInt())
                        )

                        val scrimPath = Path().apply {
                            fillType = PathFillType.EvenOdd
                            addRect(Rect(0f, 0f, size.width, size.height))
                            addOval(Rect(0f, 0f, size.width, size.height))
                        }
                        drawPath(scrimPath, color = Color.Black.copy(alpha = 0.58f))
                        drawCircle(
                            color = ringColor,
                            radius = size.minDimension / 2f - 2f,
                            style = Stroke(width = 4f)
                        )
                    }
                }

                // Live Circular Preview + Zoom Controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ringColor, CircleShape)
                    ) {
                        val bmpW = sourceBitmap.width.toFloat().coerceAtLeast(1f)
                        val bmpH = sourceBitmap.height.toFloat().coerceAtLeast(1f)
                        val baseScale = maxOf(size.width / bmpW, size.height / bmpH)
                        val totalScale = baseScale * zoom
                        val dispW = bmpW * totalScale
                        val dispH = bmpH * totalScale
                        val maxPanX = maxOf(0f, (dispW - size.width) / 2f)
                        val maxPanY = maxOf(0f, (dispH - size.height) / 2f)
                        val tx = (size.width - dispW) / 2f + normX * maxPanX
                        val ty = (size.height - dispH) / 2f + normY * maxPanY
                        drawImage(
                            image = imageBitmap,
                            dstOffset = IntOffset(tx.roundToInt(), ty.roundToInt()),
                            dstSize = IntSize(dispW.roundToInt(), dispH.roundToInt())
                        )
                    }

                    Icon(
                        imageVector = Icons.Default.ZoomIn,
                        contentDescription = "Zoom level",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..4f,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${((zoom * 10).roundToInt() / 10.0)}x",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (photoUploadState) {
                    is PhotoUploadState.Uploading -> {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cropper_upload_status")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = photoUploadState.stepMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    is PhotoUploadState.Error -> {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cropper_upload_error")
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = photoUploadState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    PhotoUploadState.Idle -> Unit
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isBusy
                    ) {
                        Text("Cancel")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            isRendering = true
                            scope.launch {
                                val bytes = withContext(Dispatchers.Default) {
                                    ImageCodec.renderCroppedAvatarJpeg(
                                        source = sourceBitmap,
                                        zoom = zoom,
                                        offsetXFraction = normX,
                                        offsetYFraction = normY
                                    )
                                }
                                isRendering = false
                                onConfirmCrop(bytes)
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("save_cropped_avatar_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (isRendering) "Preparing..." else "Saving...")
                        } else {
                            Text(if (photoUploadState is PhotoUploadState.Error) "Retry Save" else "Save Photo")
                        }
                    }
                }
            }
        }
    }
}
