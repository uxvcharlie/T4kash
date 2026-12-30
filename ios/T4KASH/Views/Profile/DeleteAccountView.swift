import SwiftUI

/// Eliminar la cuenta: qué se borra, qué se conserva y la confirmación con contraseña.
struct DeleteAccountView: View {
    @Environment(AppDependencies.self) private var dependencies
    @Environment(SessionStore.self) private var session

    @State private var viewModel: DeleteAccountViewModel?
    @State private var password = ""
    @State private var confirmDelete = false
    @State private var isDeleting = false

    var body: some View {
        Group {
            if let viewModel {
                content(viewModel: viewModel)
            } else {
                LoadingStateView()
            }
        }
        .screenBackground()
        .navigationTitle("Eliminar cuenta")
        .navigationBarTitleDisplayMode(.inline)
        .navigationBarBackButtonHidden(isDeleting)
        .onAppear {
            guard viewModel == nil else { return }
            viewModel = DeleteAccountViewModel(auth: dependencies.auth, session: session)
        }
    }

    private func content(viewModel: DeleteAccountViewModel) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Theme.Spacing.md) {
                if let reason = viewModel.pendingReason {
                    VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
                        Text("Todavía no podés eliminar tu cuenta")
                            .font(Theme.Font.headline)
                            .foregroundStyle(Theme.Color.text)
                        InlineErrorBanner(message: reason)
                        if viewModel.pendingInWallet {
                            NavigationLink("Ir a la billetera") { WalletView() }
                                .buttonStyle(SecondaryButtonStyle())
                        }
                    }
                    .cardSurface()
                }

                points(
                    title: "Qué se borra",
                    icon: "trash",
                    [
                        "Tu nombre, correo, usuario, cuenta bancaria y verificación de identidad.",
                        "Tus archivos personales, avisos, conexiones y lo que guardaste.",
                        "Tus publicaciones y postulaciones abiertas se cancelan.",
                    ]
                )
                points(
                    title: "Qué se conserva",
                    icon: "lock",
                    [
                        "Los pagos, los retiros y los trabajos terminados, sin tu nombre. Son parte de "
                            + "las cuentas de la otra persona y del registro del dinero que se movió.",
                        "Los mensajes y las calificaciones de esos trabajos, sin tu nombre.",
                    ]
                )

                LabeledField(
                    label: "Contraseña",
                    hint: "La pedimos para confirmar que sos vos.",
                    error: viewModel.passwordError
                ) {
                    SecureField("Tu contraseña", text: $password)
                        .textContentType(.password)
                        .disabled(isDeleting)
                }

                if let error = viewModel.actionError {
                    InlineErrorBanner(message: error)
                }

                Button("Eliminar mi cuenta") {
                    confirmDelete = viewModel.validate(password: password)
                }
                .buttonStyle(DestructiveButtonStyle())
                .disabled(isDeleting)

                if isDeleting {
                    ProgressView("Eliminando…")
                        .tint(Theme.Color.primary)
                        .frame(maxWidth: .infinity)
                }
            }
            .padding(Theme.Spacing.md)
        }
        .scrollDismissesKeyboard(.interactively)
        .alert("¿Eliminar tu cuenta para siempre?", isPresented: $confirmDelete) {
            Button("Cancelar", role: .cancel) {}
            Button("Eliminar cuenta", role: .destructive) {
                isDeleting = true
                Task {
                    await viewModel.delete(password: password)
                    isDeleting = false
                }
            }
        } message: {
            Text("No se puede deshacer. Vas a salir de la app en este momento.")
        }
    }

    private func points(title: String, icon: String, _ items: [String]) -> some View {
        VStack(alignment: .leading, spacing: Theme.Spacing.sm) {
            SectionHeader(title)
            ForEach(items, id: \.self) { item in
                Label(item, systemImage: icon)
                    .font(Theme.Font.subheadline)
                    .foregroundStyle(Theme.Color.text)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .cardSurface()
    }
}
