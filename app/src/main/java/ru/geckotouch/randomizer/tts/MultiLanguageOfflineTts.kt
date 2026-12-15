package ru.geckotouch.randomizer.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.github.csukuangfj.piper.phonemize.piperPhonemizeInitialize
import com.github.csukuangfj.piper.phonemize.piperPhonemizeText
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Five downloadable offline voices. Models are kept in app-private storage. */
class MultiLanguageOfflineTts(private val context: Context) {
    companion object {
        private const val RELEASE = "https://github.com/aleksvaren-commits/Geckotouch-Randomizer/releases/download/tts-models-v0.3.8"
        private data class Voice(
            val code: String, val archive: String, val model: String,
            val kokoro: Boolean = false, val speakerId: Int = 0, val russianKokoro: Boolean = false
        )
        private val voices = mapOf(
            "ru" to Voice("ru", "voice-ru-sveta.tar.bz2", "model_quantized.onnx", russianKokoro = true),
            "en" to Voice("en", "voice-en.tar.bz2", "en_US-kristin-medium.onnx"),
            "de" to Voice("de", "voice-de.tar.bz2", "de_DE-kerstin-medium.onnx"),
            "fr" to Voice("fr", "voice-fr.tar.bz2", "fr_FR-siwis-medium.onnx"),
            // Kokoro multilingual v1.1: speaker 3 (zf_001), Chinese female.
            "zh" to Voice("zh", "voice-zh.tar.bz2", "model.int8.onnx", kokoro = true, speakerId = 3)
        )
    }

    private val root = File(context.filesDir, "tts")
    private val mutex = Mutex()
    private val engines = mutableMapOf<String, OfflineTts>()
    // Each new request invalidates older synthesis and playback requests.
    private val speechRequest = AtomicLong(0L)
    private val activeTrack = AtomicReference<AudioTrack?>(null)

    /** Immediately invalidates pending speech and stops currently playing audio. */
    fun cancelSpeech(): Long {
        val requestId = speechRequest.incrementAndGet()
        activeTrack.getAndSet(null)?.let { track ->
            try { track.pause() } catch (_: Exception) {}
            try { track.flush() } catch (_: Exception) {}
            try { track.stop() } catch (_: Exception) {}
        }
        return requestId
    }

    /** Preloads the selected engine so the first result does not pay the model cold-start cost. */
    suspend fun prepare(code: String) = withContext(Dispatchers.IO) {
        val voice = voices[code] ?: error("Неподдерживаемый язык озвучивания")
        mutex.withLock {
            check(isDownloaded(code)) { "Голос ещё не загружен" }
            if (engines[code] == null) engines[code] = createEngine(voice)
        }
    }

    fun isDownloaded(code: String): Boolean {
        val voice = voices[code] ?: return false
        val dir = File(root, code)
        return if (voice.russianKokoro) {
            File(dir, "model_quantized.onnx").length() > 100_000_000L &&
                File(dir, "sveta.bin").length() >= 500_000L &&
                File(dir, "tokens.txt").length() > 100L
        } else if (voice.kokoro) {
            File(dir, "model.int8.onnx").length() > 10_000_000L &&
                File(dir, "voices.bin").length() > 1_000_000L &&
                File(dir, "tokens.txt").length() > 100L &&
                File(dir, "lexicon-zh.txt").length() > 100L &&
                File(dir, "lexicon-us-en.txt").length() > 100L &&
                File(dir, "date-zh.fst").length() > 100L &&
                File(dir, "number-zh.fst").length() > 100L &&
                File(dir, "phone-zh.fst").length() > 100L
        } else {
            File(dir, voice.model).length() > 1_000_000L && File(dir, "tokens.txt").length() > 100L
        }
    }

    suspend fun downloadModel(code: String, onProgress: (String, Int) -> Unit = { _, _ -> }) {
        val voice = voices[code] ?: error("Неподдерживаемый язык озвучивания")
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (isDownloaded(code)) {
                    onProgress("Голос уже загружен", 100)
                    return@withLock
                }
                val dir = File(root, code)
                dir.deleteRecursively()
                dir.mkdirs()
                val archive = File(dir, voice.archive)
                onProgress("Загрузка голосовой модели…", 0)
                download("$RELEASE/${voice.archive}", archive) { p -> onProgress("Загрузка голосовой модели…", p) }
                onProgress("Распаковка и проверка модели…", 96)
                extractArchive(archive, dir)
                archive.delete()
                check(isDownloaded(code)) { "Пакет голоса повреждён или содержит не все необходимые файлы. Повторите загрузку." }
                onProgress("Голос загружен · доступен офлайн", 100)
            }
        }
    }

    suspend fun speak(code: String, text: String, requestId: Long) {
        withContext(Dispatchers.IO) {
            val voice = voices[code] ?: error("Неподдерживаемый язык озвучивания")
            mutex.withLock {
                check(requestId == speechRequest.get()) { "Озвучивание отменено" }
                check(isDownloaded(code)) { "Голос не загружен. Откройте настройки и нажмите «Скачать голос»." }
                val tts = engines[code] ?: createEngine(voice).also { engines[code] = it }
                val audio = if (voice.kokoro) {
                    tts.generate(text, voice.speakerId, 0.96f)
                } else {
                    val espeakVoice = if (voice.russianKokoro) "ru" else tts.lang().ifEmpty { "en-us" }
                    val phonemes = piperPhonemizeText(text, espeakVoice)
                        ?: error("Не удалось подготовить текст для синтеза")
                    val codes = try {
                        (0 until phonemes.numSentences)
                            .map { i -> phonemes.getPhonemes(i) }
                            .filter { it.isNotEmpty() }
                            .toTypedArray()
                    } finally { phonemes.close() }
                    check(codes.isNotEmpty()) { "Фонетический разбор не вернул данных" }
                    tts.generateWithConfig("", com.k2fsa.sherpa.onnx.GenerationConfig(phonemeCodepoints = codes))
                }
                // A newer tap may have arrived while native synthesis was running.
                check(requestId == speechRequest.get()) { "Озвучивание отменено" }
                check(audio.samples.isNotEmpty() && audio.sampleRate > 0) { "Синтезатор не создал аудиоданные" }
                play(audio.samples, audio.sampleRate, requestId)
            }
        }
    }

    fun close() {
        engines.values.forEach { try { it.release() } catch (_: Exception) {} }
        engines.clear()
    }

    private fun createEngine(voice: Voice): OfflineTts {
        val dir = File(root, voice.code)
        if (voice.russianKokoro || !voice.kokoro) piperPhonemizeInitialize(context)
        val modelConfig = if (voice.russianKokoro) {
            OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = File(dir, "model_quantized.onnx").absolutePath,
                    voices = File(dir, "sveta.bin").absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath,
                    lexicon = "",
                    lengthScale = 1.0f
                ),
                numThreads = 4,
                debug = false,
                provider = "cpu"
            )
        } else if (voice.kokoro) {
            OfflineTtsModelConfig(
                kokoro = OfflineTtsKokoroModelConfig(
                    model = File(dir, "model.int8.onnx").absolutePath,
                    voices = File(dir, "voices.bin").absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath,
                    lexicon = File(dir, "lexicon-us-en.txt").absolutePath + "," + File(dir, "lexicon-zh.txt").absolutePath,
                    lengthScale = 1.0f
                ),
                numThreads = 4,
                debug = false,
                provider = "cpu"
            )
        } else {
            OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = File(dir, voice.model).absolutePath,
                    tokens = File(dir, "tokens.txt").absolutePath,
                    noiseScale = 0.55f,
                    noiseScaleW = 0.75f,
                    lengthScale = 1.0f
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu"
            )
        }
        val ruleFsts = if (voice.kokoro) {
            listOf("date-zh.fst", "number-zh.fst", "phone-zh.fst")
                .joinToString(",") { File(dir, it).absolutePath }
        } else ""
        return OfflineTts(config = OfflineTtsConfig(model = modelConfig, ruleFsts = ruleFsts))
    }

    private fun extractArchive(archive: File, destination: File) {
        TarArchiveInputStream(BZip2CompressorInputStream(BufferedInputStream(FileInputStream(archive)))).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                if (!entry.isFile) continue
                val name = entry.name.substringAfterLast('/')
                if (name !in setOf("model.onnx", "model.int8.onnx", "model_quantized.onnx", "sveta.bin", "tokens.txt", "voices.bin", "tokens.txt", "lexicon-zh.txt", "lexicon-us-en.txt", "date-zh.fst", "number-zh.fst", "phone-zh.fst") &&
                    !name.endsWith("-medium.onnx")) continue
                val out = File(destination, name)
                FileOutputStream(out).use { output ->
                    var remaining = entry.size
                    val buffer = ByteArray(64 * 1024)
                    while (remaining > 0) {
                        val count = tar.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
                        check(count >= 0) { "Архив голосовой модели повреждён" }
                        output.write(buffer, 0, count)
                        remaining -= count
                    }
                }
            }
        }
    }

    private fun download(address: String, destination: File, onProgress: (Int) -> Unit) {
        val temp = File(destination.parentFile, destination.name + ".part")
        var connection: HttpURLConnection? = null
        try {
            // GitHub Releases responds with a redirect to a separate asset host.
            // Follow redirects explicitly: this is more reliable on Android devices
            // than relying on HttpURLConnection's automatic cross-host handling.
            var currentUrl = URL(address)
            var redirects = 0
            while (true) {
                connection = (currentUrl.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30000
                    readTimeout = 180000
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "Geckotouch-Randomizer/0.3.8")
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("Accept-Encoding", "identity")
                    setRequestProperty("Connection", "close")
                }
                connection!!.connect()
                val status = connection!!.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    val location = connection!!.getHeaderField("Location")
                    check(!location.isNullOrBlank()) { "GitHub вернул перенаправление без адреса (HTTP $status)" }
                    check(++redirects <= 8) { "Слишком много перенаправлений при загрузке модели" }
                    val nextUrl = URL(currentUrl, location)
                    check(nextUrl.protocol == "https") { "Небезопасный адрес загрузки модели" }
                    connection!!.disconnect()
                    connection = null
                    currentUrl = nextUrl
                    continue
                }
                check(status in 200..299) {
                    "Не удалось загрузить модель: HTTP $status (${currentUrl.host}). Проверьте доступ к GitHub Releases."
                }
                val total = connection!!.contentLengthLong
                connection!!.inputStream.use { input -> temp.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        copied += count
                        if (total > 0) onProgress(((copied * 100) / total).toInt().coerceIn(0, 100))
                    }
                } }
                break
            }
            check(temp.length() > 100_000L) { "Загруженный пакет слишком мал" }
            check(temp.renameTo(destination)) { "Не удалось сохранить модель" }
        } catch (e: Exception) {
            temp.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    private fun play(samples: FloatArray, sampleRate: Int, requestId: Long) {
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        check(minBuffer > 0) { "Android не поддерживает выбранный аудиоформат" }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
            .setBufferSizeInBytes(minBuffer.coerceAtLeast(samples.size * 4))
            .setTransferMode(AudioTrack.MODE_STATIC).build()
        try {
            activeTrack.set(track)
            if (requestId != speechRequest.get()) return
            val written = track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            check(written > 0) { "Android не принял аудиоданные" }
            if (requestId != speechRequest.get()) return
            track.play()
            while (requestId == speechRequest.get() && track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                Thread.sleep(20)
            }
        } finally {
            activeTrack.compareAndSet(track, null)
            track.release()
        }
    }
}
