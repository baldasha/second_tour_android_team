package ru.nto.guestmanagement.mobile.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.CreateRequestBody
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.TimeProvider
import ru.nto.guestmanagement.mobile.data.toApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

private val DATE_INPUT = DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val TIME_INPUT = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)
private val PHONE_PATTERN = Regex("^\\+7\\d{10}$")

class RequestFormViewModel(
    private val container: AppContainer,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val timeProvider: TimeProvider = container.timeProvider

    private val _state = MutableStateFlow(FormState())
    val state = _state.asStateFlow()

    private val effects = Channel<FormEffect>(Channel.BUFFERED)
    val effectFlow = effects.receiveAsFlow()

    fun onEvent(event: FormEvent) {
        when (event) {
            is FormEvent.OnFullNameChanged -> edit(clearServer = "fullName") { it.copy(fullName = event.fullName) }
            is FormEvent.OnPhoneChanged -> edit(clearServer = "phone") { it.copy(phone = event.phone) }
            is FormEvent.OnOrganizationChanged -> edit(clearServer = "organization") { it.copy(organization = event.organization) }
            is FormEvent.OnPurposeChanged -> edit(clearServer = "purpose") { it.copy(purpose = event.purpose) }
            is FormEvent.OnDateChanged -> edit(clearServer = "date", clearServer2 = "validFrom") { it.copy(date = event.date) }
            is FormEvent.OnTimeFromChanged -> edit(clearServer = "validFrom") { it.copy(timeFrom = event.timeFrom) }
            is FormEvent.OnTimeToChanged -> edit(clearServer = "validTo") { it.copy(timeTo = event.timeTo) }
            FormEvent.Submit -> submit()
        }
    }

    private fun edit(
        clearServer: String? = null,
        clearServer2: String? = null,
        transform: (FormState) -> FormState,
    ) {
        _state.update { prev ->
            val next = transform(prev)
            val updatedServer = prev.serverErrors.toMutableMap().apply {
                clearServer?.let(::remove)
                clearServer2?.let(::remove)
            }
            val errors = if (next.isError) validate(next, timeProvider) else prev.fieldErrors
            next.copy(
                fieldErrors = errors,
                serverErrors = updatedServer,
                commonError = null,
            )
        }
    }

    private fun submit() {
        val prev = _state.value
        if (prev.isLoading) return
        val errors = validate(prev, timeProvider)
        if (!errors.isEmpty()) {
            _state.update { it.copy(isError = true, fieldErrors = errors, commonError = null) }
            return
        }
        val body = buildBody(prev) ?: return

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, commonError = null) }
            try {
                when (val result = api.create(requireNotNull(container.session.current()), body)) {
                    is ApiResult.Success -> {
                        _state.update { it.copy(isLoading = false) }
                        effects.trySend(FormEffect.Created)
                    }
                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        _state.update { it.copy(isLoading = false) }
                        effects.trySend(FormEffect.SessionExpired)
                    }
                    is ApiResult.FieldErrors -> _state.update {
                        it.copy(isLoading = false, serverErrors = result.errors)
                    }
                    is ApiResult.Conflict -> _state.update {
                        it.copy(
                            isLoading = false,
                            commonError = if (result.message == "Duplicate request") FormCommonError.DUPLICATE
                            else FormCommonError.OTHER,
                        )
                    }
                    ApiResult.Network -> _state.update {
                        it.copy(isLoading = false, commonError = FormCommonError.NETWORK)
                    }
                    else -> _state.update {
                        it.copy(isLoading = false, commonError = FormCommonError.OTHER)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, commonError = FormCommonError.OTHER) }
            }
        }
    }

    private fun buildBody(state: FormState): CreateRequestBody? {
        val date = parseDate(state.date) ?: return null
        val from = parseTime(state.timeFrom) ?: return null
        val to = parseTime(state.timeTo) ?: return null
        val validFrom = LocalDateTime.of(date, from).toApi()
        val validTo = LocalDateTime.of(date, to).toApi()
        val org = state.organization.trim().ifEmpty { null }
        return CreateRequestBody(
            fullName = state.fullName.trim(),
            phone = state.phone.trim(),
            organization = org,
            purpose = state.purpose.trim(),
            validFrom = validFrom,
            validTo = validTo,
        )
    }
}

sealed interface FormEffect {
    object Created : FormEffect
    object SessionExpired : FormEffect
}


internal fun FormErrors.isEmpty(): Boolean =
    fullName == null && phone == null && organization == null && purpose == null &&
            date == null && validFrom == null && validTo == null

internal fun validate(state: FormState, timeProvider: TimeProvider): FormErrors {
    val now = timeProvider.now()

    val fullName = state.fullName.trim()
    val fullNameErr = when {
        fullName.length !in 5..150 -> R.string.form_error_full_name
        else -> null
    }

    val phone = state.phone.trim()
    val phoneErr = if (!PHONE_PATTERN.matches(phone)) R.string.form_error_phone else null

    val org = state.organization.trim()
    val orgErr = if (org.length > 150) R.string.form_error_organization else null

    val purpose = state.purpose.trim()
    val purposeErr = if (purpose.length !in 5..200) R.string.form_error_purpose else null

    val date = parseDate(state.date)
    val dateErr = if (date == null) R.string.form_error_date else null

    val from = parseTime(state.timeFrom)
    val fromErr = when {
        from == null -> R.string.form_error_time_from_format
        date != null && LocalDateTime.of(date, from).isBefore(now) -> R.string.form_error_time_from_past
        else -> null
    }

    val to = parseTime(state.timeTo)
    val toErr = when {
        to == null -> R.string.form_error_time_to_format
        from != null && date != null && !LocalDateTime.of(date, to).isAfter(LocalDateTime.of(date, from)) ->
            R.string.form_error_time_to_order
        else -> null
    }

    return FormErrors(fullNameErr, phoneErr, orgErr, purposeErr, dateErr, fromErr, toErr)
}

private fun parseDate(s: String): LocalDate? = try {
    LocalDate.parse(s, DATE_INPUT)
} catch (_: DateTimeParseException) {
    null
}

private fun parseTime(s: String): LocalTime? = try {
    LocalTime.parse(s, TIME_INPUT)
} catch (_: DateTimeParseException) {
    null
}