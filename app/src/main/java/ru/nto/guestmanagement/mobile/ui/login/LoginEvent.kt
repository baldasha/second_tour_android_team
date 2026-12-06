package ru.nto.guestmanagement.mobile.ui.login

sealed interface LoginEvent {
    data class OnCodeChanged(val code : String) : LoginEvent
    object Submit : LoginEvent
}