package ru.nto.guestmanagement.mobile.ui.details

sealed interface DetailsEvent {
    object ScreenResumed : DetailsEvent
    object Refresh : DetailsEvent
    object Retry : DetailsEvent
    object ShowCancelDialog : DetailsEvent
    object DismissCancelDialog : DetailsEvent
    object ConfirmCancel : DetailsEvent
}