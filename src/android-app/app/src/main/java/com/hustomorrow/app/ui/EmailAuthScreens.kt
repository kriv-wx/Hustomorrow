package com.hustomorrow.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.viewmodel.EmailAuthViewModel
import kotlinx.coroutines.delay

@Composable
fun EmailLoginScreen(
    vm: EmailAuthViewModel,
    back: () -> Unit,
    onCodeSent: () -> Unit,
) {
    val focus = LocalFocusManager.current
    Column(Modifier.fillMaxSize()) {
        DetailBar("邮箱登录", back)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header("使用邮箱进入", "我们会向邮箱发送一次性验证码。")
            OutlinedTextField(
                value = vm.email,
                onValueChange = vm::updateEmail,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("邮箱地址") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focus.clearFocus()
                        vm.sendCode(onCodeSent)
                    },
                ),
            )
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            ActionButton(
                if (vm.busy) "正在发送…" else "发送验证码",
                { vm.sendCode(onCodeSent) },
                Modifier.fillMaxWidth(),
                enabled = !vm.busy,
                arrow = true,
            )
            Caption("每位用户同一时间只能绑定一个邮箱。")
        }
    }
}

@Composable
fun EmailCodeScreen(
    vm: EmailAuthViewModel,
    back: () -> Unit,
    onVerified: () -> Unit,
) {
    val focus = LocalFocusManager.current
    var seconds by remember { mutableIntStateOf(60) }
    LaunchedEffect(vm.email) {
        seconds = 60
        while (seconds > 0) {
            delay(1_000)
            seconds--
        }
    }
    Column(Modifier.fillMaxSize()) {
        DetailBar("输入验证码", back)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header("检查你的邮箱", "验证码已发送至 ${vm.email}")
            OutlinedTextField(
                value = vm.code,
                onValueChange = vm::updateCode,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("验证码") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focus.clearFocus()
                        vm.verifyCode(onVerified)
                    },
                ),
            )
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp) }
            ActionButton(
                if (vm.busy) "正在验证…" else "验证并登录",
                { vm.verifyCode(onVerified) },
                Modifier.fillMaxWidth(),
                enabled = !vm.busy && vm.code.length >= 6,
                arrow = true,
            )
            TextButton(
                onClick = {
                    vm.sendCode { seconds = 60 }
                },
                enabled = !vm.busy && seconds == 0,
            ) {
                Text(
                    if (seconds > 0) "重新发送（${seconds}s）" else "重新发送验证码",
                    color = if (seconds > 0) Muted else com.hustomorrow.app.ui.theme.Brown,
                )
            }
            Spacer(Modifier.height(4.dp))
            Caption("没有收到时，请检查垃圾邮件并确认邮箱地址。")
        }
    }
}
