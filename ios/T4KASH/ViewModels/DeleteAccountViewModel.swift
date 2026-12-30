import Foundation
import Observation

/// Eliminar la cuenta propia. El backend anonimiza los datos y cierra la sesión.
@MainActor
@Observable
final class DeleteAccountViewModel {
    private let auth: AuthRepository
    private let session: SessionStore

    init(auth: AuthRepository, session: SessionStore) {
        self.auth = auth
        self.session = session
    }

    /// La contraseña no coincide: va junto al campo.
    private(set) var passwordError: String?
    /// Lo que hay que resolver antes, tal como lo explica el backend.
    private(set) var pendingReason: String?
    private(set) var actionError: String?

    /// Los motivos de saldo y retiros se resuelven en la billetera. El backend contesta
    /// 409 por varios motivos y solo los distingue por el texto.
    var pendingInWallet: Bool {
        guard let pendingReason else { return false }
        return ["saldo", "retiro", "billetera"].contains {
            pendingReason.localizedCaseInsensitiveContains($0)
        }
    }

    /// Devuelve `true` si se puede pedir la confirmación.
    func validate(password: String) -> Bool {
        clearFeedback()
        if password.isEmpty { passwordError = "Escribí tu contraseña." }
        return passwordError == nil
    }

    func delete(password: String) async {
        clearFeedback()
        do {
            try await auth.deleteAccount(password: password)
            session.clear()
        } catch {
            let message = ErrorPresenter.message(for: error)
            switch error as? APIError {
            case .validation: passwordError = message
            case .conflict: pendingReason = message
            default: actionError = message
            }
        }
    }

    func clearFeedback() {
        passwordError = nil
        pendingReason = nil
        actionError = nil
    }
}
