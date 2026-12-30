import SwiftUI

/// Menú para bloquear o reportar a una persona. No le avisa a la otra parte.
struct PersonSafetyMenu: View {
    let userId: Int
    let nombre: String

    @Environment(AppDependencies.self) private var dependencies

    @State private var viewModel: PersonSafetyViewModel?
    @State private var confirmBlock = false
    @State private var confirmUnblock = false
    @State private var showReport = false
    /// Sigue en `true` hasta que la hoja termina de cerrarse.
    @State private var isReportOpen = false

    private var isBlocked: Bool { viewModel?.isBlocked(userId) ?? false }

    private static let blockMessage = """
    Ninguno va a ver las publicaciones ni los comentarios del otro, ni va a poder postularse a sus \
    oportunidades. Si ya tienen un trabajo en curso, el trabajo y su chat siguen hasta terminar. \
    No le avisamos. Podés desbloquear desde Ajustes.
    """
    static let unblockMessage =
        "Van a volver a ver lo que publica el otro y a poder trabajar juntos."

    /// Con la hoja abierta, el error se ve adentro y el aviso espera a que se cierre.
    private var feedback: String? {
        isReportOpen ? nil : viewModel?.infoMessage ?? viewModel?.actionError
    }

    private var isShowingFeedback: Binding<Bool> {
        Binding(
            get: { feedback != nil },
            set: { isPresented in
                guard !isPresented else { return }
                viewModel?.infoMessage = nil
                viewModel?.actionError = nil
            }
        )
    }

    var body: some View {
        menu
            .onAppear {
                guard viewModel == nil else { return }
                viewModel = PersonSafetyViewModel(moderation: dependencies.moderation)
            }
            .task { await viewModel?.load() }
            .alert("¿Bloquear a \(nombre)?", isPresented: $confirmBlock) {
                Button("Cancelar", role: .cancel) {}
                Button("Bloquear", role: .destructive) { block() }
            } message: {
                Text(Self.blockMessage)
            }
            .alert("¿Desbloquear a \(nombre)?", isPresented: $confirmUnblock) {
                Button("Cancelar", role: .cancel) {}
                Button("Desbloquear") { unblock() }
            } message: {
                Text(Self.unblockMessage)
            }
            .alert(feedback ?? "", isPresented: isShowingFeedback) {
                Button("Entendido", role: .cancel) {}
            }
            .sheet(isPresented: $showReport, onDismiss: closeReport) { reportSheet }
    }

    private var menu: some View {
        Menu {
            Button {
                viewModel?.actionError = nil
                isReportOpen = true
                showReport = true
            } label: {
                Label("Reportar", systemImage: "flag")
            }

            if isBlocked {
                Button { confirmUnblock = true } label: {
                    Label("Desbloquear", systemImage: "hand.raised.slash")
                }
            } else {
                Button(role: .destructive) { confirmBlock = true } label: {
                    Label("Bloquear", systemImage: "hand.raised")
                }
            }
        } label: {
            Image(systemName: "ellipsis.circle")
        }
        .accessibilityLabel("Opciones de \(nombre)")
    }

    private var reportSheet: some View {
        ReportSheet(
            titulo: "Reportar a \(nombre)",
            categorias: Domain.CategoriaReporte.dePersonas,
            error: viewModel?.actionError,
            onSubmit: report
        )
        .presentationDetents([.medium, .large])
    }

    private func closeReport() {
        // El error ya se vio en la hoja: no se repite al cerrarla.
        viewModel?.actionError = nil
        isReportOpen = false
    }

    private func block() {
        Task { await viewModel?.block(userId: userId, nombre: nombre) }
    }

    private func unblock() {
        Task { await viewModel?.unblock(userId: userId, nombre: nombre) }
    }

    private func report(
        categoria: Domain.CategoriaReporte,
        descripcion: String
    ) async -> Bool {
        guard let viewModel else { return false }
        return await viewModel.report(
            userId: userId,
            categoria: categoria,
            descripcion: descripcion
        )
    }
}

/// Personas bloqueadas, para poder desbloquearlas.
struct BlockedPeopleView: View {
    @Environment(AppDependencies.self) private var dependencies

    @State private var viewModel: PersonSafetyViewModel?
    @State private var unblocking: PublicIdentity?

    var body: some View {
        Group {
            if let viewModel {
                content(viewModel: viewModel)
            } else {
                LoadingStateView()
            }
        }
        .screenBackground()
        .navigationTitle("Personas bloqueadas")
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            guard viewModel == nil else { return }
            viewModel = PersonSafetyViewModel(moderation: dependencies.moderation)
        }
        .task { await viewModel?.load() }
    }

    @ViewBuilder
    private func content(viewModel: PersonSafetyViewModel) -> some View {
        switch viewModel.blocked {
        case .idle, .loading:
            LoadingStateView()

        case let .failed(message):
            ErrorStateView(message: message) { await viewModel.load() }

        case let .loaded(people):
            ScrollView {
                LazyVStack(spacing: Theme.Spacing.xs) {
                    if let error = viewModel.actionError {
                        InlineErrorBanner(message: error) { viewModel.actionError = nil }
                    }
                    if let info = viewModel.infoMessage {
                        InlineSuccessBanner(message: info)
                    }

                    if people.isEmpty {
                        EmptyStateView(
                            icon: "hand.raised",
                            title: "No bloqueaste a nadie",
                            message: "Podés bloquear a alguien desde su perfil o desde el chat."
                        )
                    }

                    ForEach(people) { person in
                        row(person)
                    }
                }
                .padding(Theme.Spacing.md)
            }
            .refreshable { await viewModel.load() }
            .alert(
                "¿Desbloquear a \(unblocking?.nombreCompleto ?? "esta persona")?",
                isPresented: Binding(
                    get: { unblocking != nil },
                    set: { if !$0 { unblocking = nil } }
                ),
                presenting: unblocking
            ) { person in
                Button("Cancelar", role: .cancel) {}
                Button("Desbloquear") {
                    Task {
                        await viewModel.unblock(
                            userId: person.idUsuario,
                            nombre: person.nombreCompleto
                        )
                    }
                }
            } message: { _ in
                Text(PersonSafetyMenu.unblockMessage)
            }
        }
    }

    private func row(_ person: PublicIdentity) -> some View {
        HStack(spacing: Theme.Spacing.sm) {
            InitialsAvatar(initials: person.iniciales, size: 40)

            VStack(alignment: .leading, spacing: 2) {
                Text(person.nombreCompleto)
                    .font(Theme.Font.subheadline.weight(.semibold))
                    .foregroundStyle(Theme.Color.text)
                if !person.arroba.isEmpty {
                    Text(person.arroba)
                        .font(Theme.Font.caption)
                        .foregroundStyle(Theme.Color.textMuted)
                }
            }

            Spacer(minLength: 0)

            Button("Desbloquear") { unblocking = person }
                .font(Theme.Font.footnote.weight(.semibold))
                .foregroundStyle(Theme.Color.primary)
                .accessibilityLabel("Desbloquear a \(person.nombreCompleto)")
        }
        .cardSurface(padding: Theme.Spacing.sm)
    }
}
