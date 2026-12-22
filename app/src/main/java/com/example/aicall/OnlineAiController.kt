package com.example.aicall

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OnlineAiState(
    val status: String = "سرویس آنلاین هنوز تنظیم نشده است.",
    val progress: Int = 0,
    val downloading: Boolean = false,
    val loading: Boolean = false,
    val ready: Boolean = false,
    val busy: Boolean = false,
    val reply: String = "",
    val error: String? = null
)

class OnlineAiController {
    companion object {
        // Replace this after deploying the Worker. Never put the OpenAI key here.
        private const val ENDPOINT = "https://YOUR-WORKER-NAME.workers.dev/chat"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val history = mutableListOf<Pair<String, String>>()
    private val _state = MutableStateFlow(OnlineAiState())
    val state: StateFlow<OnlineAiState> = _state.asStateFlow()

    fun start() {
        if (ENDPOINT.contains("YOUR-WORKER-NAME")) {
            _state.value = _state.value.copy(
                ready = false,
                status = "واسط امن ساخته شده؛ پس از انتشار و تنظیم نشانی سرویس فعال می‌شود."
            )
        } else {
            _state.value = _state.value.copy(
                ready = true,
                status = "اتصال آنلاین آماده است. می‌توانی صحبت کنی."
            )
        }
    }

    fun sendMessage(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty() || !_state.value.ready || _state.value.busy) return
        history.add("user" to prompt)
        scope.launch {
            _state.value = _state.value.copy(busy = true, reply = "", error = null, status = "در حال دریافت پاسخ آنلاین...")
            try {
                val answer = withContext(Dispatchers.IO) { requestReply() }
                history.add("assistant" to answer)
                _state.value = _state.value.copy(reply = answer, status = "پاسخ دریافت شد.")
            } catch (e: Exception) {
                if (history.lastOrNull()?.first == "user") history.removeAt(history.lastIndex)
                _state.value = _state.value.copy(
                    error = e.message ?: "ارتباط با سرویس برقرار نشد.",
                    status = "دریافت پاسخ ناموفق بود."
                )
            } finally {
                _state.value = _state.value.copy(busy = false)
            }
        }
    }

    private fun requestReply(): String {
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 45000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        try {
            val messages = JSONArray()
            history.takeLast(16).forEach { (role, content) ->
                messages.put(JSONObject().put("role", role).put("content", content))
            }
            val payload = JSONObject().put("messages", messages).toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IllegalStateException("خطای سرویس: $code")
            val reply = JSONObject(body).optString("reply").trim()
            if (reply.isBlank()) throw IllegalStateException("پاسخ خالی از سرویس دریافت شد.")
            return reply
        } finally {
            connection.disconnect()
        }
    }

    fun close() {
        scope.cancel()
    }
}
