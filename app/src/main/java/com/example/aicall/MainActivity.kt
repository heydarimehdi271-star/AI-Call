package com.example.aicall

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.core.content.ContextCompat
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureNotificationPermission()
        setContent {
            AiCallTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AiCallHome(
                        onSchedule = { hour, minute, voice ->
                            scheduleIncomingCall(hour, minute, voice)
                        },
                        onTestCall = {
                            startActivity(Intent(this, CallActivity::class.java))
                        }
                    )
                }
            }
        }
    }

    private fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun scheduleIncomingCall(hour: Int, minute: Int, voice: String): String {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = Calendar.getInstance()
        val callTime = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }

        val intent = Intent(this, IncomingCallReceiver::class.java).apply {
            putExtra(IncomingCallReceiver.EXTRA_VOICE, voice)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            callTime.timeInMillis,
            pendingIntent
        )

        val formatted = "%02d:%02d".format(hour, minute)
        return "تماس برای ساعت $formatted تنظیم شد. اگر این ساعت گذشته باشد، تماس فردا برقرار می‌شود."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AiCallHome(
    onSchedule: (Int, Int, String) -> String,
    onTestCall: () -> Unit
) {
    val timeState = rememberTimePickerState()
    var voice by remember { mutableStateOf("زنانه") }
    var status by remember { mutableStateOf("هنوز تماسی زمان‌بندی نشده است") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .animateContentSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("☎ تلفن مجازی", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(6.dp))
        Text("تماس ورودی زمان‌بندی‌شده", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(18.dp))
        Text("زمان تماس را انتخاب کن", style = MaterialTheme.typography.titleSmall)
        TimePicker(state = timeState)
        Spacer(Modifier.height(8.dp))
        Text("صدای انتخابی: $voice", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = { voice = "زنانه" },
                elevation = ButtonDefaults.outlinedButtonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
            ) { Text("زنانه") }
            OutlinedButton(
                onClick = { voice = "مردانه" },
                elevation = ButtonDefaults.outlinedButtonElevation(defaultElevation = 4.dp, pressedElevation = 1.dp)
            ) { Text("مردانه") }
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { status = onSchedule(timeState.hour, timeState.minute, voice) },
            modifier = Modifier.fillMaxWidth(),
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp, pressedElevation = 2.dp)
        ) {
            Text("ثبت زمان تماس")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onTestCall,
            modifier = Modifier.fillMaxWidth(),
            elevation = ButtonDefaults.outlinedButtonElevation(defaultElevation = 5.dp, pressedElevation = 1.dp)
        ) {
            Text("نمایش تماس آزمایشی")
        }
        Spacer(Modifier.height(14.dp))
        Text(status, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "این نسخه تماس شبیه‌سازی‌شده داخل برنامه را نمایش می‌دهد؛ مکالمه هوش مصنوعی هنوز متصل نشده است.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
