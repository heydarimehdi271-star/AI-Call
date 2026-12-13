package com.example.aicall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val voice = intent.getStringExtra(IncomingCallReceiver.EXTRA_VOICE) ?: "زنانه"
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("تلفن مجازی", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(20.dp))
                        Text("تماس ورودی شبیه‌سازی‌شده", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text("صدای انتخاب‌شده: $voice")
                        Spacer(Modifier.height(28.dp))
                        Text(
                            "صفحه تماس آماده است. اتصال مکالمه صوتی هوش مصنوعی در مرحله بعد اضافه می‌شود.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(28.dp))
                        Button(onClick = { finish() }) { Text("پایان تماس") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { finish() }) { Text("بستن") }
                    }
                }
            }
        }
    }
}
