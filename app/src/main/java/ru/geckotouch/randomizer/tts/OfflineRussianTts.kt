package ru.geckotouch.randomizer.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.k2fsa.sherpa.onnx.GenerationConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Russian Piper voice. The model is downloaded once and then used fully offline. */
class OfflineRussianTts(private val context: Context) {
    companion object {
        private const val MODEL = "ru_RU-denis-medium.onnx"
        private const val MODEL_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/ru_RU-denis-medium.onnx"
        private const val CONFIG_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/ru_RU-denis-medium.onnx.json"
        private const val CARD_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/MODEL_CARD"
    }

    private val dir = File(context.filesDir, "tts/ru_RU-denis-medium")
    private val modelFile get() = File(dir, MODEL)
    private val configFile get() = File(dir, "$MODEL.json")
    private val mutex = Mutex()
    @Volatile private var engine: OfflineTts? = null

    fun isDownloaded(): Boolean = modelFile.exists() && modelFile.length() > 1_000_000L &&
        configFile.exists() && configFile.length() > 100L

    suspend fun downloadModel(onProgress: (String, Int) -> Unit = { _, _ -> }) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (isDownloaded()) {
                    onProgress("Голос уже загружен", 100)
                    return@withLock
                }
                dir.mkdirs()
                onProgress("Загрузка русской голосовой модели…", 0)
                download(MODEL_URL, modelFile) { percent ->
                    onProgress("Загрузка голосовой модели…", (percent * 0.94f).toInt())
                }
                onProgress("Загрузка конфигурации…", 96)
                download(CONFIG_URL, configFile) { percent ->
                    onProgress("Загрузка конфигурации…", 96 + (percent * 0.04f).toInt())
                }
                check(isDownloaded()) { "Файлы голоса загружены не полностью. Повторите загрузку." }
                // The card is retained for attribution/licensing, but it is not required for playback.
                runCatching { download(CARD_URL, File(dir, "MODEL_CARD")) }
                File(dir, "MODEL_NOTICE.txt").writeText(
                    "Voice: ru_RU-denis-medium.\n" +
                    "Model card reports CC0 training data; preserve this notice and the model card.\n" +
                    "Model source: https://huggingface.co/rhasspy/piper-voices/tree/main/ru/ru_RU/denis/medium\n" +
                    "Commercial-use guidance: https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/COMMERCIAL_USE.md\n"
                )
                engine = null
                onProgress("Голос успешно загружен", 100)
            }
        }
    }

    suspend fun speak(text: String) = withContext(Dispatchers.IO) {
        val tts = mutex.withLock {
            if (!isDownloaded()) {
                dir.mkdirs()
                download(MODEL_URL, modelFile)
                download(CONFIG_URL, configFile)
            }
            engine ?: run {
                piperPhonemizeInitialize(context)
                val config = OfflineTtsConfig(
                    model = OfflineTtsModelConfig(
                        vits = OfflineTtsVitsModelConfig(model = modelFile.absolutePath)
                    )
                )
                OfflineTts(config = config).also { engine = it }
            }
        }
        val phonemes = piperPhonemizeText(text, "ru")
            ?: error("Не удалось преобразовать русский текст в фонемы")
        val codes = try {
            Array(phonemes.numSentences) { i -> phonemes.getPhonemes(i) }
        } finally {
            phonemes.close()
        }
        val audio = tts.generateWithConfig(text, GenerationConfig(phonemeCodepoints = codes))
        check(audio.samples.isNotEmpty() && audio.sampleRate > 0) { "Синтезатор не создал аудиоданные" }
        play(audio.samples, audio.sampleRate)
    }

    private fun download(address: String, destination: File, onProgress: (Int) -> Unit = {}) {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 25000
            readTimeout = 120000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Geckotouch-Randomizer/0.3.2")
            setRequestProperty("Accept", "application/octet-stream")
        }
        val temp = File(destination.parentFile, destination.name + ".part")
        try {
            connection.connect()
            check(connection.responseCode in 200..299) {
                "Не удалось загрузить голос: HTTP ${connection.responseCode}"
            }
            val total = connection.contentLengthLong
            connection.inputStream.use { input ->
                temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        copied += count
                        if (total > 0) onProgress(((copied * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            val minimum = if (destination.name.endsWith(".onnx")) 1_000_000L else 100L
            check(temp.length() > minimum) { "Загруженный файл слишком маленький или повреждён" }
            if (destination.exists()) destination.delete()
            check(temp.renameTo(destination)) { "Не удалось сохранить файл голосовой модели" }
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    private fun play(samples: FloatArray, sampleRate: Int) {
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT
        )
        check(minBuffer > 0) { "Android не поддерживает выбранный аудиоформат" }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                    .build()
            )
            .setBufferSizeInBytes(minBuffer.coerceAtLeast(samples.size * 4))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            val written = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            check(written > 0) { "Android не принял аудиоданные для воспроизведения" }
            track.play()
            while (track.playState == AudioTrack.PLAYSTATE_PLAYING) Thread.sleep(30)
        } finally {
            track.release()
        }
    }
}
