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
import kotlinx.coroutines.delay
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
    val loading: Boolean = false,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null
)

/**
 * Downloads a pinned public model only after an explicit user tap,
 * verifies its SHA-256, then runs it locally on the CPU.
 * Engine and Conversation are owned by one single-thread executor.
 */
class OfflineAiController(context: Context) {
    companion object {
        private const val MODEL_FILE = "Qwen3-0.6B.litertlm"
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/e6687177e00897731e7716267eebd4eba0dde7c2/Qwen3-0.6B.litertlm"
        private const val MODEL_SHA256 =
            "c5f39b4191926786c3e6668b62af4d6eb15248dfc7a5348252a9b406f33f2108"
        private const val MODEL_SIZE_BYTES = 643825664L
    }

    private val appContext = context.applicationContext
    private val model = File(appContext.filesDir, MODEL_FILE)
    private val executor = Executors.newSingleThreadExecutor()
    private val engineDispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + engineDispatcher)
    private var engine: Engine? = null
    private var conversation: Conversation? = null
    @Volatile private var closing = false

    private val _state = MutableStateFlow(OfflineAiState())
    val state: StateFlow<OfflineAiState> = _state.asStateFlow()

    fun start() {
        if (closing || _state.value.loading || _state.value.ready) return
        scope.launch {
            _state.value = _state.value.copy(
                loading = true,
                status = "در حال بررسی فایل مدل روی گوشی...",
                error = null
            )
            val valid = withContext(Dispatchers.IO) {
                model.exists() && model.length() == MODEL_SIZE_BYTES && verifyFile(model)
            }
            if (valid) {
                loadModelOnOwnerThread()
            } else {
                _state.value = _state.value.copy(
                    loading = false,
                    status = "برای دریافت مدل آفلاین، دکمه دانلود را بزن."
                )
            }
        }
    }

    fun downloadAndLoad() {
        if (closing || _state.value.downloading || _state.value.loading || _state.value.ready) return
        scope.launch {
            _state.value = _state.value.copy(
                status = "در حال آماده‌سازی دانلود...",
                progress = 0,
                downloading = true,
                loading = false,
                error = null
            )
            try {
                withContext(Dispatchers.IO) { downloadModel() }
                _state.value = _state.value.copy(
                    downloading = false,
                    loading = true,
                    progress = 100,
                    status = "دانلود کامل شد؛ در حال آماده‌سازی مدل روی گوشی..."
                )
                loadModelOnOwnerThread()
            } catch (e: Exception) {
                model.delete()
                _state.value = _state.value.copy(
                    downloading = false,
                    loading = false,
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
            val available = appContext.filesDir.usableSpace
            if (available < MODEL_SIZE_BYTES + 160L * 1024L * 1024L) {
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
                        val percent = ((received * 100) / MODEL_SIZE_BYTES).toInt().coerceIn(0, 99)
                        _state.value = _state.value.copy(progress = percent)
                        if (received > MODEL_SIZE_BYTES) error("حجم فایل بیشتر از مقدار تأییدشده است.")
                    }
                }
            }
            if (received != MODEL_SIZE_BYTES) {
                error("حجم فایل با نسخه تأییدشده برابر نیست.")
            }
            if (!verifyFile(temporary)) {
                error("بررسی امنیتی SHA-256 فایل موفق نبود.")
            }
            if (model.exists() && !model.delete()) error("جایگزینی فایل مدل ممکن نشد.")
            if (!temporary.renameTo(model)) error("ذخیره فایل مدل در حافظه برنامه ناموفق بود.")
        } finally {
            connection.disconnect()
            if (temporary.exists()) temporary.delete()
        }
    }

    private fun verifyFile(file: File): Boolean {
        if (!file.isFile || file.length() != MODEL_SIZE_BYTES) return false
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

    private suspend fun loadModelOnOwnerThread() {
        _state.value = _state.value.copy(
            loading = true,
            status = "در حال بارگذاری مدل آفلاین..."
        )
        try {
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
            _state.value = _state.value.copy(
                loading = false,
                ready = true,
                status = "هوش مصنوعی آفلاین آماده است. می‌توانی پیام بفرستی.",
                error = null
            )
        } catch (e: Exception) {
            conversation?.close()
            conversation = null
            engine?.close()
            engine = null
            _state.value = _state.value.copy(
                loading = false,
                ready = false,
                status = "مدل روی این گوشی بارگذاری نشد.",
                error = e.message ?: "خطای نامشخص"
            )
        }
    }

    fun sendMessage(text: String) {
        val prompt = text.trim()
        if (closing || prompt.isEmpty() || !_state.value.ready || _state.value.busy) return
        scope.launch {
            _state.value = _state.value.copy(busy = true, reply = "", error = null)
            try {
                checkNotNull(conversation).sendMessageAsync(prompt).collect { chunk ->
                    _state.value = _state.value.copy(reply = _state.value.reply + chunk)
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
        if (closing) return
        closing = true
        scope.launch {
            if (_state.value.busy) {
                conversation?.cancelProcess()
                while (_state.value.busy) delay(100)
            }
            conversation?.close()
            conversation = null
            engine?.close()
            engine = null
            scope.cancel()
            engineDispatcher.close()
            executor.shutdown()
        }
    }
}
