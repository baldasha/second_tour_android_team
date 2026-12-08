package ru.nto.guestmanagement.mobile.ui.form

data class FormState(
    val fullName : String = "",
    val phone : String = "",
    val organization : String = "",
    val purpose : String = "",
    val date : String = "",
    val timeFrom : String = "",
    val timeTo : String = "",
    val isLoading : Boolean = false,
    val isError : Boolean = false,
    val fieldErrors : FormErrors = FormErrors(),
    val serverErrors : Map<String, String> =  emptyMap(),
    val commonError : FormCommonError? = null
)
