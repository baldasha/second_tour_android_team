package ru.nto.guestmanagement.mobile.ui.list

import ru.nto.guestmanagement.mobile.data.RequestStatus

sealed interface RequestListEvent {
    object OnRefresh : RequestListEvent
    data class FilterSelected(val status : RequestStatus?) : RequestListEvent
    data class OnRequest(val requestId : Long) : RequestListEvent
    object OnAdd : RequestListEvent
    object OnLogout : RequestListEvent
    object ScreenResumed : RequestListEvent
}