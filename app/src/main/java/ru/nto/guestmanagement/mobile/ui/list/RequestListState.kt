package ru.nto.guestmanagement.mobile.ui.list

import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestSummary

data class RequestListState(
    val requests : List<RequestSummary> = emptyList(),
    val selectedStatus : RequestStatus? = null,
    val isLoading : Boolean = false,
    val hasLoaded : Boolean = false,
    val hasError : Boolean = false,
    val isOffline : Boolean = false
)
