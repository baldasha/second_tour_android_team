package ru.nto.guestmanagement.mobile.ui.details

sealed interface DetailsEffect {
    object SessionExpired : DetailsEffect
}