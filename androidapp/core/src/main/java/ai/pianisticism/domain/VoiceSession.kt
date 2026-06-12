package ai.pianisticism.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * マルチモーダルAIとの音声対話の境界（差し替え点）。
 *
 * - プロトタイプ: [ai.pianisticism.ui.MockVoiceSession]
 *   = Android の TextToSpeech（先生の発話）＋ SpeechRecognizer（生徒の音声）
 * - 本番: [ai.pianisticism.ui.GeminiLiveVoiceSession]
 *   = Gemini Live API（WebSocket で音声入出力を speech-to-speech）に丸ごと差し替え
 *
 * 上位（LessonViewModel）は「話す/聴く」と認識結果だけを見ればよく、
 * ローカル合成か Gemini Live かを意識しない。
 */
interface VoiceSession {
    /** この端末/構成で音声入力が使えるか。 */
    val available: Boolean

    /** 生徒の音声を聴き取り中か。 */
    val listening: StateFlow<Boolean>

    /** 認識途中の文字列（ライブ字幕）。 */
    val partial: StateFlow<String>

    /** 先生が発話中か。 */
    val speaking: StateFlow<Boolean>

    /** 先生の音声出力が有効か（ミュート切り替え用）。 */
    val outputEnabled: StateFlow<Boolean>

    /** 確定した生徒の発話（1ターン分）。 */
    val recognized: Flow<String>

    /** 先生のテキストを音声で話す。出力無効時は無視。発話開始時は聴き取りを止める。 */
    fun speak(text: String)

    fun stopSpeaking()

    /** 生徒の音声入力を開始（権限が無ければ要求する）。単発。 */
    fun startListening()

    fun stopListening()

    /**
     * 連続音声入力のオン/オフ。オンの間はセッション中ずっと聴き続け、1発話ごとに自動で再開する。
     * 先生の発話中は自動で一時停止し、終わると再開する。レッスンのように常時マイクを開けたいとき用。
     */
    fun setContinuousListening(enabled: Boolean)

    fun setOutputEnabled(enabled: Boolean)

    /** リソース解放。 */
    fun release()
}
