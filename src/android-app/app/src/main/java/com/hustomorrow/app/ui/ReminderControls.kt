package com.hustomorrow.app.ui

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hustomorrow.app.reminder.SignupReminders
import com.hustomorrow.app.ui.theme.Ink

fun reminderLeadLabel(days: Int) = when {
    days < 0 -> "不提醒"
    days == 0 -> "截止当天早上提醒"
    else -> "提前 $days 天提醒"
}

@Composable
fun ReminderLeadPicker(
    days: Int,
    onChange: (Int) -> Unit,
    onUseDefault: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(SignupReminders.canNotify(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = SignupReminders.canNotify(context)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = SignupReminders.canNotify(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun select(value: Int) {
        val next = value.coerceIn(-1, 30)
        if (next >= 0 && !granted && Build.VERSION.SDK_INT >= 33) {
            launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        onChange(next)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Chip("不提醒", days < 0) { select(-1) }
            Chip("当天", days == 0) { select(0) }
            Chip("提前 1 天", days == 1) { select(1) }
            Chip("提前 3 天", days == 3) { select(3) }
            Chip("提前 7 天", days == 7) { select(7) }
        }
        if (days >= 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { select((days - 1).coerceAtLeast(0)) }, enabled = days > 0) {
                    Icon(Icons.Rounded.Remove, "少一天", tint = Ink)
                }
                Text(reminderLeadLabel(days), color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                IconButton(onClick = { select((days + 1).coerceAtMost(30)) }, enabled = days < 30) {
                    Icon(Icons.Rounded.Add, "多一天", tint = Ink)
                }
            }
        }
        if (days >= 0 && !granted) Caption("还没允许通知。允许之后，截止前才会响。")
        if (onUseDefault != null) {
            TextButton(onClick = onUseDefault) { Text("改回默认提前量") }
        }
    }
}
