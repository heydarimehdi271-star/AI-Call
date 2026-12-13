package com.example.aicall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AiCallHome()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiCallHome() {
    val timeState = rememberTimePickerState()
    var voice by remember { mutableStateOf("زنانه") }
    var status by remember { mutableStateOf("هنوز تماسی زمان‌بندی نشده است") }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("تلفن مجازی", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(8.dp))
        Text("نسخه آغازین برنامه AI Call")
        Spacer(Modifier.height(24.dp))
        Text("زمان تماس را انتخاب کن")
        TimePicker(state = timeState)
        Spacer(Modifier.height(12.dp))
        Text("صدای انتخابی: $voice")
        RowVoiceSelector(
            current = voice,
            onSelect = { voice = it }
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                status = "زمان انتخاب‌شده: %02d:%02d. زمان‌بندی تماس هنوز در مرحله پیاده‌سازی است."
                    .format(timeState.hour, timeState.minute)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("ثبت زمان تماس")
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { status = "رابط برنامه آماده است؛ اتصال مکالمه هوش مصنوعی هنوز پیاده‌سازی نشده است." },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("تماس آزمایشی")
        }
        Spacer(Modifier.height(16.dp))
        Text(status, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun RowVoiceSelector(current: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedButton(onClick = { onSelect("زنانه") }) { Text("زنانه") }
        OutlinedButton(onClick = { onSelect("مردانه") }) { Text("مردانه") }
    }
}
