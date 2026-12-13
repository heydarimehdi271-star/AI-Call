package com.example.aicall

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

data class OfflineAiState(
    val status: String = "مدل هوش مصنوعی هنوز دریافت نشده است.",
    val progress: Int = 0,
    val downloading: Boolean = false,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null
)

/**
 * Downloads a pinned, public LiteRT-LM model only after the user taps Download,
 * verifies its SHA-256, then runs it locally on the CPU.
 */
class OfflineAiController(context: Context) {
    companion object {
        private const val MODEL_FILE = "Qwen3-0.6B.litertlm"
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"
        private const val MODEL_SHA256 =
            "c5f39b4191926786c3e6668b62af4d6eb15248dfc7a5348252a9b406f33f2108"
    }

    private val appContext = context.applicationContext
    private val model = File(appContext.filesDir, MODEL_FILE)
    private val executor = Executors.newSingleThreadExecutor()
    private val engineDispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    private val _state = MutableStateFlow(OfflineAiState())
    val state: StateFlow<OfflineAiState> = _state.asStateFlow()

    fun start() {
        scope.launch {
            val valid = withContext(Dispatchers.IO) { model.exists() && verifyFile(model) }
            if (valid) loadModel()
            else _state.value = OfflineAiState(
                status = "برای دریافت مدل آفلاین، دکمه دانلود را بزن."
            )
        }
    }

    fun downloadAndLoad() {
        if (_state.value.downloading || _state.value.ready) return
        scope.launch {
            _state.value = _state.value.copy(
                status = "در حال آماده‌سازی دانلود...",
                progress = 0,
                downloading = true,
                error = null
            )
            try {
                withContext(Dispatchers.IO) { downloadModel() }
                _state.value = _state.value.copy(
                    downloading = false,
                    progress = 100,
                    status = "دانلود کامل شد؛ در حال آماده‌سازی مدل روی گوشی..."
                )
                loadModel()
            } catch (e: Exception) {
                model.delete()
                _state.value = _state.value.copy(
                    downloading = false,
                    ready = false,
                    status = "دانلود یا بررسی فایل ناموفق بود.",
                    error = e.message ?: "خطای نامشخص"
                )
            }
        }
    }

    private fun downloadModel() {
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20000
            readTimeout = 60000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        val temporary = File(appContext.filesDir, "$MODEL_FILE.part")
        try {
            connection.connect()
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                error("سرور فایل را ارسال نکرد. کد: ${connection.responseCode}")
            }
            val expectedLength = connection.contentLengthLong
            if (expectedLength <= 0L) error("حجم فایل از سرور مشخص نشد.")
            val available = appContext.filesDir.usableSpace
            if (available < expectedLength + 80L * 1024L * 1024L) {
                error("فضای خالی کافی برای دانلود و آماده‌سازی مدل وجود ندارد.")
            }

            var received = 0L
            connection.inputStream.use { input ->
                temporary.outputStream().buffered().use { output ->
                    val buffer = ByteArray(1024 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        received += count
                        val percent = ((received * 100) / expectedLength).toInt().coerceIn(0, 99)
                        _state.value = _state.value.copy(progress = percent)
                    }
                }
            }
            if (received != expectedLength) {
                error("دانلود ناقص است: حجم دریافت‌شده با حجم اعلام‌شده برابر نیست.")
            }
            if (!verifyFile(temporary)) {
                error("بررسی امنیتی SHA-256 فایل موفق نبود.")
            }
            if (model.exists()) model.delete()
            if (!temporary.renameTo(model)) error("ذخیره فایل مدل در حافظه برنامه ناموفق بود.")
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun verifyFile(file: File): Boolean {
        if (!file.isFile || file.length() == 0L) return false
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(1024 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) } == MODEL_SHA256
    }

    private fun loadModel() {
        scope.launch {
            _state.value = _state.value.copy(status = "در حال بارگذاری مدل آفلاین...")
            try {
                withContext(engineDispatcher) {
                    val created = Engine(
                        EngineConfig(
                            modelPath = model.absolutePath,
                            backend = Backend.CPU(),
                            cacheDir = appContext.cacheDir.absolutePath
                        )
                    )
                    created.initialize()
                    engine = created
                    conversation = created.createConversation(
                        ConversationConfig(
                            systemInstruction = Contents.of(
                                "You are the friendly voice assistant in a simulated phone call. " +
                                    "Reply in natural Persian when the user writes Persian. " +
                                    "Be concise, warm, mostly playful, and respectful. " +
                                    "Never claim to be a real person."
                            )
                        )
                    )
                }
                _state.value = _state.value.copy(
                    ready = true,
                    status = "هوش مصنوعی آفلاین آماده است. می‌توانی پیام بفرستی.",
                    error = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    ready = false,
                    status = "مدل روی این گوشی بارگذاری نشد.",
                    error = e.message ?: "خطای نامشخص"
                )
            }
        }
    }

    fun sendMessage(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty() || !_state.value.ready || _state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true, reply = "", error = null)
            try {
                withContext(engineDispatcher) {
                    checkNotNull(conversation).sendMessageAsync(prompt).collect { chunk ->
                        val piece = chunk.toString()
                        withContext(Dispatchers.Main) {
                            _state.value = _state.value.copy(reply = _state.value.reply + piece)
                        }
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    error = e.message ?: "پاسخ‌گویی انجام نشد."
                )
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }

    fun close() {
        scope.launch {
            withContext(engineDispatcher) {
                conversation?.close()
                conversation = null
                engine?.close()
                engine = null
            }
            engineDispatcher.close()
            scope.cancel()
        }
    }
}
