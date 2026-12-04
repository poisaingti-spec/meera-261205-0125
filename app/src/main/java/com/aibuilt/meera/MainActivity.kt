package com.aibuilt.meera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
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
import com.aibuilt.meera.model.Message
import com.aibuilt.meera.services.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    val settings: AppSettings = AppSettings()
)

class ChatViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui.asStateFlow()

    init {
        container.voice.onMouth = { talking -> _ui.update { it.copy(speaking = talking) } }
        container.ears.onHeard = { heard -> send(heard) }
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

    fun send(raw: String) {
        val text = raw.trim()
        val before = _ui.value
        if (text.isEmpty() || !before.loaded || before.busy) return
        val history = before.messages + Message("user", text)
        val cfg = before.settings
        _ui.update { it.copy(messages = history, busy = true, error = null) }
        viewModelScope.launch {
            val result = answer(text, history, cfg)
            result
                .onSuccess { (spoken, shown) ->
                    val updated = _ui.value.messages + Message("assistant", shown)
                    _ui.update { it.copy(messages = updated, busy = false) }
                    viewModelScope.launch { container.chat.save(updated) }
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
    ): Result<Pair<String, String>> {
        val command = Core.match(text)
        return when {
            command is Command.Control -> {
                val line = runControl(command, cfg)
                Result.success(line to line)
            }
            command != null -> {
                val line = Core.spokenFor(command, cfg.myName)
                Result.success(line to "$line\n\n$NO_BODY_NOTE")
            }
            cfg.apiKey.isBlank() -> {
                val line = Core.noKeyReply()
                Result.success(line to line)
            }
            else -> container.llm.reply(history, cfg).map { reply ->
                val action = reply.action
                val note = if (action == null || action is Action.Speak) null else NO_BODY_NOTE
                reply.text to (if (note == null) reply.text else reply.text + "\n\n" + note)
            }
        }
    }

    private fun runControl(command: Command.Control, cfg: AppSettings): String {
        val phone = container.phone
        val arg = command.arg.orEmpty()
        when (command.what) {
            "back" -> phone.back()
            "home" -> phone.home()
            "recents" -> phone.recents()
            "torch_on" -> phone.torch(true)
            "torch_off" -> phone.torch(false)
            "volume_up" -> phone.volume(true)
            "volume_down" -> phone.volume(false)
            "call" -> phone.call(arg)
            "sms" -> phone.sms(arg, "")
            "open" -> phone.openApp(arg)
        }
        return Core.spokenFor(command, cfg.myName)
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
        if (!on) container.voice.stop()
        viewModelScope.launch { container.settings.setVoiceEnabled(on) }
    }

    fun saveSettings(apiKey: String, baseUrl: String, model: String, myName: String) {
        viewModelScope.launch {
            container.settings.setApiKey(apiKey)
            container.settings.setBaseUrl(baseUrl)
            container.settings.setModel(model)
            container.settings.setMyName(myName)
        }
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
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeeraScreen(vm: ChatViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.startListening() else vm.showError("Meera needs the microphone to hear you.")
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

    LaunchedEffect(ui.messages.size) {
        if (ui.messages.isNotEmpty()) listState.animateScrollToItem(ui.messages.size - 1)
    }

    val status = when {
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
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onMicPressed() }, enabled = ui.loaded && !ui.busy) {
                        Icon(
                            imageVector = if (ui.listening) Icons.Filled.MicOff else Icons.Filled.Mic,
                            contentDescription = if (ui.listening) "Stop listening" else "Talk to Meera"
                        )
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Say something...") },
                        maxLines = 4,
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
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                !ui.loaded -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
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
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ui.messages) { message -> MessageBubble(message) }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            current = ui.settings,
            onDismiss = { showSettings = false },
            onSave = { apiKey, baseUrl, model, myName ->
                vm.saveSettings(apiKey, baseUrl, model, myName)
                showSettings = false
            }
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
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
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
    onSave: (String, String, String, String) -> Unit
) {
    var apiKey by rememberSaveable { mutableStateOf(current.apiKey) }
    var baseUrl by rememberSaveable { mutableStateOf(current.baseUrl) }
    var model by rememberSaveable { mutableStateOf(current.model) }
    var myName by rememberSaveable { mutableStateOf(current.myName) }

    val urlOk = baseUrl.trim().let { it.startsWith("https://") || it.startsWith("http://") }
    val modelOk = model.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = myName,
                    onValueChange = { myName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    supportingText = {
                        if (!urlOk) Text("Must start with http:// or https://")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("AI model") },
                    singleLine = true,
                    isError = !modelOk,
                    supportingText = {
                        if (!modelOk) Text("Enter a model name")
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = urlOk && modelOk,
                onClick = {
                    onSave(apiKey.trim(), baseUrl.trim(), model.trim(), myName.trim())
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
