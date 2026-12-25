package com.t4kash.app.ui.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.t4kash.app.ui.components.ConnectionErrorState
import com.t4kash.app.ui.components.EmptyState
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4LoadingState
import com.t4kash.app.ui.components.T4PasswordField
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.T4TopBar
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import com.t4kash.app.ui.theme.T4Background
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.viewmodel.WithdrawalsUiState
import com.t4kash.app.ui.viewmodel.WithdrawalsViewModel
import kotlinx.coroutines.launch

/** Cuenta de banco donde la persona recibe sus retiros. [holderName] es quien tiene la sesión. */
@Composable
fun PayoutAccountScreen(
    viewModel: WithdrawalsViewModel,
    holderName: String,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenWithdrawals: () -> Unit
) {
    val state = viewModel.uiState
    val account = state.account
    val withdrawals = state.withdrawals
    val open = openWithdrawal(withdrawals.orEmpty(), inWithdrawal = null)
    var isChanging by rememberSaveable { mutableStateOf(false) }
    var isRemoving by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.clearAccountErrors()
        viewModel.load()
    }
    if (isRemoving && account != null) {
        ActionDialog(
            title = "¿Quitar esta cuenta?",
            confirmLabel = "Quitar cuenta",
            onConfirm = {
                isRemoving = false
                viewModel.deleteAccount(onDeleted = onSaved)
            },
            onDismiss = { isRemoving = false }
        ) {
            DialogText("${account.summary}. Tu saldo no cambia.")
            DialogText("Para volver a retirar vas a tener que registrar una cuenta.")
        }
    }

    Scaffold(
        containerColor = T4Background,
        topBar = {
            T4TopBar(
                title = "Cuenta para recibir",
                onBack = { if (!state.isSavingAccount) onBack() }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(T4Spacing.md),
            verticalArrangement = Arrangement.spacedBy(T4Spacing.md)
        ) {
            when {
                state.isUnsupported -> EmptyState(
                    title = "Todavía no se puede retirar",
                    message = "Tu saldo queda guardado en tu cuenta de T4KASH."
                )

                withdrawals == null -> state.loadError?.let {
                    ConnectionErrorState(message = it, onRetry = viewModel::load)
                } ?: T4LoadingState(message = "Cargando tu cuenta…")

                account != null && (open != null || !isChanging) -> {
                    AccountDetails(account)
                    state.accountError?.let { InlineError(it) }
                    if (open != null) {
                        LockedAccountCard(onOpenWithdrawals)
                    } else {
                        T4PrimaryButton(
                            text = "Cambiar cuenta",
                            onClick = {
                                viewModel.clearAccountErrors()
                                isChanging = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !state.isSavingAccount
                        )
                        T4SecondaryButton(
                            text = "Quitar cuenta",
                            onClick = { isRemoving = true },
                            modifier = Modifier.fillMaxWidth(),
                            loading = state.isSavingAccount,
                            loadingText = "Quitando…"
                        )
                    }
                }

                else -> AccountForm(
                    state = state,
                    holderName = holderName,
                    replaces = account,
                    onEdit = viewModel::clearAccountErrors,
                    onSave = { viewModel.saveAccount(it, onSaved) }
                )
            }
        }
    }
}

@Composable
private fun AccountDetails(account: PayoutAccountDto) {
    SectionCard(title = "Acá recibís tus retiros") {
        T4InfoRow(label = "Banco", value = bankName(account.nombreBanco, account.banco))
        T4InfoRow(label = "Tipo", value = accountTypeLabel(account.tipoCuenta))
        account.titular?.let { T4InfoRow(label = "Titular", value = it, stacked = true) }
        T4InfoRow(label = "Termina en", value = account.ultimosCuatro ?: "Sin datos")
        account.fechaActualizacion?.let {
            T4InfoRow(label = "La guardaste", value = formatApiDateTime(it))
        }
        SupportingText("Por seguridad no mostramos el número completo.")
    }
}

@Composable
private fun LockedAccountCard(onOpenWithdrawals: () -> Unit) {
    SectionCard(title = "Ahora no la podés cambiar") {
        SupportingText(
            "Tenés un retiro sin terminar y el dinero va a esta cuenta. La vas a poder cambiar " +
                "o quitar cuando se pague o se cancele."
        )
        T4SecondaryButton(
            text = "Ver mi retiro",
            onClick = onOpenWithdrawals,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AccountForm(
    state: WithdrawalsUiState,
    holderName: String,
    replaces: PayoutAccountDto?,
    onEdit: () -> Unit,
    onSave: (SavePayoutAccountRequest) -> Unit
) {
    SensitiveScreen()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val places = remember { PayoutAccountField.entries.associateWith { BringIntoViewRequester() } }
    var bank by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var holder by rememberSaveable { mutableStateOf(replaces?.titular ?: holderName) }
    // Sin guardar a propósito: Android escribe en disco lo que sobrevive al giro.
    var number by remember { mutableStateOf("") }
    var repeatedNumber by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showErrors by rememberSaveable { mutableStateOf(false) }

    val form = PayoutAccountForm(bank, type, holder, number, repeatedNumber, password)
    val errors = if (showErrors) form.errors() else emptyMap()
    val enabled = !state.isSavingAccount
    fun place(field: PayoutAccountField) =
        Modifier.bringIntoViewRequester(places.getValue(field))

    fun submit() {
        focusManager.clearFocus()
        val request = form.toRequest()
        if (request != null) {
            onSave(request)
            return
        }
        showErrors = true
        form.errors().keys.firstOrNull()?.let { field ->
            scope.launch { places.getValue(field).bringIntoView() }
        }
    }

    replaces?.let { SupportingText("Reemplaza a ${it.summary}.") }
    SectionCard(title = "Tu cuenta") {
        SupportingText("Tiene que estar a tu nombre. Ahí te transferimos cada retiro.")
        ChoiceGroup(
            label = "Banco",
            options = PAYOUT_BANKS,
            selected = bank,
            error = errors[PayoutAccountField.BANK],
            enabled = enabled,
            modifier = place(PayoutAccountField.BANK),
            onSelect = {
                bank = it
                onEdit()
            }
        )
        ChoiceGroup(
            label = "Tipo de cuenta",
            options = PAYOUT_ACCOUNT_TYPES.map { it to accountTypeLabel(it) },
            selected = type,
            error = errors[PayoutAccountField.TYPE],
            enabled = enabled,
            modifier = place(PayoutAccountField.TYPE),
            onSelect = {
                type = it
                onEdit()
            }
        )
        T4TextField(
            value = holder,
            onValueChange = {
                holder = it.take(MAX_HOLDER_LENGTH)
                onEdit()
            },
            label = "Titular",
            modifier = place(PayoutAccountField.HOLDER),
            helper = "El nombre como aparece en el banco.",
            error = errors[PayoutAccountField.HOLDER],
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Words,
                imeAction = ImeAction.Next
            )
        )
        AccountNumberField(
            value = number,
            onValueChange = {
                number = it
                onEdit()
            },
            label = "Número de cuenta",
            error = errors[PayoutAccountField.NUMBER],
            enabled = enabled,
            modifier = place(PayoutAccountField.NUMBER)
        )
        AccountNumberField(
            value = repeatedNumber,
            onValueChange = {
                repeatedNumber = it
                onEdit()
            },
            label = "Repetí el número de cuenta",
            helper = "Si hay un error, el dinero puede llegarle a otra persona.",
            error = errors[PayoutAccountField.REPEATED_NUMBER],
            enabled = enabled,
            modifier = place(PayoutAccountField.REPEATED_NUMBER)
        )
    }
    T4PasswordField(
        value = password,
        onValueChange = {
            password = it
            onEdit()
        },
        modifier = place(PayoutAccountField.PASSWORD),
        label = "Tu contraseña de T4KASH",
        helper = "La pedimos para que nadie más pueda cambiar adónde va tu dinero.",
        error = errors[PayoutAccountField.PASSWORD] ?: state.passwordError,
        enabled = enabled
    )
    state.accountError?.let { InlineError(it) }
    if (errors.isNotEmpty()) ActionError("Revisá los campos marcados en rojo.")
    T4PrimaryButton(
        text = "Guardar cuenta",
        onClick = ::submit,
        modifier = Modifier.fillMaxWidth(),
        loading = state.isSavingAccount,
        loadingText = "Guardando…"
    )
}

@Composable
private fun AccountNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    helper: String? = null
) {
    T4TextField(
        value = value,
        onValueChange = { onValueChange(it.take(MAX_TYPED_NUMBER_LENGTH)) },
        label = label,
        modifier = modifier,
        helper = helper,
        error = error,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(
            // Así el teclado no aprende el número ni lo ofrece como sugerencia.
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Number,
            imeAction = ImeAction.Next
        )
    )
}

@Composable
private fun ChoiceGroup(
    label: String,
    options: List<Pair<String, String>>,
    selected: String?,
    error: String?,
    enabled: Boolean,
    modifier: Modifier,
    onSelect: (String) -> Unit
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(T4Spacing.xxs)) {
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = T4Text)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            options.forEach { (code, name) ->
                T4FilterChip(
                    label = name,
                    selected = selected == code,
                    onClick = { onSelect(code) },
                    enabled = enabled
                )
            }
        }
        error?.let { ActionError(it) }
    }
}

// Los 20 dígitos con sus separadores.
private const val MAX_TYPED_NUMBER_LENGTH = 40
