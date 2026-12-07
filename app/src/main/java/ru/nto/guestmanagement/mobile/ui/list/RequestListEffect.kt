package ru.nto.guestmanagement.mobile.ui.list

sealed interface RequestListEffect {
    data class OpenDetails(val requestId : Long) : RequestListEffect
    object AddRequest : RequestListEffect
    object Logout : RequestListEffect
    object SessionExpired : RequestListEffect
}