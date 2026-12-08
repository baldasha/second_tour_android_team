package ru.nto.guestmanagement.mobile.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate

class RequestDetailsViewModel(
    private val container: AppContainer,
    private val requestId: Long,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val refreshGate = RefreshGate()

    private val _state = MutableStateFlow(DetailsState())
    val state = _state.asStateFlow()

    private val effects = Channel<DetailsEffect>(Channel.BUFFERED)
    val effectFlow = effects.receiveAsFlow()

    private var sessionExpiredHandled = false

    fun onEvent(event: DetailsEvent) {
        when (event) {
            DetailsEvent.ScreenResumed -> startRefresh(clearErrors = false)
            DetailsEvent.Refresh -> startRefresh(clearErrors = false)
            DetailsEvent.Retry -> startRefresh(clearErrors = true)
            DetailsEvent.ShowCancelDialog -> _state.update { it.copy(showCancelDialog = true) }
            DetailsEvent.DismissCancelDialog -> _state.update { it.copy(showCancelDialog = false) }
            DetailsEvent.ConfirmCancel -> cancel()
        }
    }

    private fun startRefresh(clearErrors: Boolean) {
        val job = refreshGate.launch(viewModelScope) { load() } ?: return
        job.invokeOnCompletion {}
    }

    private suspend fun load() {
        _state.update {
            it.copy(
                isLoading = true,
                isError = false,
                isOffline = false,
            )
        }
        try {
            val code = container.session.current()
            if (code.isNullOrEmpty()) {
                expireSession()
                return
            }
            when (val result = api.get(code, requestId)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        details = result.value,
                        isLoading = false,
                        isLoaded = true,
                        isError = false,
                        isOffline = false,
                        showCancelDialog = it.showCancelDialog && result.value.status.name == "PENDING",
                    )
                }
                ApiResult.Unauthorized -> expireSession()
                ApiResult.NotFound -> _state.update {
                    it.copy(
                        isLoading = false,
                        isError = !it.isLoaded,
                        isOffline = it.isLoaded,
                    )
                }
                ApiResult.Network,
                is ApiResult.Failure,
                is ApiResult.Conflict,
                is ApiResult.FieldErrors -> _state.update {
                    it.copy(
                        isLoading = false,
                        isError = !it.isLoaded,
                        isOffline = it.isLoaded,
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _state.update {
                it.copy(
                    isLoading = false,
                    isError = !it.isLoaded,
                    isOffline = it.isLoaded,
                )
            }
        }
    }

    private fun cancel() {
        if (_state.value.isCancelling) return
        _state.update {
            it.copy(
                showCancelDialog = false,
                isCancelling = true,
                cancelError = null
            )
        }

        viewModelScope.launch {
            try {
                val code = container.session.current()
                if (code.isNullOrEmpty()) {
                    expireSession()
                    return@launch
                }
                when (val result = api.cancel(code, requestId)) {
                    is ApiResult.Success -> _state.update {
                        it.copy(
                            details = result.value,
                            isCancelling = false,
                            cancelError = null
                        )
                    }
                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        _state.update {
                            it.copy(
                                isCancelling = false
                            )
                        }
                        effects.trySend(DetailsEffect.SessionExpired)
                    }
                    is ApiResult.Conflict -> {
                        _state.update {
                            it.copy(
                                isCancelling = false,
                                cancelError = CancelError.CONFLICT
                            )
                        }
                        refreshGate.launch(viewModelScope) { load() }
                    }
                    ApiResult.Network -> _state.update {
                        it.copy(
                            isCancelling = false,
                            cancelError = CancelError.NETWORK
                        )
                    }
                    else -> _state.update {
                        it.copy(
                            isCancelling = false,
                            cancelError = CancelError.OTHER
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        isCancelling = false,
                        cancelError = CancelError.OTHER
                    )
                }
            }
        }
    }

    private suspend fun expireSession() {
        if (sessionExpiredHandled) return
        sessionExpiredHandled = true
        try {
            container.session.clear()
        } finally {
            effects.trySend(DetailsEffect.SessionExpired)
        }
    }
}