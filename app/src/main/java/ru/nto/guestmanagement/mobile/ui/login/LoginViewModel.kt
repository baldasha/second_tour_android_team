package ru.nto.guestmanagement.mobile.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer

private val CODE_PATTERN = Regex("[A-Za-z0-9]{4}")

class LoginViewModel(
    private val container : AppContainer,
    private val sessionExpired : Boolean
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)

    private val _state = MutableStateFlow(LoginUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                if (sessionExpired) {
                    container.session.clear()
                }

                val savedCode = if (sessionExpired) null else container.session.current()
                _state.update {
                    it.copy(
                        isRestoringSession = false,
                        authenticated = savedCode != null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isRestoringSession = false,
                        error = LoginError.OTHER
                    )
                }
            }
        }
    }

    fun onEvent(event : LoginEvent){
        when(event){
            is LoginEvent.OnCodeChanged -> onCodeChanged(event.code)
            LoginEvent.Submit -> submit()
        }
    }

    private fun onCodeChanged(code : String) {
        _state.update {
            it.copy(
                code = code,
                error = null
            )
        }
    }

    private fun submit() {
        val code = _state.value.code
        if (_state.value.isLoading || _state.value.isRestoringSession || !CODE_PATTERN.matches(code)) {
            return
        }
        viewModelScope.launch {
            val result = api.auth(code)
            _state.update {
                it.copy(
                    isLoading = true,
                    error = null
                )
            }
            try {
                when (result) {
                    is ApiResult.Success -> {
                        container.session.save(code)
                        _state.update {
                            it.copy(
                                isLoading = false,
                                authenticated = true
                            )
                        }
                    }

                    ApiResult.Unauthorized -> {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = LoginError.UNKNOWN_CODE
                            )
                        }
                    }

                    ApiResult.Network -> {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = LoginError.NETWORK
                            )
                        }
                    }

                    is ApiResult.Failure,
                    is ApiResult.Conflict,
                    is ApiResult.FieldErrors,
                    ApiResult.NotFound -> {
                        _state.update {
                            it.copy(
                                isLoading = false,
                                error = LoginError.OTHER
                            )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = LoginError.OTHER
                    )
                }
            }
        }
    }
}