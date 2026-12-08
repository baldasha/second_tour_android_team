package ru.nto.guestmanagement.mobile.ui.form

sealed interface FormEvent {
    data class OnFullNameChanged(val fullName : String) : FormEvent
    data class OnPhoneChanged(val phone : String) : FormEvent
    data class OnOrganizationChanged(val organization : String) : FormEvent
    data class OnPurposeChanged(val purpose : String) : FormEvent
    data class OnDateChanged(val date : String) : FormEvent
    data class OnTimeFromChanged(val timeFrom : String) : FormEvent
    data class OnTimeToChanged(val timeTo : String) : FormEvent
    object Submit : FormEvent
}