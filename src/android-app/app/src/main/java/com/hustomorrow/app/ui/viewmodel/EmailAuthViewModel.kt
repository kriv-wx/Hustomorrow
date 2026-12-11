package com.hustomorrow.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hustomorrow.app.data.ApiFailure
import com.hustomorrow.app.data.AppRepository
import com.hustomorrow.app.data.SupabaseAuthClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class EmailAuthViewModel(private val repository: AppRepository) : ViewModel() {
    var email by mutableStateOf("")
        private set
    var code by mutableStateOf("")
        private set
    var busy by mutableStateOf(false)
        private set
    var codeSent by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun prepare(initialEmail: String? = null) {
        email = initialEmail.orEmpty()
        code = ""
        codeSent = false
        error = null
        busy = false
    }

    fun updateEmail(value: String) {
        email = value
        error = null
    }

    fun updateCode(value: String) {
        code = value.filter(Char::isDigit).take(8)
        error = null
    }

    fun sendCode(onSent: () -> Unit) = launchAction {
        val normalized = email.trim().lowercase()
        if (!EMAIL_PATTERN.matches(normalized)) {
            throw ApiFailure(422, "请输入有效邮箱地址")
        }
        SupabaseAuthClient.sendCode(normalized)
        email = normalized
        codeSent = true
        onSent()
    }

    fun verifyCode(onSuccess: () -> Unit) = launchAction {
        if (code.length !in 6..8) {
            throw ApiFailure(422, "请输入完整验证码")
        }
        val session = SupabaseAuthClient.verifyCode(email, code)
        repository.exchangeSupabase(session.access_token)
        onSuccess()
    }

    private fun launchAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.userMessage()
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
