package com.meridian.tracker.ui.screens

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meridian.tracker.data.ActivityMedia
import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.MediaItem
import com.meridian.tracker.data.Prefs
import com.meridian.tracker.share.Ink
import com.meridian.tracker.share.InstagramResult
import com.meridian.tracker.share.ShareActions
import com.meridian.tracker.share.ShareLayout
import com.meridian.tracker.share.ShareOptions
import com.meridian.tracker.share.ShareRenderer
import com.meridian.tracker.ui.components.CircleIconButton
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.Segmented
import com.meridian.tracker.ui.components.eveningPhoto
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class PreviewBg(val label: String) { PHOTO("Photo"), LIGHT("Light"), CHECKER("Clear") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareScreen(record: ActivityRecord, onBack: () -> Unit) {
    val zones by Prefs.zones.collectAsStateWithLifecycle()
    val context = LocalContext.current
    BackHandler(onBack = onBack)

    var layoutName by rememberSaveable { mutableStateOf(ShareLayout.STATS.name) }
    var inkName by rememberSaveable { mutableStateOf(Ink.WHITE.name) }
    var showRoute by rememberSaveable { mutableStateOf(true) }
    var shadow by rememberSaveable { mutableStateOf(true) }
    var previewName by rememberSaveable { mutableStateOf(PreviewBg.PHOTO.name) }
    var photoId by rememberSaveable(record.id) { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    // Your photos from this activity, any of which can be the background.
    val photos = remember(record.id, record.media) { ActivityMedia.photos(record) }
    val photo = photos.firstOrNull { it.id == photoId }
    val photoPath = photo?.let { ActivityMedia.fileOf(record.id, it)?.path }

    val options = ShareOptions(ShareLayout.valueOf(layoutName), Ink.valueOf(inkName), showRoute, shadow, photoPath)
    val previewBg = PreviewBg.valueOf(previewName)

    val bitmap by produceState<Bitmap?>(initialValue = null, record.id, options) {
        value = withContext(Dispatchers.Default) { ShareRenderer.render(context, record, options) }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(3200)
            message = null
        }
    }

    val fileName = "meridian-${record.startTimeMs}-${options.layout.name.lowercase()}${if (photoPath != null) "-photo" else ""}"

    val transparent = options.transparent

    /** Saves the PNG; optionally opens Instagram afterwards, ready for the Photo sticker. */
    fun save(bmp: Bitmap, thenOpenInstagram: Boolean = false) {
        if (!ShareActions.saveToGallery(context, bmp, fileName)) {
            message = "Couldn't save the image"
            return
        }
        message = if (transparent) "Saved to Photos. In your Story, tap stickers, then Photo" else "Saved to Photos, in Pictures/Meridian"
        if (thenOpenInstagram && ShareActions.openInstagram(context) == InstagramResult.NO_INSTAGRAM) {
            message = "Saved to Photos. Instagram isn't installed"
        }
    }

    var pendingOpenInstagram by remember { mutableStateOf(false) }

    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val bmp = bitmap
        if (granted && bmp != null) save(bmp, pendingOpenInstagram) else if (!granted) message = "Storage permission is needed to save"
        pendingOpenInstagram = false
    }

    fun saveWithPermission(bmp: Bitmap, thenOpenInstagram: Boolean = false) {
        val needs = ShareActions.needsStoragePermission() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needs) {
            pendingOpenInstagram = thenOpenInstagram
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            save(bmp, thenOpenInstagram)
        }
    }

    fun toInstagram() {
        val bmp = bitmap ?: return
        if (transparent) {
            // Save first, then open Instagram so the Photo sticker can pick it up.
            saveWithPermission(bmp, thenOpenInstagram = true)
        } else {
            val activity = context as? Activity ?: return
            message = when (ShareActions.toInstagram(activity, bmp, fileName)) {
                InstagramResult.OPENED -> null
                InstagramResult.NO_INSTAGRAM -> "Instagram isn't installed"
                InstagramResult.FAILED -> "Couldn't open Instagram"
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MColors.Bg).statusBarsPadding()) {
        TopBar("Share", onBack = onBack)

        // Preview
        Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
            Crossfade(targetState = bitmap, label = "preview", modifier = Modifier.align(Alignment.Center).fillMaxSize().padding(horizontal = 74.dp)) { bmp ->
                if (bmp != null) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(Modifier.aspectRatio(if (transparent) 240f / 414f else bmp.width.toFloat() / bmp.height).clip(RoundedCornerShape(22.dp))) {
                        if (transparent) PreviewBackground(previewBg, Modifier.fillMaxSize())
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Share image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(if (transparent) 10.dp else 0.dp),
                        )
                    }
                }
            }
            if (transparent) {
                Column(
                    Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MColors.Surface2)
                        .padding(4.dp)
                        .width(IntrinsicSize.Max),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    PreviewBg.entries.forEach { bg ->
                        val on = bg == previewBg
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .widthIn(min = 58.dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (!on) Color.Transparent else if (MColors.palette.dark) MColors.Pine else MColors.Surface)
                                .semantics { selected = on; contentDescription = "See it on: ${bg.label}" }
                                .clickable(role = Role.Tab) { previewName = bg.name }
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(bg.label, style = MType.Small.copy(color = if (on) MColors.Text else MColors.Muted, fontWeight = FontWeight.Bold), maxLines = 1)
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = message != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            ) {
                Text(
                    message.orEmpty(),
                    style = MType.Body.copy(color = MColors.OnPine, fontWeight = FontWeight.Bold),
                    modifier = Modifier
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .clip(RoundedCornerShape(20.dp))
                        .background(MColors.Pine)
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                )
            }
        }

        // Controls
        Column(
            Modifier
                .fillMaxWidth()
                // Leaves room for the preview when the phone's text is large.
                .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.56f).dp)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MColors.Surface)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
        ) {
            Segmented(
                options = ShareLayout.entries.map { it.label },
                selected = options.layout.ordinal,
                onSelect = { layoutName = ShareLayout.entries[it].name },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Ink.entries.forEach { ink -> InkSwatch(ink, selected = ink == options.ink, onClick = { inkName = ink.name }) }
                val canHideRoute = options.layout == ShareLayout.STATS || (options.layout == ShareLayout.CARD && photoPath != null)
                if (canHideRoute || options.layout.transparent) {
                    Box(Modifier.padding(horizontal = 8.dp).height(48.dp), contentAlignment = Alignment.Center) { Box(Modifier.width(1.dp).height(32.dp).background(MColors.Hairline)) }
                }
                if (canHideRoute) ToggleChip("Route", showRoute) { showRoute = !showRoute }
                if (canHideRoute && options.layout.transparent) Spacer(Modifier.width(8.dp))
                if (options.layout.transparent) ToggleChip("Shadow", shadow) { shadow = !shadow }
            }
            if (photos.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NoPhotoTile(selected = photo == null, onClick = { photoId = null })
                    photos.forEach { p -> PhotoTile(record.id, p, selected = p.id == photo?.id, onClick = { photoId = p.id }) }
                }
            }
            if (zones.isNotEmpty() && record.points.isNotEmpty()) {
                Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp)) {
                    Icon(MIcons.Lock, contentDescription = null, tint = MColors.Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Your privacy ${if (zones.size == 1) "zone hides" else "zones hide"} the start and end of the route.", style = MType.Small)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Save image", icon = MIcons.Download, onClick = { bitmap?.let { saveWithPermission(it) } }, modifier = Modifier.weight(1f))
                CircleIconButton(MIcons.Camera, "Instagram", onClick = ::toInstagram, size = 60.dp)
                CircleIconButton(MIcons.Share, "More apps", onClick = { bitmap?.let { ShareActions.share(context, it, fileName) } }, size = 60.dp)
            }
            if (transparent) Text(
                "The background stays see-through. In an Instagram Story, tap the sticker icon, then Photo, and pick this image.",
                style = MType.Small,
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 10.dp),
            )
        }
    }
}

@Composable
private fun NoPhotoTile(selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(56.dp)
            .clip(shape)
            .background(MColors.Surface2)
            .border(3.dp, if (selected) MColors.Accent else Color.Transparent, shape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClickLabel = "No photo", onClick = onClick)
            .semantics { contentDescription = "No photo, see-through sticker" },
        contentAlignment = Alignment.Center,
    ) {
        Text("None", style = MType.Small.copy(fontSize = 12.5.sp, color = MColors.Text))
    }
}

@Composable
private fun PhotoTile(activityId: String, item: MediaItem, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val thumb by produceState<Bitmap?>(initialValue = null, activityId, item.id) {
        value = withContext(Dispatchers.IO) { ActivityMedia.thumbnail(activityId, item, 240) }
    }
    Box(
        Modifier
            .size(56.dp)
            .clip(shape)
            .background(MColors.Surface2)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClickLabel = "Use this photo", onClick = onClick)
            .semantics { contentDescription = "Photo background" },
    ) {
        thumb?.let {
            Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().border(3.dp, if (selected) MColors.Accent else Color.Transparent, shape))
    }
}

@Composable
private fun InkSwatch(ink: Ink, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { contentDescription = "${ink.label} text"; this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(2.dp)
            .border(3.dp, if (selected) MColors.Accent else Color.Transparent, CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(Color(ink.argb))
            .border(1.5.dp, MColors.Stroke, CircleShape),
    )
}

@Composable
private fun ToggleChip(label: String, on: Boolean, onClick: () -> Unit) {
    val ink = if (on) MColors.OnPine else MColors.Text
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (on) MColors.Pine else MColors.Surface2)
            .toggleable(on, role = Role.Switch) { onClick() }
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) {
            Icon(MIcons.Check, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MType.Button.copy(color = ink))
    }
}

/** Something to judge the sticker against: a "photo", a bright wall, or a grid that means see-through. */
@Composable
private fun PreviewBackground(bg: PreviewBg, modifier: Modifier) {
    when (bg) {
        PreviewBg.PHOTO -> Box(modifier.eveningPhoto())
        PreviewBg.LIGHT -> Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFFE9EEF2), Color(0xFFC9D6DF)))))
        PreviewBg.CHECKER -> Canvas(modifier) {
            val s = 14.dp.toPx()
            drawRect(Color(0xFF6E7A74))
            var y = 0f
            var row = 0
            while (y < size.height) {
                var x = if (row % 2 == 0) 0f else s
                while (x < size.width) {
                    drawRect(Color(0xFF7C8882), Offset(x, y), Size(s, s))
                    x += 2 * s
                }
                y += s
                row++
            }
        }
    }
}
