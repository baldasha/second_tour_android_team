package ru.nto.guestmanagement.mobile.ui.form

import androidx.annotation.StringRes

data class FormErrors(
    @StringRes val fullName : Int? = null,
    @StringRes val phone : Int? = null,
    @StringRes val organization : Int? = null,
    @StringRes val purpose : Int? = null,
    @StringRes val date : Int? = null,
    @StringRes val validFrom : Int? = null,
    @StringRes val validTo : Int? = null,
)

enum class FormCommonError {
    DUPLICATE,
    NETWORK,
    OTHER
}
