package com.example.aicall

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.util.Locale

class CallActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var speechReady = false
    private var onRecognized: ((String) -> Unit)? = null
    private var onStatus: ((String) -> Unit)? = null

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening()
        else onStatus?.invoke("برای استفاده از میکروفون باید اجازه بدهی.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : android.speech.RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { onStatus?.invoke("گوش می‌دهم...") }
                    override fun onBeginningOfSpeech() { onStatus?.invoke("در حال شنیدن صدای تو...") }
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { onStatus?.invoke("در حال تبدیل صدا به متن...") }
                    override fun onError(error: Int) { onStatus?.invoke("تشخیص صدا انجام نشد. دوباره امتحان کن.") }
                    override fun onResults(results: Bundle?) {
                        val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (text.isNotBlank()) onRecognized?.invoke(text)
                        onStatus?.invoke(if (text.isBlank()) "صدایی تشخیص داده نشد." else "صدایت به متن تبدیل شد.")
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VoiceCallScreen(
                        voice = intent.getStringExtra(IncomingCallReceiver.EXTRA_VOICE) ?: "زنانه",
                        onListen = { textCallback, statusCallback ->
                            onRecognized = textCallback
                            onStatus = statusCallback
                            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                                == PackageManager.PERMISSION_GRANTED) startListening()
                            else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onSpeak = { text -> speak(text) },
                        onEnd = { finish() }
                    )
                }
            }
        }
    }

    private fun startListening() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            onStatus?.invoke("تشخیص گفتار در این دستگاه در دسترس نیست.")
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try {
            recognizer.startListening(intent)
        } catch (_: Exception) {
            onStatus?.invoke("شروع شنیدن صدا ممکن نشد.")
        }
    }

    private fun speak(text: String) {
        if (speechReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ai_call_reply")
        else onStatus?.invoke("موتور تبدیل متن به گفتار هنوز آماده نیست.")
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("fa", "IR"))
            speechReady = result != TextToSpeech.LANG_MISSING_DATA &&
                result != TextToSpeech.LANG_NOT_SUPPORTED
            if (!speechReady) onStatus?.invoke("صدای فارسی در موتور گفتار این دستگاه موجود نیست.")
        }
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun VoiceCallScreen(
    voice: String,
    onListen: ((String) -> Unit, (String) -> Unit) -> Unit,
    onSpeak: (String) -> Unit,
    onEnd: () -> Unit
) {
    var recognizedText by remember { mutableStateOf("هنوز چیزی گفته نشده است.") }
    var status by remember { mutableStateOf("برای شروع، دکمه میکروفون را بزن.") }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("تلفن مجازی", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Text("تماس شبیه‌سازی‌شده", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text("انتخاب صدای رابط: $voice")
        Spacer(Modifier.height(24.dp))
        Text("متن تشخیص‌داده‌شده:", style = MaterialTheme.typography.titleMedium)
        Text(recognizedText, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Text(status, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                onListen(
                    { text -> recognizedText = text },
                    { message -> status = message }
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("🎙️ شروع صحبت") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                onSpeak("صدای فارسی دستگاه برای آزمایش پخش گفتار فعال شد. اتصال پاسخ‌گوی هوشمند در مرحله بعد انجام می‌شود.")
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("آزمایش پخش صدا") }
        Spacer(Modifier.height(20.dp))
        Text(
            "این مرحله فقط ورودی گفتار و پخش صدای دستگاه را فراهم می‌کند؛ پاسخ هوشمند آنلاین هنوز متصل نشده است.",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onEnd) { Text("پایان تماس") }
    }
}
