package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.ui.theme.SynapseBorder
import com.example.ui.theme.SynapseCardSurface
import com.example.ui.theme.SynapseCyan
import com.example.ui.theme.SynapseElevatedSurface
import java.io.ByteArrayOutputStream
import kotlin.math.max

/**
 * Reads an image from a content [Uri] picked via Android Photo Picker, downscales it
 * so its longest edge is at most [maxDimension], and compresses it to a Base64 JPEG string
 * safe for Firestore storage.
 */
fun encodeUriToCompressedBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 720,
    quality: Int = 68
): String? = runCatching {
    val inputBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: return null
    val original = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size)
        ?: return null

    val largestSide = max(original.width, original.height)
    val scaledBitmap = if (largestSide > maxDimension) {
        val ratio = maxDimension.toFloat() / largestSide.toFloat()
        val targetWidth = (original.width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (original.height * ratio).toInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)
    } else {
        original
    }

    val output = ByteArrayOutputStream()
    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
    val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    if (encoded.length <= 450_000) encoded else null
}.getOrNull()

@Composable
fun rememberNoteImageBitmap(base64String: String): ImageBitmap? {
    return remember(base64String) {
        if (base64String.isBlank()) return@remember null
        runCatching {
            val bytes = Base64.decode(base64String, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun StudentAvatar(
    photoUrl: String,
    displayName: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    var imageLoadFailed by remember(photoUrl) { mutableStateOf(false) }
    val initials = remember(displayName) {
        displayName
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "FE" }
    }

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = SynapseCyan.copy(alpha = 0.16f),
        border = BorderStroke(1.2.dp, SynapseCyan.copy(alpha = 0.55f))
    ) {
        if (photoUrl.isNotBlank() && !imageLoadFailed) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "Foto de perfil de $displayName",
                contentScale = ContentScale.Crop,
                onError = { imageLoadFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = if (size >= 52.dp) {
                        MaterialTheme.typography.titleMedium
                    } else if (size >= 38.dp) {
                        MaterialTheme.typography.labelLarge
                    } else {
                        MaterialTheme.typography.labelSmall
                    },
                    color = SynapseCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun NoteImageAttachmentCard(
    noteImageBase64: String,
    caption: String,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null
) {
    val imageBitmap = rememberNoteImageBitmap(noteImageBase64) ?: return
    var showZoomDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable { showZoomDialog = true }
            .testTag("note_image_attachment_card"),
        color = SynapseElevatedSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SynapseBorder)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 185.dp)
                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                    .background(Color.Black.copy(alpha = 0.06f))
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth()
                )

                // Top-right action (Remove button when editing, or Zoom badge when viewing)
                if (onRemove != null) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .testTag("remove_note_image_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Quitar foto de apuntes",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else {
                    Surface(
                        color = Color.Black.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = "Ampliar apuntes",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Toca para ampliar",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = SynapseCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showZoomDialog) {
        FullScreenNotePreviewDialog(
            imageBitmap = imageBitmap,
            caption = caption,
            onDismiss = { showZoomDialog = false }
        )
    }
}

@Composable
private fun FullScreenNotePreviewDialog(
    imageBitmap: ImageBitmap,
    caption: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableStateOf(1f) }
    var offsetX by remember { mutableStateOf(0f) }
    var offsetY by remember { mutableStateOf(0f) }
    val imageAspectRatio = remember(imageBitmap) {
        val w = imageBitmap.width.toFloat().coerceAtLeast(1f)
        val h = imageBitmap.height.toFloat().coerceAtLeast(1f)
        (w / h).coerceIn(0.75f, 2.0f)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { onDismiss() }
                .padding(horizontal = 20.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        indication = null,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    ) { /* consume click inside floating modal */ }
                    .testTag("floating_note_preview_modal"),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SynapseCardSurface),
                elevation = CardDefaults.cardElevation(defaultElevation = 12.dp),
                border = BorderStroke(1.dp, SynapseBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                color = SynapseCyan.copy(alpha = 0.15f),
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = null,
                                        tint = SynapseCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = caption,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (scale > 1.05f) "Zoom activo (${String.format("%.1fx", scale)})" else "Toca 2x para acercar los apuntes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = SynapseElevatedSurface,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, SynapseBorder),
                                modifier = Modifier
                                    .clickable {
                                        if (scale > 1.1f) {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        } else {
                                            scale = 1.85f
                                        }
                                    }
                                    .testTag("toggle_zoom_note_button")
                            ) {
                                Text(
                                    text = if (scale > 1.1f) "1x" else "2x",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SynapseCyan,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar vista de apuntes"
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(imageAspectRatio)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SynapseElevatedSurface)
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (scale * zoom).coerceIn(1f, 3f)
                                    scale = newScale
                                    if (newScale > 1.02f) {
                                        offsetX = (offsetX + pan.x).coerceIn(-300f, 300f)
                                        offsetY = (offsetY + pan.y).coerceIn(-220f, 220f)
                                    } else {
                                        offsetX = 0f
                                        offsetY = 0f
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = caption,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                )
                        )
                    }
                }
            }
        }
    }
}

