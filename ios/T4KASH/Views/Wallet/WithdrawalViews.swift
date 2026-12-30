import SwiftUI

/// Lo que se puede hacer ahora con el saldo, con una sola acción principal.
struct WithdrawalCard: View {
    let viewModel: WithdrawalsViewModel
    let wallet: Wallet
    let onRequest: () -> Void
    let onReload: () async -> Void

    var body: some View {
        let step = viewModel.step(for: wallet)
        if step != .unavailable {
            VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
                content(for: step)

                Divider().overlay(Theme.Color.border)

                link(
                    title: "Cuenta para recibir",
                    detail: viewModel.account?.resumen ?? "Todavía no registraste una",
                    icon: "building.columns"
                ) {
                    PayoutAccountView(viewModel: viewModel)
                }
                link(
                    title: "Mis retiros",
                    detail: "Estado, fecha y referencia de cada uno",
                    icon: "list.bullet.rectangle"
                ) {
                    WithdrawalsView(viewModel: viewModel, onChanged: onReload)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .cardSurface()
        }
    }

    @ViewBuilder
    private func content(for step: WithdrawalStep) -> some View {
        switch step {
        case .unavailable:
            EmptyView()

        case .loading:
            SectionHeader("Retirar a tu banco")
            ProgressView().tint(Theme.Color.primary).frame(maxWidth: .infinity)

        case let .loadFailed(message):
            SectionHeader("Retirar a tu banco")
            InlineErrorBanner(message: message)
            AsyncButton("Reintentar") { await onReload() }
                .buttonStyle(SecondaryButtonStyle())

        case .uncertain:
            SectionHeader("Retirar a tu banco")
            supporting("Se cortó la conexión y no sabemos si tu solicitud de retiro llegó. "
                       + "No la mandes otra vez: consultá primero.")
            AsyncButton("Consultar mi solicitud") { await onReload() }
                .buttonStyle(PrimaryButtonStyle())

        case let .open(withdrawal):
            SectionHeader("Tu retiro en curso")
            WithdrawalSummary(withdrawal: withdrawal)
            if withdrawal.puedeCancelarse {
                supporting("Lo podés cancelar desde «Mis retiros».")
            }

        case .noBalance:
            SectionHeader("Retirar a tu banco")
            supporting("Todavía no tenés saldo para retirar. Vas a tenerlo cuando aprueben una "
                       + "entrega tuya con pago protegido.")

        case .verifyIdentity:
            SectionHeader("Retirar a tu banco")
            supporting("Antes de retirar tenés que verificar tu identidad. Así nadie más puede "
                       + "sacar tu dinero.")
            NavigationLink("Verificar mi identidad") { IdentityVerificationEntry() }
                .buttonStyle(PrimaryButtonStyle())

        case .addAccount:
            SectionHeader("Retirar a tu banco")
            supporting("Decinos a qué cuenta de banco te mandamos el dinero.")
            NavigationLink("Registrar mi cuenta") { PayoutAccountView(viewModel: viewModel) }
                .buttonStyle(PrimaryButtonStyle())

        case let .ready(soloCompleto):
            SectionHeader("Retirar a tu banco")
            let minimo = DisplayFormatter.money(wallet.minimoRetiro)
            supporting(
                soloCompleto
                    ? "Tu saldo no pasa del mínimo de \(minimo), pero lo podés retirar completo."
                    : "Desde \(minimo). Una persona de administración revisa el pedido y te hace "
                        + "la transferencia."
            )
            Button("Retirar", action: onRequest)
                .buttonStyle(PrimaryButtonStyle())
        }
    }

    private func supporting(_ text: String) -> some View {
        Text(text)
            .font(Theme.Font.subheadline)
            .foregroundStyle(Theme.Color.textMuted)
    }

    private func link<Destination: View>(
        title: String,
        detail: String,
        icon: String,
        @ViewBuilder destination: () -> Destination
    ) -> some View {
        NavigationLink(destination: destination) {
            HStack(spacing: Theme.Spacing.sm) {
                Image(systemName: icon)
                    .foregroundStyle(Theme.Color.primary)
                    .frame(width: 28)
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(Theme.Font.subheadline.weight(.semibold))
                        .foregroundStyle(Theme.Color.text)
                    Text(detail)
                        .font(Theme.Font.caption)
                        .foregroundStyle(Theme.Color.textMuted)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right")
                    .font(.caption.weight(.semibold))
                    .foregroundStyle(Theme.Color.textSoft)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// Estado, monto, destino y qué pasó con el dinero.
struct WithdrawalSummary: View {
    let withdrawal: Withdrawal

    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.xs) {
            HStack(spacing: Theme.Spacing.xs) {
                StatusPill(
                    text: withdrawal.estadoLegible,
                    tint: StatusTint.withdrawal(withdrawal.estado)
                )
                if withdrawal.esPrueba {
                    StatusPill(text: "De prueba", tint: Theme.Color.textMuted)
                }
                Spacer(minLength: 0)
            }

            DetailRow(
                label: "Monto",
                value: DisplayFormatter.money(withdrawal.monto, currencyCode: withdrawal.moneda),
                icon: "banknote",
                valueColor: Theme.Color.primaryDark
            )
            DetailRow(label: "Cuenta", value: withdrawal.cuenta, icon: "building.columns")
            if let fecha = withdrawal.fechaSolicitud {
                DetailRow(label: "Lo pediste", value: DisplayFormatter.dateTime(fecha), icon: "clock")
            }
            if let fecha = withdrawal.fechaPago {
                DetailRow(label: "Se pagó", value: DisplayFormatter.dateTime(fecha), icon: "checkmark")
            }
            if let referencia = withdrawal.referencia, !referencia.isEmpty {
                DetailRow(label: "Referencia del banco", value: referencia, icon: "number")
            }
            if let motivo = withdrawal.motivoRechazo, !motivo.isEmpty {
                DetailRow(label: "Motivo del rechazo", value: motivo, icon: "text.bubble")
            }
            if let explicacion = withdrawal.explicacion {
                Text(explicacion)
                    .font(Theme.Font.caption)
                    .foregroundStyle(Theme.Color.textMuted)
            }
        }
    }
}

/// Historial de retiros, con la opción de cancelar el que todavía nadie atendió.
struct WithdrawalsView: View {
    let viewModel: WithdrawalsViewModel
    let onChanged: () async -> Void

    @State private var cancelling: Withdrawal?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: Theme.Spacing.sm) {
                if let error = viewModel.cancelError {
                    InlineErrorBanner(message: error) { viewModel.cancelError = nil }
                }
                if let error = viewModel.loadError {
                    InlineErrorBanner(message: error)
                }
                if let info = viewModel.infoMessage {
                    InlineSuccessBanner(message: info)
                }

                if let withdrawals = viewModel.withdrawals {
                    if withdrawals.isEmpty {
                        EmptyStateView(
                            icon: "list.bullet.rectangle",
                            title: "Todavía no pediste retiros",
                            message: "Cuando pidas uno, acá ves en qué va y la referencia del banco."
                        )
                    }
                    ForEach(withdrawals) { withdrawal in
                        card(withdrawal)
                    }
                } else if viewModel.loadError == nil {
                    LoadingStateView(message: "Cargando tus retiros…")
                }

                if viewModel.hasMore {
                    AsyncButton("Ver más") { await viewModel.loadMore() }
                        .buttonStyle(SecondaryButtonStyle())
                }
            }
            .padding(Theme.Spacing.md)
        }
        .screenBackground()
        .navigationTitle("Mis retiros")
        .navigationBarTitleDisplayMode(.inline)
        .refreshable { await onChanged() }
        .alert(
            "¿Cancelar este retiro?",
            isPresented: Binding(
                get: { cancelling != nil },
                set: { if !$0 { cancelling = nil } }
            ),
            presenting: cancelling
        ) { withdrawal in
            Button("No, volver", role: .cancel) {}
            Button("Sí, cancelar", role: .destructive) {
                Task {
                    await viewModel.cancel(withdrawal)
                    await onChanged()
                }
            }
        } message: { withdrawal in
            Text("\(DisplayFormatter.money(withdrawal.monto)) vuelven a tu saldo y no se hace la "
                 + "transferencia. Después podés pedir otro retiro.")
        }
    }

    private func card(_ withdrawal: Withdrawal) -> some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
            WithdrawalSummary(withdrawal: withdrawal)
            if withdrawal.puedeCancelarse {
                Button(
                    viewModel.cancellingId == withdrawal.idRetiro ? "Cancelando…" : "Cancelar retiro"
                ) {
                    cancelling = withdrawal
                }
                .buttonStyle(DestructiveButtonStyle())
                .disabled(viewModel.cancellingId != nil)
            }
        }
        .cardSurface()
    }
}

/// Formulario para pedir un retiro. Confirma el monto y la cuenta antes de mandarlo.
struct RequestWithdrawalSheet: View {
    let viewModel: WithdrawalsViewModel
    let wallet: Wallet
    let onRequested: () async -> Void

    @Environment(\.dismiss) private var dismiss
    @State private var typed = ""
    @State private var showError = false
    @State private var confirmRequest = false

    private var disponible: Decimal { wallet.balanceDisponible }
    private var soloCompleto: Bool { disponible <= wallet.minimoRetiro }
    private var amountError: String? {
        WithdrawalAmount.error(for: typed, disponible: disponible, minimo: wallet.minimoRetiro)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: Theme.Spacing.md) {
                    if wallet.saldoDePrueba == true { TestBalanceNotice() }

                    DetailRow(
                        label: "Tenés disponible",
                        value: DisplayFormatter.money(disponible, currencyCode: wallet.moneda),
                        icon: "wallet.pass",
                        valueColor: Theme.Color.primaryDark
                    )

                    LabeledField(
                        label: "Monto a retirar",
                        hint: soloCompleto
                            ? "Tu saldo no pasa del mínimo: se retira completo."
                            : "Mínimo \(DisplayFormatter.money(wallet.minimoRetiro)).",
                        error: showError ? amountError : nil
                    ) {
                        HStack {
                            Text("C$").foregroundStyle(Theme.Color.textMuted)
                            TextField("0.00", text: $typed)
                                .keyboardType(.decimalPad)
                                .disabled(soloCompleto || viewModel.isRequesting)
                                .onChange(of: typed) { showError = false }
                            if !soloCompleto {
                                Button("Todo") { typed = "\(disponible)" }
                                    .font(Theme.Font.footnote.weight(.semibold))
                                    .foregroundStyle(Theme.Color.primary)
                                    .disabled(viewModel.isRequesting)
                                    .accessibilityLabel("Retirar todo tu saldo")
                            }
                        }
                    }

                    DetailRow(
                        label: "Lo mandamos a",
                        value: viewModel.account?.resumen ?? "Cuenta sin datos",
                        icon: "building.columns"
                    )

                    if let error = viewModel.requestError {
                        InlineErrorBanner(message: error)
                    }

                    if viewModel.needsIdentity {
                        NavigationLink("Verificar mi identidad") { IdentityVerificationEntry() }
                            .buttonStyle(PrimaryButtonStyle())
                    } else {
                        Button(viewModel.isRequesting ? "Mandando tu solicitud…" : "Pedir retiro") {
                            showError = amountError != nil
                            confirmRequest = amountError == nil
                        }
                        .buttonStyle(PrimaryButtonStyle(isLoading: viewModel.isRequesting))
                        .disabled(viewModel.isRequesting)
                    }
                }
                .padding(Theme.Spacing.md)
            }
            .screenBackground()
            .navigationTitle("Pedir un retiro")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancelar") { dismiss() }
                        .disabled(viewModel.isRequesting)
                }
            }
            .alert("¿Pedir este retiro?", isPresented: $confirmRequest) {
                Button("Cancelar", role: .cancel) {}
                Button("Sí, pedirlo") { Task { await submit() } }
            } message: {
                Text(confirmMessage)
            }
        }
        .interactiveDismissDisabled(viewModel.isRequesting)
        .onAppear {
            viewModel.clearRequestError()
            if soloCompleto { typed = "\(disponible)" }
        }
    }

    private var confirmMessage: String {
        let monto = DisplayFormatter.money(WithdrawalAmount.parse(typed))
        let cuenta = viewModel.account?.resumen ?? "tu cuenta"
        let aviso = wallet.saldoDePrueba == true
            ? "Es saldo de prueba: no va a llegar dinero real a tu banco."
            : "Revisá que sea tu cuenta: ahí te hacemos la transferencia."
        return "\(monto) a \(cuenta). \(aviso) El monto queda apartado de tu saldo hasta que se "
            + "pague o lo canceles."
    }

    private func submit() async {
        guard amountError == nil, let monto = WithdrawalAmount.parse(typed) else { return }
        let requested = await viewModel.request(monto: monto)
        // Con la solicitud en duda, la billetera es la que dice cómo seguir.
        if requested || viewModel.isUncertain { dismiss() }
        await onRequested()
    }
}

/// Cuenta de banco donde la persona recibe sus retiros.
struct PayoutAccountView: View {
    let viewModel: WithdrawalsViewModel

    @Environment(\.dismiss) private var dismiss
    @State private var form = PayoutAccountForm()
    @State private var showErrors = false
    @State private var confirmDelete = false

    var body: some View {
        Form {
            if let account = viewModel.account {
                Section("Cuenta actual") {
                    LabeledContent("Cuenta", value: account.resumen)
                    LabeledContent("Titular", value: account.titular)
                    Button("Quitar esta cuenta", role: .destructive) { confirmDelete = true }
                        .disabled(viewModel.isChangingAccount)
                }
            }

            if let error = viewModel.accountError {
                Section { InlineErrorBanner(message: error) }
            }

            Section {
                Picker("Banco", selection: $form.banco) {
                    Text("Elegí uno").tag(Domain.Banco?.none)
                    ForEach(Domain.Banco.allCases) { banco in
                        Text(banco.label).tag(Domain.Banco?.some(banco))
                    }
                }
                errorText(.banco)

                Picker("Tipo de cuenta", selection: $form.tipo) {
                    Text("Elegí uno").tag(Domain.TipoCuenta?.none)
                    ForEach(Domain.TipoCuenta.allCases) { tipo in
                        Text(tipo.label).tag(Domain.TipoCuenta?.some(tipo))
                    }
                }
                errorText(.tipo)

                TextField("Nombre del titular", text: $form.titular)
                    .textInputAutocapitalization(.words)
                    .autocorrectionDisabled()
                errorText(.titular)

                TextField("Número de cuenta", text: $form.numero)
                    .keyboardType(.numbersAndPunctuation)
                    .autocorrectionDisabled()
                    .privacySensitive()
                errorText(.numero)

                TextField("Repetí el número de cuenta", text: $form.numeroRepetido)
                    .keyboardType(.numbersAndPunctuation)
                    .autocorrectionDisabled()
                    .privacySensitive()
                errorText(.numeroRepetido)
            } header: {
                Text(viewModel.account == nil ? "Registrar una cuenta" : "Cambiar la cuenta")
            } footer: {
                Text("Revisá bien el número: ahí te hacemos la transferencia. Después solo vas a "
                     + "ver los últimos cuatro dígitos.")
            }

            Section {
                SecureField("Tu contraseña de T4KASH", text: $form.password)
                    .textContentType(.password)
                errorText(.password, serverError: viewModel.passwordError)
            } footer: {
                Text("La pedimos para que nadie más pueda cambiar adónde va tu dinero.")
            }

            Section {
                AsyncButton {
                    showErrors = true
                    guard let request = form.request else { return }
                    if await viewModel.saveAccount(request) { dismiss() }
                } label: {
                    Text("Guardar cuenta").frame(maxWidth: .infinity)
                }
                .disabled(viewModel.isChangingAccount)
            }
        }
        .navigationTitle("Cuenta para recibir")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear { viewModel.clearAccountErrors() }
        .alert("¿Quitar esta cuenta?", isPresented: $confirmDelete) {
            Button("Cancelar", role: .cancel) {}
            Button("Quitar", role: .destructive) {
                Task { _ = await viewModel.deleteAccount() }
            }
        } message: {
            Text("Vas a tener que registrar otra para pedir un retiro.")
        }
    }

    @ViewBuilder
    private func errorText(
        _ field: PayoutAccountForm.Field,
        serverError: String? = nil
    ) -> some View {
        if let message = serverError ?? (showErrors ? form.errores[field] : nil) {
            Text(message)
                .font(Theme.Font.caption)
                .foregroundStyle(Theme.Color.danger)
        }
    }
}

/// El saldo de Sandbox no es dinero real.
struct TestBalanceNotice: View {
    var body: some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.xxs) {
            Label("Es saldo de prueba", systemImage: "exclamationmark.triangle.fill")
                .font(Theme.Font.subheadline.weight(.semibold))
            Text("Podés probar un retiro completo, pero no llega dinero real a tu banco.")
                .font(Theme.Font.caption)
        }
        .foregroundStyle(Theme.Color.text)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(Theme.Spacing.sm)
        .background(
            RoundedRectangle(cornerRadius: Theme.Radius.sm, style: .continuous)
                .fill(Theme.Color.amberContainer)
        )
        .accessibilityElement(children: .combine)
    }
}
