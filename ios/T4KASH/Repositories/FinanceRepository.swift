import Foundation

/// Acceso al módulo `finance`: wallet, pagos, disputas.
struct FinanceRepository {
    private let client: APIClient

    init(client: APIClient) { self.client = client }

    /// `GET /wallet?page=&size=`
    func wallet(page: Int = 0, size: Int = AppConfig.defaultPageSize) async throws -> Wallet {
        try await client.send(
            .get("wallet", query: [
                "page": "\(page)",
                "size": "\(min(size, AppConfig.maximumPageSize))",
            ])
        )
    }

    // MARK: - Retiros

    /// `GET /wallet/payout-account` — 204 si todavía no hay una cuenta registrada.
    func payoutAccount() async throws -> PayoutAccount? {
        try await client.sendIfPresent(.get("wallet/payout-account"))
    }

    /// `PUT /wallet/payout-account` — pide la contraseña: con una sesión robada no se
    /// puede desviar el dinero.
    func savePayoutAccount(_ request: SavePayoutAccountRequest) async throws -> PayoutAccount {
        try await client.send(try .json("wallet/payout-account", method: .put, body: request))
    }

    /// `DELETE /wallet/payout-account`
    func deletePayoutAccount() async throws {
        try await client.sendIgnoringResponse(.empty("wallet/payout-account", method: .delete))
    }

    /// `GET /wallet/withdrawals?page=&size=` — el más nuevo primero.
    func withdrawals(page: Int, size: Int) async throws -> [Withdrawal] {
        try await client.send(
            .get("wallet/withdrawals", query: ["page": "\(page)", "size": "\(size)"])
        )
    }

    /// `POST /wallet/withdrawals`
    func requestWithdrawal(monto: Decimal) async throws -> Withdrawal {
        try await client.send(
            try .json(
                "wallet/withdrawals",
                method: .post,
                body: CreateWithdrawalRequest(monto: monto)
            )
        )
    }

    /// `POST /wallet/withdrawals/{id}/cancel` — solo mientras está `PENDIENTE`.
    func cancelWithdrawal(id: Int) async throws -> Withdrawal {
        try await client.send(.empty("wallet/withdrawals/\(id)/cancel", method: .post))
    }

    // MARK: - Pagos

    /// `GET /jobs/{id}/payment`
    func payment(jobId: Int) async throws -> Payment {
        try await client.send(.get("jobs/\(jobId)/payment"))
    }

    /// `POST /jobs/{id}/payment/checkout` — devuelve la URL de Pagadito.
    func createCheckout(jobId: Int) async throws -> Checkout {
        try await client.send(.empty("jobs/\(jobId)/payment/checkout", method: .post))
    }

    /// `POST /jobs/{id}/payment/cash/confirm-receipt`
    /// Solo lo puede llamar el estudiante asignado, y solo en pagos en efectivo.
    func confirmCashReceipt(jobId: Int) async throws -> Payment {
        try await client.send(
            .empty("jobs/\(jobId)/payment/cash/confirm-receipt", method: .post)
        )
    }

    /// `POST /payments/{id}/refresh` — consulta el estado real en Pagadito.
    func refreshPayment(id: Int) async throws -> Payment {
        try await client.send(.empty("payments/\(id)/refresh", method: .post))
    }

    /// `POST /payments/{id}/disputes`
    func openDispute(
        paymentId: Int,
        motivo: String,
        descripcion: String,
        solucion: Domain.SolucionDisputa
    ) async throws -> PaymentDispute {
        try await client.send(
            try .json(
                "payments/\(paymentId)/disputes",
                method: .post,
                body: CreatePaymentDisputeRequest(
                    motivo: motivo,
                    descripcion: descripcion,
                    solucionSolicitada: solucion.rawValue
                )
            )
        )
    }

    /// `GET /disputes/me?page=&size=`
    func myDisputes(
        page: Int = 0,
        size: Int = AppConfig.defaultPageSize
    ) async throws -> [PaymentDispute] {
        try await client.send(
            .get("disputes/me", query: [
                "page": "\(page)",
                "size": "\(min(size, AppConfig.maximumPageSize))",
            ])
        )
    }
}
