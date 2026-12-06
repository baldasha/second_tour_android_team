package ru.nto.guestmanagement.mobile.ui.login

enum class LoginError{
    UNKNOWN_CODE,
    NETWORK,
    OTHER
}

data class LoginUiState(
    val code : String = "",
    val isRestoringSession : Boolean = true,
    val isLoading : Boolean = false,
    val error : LoginError? = null,
    val authenticated : Boolean = false
)