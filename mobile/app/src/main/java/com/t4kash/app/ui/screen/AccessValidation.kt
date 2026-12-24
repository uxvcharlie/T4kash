package com.t4kash.app.ui.screen

import com.t4kash.app.ui.extractEmailDomain

/*
 * Reglas de los formularios de acceso. Son las mismas que aplica el servidor, para avisar
 * junto al campo antes de enviar. Cada función devuelve el error o `null` si está bien.
 */

internal const val MAX_NAME_LENGTH = 80
internal const val MAX_EMAIL_LENGTH = 150
internal const val MAX_USERNAME_LENGTH = 30
internal const val MAX_STUDENT_CARD_LENGTH = 50
internal const val CODE_LENGTH = 6

internal fun emailError(email: String): String? {
    val value = email.trim()
    return when {
        value.isEmpty() -> "Escribí tu correo."
        value.any(Char::isWhitespace) || extractEmailDomain(value) == null ->
            "Ese correo no es válido. Revisá que esté completo."

        value.length > MAX_EMAIL_LENGTH -> "El correo es demasiado largo."
        else -> null
    }
}

internal fun codeError(code: String): String? =
    if (code.length == CODE_LENGTH && code.all(Char::isDigit)) {
        null
    } else {
        "El código tiene $CODE_LENGTH números."
    }

internal fun newPasswordError(password: String): String? = when {
    password.isEmpty() -> "Elegí una contraseña."
    password.length < 8 -> "Tiene que tener al menos 8 caracteres."
    password.length > 72 -> "Puede tener hasta 72 caracteres."
    else -> null
}

internal fun confirmationError(password: String, confirmation: String): String? = when {
    confirmation.isEmpty() -> "Repetí la contraseña."
    confirmation != password -> "Las contraseñas no coinciden."
    else -> null
}

internal fun usernameError(username: String): String? = when {
    username.length < 3 -> "Tiene que tener al menos 3 caracteres."
    USERNAME_PATTERN.matches(username) -> null
    else -> "Usá solo letras, números, puntos y guiones bajos, y empezá con letra o número."
}

private val USERNAME_PATTERN = Regex("[A-Za-z0-9][A-Za-z0-9._]{2,29}")

internal data class LoginErrors(val email: String? = null, val password: String? = null) {
    val isValid: Boolean
        get() = this == LoginErrors()
}

internal fun loginErrors(email: String, password: String) = LoginErrors(
    email = emailError(email),
    password = if (password.isEmpty()) "Escribí tu contraseña." else null
)

internal data class RegisterErrors(
    val firstName: String? = null,
    val lastName: String? = null,
    val email: String? = null,
    val career: String? = null,
    val password: String? = null,
    val confirmation: String? = null
) {
    val isValid: Boolean
        get() = this == RegisterErrors()
}

/** [needsCareer]: el correo es de una universidad y todavía no eligió carrera. */
internal fun registerErrors(
    firstName: String,
    lastName: String,
    email: String,
    needsCareer: Boolean,
    password: String,
    confirmation: String
) = RegisterErrors(
    firstName = if (firstName.isBlank()) "Escribí tu nombre." else null,
    lastName = if (lastName.isBlank()) "Escribí tu apellido." else null,
    email = emailError(email),
    career = if (needsCareer) "Elegí tu carrera." else null,
    password = newPasswordError(password),
    confirmation = confirmationError(password, confirmation)
)

/** Segundos que faltan para poder pedir otro código. El servidor exige un minuto. */
internal fun resendSecondsLeft(sentAt: Long?, now: Long): Int {
    if (sentAt == null) return 0
    val remaining = RESEND_WAIT_MILLIS - (now - sentAt)
    return ((remaining + 999) / 1000).coerceIn(0, RESEND_WAIT_MILLIS / 1000).toInt()
}

private const val RESEND_WAIT_MILLIS = 60_000L
