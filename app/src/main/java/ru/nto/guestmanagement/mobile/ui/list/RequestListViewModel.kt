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
    private val container : AppContainer
) : ViewModel(){
    private val api = RequestsApi(container.httpClient)
    private val refreshGate = RefreshGate()

    private val _state = MutableStateFlow(RequestListState())
    val state = _state.asStateFlow()

    private val effectsChannel = Channel<RequestListEffect>(Channel.BUFFERED)
    val effects = effectsChannel.receiveAsFlow()

    private var activeRefreshJob : Job? = null
    private var filterSelectionVersion = 0
    private var sessionExpiredHandled = false

    fun onEvent(event : RequestListEvent){
        when(event){
            is RequestListEvent.FilterSelected -> selectFilter(event.status)
            RequestListEvent.OnAdd -> emitEffect(RequestListEffect.AddRequest)
            RequestListEvent.OnLogout -> logout()
            RequestListEvent.OnRefresh -> startRefresh()
            is RequestListEvent.OnRequest -> emitEffect(OpenDetails(event.requestId))
            RequestListEvent.ScreenResumed -> {
                viewModelScope.launch {
                    loadRequests()
                }
            }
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

    private suspend fun loadRequests() {
        _state.update {
            it.copy(
                isLoading = true,
                hasError = false,
                isOffline = false,
            )
        }

        try {
            val code = container.session.current()
            if (code.isNullOrEmpty()) {
                expireSession()
                return
            }

            when (val result = api.list(code, _state.value.selectedStatus)) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            requests = result.value,
                            isLoading = false,
                            hasLoaded = true,
                            hasError = false,
                            isOffline = false,
                        )
                    }
                }

                ApiResult.Unauthorized -> expireSession()

                ApiResult.Network,
                is ApiResult.Failure,
                is ApiResult.Conflict,
                is ApiResult.FieldErrors,
                ApiResult.NotFound -> {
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
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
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

    private fun startRefresh(){
        val job = refreshGate.launch(viewModelScope){
            loadRequests()
        } ?: return

        activeRefreshJob = job
        job.invokeOnCompletion {
            if(activeRefreshJob === job){
                activeRefreshJob = null
            }
        }
    }

    private fun selectFilter(status : RequestStatus?){
        if (_state.value.selectedStatus == status){
            return
        }
        _state.update {
            it.copy(
                selectedStatus = status,
                hasError = false,
                isOffline = false
            )
        }

        val version = filterSelectionVersion++
        val previousJob = activeRefreshJob
        refreshGate.cancel()

        viewModelScope.launch {
            previousJob?.cancelAndJoin()
            if(version == filterSelectionVersion){
                startRefresh()
            }
        }
    }

    private fun logout(){
        sessionExpiredHandled = true
        val previousJob = activeRefreshJob
        refreshGate.cancel()

        viewModelScope.launch {
            try {
                previousJob?.cancelAndJoin()
                container.session.clear()
                emitEffect(RequestListEffect.Logout)
            }catch (cancelled : CancellationException){
                throw cancelled
            }catch (e : Exception){
                emitEffect(RequestListEffect.Logout)
            }
        }
    }
}