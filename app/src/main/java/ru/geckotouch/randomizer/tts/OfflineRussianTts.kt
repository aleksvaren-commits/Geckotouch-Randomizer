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
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** First-stage offline Russian Piper voice. Model is downloaded once, then retained locally. */
class OfflineRussianTts(private val context: Context) {
    companion object {
        private const val MODEL = "ru_RU-denis-medium.onnx"
        private const val MODEL_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/ru_RU-denis-medium.onnx"
        private const val CONFIG_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/ru_RU-denis-medium.onnx.json"
        private const val CARD_URL = "https://huggingface.co/rhasspy/piper-voices/resolve/main/ru/ru_RU/denis/medium/MODEL_CARD"
    }

    private val dir = File(context.filesDir, "tts/ru_RU-denis-medium")
    @Volatile private var engine: OfflineTts? = null

    suspend fun speak(text: String) = withContext(Dispatchers.IO) {
        val tts = getEngine()
        val phonemes = piperPhonemizeText(text, "ru")
            ?: error("Не удалось преобразовать русский текст в фонемы")
        val codes = try {
            Array(phonemes.numSentences) { i -> phonemes.getPhonemes(i) }
        } finally { phonemes.close() }
        val audio = tts.generateWithConfig(text, GenerationConfig(phonemeCodepoints = codes))
        play(audio.samples, audio.sampleRate)
    }

    @Synchronized private fun getEngine(): OfflineTts {
        engine?.let { return it }
        dir.mkdirs()
        val model = File(dir, MODEL)
        val configFile = File(dir, "$MODEL.json")
        val cardFile = File(dir, "MODEL_CARD")
        if (!model.exists() || !configFile.exists() || !cardFile.exists()) {
            download(MODEL_URL, model)
            download(CONFIG_URL, configFile)
            download(CARD_URL, cardFile)
            // Preserve the model card and attribution notice alongside the voice.
            File(dir, "MODEL_NOTICE.txt").writeText(
                "Voice: ru_RU-denis-medium. Piper voice model; consult its current upstream MODEL_CARD and Piper commercial-use documentation before redistribution.\n" +
                "Model source: https://huggingface.co/rhasspy/piper-voices/tree/main/ru/ru_RU/denis/medium\n" +
                "License information: https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/COMMERCIAL_USE.md\n"
            )
        }
        piperPhonemizeInitialize(context)
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(model = model.absolutePath)
            )
        )
        return OfflineTts(config = config).also { engine = it }
    }

    private fun download(address: String, destination: File) {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000; readTimeout = 60000; instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Geckotouch-Randomizer/0.3.0")
        }
        try {
            connection.connect()
            check(connection.responseCode in 200..299) { "Загрузка голосовой модели: HTTP ${connection.responseCode}" }
            val temp = File(destination.parentFile, destination.name + ".part")
            connection.inputStream.use { input -> temp.outputStream().use { output -> input.copyTo(output) } }
            check(temp.length() > 1024) { "Файл голосовой модели загружен некорректно" }
            if (!temp.renameTo(destination)) { temp.copyTo(destination, overwrite = true); temp.delete() }
        } finally { connection.disconnect() }
    }

    private fun play(samples: FloatArray, sampleRate: Int) {
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build())
            .setBufferSizeInBytes(minBuffer.coerceAtLeast(samples.size * 4))
            .setTransferMode(AudioTrack.MODE_STATIC).build()
        try {
            track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            track.play()
            while (track.playState == AudioTrack.PLAYSTATE_PLAYING) Thread.sleep(30)
        } finally { track.release() }
    }
}
