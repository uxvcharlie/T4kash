import Foundation
import Observation

/// Bloquear y reportar personas.
@MainActor
@Observable
final class PersonSafetyViewModel {
    private let moderation: ModerationRepository

    init(moderation: ModerationRepository) {
        self.moderation = moderation
    }

    private(set) var blocked: LoadState<[PublicIdentity]> = .idle
    var actionError: String?
    var infoMessage: String?

    func isBlocked(_ userId: Int) -> Bool {
        blocked.value?.contains { $0.idUsuario == userId } ?? false
    }

    func load() async {
        if blocked.value == nil { blocked = .loading }
        do {
            blocked = .loaded(try await moderation.blockedPeople())
        } catch {
            if let message = blocked.fail(with: error) { actionError = message }
        }
    }

    func block(userId: Int, nombre: String) async {
        do {
            try await moderation.block(userId: userId)
            infoMessage = "Bloqueaste a \(nombre)."
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func unblock(userId: Int, nombre: String) async {
        do {
            try await moderation.unblock(userId: userId)
            if let current = blocked.value {
                blocked = .loaded(current.filter { $0.idUsuario != userId })
            }
            infoMessage = "Desbloqueaste a \(nombre)."
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func report(
        userId: Int,
        categoria: Domain.CategoriaReporte,
        descripcion: String
    ) async -> Bool {
        let texto = descripcion.trimmingCharacters(in: .whitespacesAndNewlines)
        actionError = nil
        do {
            _ = try await moderation.reportUser(
                userId: userId,
                categoria: categoria,
                descripcion: texto.isEmpty ? nil : texto
            )
            infoMessage = "Recibimos tu reporte. Lo revisa el equipo de T4KASH."
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }
}
