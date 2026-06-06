package ai.pianisticism.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import ai.pianisticism.domain.VoiceSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * プロトタイプ用の [VoiceSession]。
 * 先生の発話は Android `TextToSpeech`、生徒の音声は `SpeechRecognizer` で、
 * いずれもアプリ内で完結する（システムの認識ダイアログは使わない）。
 * 本番では [GeminiLiveVoiceSession] に差し替える。
 */
class MockVoiceSession(private val appContext: Context) : VoiceSession {

    private val _listening = MutableStateFlow(false)
    override val listening: StateFlow<Boolean> = _listening.asStateFlow()

    private val _partial = MutableStateFlow("")
    override val partial: StateFlow<String> = _partial.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    override val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private val _outputEnabled = MutableStateFlow(true)
    override val outputEnabled: StateFlow<Boolean> = _outputEnabled.asStateFlow()

    private val _recognized = MutableSharedFlow<String>(extraBufferCapacity = 16)
    override val recognized: Flow<String> = _recognized

    override val available: Boolean = SpeechRecognizer.isRecognitionAvailable(appContext)

    /** 権限が無いとき Composable 側が権限要求を行うためのフック。 */
    var permissionRequester: () -> Unit = {}

    private var ttsReady = false
    private var counter = 0
    private val tts = TextToSpeech(appContext) { status ->
        if (status == TextToSpeech.SUCCESS) ttsReady = true
    }.apply {
        language = Locale.JAPANESE
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { _speaking.value = true }
            override fun onDone(utteranceId: String?) { _speaking.value = false }
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onError(utteranceId: String?) { _speaking.value = false }
        })
    }

    private val recognizer: SpeechRecognizer? =
        if (available) SpeechRecognizer.createSpeechRecognizer(appContext) else null

    init {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { _listening.value = true; _partial.value = "" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { _listening.value = false }

            override fun onPartialResults(partialResults: Bundle?) {
                partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.let { _partial.value = it }
            }

            override fun onResults(results: Bundle?) {
                _listening.value = false
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                _partial.value = ""
                if (!text.isNullOrEmpty()) _recognized.tryEmit(text)
            }

            override fun onError(error: Int) {
                _listening.value = false
                _partial.value = ""
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    override fun speak(text: String) {
        if (!_outputEnabled.value || !ttsReady || text.isBlank()) return
        if (_listening.value) stopListening()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u${counter++}")
    }

    override fun stopSpeaking() {
        tts.stop()
        _speaking.value = false
    }

    override fun startListening() {
        val r = recognizer ?: return
        if (!hasPermission()) {
            permissionRequester()
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ja-JP")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        _partial.value = ""
        _listening.value = true
        r.startListening(intent)
    }

    override fun stopListening() {
        recognizer?.cancel()
        _listening.value = false
        _partial.value = ""
    }

    override fun setOutputEnabled(enabled: Boolean) {
        _outputEnabled.value = enabled
        if (!enabled) stopSpeaking()
    }

    override fun release() {
        stopListening()
        recognizer?.destroy()
        tts.stop()
        tts.shutdown()
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}

/**
 * [VoiceSession] を生成し、マイク権限要求とライフサイクル破棄を配線する。
 * 返すのはインターフェース型なので、呼び出し側は実装（モック/Gemini Live）を意識しない。
 */
@Composable
fun rememberVoiceSession(): VoiceSession {
    val context = LocalContext.current
    val session = remember { MockVoiceSession(context.applicationContext) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> if (granted) session.startListening() }
    session.permissionRequester = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }

    DisposableEffect(Unit) { onDispose { session.release() } }
    return session
}
