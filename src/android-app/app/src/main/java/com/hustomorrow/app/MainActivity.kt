package com.hustomorrow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import com.hustomorrow.app.ui.PrimaryActionButton
import com.hustomorrow.app.ui.WelcomeScreen
import com.hustomorrow.app.ui.theme.Cream
import com.hustomorrow.app.ui.theme.Muted
import com.hustomorrow.app.ui.theme.WarmBrown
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

    when (vm.boot) {
        BootState.Loading -> {
            Box(
                Modifier.fillMaxSize().background(Cream),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = WarmBrown, strokeWidth = 2.5.dp)
            }
        }

        BootState.Welcome -> WelcomeScreen(
            loading = vm.loading,
            onEnter = vm::startGuest,
        )

        BootState.Onboarding -> OnboardingScreen(vm)

        BootState.Main -> MainScaffold(vm)

        BootState.Error -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Cream)
                    .padding(30.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("暂时无法连接服务", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "请检查网络和后端地址后重试。",
                    modifier = Modifier.padding(top = 10.dp, bottom = 24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted,
                )
                PrimaryActionButton(
                    text = "重新连接",
                    onClick = vm::startGuest,
                    loading = vm.loading,
                )
            }
        }
    }
}
