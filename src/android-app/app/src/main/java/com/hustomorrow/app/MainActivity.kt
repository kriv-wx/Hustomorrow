package com.hustomorrow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hustomorrow.app.ui.AppViewModel
import com.hustomorrow.app.ui.BootState
import com.hustomorrow.app.ui.MainScaffold
import com.hustomorrow.app.ui.OnboardingScreen
import com.hustomorrow.app.ui.theme.HustomorrowTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HustomorrowTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    LaunchedEffect(Unit) {
        if (vm.boot == BootState.Loading) vm.bootstrap()
    }

    when (val state = vm.boot) {
        is BootState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }

        is BootState.Onboarding -> OnboardingScreen(vm)

        is BootState.Main -> MainScaffold(vm)

        is BootState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column {
                Text("无法连接后端服务", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { vm.bootstrap() },
                    modifier = Modifier.padding(top = 12.dp).align(Alignment.CenterHorizontally),
                ) { Text("重试") }
            }
        }
    }
}
