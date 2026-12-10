package ru.nto.guestmanagement.mobile.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.list.RequestListEffect.*
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import kotlin.coroutines.cancellation.CancellationException

class RequestListViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val refreshGate = RefreshGate()

    private val _state = MutableStateFlow(RequestListState())
    val state = _state.asStateFlow()

    private val effectsChannel = Channel<RequestListEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    private var loadVersion = 0
    private var sessionExpiredHandled = false

    fun onEvent(event: RequestListEvent) {
        when (event) {
            is RequestListEvent.FilterSelected -> selectFilter(event.status)
            RequestListEvent.OnAdd -> emitEffect(RequestListEffect.AddRequest)
            RequestListEvent.OnLogout -> logout()
            RequestListEvent.OnRefresh -> startRefresh()
            is RequestListEvent.OnRequest -> emitEffect(OpenDetails(event.requestId))
            RequestListEvent.ScreenResumed -> startRefresh()
        }
    }

    private fun emitEffect(effect: RequestListEffect) {
        effectsChannel.trySend(effect)
    }

    private suspend fun expireSession() {
        if (sessionExpiredHandled) return
        sessionExpiredHandled = true
        try {
            container.session.clear()
        } finally {
            emitEffect(RequestListEffect.SessionExpired)
        }
    }

    private suspend fun loadRequests(version: Int) {
        _state.update {
            it.copy(isLoading = true, hasError = false)
        }

        try {
            val code = container.session.current()
            if (code.isNullOrEmpty()) {
                if (version == loadVersion) expireSession()
                return
            }

            val selectedStatus = _state.value.selectedStatus
            val result = api.list(code, selectedStatus)

            if (version != loadVersion) return

            when (result) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        requests = result.value,
                        isLoading = false,
                        hasLoaded = true,
                        hasError = false,
                        isOffline = false,
                    )
                }

                ApiResult.Unauthorized -> expireSession()

                ApiResult.Network,
                is ApiResult.Failure,
                is ApiResult.Conflict,
                is ApiResult.FieldErrors,
                ApiResult.NotFound -> _state.update {
                    val alreadyLoaded = it.hasLoaded
                    it.copy(
                        isLoading = false,
                        hasError = !alreadyLoaded,
                        isOffline = alreadyLoaded,
                    )
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            if (version != loadVersion) return
            _state.update {
                val alreadyLoaded = it.hasLoaded
                it.copy(
                    isLoading = false,
                    hasError = !alreadyLoaded,
                    isOffline = alreadyLoaded,
                )
            }
        }
    }

    private fun startRefresh() {
        val newVersion = loadVersion + 1
        refreshGate.launch(viewModelScope) {
            loadVersion = newVersion
            loadRequests(newVersion)
        }
    }

    private fun selectFilter(status: RequestStatus?) {
        if (_state.value.selectedStatus == status) return

        _state.update {
            it.copy(
                selectedStatus = status,
                hasError = false,
            )
        }

        refreshGate.cancel()
        startRefresh()
    }

    private fun logout() {
        sessionExpiredHandled = true
        loadVersion++
        refreshGate.cancel()

        viewModelScope.launch {
            try {
                container.session.clear()
                emitEffect(RequestListEffect.Logout)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                emitEffect(RequestListEffect.Logout)
            }
        }
    }
}