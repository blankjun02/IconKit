package com.blacksoft.iconkit.ui

import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.blacksoft.iconkit.R
import com.blacksoft.iconkit.ui.icons.IconKitGlassIcons
import com.blacksoft.iconkit.ui.icons.ImageOutline
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun IconMakerPage(style: UiStyle, modifier: Modifier = Modifier, contentPadding: PaddingValues = PaddingValues(0.dp)) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uriText by rememberSaveable { mutableStateOf<String?>(null) }
    var resolutionIndex by rememberSaveable { mutableIntStateOf(iconRenderSizes.indexOf(512)) }
    var shapeIndex by rememberSaveable { mutableIntStateOf(7) }
    var showShadow by rememberSaveable { mutableStateOf(false) }
    var cropZoom by rememberSaveable(uriText) { mutableStateOf(1f) }
    var cropCenterX by rememberSaveable(uriText) { mutableStateOf(.5f) }
    var cropCenterY by rememberSaveable(uriText) { mutableStateOf(.5f) }
    var showCrop by remember { mutableStateOf(false) }
    val sizes = iconRenderSizes
    val previews = remember { iconPreviewShapes().filterNot { it.first == "完整" } }
    val shapes = previews.map { it.second }
    val shapeLabels = previews.map { (name, _) ->
        stringResource(when (name) {
            "完整" -> R.string.preview_full
            "正方形" -> R.string.preview_square
            "圆角方形" -> R.string.preview_rounded_square
            "苹果" -> R.string.preview_apple
            "酷派" -> R.string.preview_coolpad
            "小米" -> R.string.preview_xiaomi
            "三星" -> R.string.preview_samsung
            "水滴" -> R.string.preview_teardrop
            "圆形" -> R.string.preview_round
            else -> R.string.preview_cylinder
        })
    }
    val sizeLabels = sizes.map { "$it × $it px" }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> uri?.let { uriText = it.toString() } }
    val image by produceState<Bitmap?>(null, uriText) {
        value = null
        val uri = uriText?.let(Uri::parse) ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2048) sample *= 2
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            }.getOrNull()
        }
        if (value == null) Toast.makeText(context, R.string.maker_image_error, Toast.LENGTH_SHORT).show()
    }
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val croppedImage = remember(image, cropZoom, cropCenterX, cropCenterY) {
        image?.let { source ->
            val side = (minOf(source.width, source.height) / cropZoom).toInt().coerceIn(1, minOf(source.width, source.height))
            val left = (source.width * cropCenterX - side / 2f).toInt().coerceIn(0, source.width - side)
            val top = (source.height * cropCenterY - side / 2f).toInt().coerceIn(0, source.height - side)
            Bitmap.createBitmap(source, left, top, side, side)
        }
    }
    val size = sizes[resolutionIndex.coerceIn(sizes.indices)]
    val shape = shapes[shapeIndex.coerceIn(shapes.indices)]
    val output = remember(croppedImage, size, shape, density, direction, showShadow) {
        croppedImage?.let { source ->
            val result = if (showShadow) createPreviewShadow(shape, density, direction, size) else Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val iconSize = if (showShadow) size * 5f / 6f else size.toFloat()
            val inset = (size - iconSize) / 2f
            val outline = shape.createOutline(Size(iconSize, iconSize), direction, density)
            val path = when (outline) {
                is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
                is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                is Outline.Generic -> outline.path
            }
            canvas.translate(inset, inset)
            canvas.clipPath(path.asAndroidPath())
            val scale = maxOf(iconSize / source.width, iconSize / source.height)
            val w = source.width * scale
            val h = source.height * scale
            canvas.drawBitmap(source, null, RectF((iconSize - w) / 2, (iconSize - h) / 2, (iconSize + w) / 2, (iconSize + h) / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            result
        }
    }
    var pendingSave by remember { mutableStateOf<Bitmap?>(null) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val bitmap = pendingSave
        pendingSave = null
        if (uri != null && bitmap != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) } == true }.getOrDefault(false) }
            Toast.makeText(context, if (ok) R.string.icon_saved else R.string.icon_action_failed, Toast.LENGTH_SHORT).show()
        }
    }
    fun openOrShare(bitmap: Bitmap, share: Boolean) {
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                runCatching {
                    val directory = File(context.cacheDir, "icon_previews").apply { mkdirs() }
                    val file = File(directory, "${UUID.randomUUID()}_IconKit.png")
                    file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                    FileProvider.getUriForFile(context, "${context.packageName}.fileProvider", file)
                }.getOrNull()
            }
            if (uri == null) { Toast.makeText(context, R.string.icon_action_failed, Toast.LENGTH_SHORT).show(); return@launch }
            runCatching {
                val intent = if (share) Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri) }
                    else Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "image/png") }
                intent.clipData = ClipData.newRawUri("image", uri)
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(intent, context.getString(if (share) R.string.icon_share else R.string.icon_open)))
            }.onFailure { Toast.makeText(context, R.string.icon_action_failed, Toast.LENGTH_SHORT).show() }
        }
    }
    val surface = if (style == UiStyle.MIUIX) MiuixTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    Column(modifier.verticalScroll(rememberScrollState()).padding(top = contentPadding.calculateTopPadding(), bottom = contentPadding.calculateBottomPadding()).padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(112.dp).clip(RoundedCornerShape(8.dp)).background(surface), contentAlignment = Alignment.Center) {
                    if (croppedImage != null) Image(croppedImage.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                    else MakerLabel(style, stringResource(R.string.maker_source_preview))
                }
                Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    if (style == UiStyle.MIUIX) {
                        MiuixIconButton(onClick = { picker.launch("image/*") }) { MiuixIcon(IconKitGlassIcons.ImageOutline, stringResource(R.string.maker_choose_image)) }
                        MiuixIconButton(onClick = { showCrop = true }, enabled = image != null) {
                            MiuixIcon(
                                painterResource(R.drawable.ic_miuix_crop),
                                stringResource(R.string.maker_crop),
                                tint = if (image != null) top.yukonga.miuix.kmp.theme.LocalContentColor.current else MiuixTheme.colorScheme.disabledOnSurface.copy(alpha = .38f),
                            )
                        }
                    } else {
                        IconButton(onClick = { picker.launch("image/*") }) { Icon(Icons.Filled.Image, stringResource(R.string.maker_choose_image)) }
                        IconButton(onClick = { showCrop = true }, enabled = image != null) { Icon(Icons.Filled.Crop, stringResource(R.string.maker_crop)) }
                    }
                }
            }
            Column(Modifier.weight(1f)) {
                MakerChoice(style, stringResource(R.string.maker_resolution), sizeLabels, resolutionIndex) { resolutionIndex = it }
                MakerChoice(style, stringResource(R.string.maker_shape), shapeLabels, shapeIndex) { shapeIndex = it }
                if (style == UiStyle.MIUIX) {
                    CheckboxPreference(title = stringResource(R.string.maker_shadow), checked = showShadow, onCheckedChange = { showShadow = it }, checkboxLocation = CheckboxLocation.End, insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp))
                } else {
                    OutlinedButton(onClick = { showShadow = !showShadow }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(stringResource(R.string.maker_shadow), maxLines = 1)
                        Checkbox(checked = showShadow, onCheckedChange = null)
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        BoxWithConstraints(Modifier.fillMaxWidth().widthIn(max = 300.dp).aspectRatio(1f).background(surface, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            if (output != null) {
                val previewSize = with(density) { minOf(output.width.toFloat(), maxWidth.toPx()).toDp() }
                Image(output.asImageBitmap(), null, Modifier.size(previewSize), contentScale = ContentScale.Fit)
            } else MakerLabel(style, stringResource(R.string.maker_result_preview))
        }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MakerButton(style, stringResource(R.string.icon_open), output != null, Modifier.weight(1f)) { output?.let { openOrShare(it, false) } }
            MakerButton(style, stringResource(R.string.icon_share), output != null, Modifier.weight(1f)) { output?.let { openOrShare(it, true) } }
            MakerButton(style, stringResource(R.string.icon_save), output != null, Modifier.weight(1f)) { pendingSave = output; save.launch("IconKit.png") }
        }
    }
    if (showCrop && image != null) {
        SquareCropDialog(image!!, style, cropZoom, cropCenterX, cropCenterY, onDismiss = { showCrop = false }) { zoom, x, y ->
            cropZoom = zoom
            cropCenterX = x
            cropCenterY = y
            showCrop = false
        }
    }
}

@Composable
private fun SquareCropDialog(image: Bitmap, style: UiStyle, initialZoom: Float, initialX: Float, initialY: Float, onDismiss: () -> Unit, onConfirm: (Float, Float, Float) -> Unit) {
    var zoom by remember(image) { mutableStateOf(initialZoom) }
    var centerX by remember(image) { mutableStateOf(initialX) }
    var centerY by remember(image) { mutableStateOf(initialY) }
    val surface = if (style == UiStyle.MIUIX) MiuixTheme.colorScheme.surface else MaterialTheme.colorScheme.surface
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(surface).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (style == UiStyle.MIUIX) MiuixText(stringResource(R.string.maker_crop)) else Text(stringResource(R.string.maker_crop), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(4.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                val pixels = with(LocalDensity.current) { maxWidth.toPx() }
                val baseScale = pixels / minOf(image.width, image.height)
                val scale = baseScale * zoom
                androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                    drawIntoCanvas { canvas ->
                        val left = pixels / 2f - centerX * image.width * scale
                        val top = pixels / 2f - centerY * image.height * scale
                        canvas.nativeCanvas.drawBitmap(image, null, RectF(left, top, left + image.width * scale, top + image.height * scale), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                    }
                }
                Box(Modifier.matchParentSize().pointerInput(image, pixels) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        val nextZoom = (zoom * gestureZoom).coerceIn(1f, 8f)
                        val nextScale = baseScale * nextZoom
                        val half = minOf(image.width, image.height) / (2f * nextZoom)
                        centerX = (centerX - pan.x / nextScale / image.width).coerceIn(half / image.width, 1f - half / image.width)
                        centerY = (centerY - pan.y / nextScale / image.height).coerceIn(half / image.height, 1f - half / image.height)
                        zoom = nextZoom
                    }
                })
            }
            Spacer(Modifier.height(12.dp))
            MakerLabel(style, stringResource(R.string.maker_crop_hint))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MakerButton(style, stringResource(R.string.maker_cancel), true, Modifier.weight(1f), onDismiss)
                MakerButton(style, stringResource(R.string.maker_confirm), true, Modifier.weight(1f)) { onConfirm(zoom, centerX, centerY) }
            }
        }
    }
}

@Composable
private fun MakerLabel(style: UiStyle, text: String) {
    if (style == UiStyle.MIUIX) MiuixText(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, textAlign = TextAlign.Center)
    else Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MakerButton(style: UiStyle, text: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    if (style == UiStyle.MIUIX) MiuixTextButton(text = text, onClick = onClick, enabled = enabled, modifier = modifier)
    else FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(text, maxLines = 1) }
}

@Composable
private fun MakerChoice(style: UiStyle, title: String, items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    if (style == UiStyle.MIUIX) {
        OverlayDropdownPreference(title = title, items = items, selectedIndex = selected, onSelectedIndexChange = onSelect, insideMargin = PaddingValues(horizontal = 16.dp, vertical = 6.dp))
    } else {
        var expanded by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("$title · ${items[selected]}", maxLines = 1)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                items.forEachIndexed { index, item -> DropdownMenuItem(text = { Text(item) }, onClick = { onSelect(index); expanded = false }) }
            }
        }
    }
}
