package ai.pianisticism.audio

import ai.pianisticism.domain.AudioClip
import ai.pianisticism.domain.MusicPerformanceInputSource
import ai.pianisticism.domain.PerformanceCapture
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlin.concurrent.thread
import kotlin.random.Random

/**
 * 実マイク入力。startListening()〜stopListening() の間 AudioRecord で
 * 16kHz モノラル PCM をリングバッファに録りため、capture() が「直近 N 秒」を返す。
 *
 * - 権限が無い・マイクが取れない場合は audio = null の capture を返し、
 *   AudioFeatureExtractor 側がモック特徴量へフォールバックする（アプリは止まらない）。
 * - 解析コストを抑えるため capture は最大 [MAX_CAPTURE_SEC] 秒に丸める。
 */
class MicMusicPerformanceInputSource(
    private val sampleRateHz: Int = 16_000,
    bufferSec: Int = 90,
) : MusicPerformanceInputSource {

    private val ring = FloatArray(sampleRateHz * bufferSec)
    private var writePos = 0L // 累計書き込みサンプル数（ring へは mod で書く）
    private val lock = Object()

    @Volatile
    private var running = false
    private var record: AudioRecord? = null
    private var readerThread: Thread? = null

    override fun startListening() {
        synchronized(lock) {
            if (running) return
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRateHz, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT,
            )
            val rec = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRateHz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_FLOAT,
                    maxOf(minBuf * 2, sampleRateHz), // 最低 1 秒ぶん
                )
            } catch (e: Exception) {
                Log.w(TAG, "AudioRecord unavailable", e)
                null
            }
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) {
                rec?.release()
                return
            }
            record = rec
            running = true
            writePos = 0L
            rec.startRecording()
            readerThread = thread(name = "mic-capture", isDaemon = true) {
                val chunk = FloatArray(sampleRateHz / 10)
                while (running) {
                    val n = rec.read(chunk, 0, chunk.size, AudioRecord.READ_BLOCKING)
                    if (n <= 0) continue
                    synchronized(lock) {
                        for (i in 0 until n) {
                            ring[((writePos + i) % ring.size).toInt()] = chunk[i]
                        }
                        writePos += n
                    }
                }
            }
        }
    }

    override fun stopListening() {
        val toRelease: AudioRecord?
        synchronized(lock) {
            if (!running) return
            running = false
            toRelease = record
            record = null
        }
        readerThread?.join(500)
        readerThread = null
        try {
            toRelease?.stop()
        } catch (_: IllegalStateException) {
        }
        toRelease?.release()
    }

    override fun capture(durationSec: Int): PerformanceCapture {
        val wantSamples = durationSec.coerceAtMost(MAX_CAPTURE_SEC) * sampleRateHz
        val snapshot: FloatArray?
        synchronized(lock) {
            val available = minOf(writePos, ring.size.toLong()).toInt()
            snapshot = if (available < sampleRateHz) {
                null // 1 秒未満しか録れていない（権限なし・開始直後）
            } else {
                val take = minOf(wantSamples, available)
                FloatArray(take) { i ->
                    ring[((writePos - take + i).mod(ring.size.toLong())).toInt()]
                }
            }
        }
        return PerformanceCapture(
            durationSec = durationSec,
            noteCount = 0,
            seed = Random.Default.nextLong(),
            audio = snapshot?.let { AudioClip(it, sampleRateHz) },
        )
    }

    companion object {
        private const val TAG = "MicInput"

        /** 解析に使う上限秒数（それ以上の演奏は直近のみ評価）。 */
        const val MAX_CAPTURE_SEC = 60
    }
}
