import Foundation
import Observation

/// Cuenta para recibir y retiros del saldo.
///
/// Un retiro mueve dinero: si la conexión se corta al pedirlo, no se ofrece pedirlo
/// otra vez hasta consultar si el primero llegó.
@MainActor
@Observable
final class WithdrawalsViewModel {
    private let finance: FinanceRepository
    private let identityVerification: IdentityVerificationRepository

    init(finance: FinanceRepository, identityVerification: IdentityVerificationRepository) {
        self.finance = finance
        self.identityVerification = identityVerification
    }

    private static let pageSize = 20

    private(set) var account: PayoutAccount?
    /// `nil` hasta la primera carga. El más nuevo va primero.
    private(set) var withdrawals: [Withdrawal]?
    private(set) var hasMore = false
    private(set) var identityVerified: Bool?
    private(set) var isUnsupported = false
    private(set) var loadError: String?

    private(set) var isRequesting = false
    private(set) var isChangingAccount = false
    private(set) var cancellingId: Int?

    private(set) var requestError: String?
    private(set) var needsIdentity = false
    private(set) var accountError: String?
    private(set) var passwordError: String?
    var cancelError: String?
    var infoMessage: String?

    /// Los retiros que ya existían cuando una solicitud quedó en duda.
    private var knownBeforeUncertainRequest: Set<Int>?
    /// Cuenta los cambios hechos acá: una carga que empezó antes trae datos viejos.
    private var changes = 0

    var isUncertain: Bool { knownBeforeUncertainRequest != nil }

    private var isChanging: Bool {
        isRequesting || isChangingAccount || cancellingId != nil
    }

    /// Sin saber si la identidad está verificada no se bloquea a nadie: el backend lo
    /// vuelve a revisar y lo explica.
    func step(for wallet: Wallet) -> WithdrawalStep {
        if isUnsupported || !wallet.admiteRetiros { return .unavailable }
        if isUncertain { return .uncertain }
        guard let withdrawals else {
            return loadError.map(WithdrawalStep.loadFailed) ?? .loading
        }
        if let open = withdrawals.first(where: \.abierto) { return .open(open) }
        if wallet.balanceDisponible <= 0 { return .noBalance }
        if identityVerified == false { return .verifyIdentity }
        if account == nil { return .addAccount }
        return .ready(soloCompleto: wallet.balanceDisponible <= wallet.minimoRetiro)
    }

    func load() async {
        async let status = try? await identityVerification.status()
        await reload()
        identityVerified = (await status)?.verificada ?? identityVerified
    }

    func loadMore() async {
        guard hasMore, !isChanging, let loaded = withdrawals else { return }
        let started = changes
        do {
            let next = try await finance.withdrawals(
                page: loaded.count / Self.pageSize,
                size: Self.pageSize
            )
            guard started == changes else { return }
            let known = Set(loaded.map(\.idRetiro))
            withdrawals = loaded + next.filter { !known.contains($0.idRetiro) }
            hasMore = next.count >= Self.pageSize
            loadError = nil
        } catch {
            loadError = ErrorPresenter.message(for: error)
        }
    }

    /// Pide el retiro una sola vez. Devuelve `true` si la solicitud existe.
    func request(monto: Decimal) async -> Bool {
        guard !isChanging, !isUncertain, let known = withdrawals else { return false }
        isRequesting = true
        clearRequestError()
        defer { isRequesting = false }

        do {
            let created = try await finance.requestWithdrawal(monto: monto)
            changes += 1
            withdrawals = [created] + known
            infoMessage = Self.requestedMessage(created.monto)
            return true
        } catch {
            guard !APIError.isUncertain(error) else {
                knownBeforeUncertainRequest = Set(known.map(\.idRetiro))
                let isReloaded = await reload()
                return isReloaded && requestError == nil
            }
            requestError = ErrorPresenter.message(for: error)
            switch error as? APIError {
            case .forbidden: needsIdentity = true
            // El saldo, la cuenta o el retiro abierto cambiaron por otro lado.
            case .conflict: await reload()
            default: break
            }
            return false
        }
    }

    func cancel(_ withdrawal: Withdrawal) async {
        guard !isChanging else { return }
        cancellingId = withdrawal.idRetiro
        cancelError = nil
        defer { cancellingId = nil }

        do {
            let cancelled = try await finance.cancelWithdrawal(id: withdrawal.idRetiro)
            changes += 1
            withdrawals = withdrawals?.map { $0.idRetiro == cancelled.idRetiro ? cancelled : $0 }
            infoMessage = Self.cancelledMessage(withdrawal.monto)
        } catch {
            let isUncertain = APIError.isUncertain(error)
            var isConflict = false
            if case .conflict = error as? APIError { isConflict = true }

            guard isUncertain || isConflict else {
                cancelError = ErrorPresenter.message(for: error)
                return
            }
            let isReloaded = await reload()
            let wasCancelled = withdrawals?.contains {
                $0.idRetiro == withdrawal.idRetiro && $0.estado == Domain.EstadoRetiro.cancelado
            } ?? false
            if isUncertain, isReloaded, wasCancelled {
                infoMessage = Self.cancelledMessage(withdrawal.monto)
            } else if isUncertain, !isReloaded {
                cancelError = "No sabemos si el retiro se canceló. Actualizá la lista para ver cómo quedó."
            } else {
                cancelError = ErrorPresenter.message(for: error)
            }
        }
    }

    func saveAccount(_ request: SavePayoutAccountRequest) async -> Bool {
        guard !isChanging else { return false }
        isChangingAccount = true
        clearAccountErrors()
        defer { isChangingAccount = false }

        do {
            let saved = try await finance.savePayoutAccount(request)
            changes += 1
            account = saved
            infoMessage = "Guardamos tu cuenta para recibir."
            return true
        } catch {
            let message = ErrorPresenter.message(for: error)
            switch error as? APIError {
            case .validation where message.localizedCaseInsensitiveContains("contraseña"):
                passwordError = message
            case .conflict:
                accountError = message
                await reload()
            default:
                accountError = message
            }
            return false
        }
    }

    func deleteAccount() async -> Bool {
        guard !isChanging else { return false }
        isChangingAccount = true
        clearAccountErrors()
        defer { isChangingAccount = false }

        do {
            try await finance.deletePayoutAccount()
            changes += 1
            account = nil
        } catch {
            // Si se cortó la conexión, puede que igual se haya quitado.
            var wasDeleted = false
            if APIError.isUncertain(error) {
                let isReloaded = await reload()
                wasDeleted = isReloaded && account == nil
            }
            guard wasDeleted else {
                accountError = ErrorPresenter.message(for: error)
                return false
            }
        }
        infoMessage = "Quitamos tu cuenta para recibir."
        return true
    }

    func clearRequestError() {
        requestError = nil
        needsIdentity = false
    }

    func clearAccountErrors() {
        accountError = nil
        passwordError = nil
    }

    /// Devuelve `true` si trajo los datos. También resuelve la solicitud que quedó en duda.
    @discardableResult
    private func reload() async -> Bool {
        let started = changes
        do {
            async let accountRequest = finance.payoutAccount()
            async let withdrawalsRequest = finance.withdrawals(page: 0, size: Self.pageSize)
            let (loadedAccount, loaded) = try await (accountRequest, withdrawalsRequest)

            guard started == changes else { return false }
            account = loadedAccount
            withdrawals = loaded
            hasMore = loaded.count >= Self.pageSize
            isUnsupported = false
            loadError = nil
            resolveUncertainRequest(with: loaded)
            return true
        } catch APIError.notFound(_) where withdrawals == nil {
            isUnsupported = true
            loadError = nil
        } catch {
            // Salir de la pantalla cancela la carga: no hay nada que avisar.
            if let apiError = error as? APIError, apiError == .cancelled { return false }
            loadError = ErrorPresenter.message(for: error)
        }
        return false
    }

    private func resolveUncertainRequest(with loaded: [Withdrawal]) {
        guard let known = knownBeforeUncertainRequest else { return }
        knownBeforeUncertainRequest = nil
        if let arrived = loaded.first(where: { !known.contains($0.idRetiro) }) {
            infoMessage = Self.requestedMessage(arrived.monto)
        } else {
            requestError = "Se cortó la conexión y tu solicitud no llegó. "
                + "Tu saldo sigue igual: podés pedirla de nuevo."
        }
    }

    private static func requestedMessage(_ monto: Decimal) -> String {
        "Pediste un retiro de \(DisplayFormatter.money(monto)). Te avisamos cuando se pague."
    }

    private static func cancelledMessage(_ monto: Decimal) -> String {
        "Cancelaste el retiro. Los \(DisplayFormatter.money(monto)) volvieron a tu saldo."
    }
}
