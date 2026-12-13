package com.brahma.omega

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.CancellationSignal
import android.net.Uri
import android.util.Size
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.brahma.omega.evolution.EncryptedAgentHarnessStore
import com.brahma.omega.evolution.JarvisBrainRepository
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.brahma.omega.data.ChatMessage
import com.brahma.omega.data.ChatViewModel
import com.brahma.omega.actions.AppLaunchCandidate
import com.brahma.omega.voice.VoiceController
import com.brahma.omega.evolution.EvolutionLabDialog
import com.brahma.omega.evolution.EvolutionViewModel

private val Night = Color(0xFF080D17)
private val Panel = Color(0xFF111B2B)
private val Mint = Color(0xFF63E6BE)

class MainActivity : ComponentActivity() {
    private var brainStatus by mutableStateOf("BRAIN CHECKING")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            // Migration runs off the UI thread. Legacy encrypted preferences remain untouched.
            brainStatus = try {
                val result = withContext(Dispatchers.IO) {
                    val legacy = EncryptedAgentHarnessStore(applicationContext).ensureDefaults()
                    JarvisBrainRepository(applicationContext).migrateLegacyArchive(legacy)
                }
                if (result.verified) "BRAIN SYNCED" else "BRAIN CHECK REQUIRED"
            } catch (_: Exception) {
                "BRAIN MIGRATION ERROR"
            }
        }
        setContent { JarvisTheme { JarvisScreen(brainStatus = brainStatus) } }
    }
}

@Composable private fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme(primary = Mint, secondary = Color(0xFF8AB4F8), background = Night, surface = Panel), content = content)
}

@Composable private fun JarvisScreen(
    brainStatus: String = "BRAIN STATUS UNKNOWN",
    vm: ChatViewModel = viewModel()
) {
    val state by vm.state.collectAsState()
    var input by remember { mutableStateOf("") }
    var showSettings by remember { mutableStateOf(false) }
    var showEvolutionLab by remember { mutableStateOf(false) }
    val evolutionVm: EvolutionViewModel = viewModel()
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var speakReplies by remember { mutableStateOf(false) }
    var voiceError by remember { mutableStateOf<String?>(null) }
    var partialTranscript by remember { mutableStateOf("") }
    var showCamera by remember { mutableStateOf(false) }
    var capturedImagePath by remember { mutableStateOf<String?>(null) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var showImageConsent by remember { mutableStateOf(false) }
    var imagePrompt by remember { mutableStateOf("") }
    var attachmentPreview by remember { mutableStateOf<Bitmap?>(null) }
    var lastSpokenMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        selectedImageUri = uri
        if (uri != null) {
            capturedImagePath?.let { runCatching { File(it).delete() } }
            capturedImagePath = null
            voiceError = null
        }
    }
    LaunchedEffect(selectedImageUri, capturedImagePath) {
        attachmentPreview = withContext(Dispatchers.IO) {
            runCatching { loadAttachmentPreview(context, selectedImageUri, capturedImagePath) }.getOrNull()
        }
    }
    DisposableEffect(capturedImagePath) {
        val pathToClean = capturedImagePath
        onDispose { pathToClean?.let { runCatching { File(it).delete() } } }
    }
    val voice = remember(context, vm) {
        VoiceController(
            context.applicationContext,
            onResult = { phrase -> voiceError = null; vm.send(phrase) },
            onListeningChanged = { listening = it },
            onVoiceError = { voiceError = it },
            onPartialResult = { partialTranscript = it }
        )
    }
    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { voiceError = null; voice.startListening() }
        else voiceError = "Microphone permission denied. Text chat remains available."
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(voice, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                voice.stopListening()
                voice.stopSpeaking()
                partialTranscript = ""
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            voice.dispose()
        }
    }
    LaunchedEffect(state.messages.lastOrNull(), speakReplies) {
        val latest = state.messages.lastOrNull()
        if (speakReplies && state.messages.size > 1 && latest?.role == "assistant" && latest.text != lastSpokenMessage) {
            lastSpokenMessage = latest.text
            voice.speak(latest.text)
        }
    }
    Column(Modifier.fillMaxSize().background(Night).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("JARVIS Ω", color = Mint, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("PERSONAL INTELLIGENCE · MOBILE 0.15", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                Text(brainStatus, color = if (brainStatus == "BRAIN SYNCED") Mint else Color(0xFFFFC66D),
                    style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { showEvolutionLab = true }) { Text("EVOLVE", color = Mint) }
            IconButton(onClick = { showCamera = true }) { Icon(Icons.Default.CameraAlt, "Camera", tint = Mint) }
            IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Mint) }
        }
        Spacer(Modifier.height(14.dp))
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(Mint, RoundedCornerShape(50)))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(if (state.historyClearing) "UPDATING HISTORY" else if (state.busy) "THINKING" else "READY", color = Mint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                    Text("${state.provider} · ${state.model}", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.weight(1f))
                Text(if (state.hasKey) "KEY SECURED" else "SETUP REQUIRED", color = if (state.hasKey) Mint else Color(0xFFFFC66D), style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.messages) { message -> MessageBubble(message) }
            if (state.busy) item { Text(if (state.historyClearing) "Updating encrypted local history…" else "JARVIS is thinking…", color = Mint, style = MaterialTheme.typography.bodySmall) }
        }
        if (state.pendingAppChoices.isNotEmpty()) {
            AppLaunchConfirmation(
                choices = state.pendingAppChoices,
                onLaunch = vm::launchInstalledApp,
                onCancel = vm::cancelPendingAppLaunch
            )
        }
        state.error?.let { Text(it, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 6.dp)) }
        voiceError?.let { Text(it, color = Color(0xFFFFC66D), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f), placeholder = { Text("Ask JARVIS…") }, maxLines = 4, enabled = !state.busy)
            Spacer(Modifier.width(6.dp))
            IconButton(onClick = { imagePicker.launch("image/*") }, enabled = !state.busy) {
                Icon(Icons.Default.AttachFile, "Attach image", tint = if (selectedImageUri != null) Mint else Color.LightGray)
            }
            IconButton(onClick = {
                if (listening) voice.stopListening()
                else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    voice.stopSpeaking()
                    partialTranscript = ""
                    voice.startListening()
                }
                else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            }, enabled = !state.busy) {
                Icon(if (listening) Icons.Default.MicOff else Icons.Default.Mic, if (listening) "Stop listening" else "Speak", tint = if (listening) Color(0xFFFF8A80) else Mint)
            }
            if (state.busy && !state.historyClearing) {
                FilledIconButton(onClick = { vm.stop() }) { Icon(Icons.Default.Stop, "Stop response") }
            } else {
                FilledIconButton(onClick = {
                    voice.stopSpeaking()
                    val uri = selectedImageUri
                    val cameraPath = capturedImagePath
                    val prompt = input.ifBlank { "Please describe and analyze this image." }
                    if (uri == null && cameraPath == null) {
                        input = ""
                        vm.send(prompt)
                    } else {
                        imagePrompt = prompt
                        showImageConsent = true
                    }
                }, enabled = (input.isNotBlank() || selectedImageUri != null || capturedImagePath != null) && !state.busy) { Icon(Icons.Default.Send, "Send") }
            }
        }
        if (partialTranscript.isNotBlank()) {
            Text("HEARING: $partialTranscript", color = Color(0xFF8AB4F8), style = MaterialTheme.typography.bodySmall)
        }
        if (selectedImageUri != null || capturedImagePath != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (attachmentPreview != null) {
                    Image(
                        bitmap = attachmentPreview!!.asImageBitmap(),
                        contentDescription = "Selected image preview",
                        modifier = Modifier.size(76.dp),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Surface(color = Panel, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(76.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text("IMAGE", color = Color.LightGray) }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (capturedImagePath != null) "CAMERA IMAGE" else "GALLERY IMAGE", color = Mint, style = MaterialTheme.typography.labelMedium)
                    Text("Preview only · not uploaded. Confirmation required for ${state.provider}.", color = Color(0xFFFFC66D), style = MaterialTheme.typography.labelSmall)
                }
                TextButton(onClick = {
                    selectedImageUri = null
                    capturedImagePath?.let { runCatching { File(it).delete() } }
                    capturedImagePath = null
                    attachmentPreview = null
                    showImageConsent = false
                }, enabled = !state.busy) { Text("Remove") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.VolumeUp, contentDescription = null, tint = Color.LightGray)
            Spacer(Modifier.width(4.dp))
            Text("Speak replies", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
            Switch(checked = speakReplies, onCheckedChange = { speakReplies = it; if (!it) voice.stopSpeaking() })
            Spacer(Modifier.weight(1f))
            if (listening) Text("LISTENING · TAP MIC TO STOP", color = Color(0xFFFF8A80), style = MaterialTheme.typography.labelSmall)
        }
        Text("Voice starts only when you tap the microphone. Speech recognition may use your device's configured recognition service. App launching accepts only your explicit “open app <exact name>” command; model-generated text cannot launch apps.", color = Color.Gray, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
    if (showImageConsent) {
        AlertDialog(
            onDismissRequest = { showImageConsent = false },
            title = { Text("Send image to ${state.provider}?") },
            text = { Text("JARVIS will upload this image and your prompt to the configured AI provider for analysis. This may be a gallery image or a camera capture. The provider's privacy and retention terms apply. Nothing is sent unless you confirm.") },
            confirmButton = {
                TextButton(onClick = {
                    val uri = selectedImageUri
                    val cameraPath = capturedImagePath
                    showImageConsent = false
                    if (uri != null || cameraPath != null) {
                        val prompt = imagePrompt
                        input = ""
                        selectedImageUri = null
                        scope.launch {
                            try {
                                val image = withContext(Dispatchers.IO) {
                                    if (uri != null) loadProviderImage(context, uri)
                                    else loadProviderImageFile(File(cameraPath!!))
                                }
                                vm.sendImage(prompt, image)
                                cameraPath?.let { withContext(Dispatchers.IO) { runCatching { File(it).delete() } } }
                                capturedImagePath = null
                            } catch (failure: Exception) {
                                voiceError = failure.message ?: "Could not read image."
                            }
                        }
                    }
                }) { Text("Confirm and send") }
            },
            dismissButton = { TextButton(onClick = { showImageConsent = false }) { Text("Cancel") } }
        )
    }
    if (showEvolutionLab) EvolutionLabDialog(evolutionVm) { showEvolutionLab = false }
    if (showCamera) {
        val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (!granted) { voiceError = "Camera permission denied. No image was captured."; showCamera = false }
            else showCamera = true
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            CameraCaptureDialog(
                onCaptured = { path ->
                    selectedImageUri = null
                    capturedImagePath?.let { runCatching { File(it).delete() } }
                    capturedImagePath = path
                    showCamera = false
                },
                onDismiss = { showCamera = false }
            )
        } else {
            LaunchedEffect(showCamera) {
                if (showCamera) cameraPermission.launch(Manifest.permission.CAMERA)
            }
        }
    }
    if (showSettings) SettingsDialog(
        state.provider, state.model, state.hasKey, state.providerTestBusy, state.providerTestResult,
        onTest = vm::testGeminiConnection,
        onSave = { p, m, k -> vm.configure(p, m, k); showSettings = false },
        onClear = { vm.clearKey() },
        onClearHistory = { showSettings = false; showClearHistoryConfirm = true },
        onDismiss = { showSettings = false }
    )
    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Delete saved conversations?") },
            text = { Text("This permanently deletes JARVIS' encrypted local chat history on this device. It does not delete conversations stored by your AI provider.") },
            confirmButton = {
                TextButton(onClick = { showClearHistoryConfirm = false; vm.clearHistory() }) { Text("Delete history") }
            },
            dismissButton = { TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable private fun AppLaunchConfirmation(
    choices: List<AppLaunchCandidate>,
    onLaunch: (String) -> Unit,
    onCancel: () -> Unit
) {
    Surface(color = Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("OPEN INSTALLED APP", color = Mint, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
            Text("Choose the exact app to launch. JARVIS will not send messages or change app data.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            choices.forEach { app ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(app.label, color = Color.White)
                        Text(app.packageName, color = Color.Gray, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { onLaunch(app.packageName) }) { Text("Open") }
                }
            }
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

@Composable private fun MessageBubble(message: ChatMessage) {
    val mine = message.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(color = if (mine) Color(0xFF173B3A) else Panel, shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 310.dp)) {
            Text(message.text, color = Color(0xFFEAF2FF), modifier = Modifier.padding(13.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable private fun SettingsDialog(providerNow: String, modelNow: String, hasKey: Boolean, testBusy: Boolean, testResult: String?, onTest: (String, String) -> Unit, onSave: (String, String, String) -> Unit, onClear: () -> Unit, onClearHistory: () -> Unit, onDismiss: () -> Unit) {
    var provider by remember { mutableStateOf(providerNow) }
    var model by remember { mutableStateOf(modelNow) }
    var key by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text("AI provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Provider credentials and local chat history are encrypted with separate Android Keystore keys. Messages and any images you explicitly approve are sent to your selected provider.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = provider == "Gemini", onClick = { provider = "Gemini"; model = "gemini-3.5-flash-lite" }, label = { Text("Gemini") })
                    FilterChip(selected = provider == "OpenRouter", onClick = { provider = "OpenRouter"; model = "openai/gpt-4o-mini" }, label = { Text("OpenRouter") })
                }
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model ID") }, singleLine = true)
                OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text(if (hasKey) "New API key (leave blank to keep current)" else "API key") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true)
                if (provider == "Gemini") {
                    OutlinedButton(
                        onClick = { onTest(model.trim(), key) },
                        enabled = !testBusy && model.isNotBlank() && (key.isNotBlank() || hasKey),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (testBusy) "Testing Gemini API…" else "Test Gemini API") }
                    testResult?.let { result ->
                        Text(
                            result,
                            color = if (result.startsWith("Connection successful")) Mint else Color(0xFFFFC66D),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (hasKey) TextButton(onClick = onClear) { Text("Delete saved API key") }
                TextButton(onClick = onClearHistory) { Text("Delete saved chat history") }
                Text("API usage may incur provider charges. Check your provider's pricing and privacy terms.", color = Color.Gray, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(provider, model, key) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}


/** Creates a bounded on-device thumbnail; this function never uploads or persists the preview. */
private fun loadAttachmentPreview(context: Context, uri: Uri?, cameraPath: String?): Bitmap? {
    if (uri != null) {
        return context.contentResolver.loadThumbnail(uri, Size(512, 512), CancellationSignal())
    }
    val path = cameraPath ?: return null
    val file = File(path)
    if (!file.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

/**
 * Reads only supported raster image types and enforces the 6 MiB upload limit while streaming.
 * The selected image is sent only after the owner presses Send.
 */
private fun loadProviderImage(context: Context, uri: Uri): com.brahma.omega.data.ProviderImage {
    val mime = context.contentResolver.getType(uri)?.lowercase()
        ?: throw IllegalArgumentException("Could not determine the selected image type.")
    require(mime in setOf("image/jpeg", "image/png", "image/webp")) {
        "Choose a JPEG, PNG or WebP image."
    }
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("Could not open the selected image.")
    val output = java.io.ByteArrayOutputStream()
    input.use { stream ->
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 6 * 1024 * 1024) { "Image is larger than the 6 MB limit." }
            output.write(buffer, 0, count)
        }
    }
    return com.brahma.omega.data.ProviderImage(mime, output.toByteArray())
}

/** Reads a camera JPEG from app cache with the same 6 MiB upload bound as picker images. */
private fun loadProviderImageFile(file: File): com.brahma.omega.data.ProviderImage {
    require(file.isFile && file.exists()) { "Camera image is no longer available. Capture it again." }
    require(file.length() in 1..(6L * 1024L * 1024L)) { "Image must be between 1 byte and 6 MB." }
    val bytes = file.inputStream().use { stream ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 6 * 1024 * 1024) { "Image is larger than the 6 MB limit." }
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
    return com.brahma.omega.data.ProviderImage("image/jpeg", bytes)
}

/**
 * Explicit, foreground-only camera capture. Images are written to app cache. They can only
 * reach a provider through the separate, explicit image-upload confirmation dialog.
 */
@Composable
private fun CameraCaptureDialog(
    onCaptured: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraReady by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }

    DisposableEffect(lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        future.addListener({
            try {
                provider = future.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                provider?.unbindAll()
                provider?.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                imageCapture = capture
                cameraReady = true
            } catch (failure: Exception) {
                error = "Camera could not start: ${failure.message ?: "unknown error"}"
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            try { provider?.unbindAll() } catch (_: Exception) { }
            imageCapture = null
            cameraReady = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("JARVIS camera · local capture") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Camera is active only while this dialog is open. Capture stays on this device and is not sent to your AI provider.", style = MaterialTheme.typography.bodySmall)
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(260.dp))
                if (!cameraReady && error == null) Text("Starting camera…", color = Color.LightGray)
                error?.let { Text(it, color = Color(0xFFFF8A80)) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = cameraReady && imageCapture != null,
                onClick = {
                    val capture = imageCapture ?: return@TextButton
                    val directory = File(context.cacheDir, "jarvis_camera")
                    if (!directory.exists()) directory.mkdirs()
                    val output = File(directory, "capture_${System.currentTimeMillis()}.jpg")
                    val options = ImageCapture.OutputFileOptions.Builder(output).build()
                    capture.takePicture(options, ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                onCaptured(output.absolutePath)
                            }
                            override fun onError(exception: ImageCaptureException) {
                                error = "Capture failed: ${exception.message ?: "unknown error"}"
                            }
                        })
                }
            ) { Text("Capture locally") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
