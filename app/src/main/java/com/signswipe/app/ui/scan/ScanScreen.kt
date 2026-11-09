package com.signswipe.app.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.signswipe.app.R
import com.signswipe.app.adapter.ocr.PhotoLoader
import com.signswipe.app.ui.answer.SyllableBreakdown
import com.signswipe.app.ui.audio.Speaker
import com.signswipe.app.ui.audio.SpeakerEvent
import com.signswipe.app.ui.audio.TtsMissingDialog
import com.signswipe.app.ui.common.AssetImage
import com.signswipe.app.ui.common.currentLang
import com.signswipe.app.ui.components.BackBar
import com.signswipe.app.ui.components.PopButton
import com.signswipe.app.ui.components.PopIconButton
import com.signswipe.app.ui.components.PopStyle
import com.signswipe.app.ui.navigation.LocalAppContainer
import com.signswipe.app.ui.navigation.LocalToast
import com.signswipe.app.ui.theme.Dimens
import com.signswipe.app.ui.theme.Palette
import com.signswipe.app.ui.theme.popShadow
import com.signswipe.core.domain.model.SignId
import com.signswipe.core.domain.scan.ScanMatch
import com.signswipe.core.domain.scan.ScanOutcome

/** SCR-60 (v1.5 FR-140~143): point the camera at a real sign or pick a photo; on-device OCR finds the bundled sign. */
@Composable
fun ScanRoute(onBack: () -> Unit, onOpenSign: (SignId) -> Unit) {
    val c = LocalAppContainer.current
    val vm: ScanViewModel = viewModel(factory = viewModelFactory {
        initializer {
            ScanViewModel(
                c.textReader, c.matchScan, { scope -> Speaker(c.pronounce, c.voices, c.updateSettings, scope) },
                c.explainWithAi, c.aiStatus, { c.settings.current().lang },
            )
        }
    })
    val state by vm.state.collectAsStateWithLifecycle()
    val ai by vm.ai.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = LocalToast.current
    var ttsDialog by rememberSaveable { mutableStateOf(false) }
    vm.speaker?.let { sp ->
        LaunchedEffect(sp) {
            sp.event.collect {
                when (it) {
                    SpeakerEvent.NeedsTtsInstall -> ttsDialog = true
                    SpeakerEvent.TtsUnavailable -> toast.show(context.getString(R.string.toast_noKoVoice))
                }
            }
        }
    }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val askCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    // FR-143: the system photo picker needs no storage permission and only hands over the one photo chosen.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) PhotoLoader.load(context.contentResolver, uri)?.let { vm.read(it, 0) } ?: vm.failed()
    }
    val capture = remember { ImageCapture.Builder().setResolutionSelector(captureResolution()).build() }
    // v1.17 FR-204: where the dashed guide frame sits in the preview (px), to read only the sign inside it
    val frameInView = remember { FrameInView() }
    val shutter = {
        capture.takePicture(ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val rotation = image.imageInfo.rotationDegrees
                val bitmap = runCatching { image.toBitmap() }.getOrNull()
                image.close()
                if (bitmap != null) {
                    val turned = rotation % 180 != 0
                    val w = if (turned) bitmap.height else bitmap.width
                    val h = if (turned) bitmap.width else bitmap.height
                    val frame = frameInView.area?.let { com.signswipe.core.domain.scan.FrameMapper.toPhoto(frameInView.viewW, frameInView.viewH, it, w, h) }
                    vm.read(bitmap, rotation, frame)
                } else {
                    vm.failed()
                }
            }
            override fun onError(exception: ImageCaptureException) = vm.failed()
        })
    }
    ScanScreen(
        state = state,
        cameraAllowed = granted,
        onBack = onBack,
        onShutter = { shutter() },
        onGallery = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onAllowCamera = { askCamera.launch(Manifest.permission.CAMERA) },
        onAgain = vm::again,
        onOpenSign = onOpenSign,
        onSay = { vm.say(it) },
        ai = ai,
        onAskAi = vm::askAi,
        onSpot = vm::selectSpot,
        sendsPart = vm.sendsPart,
        onFrame = { w, h, a -> frameInView.viewW = w; frameInView.viewH = h; frameInView.area = a },
        preview = { m -> CameraPreview(capture, m) },
    )
    if (ttsDialog) TtsMissingDialog(onDismiss = { ttsDialog = false })
}

/** v1.17 FR-204: the guide frame's place in the preview view, in pixels (written on layout, read on capture). */
private class FrameInView {
    var viewW = 0f
    var viewH = 0f
    var area: com.signswipe.core.domain.scan.Area? = null
}

private fun captureResolution() = ResolutionSelector.Builder()
    .setResolutionStrategy(ResolutionStrategy(Size(1920, 1440), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER))
    .build()

/** CameraX back camera bound to this screen's lifecycle: preview + still capture. Unbound when the screen leaves. */
@Composable
private fun CameraPreview(capture: ImageCapture, modifier: Modifier) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    DisposableEffect(owner) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            provider = runCatching { future.get() }.getOrNull()
            val preview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
            runCatching {
                provider?.unbindAll()
                provider?.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose { provider?.unbindAll() }
    }
    AndroidView({ view }, modifier)
}

@Composable
fun ScanScreen(
    state: ScanUi,
    cameraAllowed: Boolean,
    onBack: () -> Unit,
    onShutter: () -> Unit,
    onGallery: () -> Unit,
    onAllowCamera: () -> Unit,
    onAgain: () -> Unit,
    onOpenSign: (SignId) -> Unit,
    onSay: (String) -> Unit,
    ai: AiUi = AiUi.Hidden,
    onAskAi: () -> Unit = {},
    onSpot: (Int) -> Unit = {},
    sendsPart: Boolean = false,
    onFrame: (Float, Float, com.signswipe.core.domain.scan.Area) -> Unit = { _, _, _ -> },
    preview: @Composable (Modifier) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().testTag("screen:scan")) {
        BackBar(stringResource(R.string.scan_title), stringResource(R.string.common_back), onBack)
        when (state) {
            is ScanUi.Done -> ResultPanel(state.outcome, onAgain, onOpenSign, onSay, Modifier.weight(1f), ai, onAskAi, state.photo, onSpot, sendsPart)
            ScanUi.Failed -> Message(stringResource(R.string.scan_failed), onAgain, Modifier.weight(1f))
            else -> {
                Viewfinder(cameraAllowed, state == ScanUi.Reading, onAllowCamera, preview, Modifier.weight(1f).padding(horizontal = 16.dp), onFrame)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    PopIconButton(Icons.Rounded.PhotoLibrary, stringResource(R.string.scan_gallery), onGallery, modifier = Modifier.testTag("scan:gallery"))
                    Shutter(enabled = cameraAllowed && state != ScanUi.Reading, onShutter)
                    Spacer(Modifier.size(Dimens.minTouch))
                }
                Text(
                    stringResource(R.string.scan_privacy),
                    style = MaterialTheme.typography.labelSmall,
                    color = Palette.textSub,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun Viewfinder(
    cameraAllowed: Boolean, reading: Boolean, onAllow: () -> Unit, preview: @Composable (Modifier) -> Unit, modifier: Modifier,
    onFrame: (Float, Float, com.signswipe.core.domain.scan.Area) -> Unit = { _, _, _ -> },
) {
    val shape = RoundedCornerShape(24.dp)
    var view by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    Box(
        modifier.fillMaxWidth().clip(shape).background(Palette.ink).border(1.dp, Palette.outline, shape)
            .onGloballyPositioned { view = it },
        contentAlignment = Alignment.Center,
    ) {
        if (cameraAllowed) {
            preview(Modifier.fillMaxSize().testTag("scan:preview"))
            // the guide frame: signs read best straight on and filling most of it
            Box(
                Modifier
                    .fillMaxWidth(0.84f)
                    .height(170.dp)
                    .drawBehind {
                        drawRoundRect(
                            Color.White,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                            style = Stroke(3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
                        )
                    }
                    .onGloballyPositioned { f ->
                        val v = view ?: return@onGloballyPositioned
                        val r = v.localBoundingBoxOf(f)
                        onFrame(v.size.width.toFloat(), v.size.height.toFloat(), com.signswipe.core.domain.scan.Area(r.left, r.top, r.right, r.bottom))
                    }
                    .testTag("scan:frame"),
            )
            Text(
                stringResource(R.string.scan_hint),
                style = MaterialTheme.typography.labelLarge,
                color = Palette.ink,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 14.dp)
                    .background(Color.White.copy(alpha = 0.92f), RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
            )
        } else {
            Column(Modifier.padding(24.dp).testTag("scan:noPermission"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(Icons.Rounded.NoPhotography, null, tint = Palette.brand, modifier = Modifier.size(48.dp))
                Text(stringResource(R.string.scan_permission), style = MaterialTheme.typography.bodyLarge, color = Color.White, textAlign = TextAlign.Center)
                PopButton(stringResource(R.string.scan_allow), onAllow, style = PopStyle.Cyan, icon = Icons.Rounded.PhotoCamera)
            }
        }
        if (reading) {
            Column(
                Modifier.fillMaxSize().background(Palette.scrim).semantics { liveRegion = LiveRegionMode.Polite }.testTag("scan:reading"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
            ) {
                // v1.13: Kabi's reading face while the photo is read
                com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.READING, size = 120.dp)
                CircularProgressIndicator(color = Palette.brand)
                Text(stringResource(R.string.scan_reading), style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
    }
}

/** 72dp round shutter, 3D like the answer buttons. */
@Composable
private fun Shutter(enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.scan_shutter)
    Box(
        Modifier
            .size(76.dp)
            .semantics { contentDescription = label }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("scan:shutter"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(72.dp).popShadow(Dimens.popMd, 36.dp)
                .background(if (enabled) Palette.known else Palette.line, CircleShape)
                .border(1.dp, Palette.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.PhotoCamera, null, tint = Palette.ink, modifier = Modifier.size(32.dp)) }
    }
}

@Composable
private fun ResultPanel(
    outcome: ScanOutcome, onAgain: () -> Unit, onOpenSign: (SignId) -> Unit, onSay: (String) -> Unit, modifier: Modifier,
    ai: AiUi = AiUi.Hidden, onAskAi: () -> Unit = {},
    photo: android.graphics.Bitmap? = null, onSpot: (Int) -> Unit = {}, sendsPart: Boolean = false,
) {
    if (outcome.nothingRead) {
        Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Message(stringResource(R.string.scan_nothing), onAgain, Modifier)
            AiCard(ai, onAskAi, onSay, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), onOpenSign, sendsPart)
        }
        return
    }
    Column(modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).testTag("scan:result")) {
            // v1.17 FR-204: a photo with several signs shows each one as a number to tap
            if (photo != null && outcome.spots.size >= 2) PhotoSpots(photo, outcome, onSpot, Modifier.padding(bottom = 14.dp))
            val focusLabel = when {
                outcome.spot != null -> stringResource(R.string.scan_spotN, outcome.spot!!)
                outcome.framed -> stringResource(R.string.scan_inFrame)
                else -> null
            }
            Text(
                listOfNotNull(stringResource(R.string.scan_read), focusLabel).joinToString(" · "),
                style = MaterialTheme.typography.labelLarge, color = Palette.textSub, modifier = Modifier.testTag("scan:focus"),
            )
            Text(
                outcome.lines.joinToString("  "),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp).testTag("scan:lines"),
            )
            if (outcome.found.isNotEmpty()) {
                com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.HAPPY, size = 72.dp) // v1.13: found it
                Text(stringResource(R.string.scan_found), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = Palette.knownText)
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    outcome.found.forEach { MatchRow(it) { onOpenSign(it.sign.id) } }
                }
            } else if (outcome.maybe.isNotEmpty()) {
                // v1.16 FR-202: a close guess is asked, not told — and the AI can check it from the same photo
                com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 72.dp)
                Text(stringResource(R.string.scan_maybe), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = Palette.brandDark, modifier = Modifier.testTag("scan:maybe"))
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    outcome.maybe.forEach { MatchRow(it, guess = true) { onOpenSign(it.sign.id) } }
                }
                AiCard(ai, onAskAi, onSay, Modifier.padding(top = 20.dp, bottom = 8.dp), onOpenSign, sendsPart)
            } else {
                com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 72.dp) // v1.13: not one of our signs
                Text(stringResource(R.string.scan_notInApp), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black), color = Palette.brandDark)
                SyllableBreakdown(outcome.hangul, Modifier.padding(top = 12.dp).testTag("scan:syllables")) {
                    PopIconButton(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.answer_listen), { onSay(outcome.hangul) }, modifier = Modifier.testTag("scan:listen"))
                }
                AiCard(ai, onAskAi, onSay, Modifier.padding(top = 20.dp, bottom = 8.dp), onOpenSign, sendsPart)
            }
        }
        Box(Modifier.padding(16.dp)) { PopButton(stringResource(R.string.scan_again), onAgain, icon = Icons.Rounded.PhotoCamera, modifier = Modifier.testTag("scan:again")) }
    }
}

@Composable
private fun MatchRow(m: ScanMatch, guess: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val text = m.sign.text(currentLang())
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .popShadow(Dimens.popSm, 18.dp)
            .clip(shape)
            .background(Palette.surface, shape)
            .border(1.dp, Palette.outline, shape)
            .semantics(mergeDescendants = true) { contentDescription = "${m.sign.hangul}, ${text.meaning}" }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(8.dp)
            .testTag(if (guess) "scan:maybe:${m.sign.id.value}" else "scan:match:${m.sign.id.value}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AssetImage(m.sign.image, null, Modifier.size(60.dp).clip(RoundedCornerShape(12.dp)))
        Column(Modifier.weight(1f)) {
            Text(if (guess) m.sign.hangul + "?" else m.sign.hangul, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(text.meaning, style = MaterialTheme.typography.bodyMedium, color = Palette.textSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Palette.textSub)
    }
}

@Composable
private fun Message(text: String, onAgain: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp).testTag("scan:message"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 110.dp) // v1.13: could not read the photo
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        PopButton(stringResource(R.string.scan_again), onAgain, icon = Icons.Rounded.PhotoCamera, modifier = Modifier.testTag("scan:again"))
    }
}

/**
 * v1.10 FR-180~182: "Not in Sign Swipe? Ask AI" — shown only when the free on-device match found nothing.
 * The button says how many of today's 5 readings are left; the note says exactly what is sent where.
 */
@Composable
fun AiCard(ai: AiUi, onAsk: () -> Unit, onSay: (String) -> Unit, modifier: Modifier = Modifier, onOpenSign: (SignId) -> Unit = {}, sendsPart: Boolean = false) {
    if (ai == AiUi.Hidden) return
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.fillMaxWidth().background(Palette.brandSoft, shape).padding(16.dp).testTag("ai:card"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.ai_title), style = MaterialTheme.typography.titleSmall, color = Palette.ink)
        when (ai) {
            is AiUi.Ready -> AiAskOrWhy(ai.status, onAsk, sendsPart)
            AiUi.Asking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("ai:asking")) {
                com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.READING, size = 44.dp) // v1.13
                androidx.compose.material3.CircularProgressIndicator(color = Palette.brand, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.ai_asking), style = MaterialTheme.typography.bodyMedium, color = Palette.textBody)
            }
            is AiUi.Answered -> AiAnswerView(ai.answer, onAsk, onSay, onOpenSign)
            AiUi.Hidden -> Unit
        }
    }
}

@Composable
private fun AiAskOrWhy(status: com.signswipe.core.application.AiStatus, onAsk: () -> Unit, sendsPart: Boolean = false) {
    when {
        !status.hasKey -> AiNote(stringResource(R.string.ai_noKey), "ai:noKey")
        status.remaining == 0 -> AiNote(stringResource(R.string.ai_limit), "ai:limit")
        else -> {
            PopButton(stringResource(R.string.ai_ask, status.remaining), onAsk, style = com.signswipe.app.ui.components.PopStyle.Cyan, modifier = Modifier.testTag("ai:ask"))
            Text(stringResource(if (sendsPart) R.string.ai_noteCrop else R.string.ai_note), style = MaterialTheme.typography.bodySmall, color = Palette.textSub)
        }
    }
}

@Composable
private fun AiAnswerView(answer: com.signswipe.core.application.AiAnswer, onAsk: () -> Unit, onSay: (String) -> Unit, onOpenSign: (SignId) -> Unit = {}) {
    when (answer) {
        is com.signswipe.core.application.AiAnswer.Read -> {
            val r = answer.reading
            // v1.16 FR-203: the AI read the letters of a bundled sign — open its card to learn it
            if (answer.matches.isNotEmpty()) {
                Text(stringResource(R.string.ai_matched), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black), color = Palette.knownText, modifier = Modifier.testTag("ai:matched"))
                answer.matches.forEach { MatchRow(it) { onOpenSign(it.sign.id) } }
            }
            com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.HAPPY, size = 56.dp) // v1.13: AI read it
            Column(Modifier.fillMaxWidth().background(Palette.surface, RoundedCornerShape(16.dp)).padding(14.dp).testTag("ai:reading"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(r.hangul, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    PopIconButton(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.answer_listen), { onSay(r.hangul) }, modifier = Modifier.testTag("ai:listen"))
                }
                if (r.romanization.isNotBlank()) Text(r.romanization, style = MaterialTheme.typography.bodyMedium, color = Palette.textSub)
                if (r.meaning.isNotBlank()) Text(r.meaning, style = MaterialTheme.typography.titleMedium)
                if (r.explanation.isNotBlank()) Text(r.explanation, style = MaterialTheme.typography.bodyMedium, color = Palette.textBody)
            }
            Text(
                if (answer.cached) stringResource(R.string.ai_cached) else stringResource(R.string.ai_left, answer.remaining),
                style = MaterialTheme.typography.bodySmall, color = Palette.textSub, modifier = Modifier.testTag("ai:left"),
            )
        }
        is com.signswipe.core.application.AiAnswer.NoKorean -> Column {
            com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 56.dp)
            AiNote(stringResource(R.string.ai_noKorean) + " " + stringResource(R.string.ai_left, answer.remaining), "ai:noKorean")
        }
        com.signswipe.core.application.AiAnswer.NoKey -> AiNote(stringResource(R.string.ai_noKey), "ai:noKey")
        com.signswipe.core.application.AiAnswer.LimitReached -> AiNote(stringResource(R.string.ai_limit), "ai:limit")
        is com.signswipe.core.application.AiAnswer.Failed -> {
            com.signswipe.app.ui.common.Kabi(com.signswipe.app.ui.common.KabiMood.CONFUSED, size = 56.dp) // v1.13: something went wrong
            AiNote(
                stringResource(
                    when (answer.reason) {
                        com.signswipe.core.domain.scan.ExplainResult.Reason.NETWORK -> R.string.ai_failNetwork
                        com.signswipe.core.domain.scan.ExplainResult.Reason.KEY -> R.string.ai_failKey
                        com.signswipe.core.domain.scan.ExplainResult.Reason.BUSY -> R.string.ai_failBusy
                        com.signswipe.core.domain.scan.ExplainResult.Reason.BAD_ANSWER -> R.string.ai_failBad
                    },
                ),
                "ai:failed",
            )
            if (answer.remaining > 0 && answer.reason != com.signswipe.core.domain.scan.ExplainResult.Reason.KEY) {
                PopButton(stringResource(R.string.ai_ask, answer.remaining), onAsk, style = com.signswipe.app.ui.components.PopStyle.Ghost, modifier = Modifier.testTag("ai:retry"))
            }
        }
    }
}

@Composable
private fun AiNote(text: String, tag: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Palette.textBody, modifier = Modifier.testTag(tag))

/**
 * v1.17 FR-204: the photo with a numbered box on each sign (green = in Kabi Lens, amber = a guess, white = not in the
 * app yet). The picked one is drawn thicker. Each number is a 48dp button read out as "Sign 2: GS25 편의점".
 */
@Composable
private fun PhotoSpots(photo: android.graphics.Bitmap, outcome: ScanOutcome, onSpot: (Int) -> Unit, modifier: Modifier) {
    val image = remember(photo) { photo.asImageBitmap() }
    Column(modifier.fillMaxWidth().testTag("scan:spots")) {
        Text(stringResource(R.string.scan_spots), style = MaterialTheme.typography.titleSmall, color = Palette.ink)
        Text(stringResource(R.string.scan_spotsHint), style = MaterialTheme.typography.bodySmall, color = Palette.textSub, modifier = Modifier.padding(bottom = 8.dp))
        val ratio = photo.width.toFloat() / photo.height.coerceAtLeast(1)
        androidx.compose.foundation.layout.BoxWithConstraints(
            Modifier.fillMaxWidth().heightIn(max = 280.dp).aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp)).background(Palette.ink),
        ) {
            val w = maxWidth
            val h = maxHeight
            androidx.compose.foundation.Image(image, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
            // v1.17.3: numbers whose circles would overlap are moved apart (a busy arcade photo hid 5 under 7)
            val badges = remember(outcome.spots, w, h) {
                spreadBadges(
                    outcome.spots.map { s -> (w * s.box.left - 12.dp).value to (h * s.box.top - 12.dp).value },
                    width = (w - 48.dp).coerceAtLeast(0.dp).value, height = (h - 48.dp).coerceAtLeast(0.dp).value, gap = 30f,
                )
            }
            outcome.spots.forEachIndexed { idx, s ->
                val picked = outcome.spot == s.number
                val color = when {
                    s.match?.exact == true -> Palette.known
                    s.match != null -> Palette.amber
                    else -> Color.White
                }
                val label = stringResource(R.string.scan_spotA11y, s.number, s.lines.joinToString(" "))
                Box(
                    Modifier.offset(x = w * s.box.left, y = h * s.box.top).size(w * s.box.width, h * s.box.height)
                        .border(if (picked) 4.dp else 2.dp, color, RoundedCornerShape(6.dp)),
                )
                // the number: a 48dp touch target centred on the box's top-left corner, kept inside the photo
                val bx = badges[idx].first.dp
                val by = badges[idx].second.dp
                Box(
                    Modifier.offset(x = bx, y = by).size(48.dp)
                        .semantics { contentDescription = label; selected = picked }
                        .clickable(role = Role.Button) { onSpot(s.number) }
                        .testTag("scan:spot:${s.number}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.size(26.dp).background(if (picked) Palette.brand else color, CircleShape).border(1.5.dp, Palette.ink, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("${s.number}", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black), color = Palette.ink) }
                }
            }
        }
    }
}

/**
 * v1.17.3: top-left corners (dp) of the number badges, in spot order. Each starts at its box's corner (clamped to the
 * photo); one that would sit within [gap] of a number already placed is moved to the nearest free place around it.
 */
internal fun spreadBadges(points: List<Pair<Float, Float>>, width: Float, height: Float, gap: Float): List<Pair<Float, Float>> {
    val placed = mutableListOf<Pair<Float, Float>>()
    fun free(p: Pair<Float, Float>) = placed.all { q -> kotlin.math.hypot(p.first - q.first, p.second - q.second) >= gap }
    fun clamp(x: Float, y: Float) = x.coerceIn(0f, width.coerceAtLeast(0f)) to y.coerceIn(0f, height.coerceAtLeast(0f))
    val dirs = listOf(1f to 0f, 0f to 1f, -1f to 0f, 0f to -1f, 1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)
    points.forEach { (x0, y0) ->
        val start = clamp(x0, y0)
        val spot = if (free(start)) start else {
            (1..4).asSequence().flatMap { k -> dirs.asSequence().map { (dx, dy) -> clamp(start.first + dx * gap * k, start.second + dy * gap * k) } }
                .firstOrNull { free(it) } ?: start
        }
        placed += spot
    }
    return placed
}
