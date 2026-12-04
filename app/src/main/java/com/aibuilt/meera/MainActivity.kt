package com.aibuilt.meera

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aibuilt.meera.core.Core
import com.aibuilt.meera.data.Settings as AppSettings
import com.aibuilt.meera.model.Action
import com.aibuilt.meera.model.Command
import com.aibuilt.meera.model.Figure
import com.aibuilt.meera.model.Look
import com.aibuilt.meera.model.Message
import com.aibuilt.meera.services.AppContainer
import com.aibuilt.meera.services.WebBridge
import com.aibuilt.meera.services.webBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import androidx.compose.foundation.background

private const val NO_BODY_NOTE = "(The 3D body isn't in this build yet, so nothing moved on screen.)"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MeeraApp).container
        setContent {
            MeeraTheme {
                val vm: ChatViewModel = viewModel(
                    factory = viewModelFactory { initializer { ChatViewModel(container) } }
                )
                MeeraScreen(vm)
            }
        }
    }
}

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF2A7D9),
    onPrimary = Color(0xFF3A0F2B),
    primaryContainer = Color(0xFF5A2A49),
    onPrimaryContainer = Color(0xFFFFD8EC),
    secondary = Color(0xFFC9B6E4),
    background = Color(0xFF12101A),
    onBackground = Color(0xFFEDE6F5),
    surface = Color(0xFF1B1826),
    onSurface = Color(0xFFEDE6F5),
    surfaceVariant = Color(0xFF2A2538),
    onSurfaceVariant = Color(0xFFCFC5DD),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF9C3F77),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD8EC),
    onPrimaryContainer = Color(0xFF3A0F2B),
    secondary = Color(0xFF6A5A8A),
    background = Color(0xFFFBF7FD),
    onBackground = Color(0xFF1D1A22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D1A22),
    surfaceVariant = Color(0xFFEFE6F2),
    onSurfaceVariant = Color(0xFF4A4452),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun MeeraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}

data class ChatUi(
    val messages: List<Message> = emptyList(),
    val loaded: Boolean = false,
    val busy: Boolean = false,
    val speaking: Boolean = false,
    val listening: Boolean = false,
    val listenState: String = "idle",
    val error: String? = null,
    val pageReady: Boolean = false,
    val bodyReady: Boolean = false,
    val bodyError: String? = null,
    val settings: AppSettings = AppSettings()
)

class ChatViewModel(internal val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui.asStateFlow()

    private val bridge = container.bridge

    init {
        bridge.onPageReady = {
            _ui.update { it.copy(pageReady = true, bodyError = null) }
        }
        bridge.onBodyReady = {
            _ui.update { it.copy(bodyReady = true, bodyError = null) }
        }
        bridge.onBodyFailed = { why ->
            _ui.update { it.copy(bodyReady = false, bodyError = why) }
        }
        bridge.onSaid = { line ->
            if (line.isNotBlank()) {
                appendAssistant(line)
                if (_ui.value.settings.voiceEnabled) container.voice.speak(line)
            }
        }
        bridge.onToast = { line -> _ui.update { it.copy(error = line) } }
        bridge.onAskAi = { line -> send(line) }

        container.voice.onMouth = { talking ->
            _ui.update { it.copy(speaking = talking) }
            bridge.speaking(talking)
        }
        container.ears.onHeard = { heard -> onHeard(heard) }
        container.ears.onState = { state ->
            _ui.update {
                it.copy(
                    listenState = state,
                    listening = state == "listening" || state == "hearing"
                )
            }
        }

        viewModelScope.launch {
            container.settings.flow.collect { saved -> _ui.update { it.copy(settings = saved) } }
        }
        viewModelScope.launch {
            val saved = container.chat.load()
            val start = if (saved.isEmpty()) {
                listOf(Message("assistant", Core.greetings.random()))
            } else {
                saved
            }
            _ui.update { it.copy(messages = start, loaded = true) }
            if (saved.isEmpty()) container.chat.save(start)
        }
    }

    fun attachWeb(web: WebView) {
        bridge.attach(web)
    }

    fun detachWeb(web: WebView) {
        bridge.detach(web)
    }

    /** The handle the 3D page calls back through, so the stage can install it on the WebView. */
    fun webBridge(): WebBridge = bridge

    fun loadModel() {
        if (!_ui.value.pageReady) return
        bridge.load(_ui.value.settings.modelFile)
    }

    suspend fun adoptOwnModel(uri: Uri) {
        val copy = withContext(Dispatchers.IO) {
            runCatching {
                val target = File(container.appContext.filesDir, "own_model.glb")
                container.appContext.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                target
            }.getOrNull()
        }
        if (copy == null) {
            showError("Could not read that file.")
            return
        }
        bridge.loadOwn("file://" + copy.absolutePath)
    }

    private fun appendAssistant(text: String) {
        val updated = _ui.value.messages + Message("assistant", text)
        _ui.update { it.copy(messages = updated) }
        viewModelScope.launch { container.chat.save(updated) }
    }

    private fun onHeard(heard: String) {
        val cfg = _ui.value.settings
        if (cfg.wakeEnabled) {
            val stripped = Core.stripWake(heard, cfg.wakeWord)
            if (stripped.isNullOrBlank()) return
            send(stripped)
        } else {
            send(heard)
        }
    }

    fun send(raw: String) {
        val text = raw.trim()
        val before = _ui.value
        if (text.isEmpty() || !before.loaded || before.busy) return
        val history = before.messages + Message("user", text)
        val cfg = before.settings
        _ui.update { it.copy(messages = history, busy = true, error = null) }
        viewModelScope.launch {
            runCatching { answer(text, history, cfg) }
                .onSuccess { (spoken, shown) ->
                    val updated = _ui.value.messages + Message("assistant", shown)
                    _ui.update { it.copy(messages = updated, busy = false) }
                    container.chat.save(updated)
                    if (cfg.voiceEnabled) container.voice.speak(spoken)
                }
                .onFailure { e ->
                    _ui.update { it.copy(busy = false, error = e.message ?: "Something went wrong.") }
                }
        }
    }

    private suspend fun answer(
        text: String,
        history: List<Message>,
        cfg: AppSettings
    ): Pair<String, String> {
        val command = Core.match(text)
        if (command is Command.Control) {
            val line = runControl(command)
            return line to line
        }
        if (command != null) {
            val line = Core.spokenFor(command, cfg.myName)
            act(command)
            return line to withBodyNote(line)
        }
        if (cfg.apiKey.isBlank()) {
            val line = Core.noKeyReply()
            return line to withBodyNote(line)
        }
        val reply = container.llm.reply(history, cfg).getOrThrow()
        val action = reply.action
        if (action != null) runAction(action)
        return reply.text to withBodyNote(reply.text)
    }

    private fun withBodyNote(line: String): String =
        if (_ui.value.bodyReady) line else "$line\n\n$NO_BODY_NOTE"

    private fun act(command: Command) {
        when (command) {
            is Command.Undress -> if (command.seduce) bridge.seduce() else bridge.undress()
            Command.Dress -> bridge.dress()
            is Command.Motion -> bridge.motion(command.name)
            is Command.NewLook -> bridge.look(lookJson(command.look))
            is Command.NewFigure -> bridge.figure(figureJson(command.figure))
            is Command.Model -> bridge.load(command.file)
            is Command.Control -> Unit
        }
    }

    private fun runAction(action: Action) {
        when (action) {
            is Action.Undress -> if (action.seduce) bridge.seduce() else bridge.undress()
            Action.Dress -> bridge.dress()
            is Action.Motion -> bridge.motion(action.name)
            is Action.LookChanged -> bridge.look(lookJson(action.look))
            is Action.FigureChanged -> bridge.figure(figureJson(action.figure))
            is Action.OutfitChanged -> Unit
            is Action.Speak -> Unit
        }
    }

    private fun lookJson(look: Look): String = Json.encodeToString(
        Look.serializer(), look
    )

    private fun figureJson(figure: Figure): String = Json.encodeToString(
        Figure.serializer(), figure
    )

    fun doMotion(name: String) = bridge.motion(name)

    fun doUndress(seduce: Boolean) {
        if (seduce) bridge.seduce() else bridge.undress()
    }

    fun doDress() = bridge.dress()

    fun doLook(dark: Boolean) {
        val look = if (dark) {
            Look(skin = "#e8b79c", hair = "#221a16", top = "#4a3a63", bottom = "#241f33", eye = "#3a2a22")
        } else {
            Look()
        }
        bridge.look(lookJson(look))
        viewModelScope.launch { container.settings.setDark(if (dark) 1 else 0) }
    }

    fun doFigure(height: Float, weight: Float, bust: Float) {
        bridge.figure(figureJson(Figure(height = height, weight = weight, bust = bust)))
    }

    private fun runControl(command: Command.Control): String {
        val phone = container.phone
        val arg = command.arg.orEmpty()
        when (command.what) {
            "back" -> phone.back()
            "home" -> phone.home()
            "recents" -> phone.recents()
            "lock" -> phone.lock()
            "screenshot" -> phone.screenshot()
            "torch_on" -> phone.torch(true)
            "torch_off" -> phone.torch(false)
            "volume_up" -> phone.volume(true)
            "volume_down" -> phone.volume(false)
            "play" -> phone.media("play")
            "pause" -> phone.media("pause")
            "next" -> phone.media("next")
            "call" -> phone.call(arg)
            "sms" -> phone.sms(arg, "")
            "open" -> phone.openApp(arg)
            "youtube" -> phone.youtube(arg)
            "maps" -> phone.maps(arg)
            "search" -> phone.search(arg)
            "alarm" -> phone.alarm(arg)
            "timer" -> phone.timer(arg)
            "settings" -> phone.settings()
            "wifi_on" -> phone.wifi(true)
            "wifi_off" -> phone.wifi(false)
            "bt_on" -> phone.bluetooth(true)
            "bt_off" -> phone.bluetooth(false)
            "data_on" -> phone.data(true)
            "data_off" -> phone.data(false)
            "hotspot_on" -> phone.hotspot(true)
            "hotspot_off" -> phone.hotspot(false)
            "dnd_on" -> phone.dnd(true)
            "dnd_off" -> phone.dnd(false)
            "rotate" -> phone.rotation()
            "location" -> phone.locationSettings()
            "bright_up" -> phone.brightness(true)
            "bright_down" -> phone.brightness(false)
            "whatsapp" -> phone.whatsapp(arg)
        }
        return Core.spokenFor(command, _ui.value.settings.myName)
    }

    fun startListening() {
        if (!container.ears.available) {
            showError("Speech recognition isn't available on this phone.")
            return
        }
        container.ears.start()
    }

    fun stopListening() {
        container.ears.stop()
    }

    fun setVoiceEnabled(on: Boolean) {
        if (!on) {
            container.voice.stop()
            bridge.speaking(false)
        }
        viewModelScope.launch { container.settings.setVoiceEnabled(on) }
    }

    fun setWakeEnabled(on: Boolean) {
        viewModelScope.launch { container.settings.setWakeEnabled(on) }
        if (on && container.ears.available) container.ears.start() else if (!on) container.ears.stop()
    }

    fun saveSettings(
        apiKey: String,
        provider: String,
        baseUrl: String,
        model: String,
        myName: String,
        wakeWord: String,
        wakeEnabled: Boolean,
        voiceEnabled: Boolean,
        dark: Int,
        ttsFallback: Boolean
    ) {
        viewModelScope.launch {
            container.settings.setApiKey(apiKey)
            container.settings.setProvider(provider)
            container.settings.setBaseUrl(baseUrl)
            container.settings.setModel(model)
            container.settings.setMyName(myName)
            container.settings.setWakeWord(wakeWord)
            container.settings.setWakeEnabled(wakeEnabled)
            container.settings.setVoiceEnabled(voiceEnabled)
            container.settings.setDark(dark)
            container.settings.setTtsFallback(ttsFallback)
            if (wakeEnabled && container.ears.available) container.ears.start() else container.ears.stop()
        }
    }

    fun pickModel(file: String) {
        viewModelScope.launch { container.settings.setModelFile(file) }
        bridge.load(file)
    }

    fun showError(message: String) {
        _ui.update { it.copy(error = message) }
    }

    fun clearError() {
        _ui.update { it.copy(error = null) }
    }

    override fun onCleared() {
        container.ears.stop()
        container.ears.onHeard = null
        container.ears.onState = null
        container.voice.stop()
        container.voice.onMouth = null
        bridge.onPageReady = null
        bridge.onBodyReady = null
        bridge.onBodyFailed = null
        bridge.onSaid = null
        bridge.onToast = null
        bridge.onAskAi = null
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeeraScreen(vm: ChatViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startListening() else vm.showError("Meera needs the microphone to hear you.")
    }

    val fileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val take = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            take.onFailure { vm.showError("Loaded without permanent access.") }
            vm.viewModelScope.launch { vm.adoptOwnModel(uri) }
        }
    }

    fun onMicPressed() {
        if (ui.listening) {
            vm.stopListening()
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) vm.startListening() else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    LaunchedEffect(ui.pageReady, ui.settings.modelFile) {
        if (ui.pageReady) vm.loadModel()
    }

    LaunchedEffect(ui.messages.size) {
        if (ui.messages.isNotEmpty()) listState.animateScrollToItem(ui.messages.size - 1)
    }

    val status = when {
        ui.bodyError != null -> "Body: ${ui.bodyError}"
        ui.busy -> "Meera is thinking..."
        ui.listening -> "Listening..."
        ui.speaking -> "Meera is speaking..."
        else -> ""
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { vm.setVoiceEnabled(!ui.settings.voiceEnabled) }) {
                        Icon(
                            imageVector = if (ui.settings.voiceEnabled) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.AutoMirrored.Filled.VolumeOff
                            },
                            contentDescription = if (ui.settings.voiceEnabled) "Turn voice off" else "Turn voice on"
                        )
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (status.isNotBlank()) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }
                ui.error?.let { message ->
                    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Text(
                                text = message,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { vm.clearError() }) { Text("Dismiss") }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onMicPressed() }, enabled = ui.loaded && !ui.busy) {
                        Icon(
                            imageVector = if (ui.listening) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.meera_talk)
                        )
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text(stringResource(R.string.meera_say_something)) },
                        maxLines = 3,
                        enabled = ui.loaded && !ui.busy
                    )
                    IconButton(
                        onClick = {
                            val text = draft
                            draft = ""
                            vm.send(text)
                        },
                        enabled = ui.loaded && !ui.busy && draft.isNotBlank()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.15f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                StageWebView(vm)
                if (ui.bodyError != null) {
                    Text(
                        text = ui.bodyError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                    )
                }
            }
            MovesBar(
                onUndress = { vm.doUndress(false) },
                onSeduce = { vm.doUndress(true) },
                onDress = { vm.doDress() },
                onMotion = { vm.doMotion(it) },
                onDark = { vm.doLook(it) },
                onFigure = { h, w, b -> vm.doFigure(h, w, b) }
            )
            Box(modifier = Modifier.fillMaxWidth().weight(0.85f)) {
                when {
                    !ui.loaded -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) { CircularProgressIndicator() }
                    ui.messages.isEmpty() -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Say hello to Meera to start.",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ui.messages) { message -> MessageBubble(message) }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            current = ui.settings,
            onDismiss = { showSettings = false },
            onPickOwnModel = { fileLauncher.launch(arrayOf("*/*")) },
            onPickModel = { vm.pickModel(it) },
            onSave = { key, provider, baseUrl, model, name, wake, wakeOn, voiceOn, dark, tts ->
                vm.saveSettings(key, provider, baseUrl, model, name, wake, wakeOn, voiceOn, dark, tts)
                showSettings = false
            }
        )
    }
}

@Composable
private fun StageWebView(vm: ChatViewModel) {
    var web by remember { mutableStateOf<WebView?>(null) }
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = true
                settings.allowFileAccessFromFileURLs = true
                settings.allowUniversalAccessFromFileURLs = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.setSupportZoom(false)
                setBackgroundColor(0xFF0B0910.toInt())
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            vm.showError("Could not open the 3D page.")
                        }
                    }
                }
                addJavascriptInterface(vm.webBridge(), "MeeraAndroid")
                loadUrl("file:///android_asset/www/index.html")
                web = this
                vm.attachWeb(this)
            }
        },
        update = { view ->
            if (web !== view) {
                web = view
                vm.attachWeb(view)
            }
        },
        onRelease = { view ->
            vm.detachWeb(view)
            view.removeJavascriptInterface("MeeraAndroid")
            view.destroy()
        }
    )
}

@Composable
private fun MovesBar(
    onUndress: () -> Unit,
    onSeduce: () -> Unit,
    onDress: () -> Unit,
    onMotion: (String) -> Unit,
    onDark: (Boolean) -> Unit,
    onFigure: (Float, Float, Float) -> Unit
) {
    var showFigure by rememberSaveable { mutableStateOf(false) }
    var height by rememberSaveable { mutableStateOf(0.5f) }
    var weight by rememberSaveable { mutableStateOf(0.5f) }
    var bust by rememberSaveable { mutableStateOf(0.5f) }

    Column {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item { AssistChip(onClick = onUndress, label = { Text("Undress") }) }
            item { AssistChip(onClick = onSeduce, label = { Text("Seduce me") }) }
            item { AssistChip(onClick = onDress, label = { Text("Dress") }) }
            item { AssistChip(onClick = { onMotion("wave") }, label = { Text("Wave") }) }
            item { AssistChip(onClick = { onMotion("dance") }, label = { Text("Dance") }) }
            item { AssistChip(onClick = { onMotion("spin") }, label = { Text("Spin") }) }
            item { AssistChip(onClick = { onMotion("kiss") }, label = { Text("Kiss") }) }
            item { AssistChip(onClick = { onMotion("bow") }, label = { Text("Bow") }) }
            item { AssistChip(onClick = { onMotion("think") }, label = { Text("Think") }) }
            item { AssistChip(onClick = { onDark(true) }, label = { Text("Dark look") }) }
            item { AssistChip(onClick = { onDark(false) }, label = { Text("Light look") }) }
            item {
                AssistChip(
                    onClick = { showFigure = !showFigure },
                    label = { Text(if (showFigure) "Hide figure" else "Figure") }
                )
            }
        }
        if (showFigure) {
            Column(modifier = Modifier.padding(horizontal = 14.dp)) {
                SliderRow("Height", height) { height = it; onFigure(height, weight, bust) }
                SliderRow("Weight", weight) { weight = it; onFigure(height, weight, bust) }
                SliderRow("Bust", bust) { bust = it; onFigure(height, weight, bust) }
            }
        }
    }
}

@Composable
private fun SliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(56.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun MessageBubble(message: Message) {
    val fromUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (fromUser) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun SettingsDialog(
    current: AppSettings,
    onDismiss: () -> Unit,
    onPickOwnModel: () -> Unit,
    onPickModel: (String) -> Unit,
    onSave: (String, String, String, String, String, String, Boolean, Boolean, Int, Boolean) -> Unit
) {
    var apiKey by rememberSaveable { mutableStateOf(current.apiKey) }
    var provider by rememberSaveable { mutableStateOf(current.provider) }
    var baseUrl by rememberSaveable { mutableStateOf(current.baseUrl) }
    var model by rememberSaveable { mutableStateOf(current.model) }
    var myName by rememberSaveable { mutableStateOf(current.myName) }
    var wakeWord by rememberSaveable { mutableStateOf(current.wakeWord) }
    var wakeOn by rememberSaveable { mutableStateOf(current.wakeEnabled) }
    var voiceOn by rememberSaveable { mutableStateOf(current.voiceEnabled) }
    var dark by rememberSaveable { mutableStateOf(current.dark) }
    var tts by rememberSaveable { mutableStateOf(current.ttsFallback) }

    val urlOk = baseUrl.trim().let { it.startsWith("https://") || it.startsWith("http://") }
    val modelOk = model.trim().isNotEmpty()
    val baseFor = when (provider) {
        "gemini" -> "https://generativelanguage.googleapis.com/v1beta/openai"
        "openai" -> "https://api.openai.com/v1"
        "claude" -> "https://api.anthropic.com/v1"
        "openrouter" -> "https://openrouter.ai/api/v1"
        "groq" -> "https://api.groq.com/openai/v1"
        else -> baseUrl
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = myName,
                    onValueChange = { myName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = wakeWord,
                    onValueChange = { wakeWord = it },
                    label = { Text("Wake word") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wake word listening", modifier = Modifier.weight(1f))
                    Switch(checked = wakeOn, onCheckedChange = { wakeOn = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Voice on", modifier = Modifier.weight(1f))
                    Switch(checked = voiceOn, onCheckedChange = { voiceOn = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Phone voice fallback", modifier = Modifier.weight(1f))
                    Switch(checked = tts, onCheckedChange = { tts = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Dark look", modifier = Modifier.weight(1f))
                    Switch(checked = dark == 1, onCheckedChange = { dark = if (it) 1 else 0 })
                }
                Text("Her figure", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(Core.presets) { preset ->
                        FilterChip(
                            selected = current.modelFile == preset,
                            onClick = { onPickModel(preset) },
                            label = { Text(preset.replace('_', ' ')) }
                        )
                    }
                }
                OutlinedButton(onClick = onPickOwnModel, modifier = Modifier.fillMaxWidth()) {
                    Text("Load your own model file")
                }
                Text("AI provider", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("gemini", "openai", "claude", "openrouter", "groq", "custom")) { name ->
                        FilterChip(
                            selected = provider == name,
                            onClick = {
                                provider = name
                                if (name != "custom") baseUrl = baseFor
                            },
                            label = { Text(name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("AI key (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("AI address") },
                    singleLine = true,
                    isError = !urlOk,
                    supportingText = { if (!urlOk) Text("Must start with http:// or https://") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("AI model") },
                    singleLine = true,
                    isError = !modelOk,
                    supportingText = { if (!modelOk) Text("Enter a model name") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = urlOk && modelOk,
                onClick = {
                    onSave(
                        apiKey.trim(), provider, baseUrl.trim(), model.trim(), myName.trim(),
                        wakeWord.trim(), wakeOn, voiceOn, dark, tts
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
