package ai.pianisticism.ui

import ai.pianisticism.domain.VoiceSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 本番実装の差し替え先（未実装のスタブ）。
 *
 * Gemini Live API を使うと、オンデバイスの STT/TTS は不要になり、次に置き換わる:
 *  - 入力: マイクの生PCM（16-bit / 16kHz / mono / little-endian）を `AudioRecord` で取得し WSS で送信
 *  - 出力: 返ってくる音声（16-bit / 24kHz / mono / little-endian PCM）を `AudioTrack` で再生
 *  - speech-to-speech をサーバ側で実行（STT/TTS 部品は不要）
 *  - 発話区間検出(VAD)・割り込み(barge-in)・ターン管理もサーバ側
 *  - 入出力の文字起こし(transcription)を受け取り、チャット字幕に使える
 *  - text 入力・function calling（決定的な評価結果をツールとして渡す）にも対応
 *
 * [speak] は「決定的な評価エンジンが出した事実テキスト」を Live セッションへ text 入力として送り、
 * 返却音声を再生する形で実装できる（res: https://ai.google.dev/gemini-api/docs/live-api）。
 */
class GeminiLiveVoiceSession(
    private val apiKey: String,
    private val model: String = "gemini-3.1-flash-live-preview",
) : VoiceSession {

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

    override val available: Boolean = false // WSS 接続を実装したら true

    override fun speak(text: String) = TODO("Gemini Live: send text turn, play 24kHz PCM via AudioTrack")
    override fun stopSpeaking() = TODO("Gemini Live: interrupt current turn")
    override fun startListening() = TODO("Gemini Live: stream 16kHz mic PCM (AudioRecord) over WSS")
    override fun stopListening() = TODO("Gemini Live: stop mic stream / send end-of-turn")
    override fun setContinuousListening(enabled: Boolean) =
        TODO("Gemini Live: keep the mic PCM stream open for the whole session; VAD/turn-taking is server-side")
    override fun setOutputEnabled(enabled: Boolean) { _outputEnabled.value = enabled }
    override fun release() = TODO("Gemini Live: close WSS session")
}
