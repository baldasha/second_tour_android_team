package ru.nto.guestmanagement.mobile.ui.details

import ru.nto.guestmanagement.mobile.data.RequestDetails

data class DetailsState(
    val details : RequestDetails? = null,
    val isLoading : Boolean = false,
    val isLoaded : Boolean = false,
    val isError : Boolean = false,
    val isOffline : Boolean = false,
    val isCancelling : Boolean = false,
    val showCancelDialog : Boolean = false,
    val cancelError : CancelError? = null
)

enum class CancelError{
    CONFLICT,
    NETWORK,
    OTHER
}
