import XCTest
@testable import T4KASH

/// Reglas del monto y del formulario de la cuenta.
final class WithdrawalRulesTests: XCTestCase {

    private func error(_ text: String, disponible: Decimal = 950, minimo: Decimal = 100) -> String? {
        WithdrawalAmount.error(for: text, disponible: disponible, minimo: minimo)
    }

    func testTheAmountHasToFitTheBalanceAndTheMinimum() {
        XCTAssertNil(error("100"))
        XCTAssertNil(error("500,50"))
        XCTAssertNil(error("950.00"))

        XCTAssertNotNil(error(" "))
        XCTAssertNotNil(error("0"))
        XCTAssertNotNil(error("950.01"))
        XCTAssertNotNil(error("99.99"))
    }

    /// `1,500` podría ser 1.5 o 1500: con dinero no se adivina.
    func testAnAmbiguousAmountIsNotGuessed() {
        for text in ["1,500", "1.500,50", "12.345", "-5", "5e2", "abc", "."] {
            XCTAssertNil(WithdrawalAmount.parse(text), text)
        }
        XCTAssertEqual(WithdrawalAmount.parse(" 500,5 "), Decimal(string: "500.5"))
    }

    func testABalanceBelowTheMinimumIsWithdrawnWhole() {
        XCTAssertNil(error("80", disponible: 80))
        XCTAssertNotNil(error("50", disponible: 80))
    }

    private func form() -> PayoutAccountForm {
        PayoutAccountForm(
            banco: .bac,
            tipo: .ahorro,
            titular: " Ana López ",
            numero: "1234 5678-90",
            numeroRepetido: "1234567890",
            password: "secreta1"
        )
    }

    func testTheAccountIsSentWithDigitsOnly() {
        let request = form().request

        XCTAssertEqual(request?.numeroCuenta, "1234567890")
        XCTAssertEqual(request?.titular, "Ana López")
        XCTAssertEqual(request?.banco, "BAC")
        XCTAssertEqual(request?.tipoCuenta, "AHORRO")
    }

    func testAnIncompleteAccountIsNotSent() {
        var different = form()
        different.numeroRepetido = "1234567891"
        XCTAssertEqual(Set(different.errores.keys), [.numeroRepetido])
        XCTAssertNil(different.request)

        var short = form()
        short.numero = "12345"
        short.numeroRepetido = "12345"
        XCTAssertEqual(Set(short.errores.keys), [.numero])

        var letters = form()
        letters.numero = "12345A7890"
        XCTAssertNotNil(letters.errores[.numero])

        XCTAssertEqual(PayoutAccountForm().errores.count, 6)
    }

    func testTheRequestNeverPrintsTheNumberOrThePassword() throws {
        let request = try XCTUnwrap(form().request)

        XCTAssertFalse("\(request)".contains("1234567890"))
        XCTAssertFalse("\(request)".contains("secreta1"))
    }
}

/// Retiros contra la capa de red simulada.
@MainActor
final class WithdrawalsViewModelTests: XCTestCase {

    /// Lo que contesta el servidor simulado. Se cambia en medio de una prueba.
    private final class Server: @unchecked Sendable {
        var account: String? = WithdrawalFixtures.account
        var withdrawals: [String] = []
        var verified = true
        var walletStatus = 200
        /// Respuesta al pedir o cancelar un retiro.
        var onChange: (Server) throws -> (Int, String) = { _ in (500, "") }
        private(set) var requests = 0

        func answer(_ request: URLRequest) throws -> (HTTPURLResponse, Data) {
            let path = request.url?.path ?? ""
            let result: (Int, String)
            if path.hasSuffix("/identity-verifications/me") {
                result = (200, WithdrawalFixtures.identity(verified: verified))
            } else if path.hasSuffix("/payout-account") {
                result = account.map { (walletStatus, $0) } ?? (204, "")
            } else if path.hasSuffix("/wallet/withdrawals"), request.httpMethod == "GET" {
                result = (walletStatus, "[\(withdrawals.joined(separator: ","))]")
            } else {
                requests += 1
                result = try onChange(self)
            }
            return (
                HTTPURLResponse.make(url: request.url!, status: result.0),
                Data(result.1.utf8)
            )
        }
    }

    // XCTest crea una instancia por prueba: cada una empieza con su propio servidor.
    private let server = Server()

    override func setUp() {
        super.setUp()
        MockURLProtocol.reset()
    }

    override func tearDown() {
        MockURLProtocol.reset()
        super.tearDown()
    }

    private func makeViewModel() -> WithdrawalsViewModel {
        let server = server
        MockURLProtocol.handler = { try server.answer($0) }
        let client = TestFixtures.makeClient()
        return WithdrawalsViewModel(
            finance: FinanceRepository(client: client),
            identityVerification: IdentityVerificationRepository(client: client)
        )
    }

    private func wallet(balance: Decimal = 950, minimo: Decimal? = 100) -> Wallet {
        Wallet(
            moneda: "NIO", balanceDisponible: balance, fondosRetenidos: 0, totalGanado: balance,
            pagos: [], movimientos: [], disputas: [], reembolsos: [], desembolsos: [],
            enRetiro: 0, totalRetirado: 0, montoMinimoRetiro: minimo, saldoDePrueba: true
        )
    }

    func testEachRequirementIsAskedInOrder() async {
        server.account = nil
        server.verified = false
        let viewModel = makeViewModel()
        XCTAssertEqual(viewModel.step(for: wallet()), .loading)

        await viewModel.load()
        XCTAssertEqual(viewModel.step(for: wallet(balance: 0)), .noBalance)
        XCTAssertEqual(viewModel.step(for: wallet()), .verifyIdentity)

        server.verified = true
        await viewModel.load()
        // Un 204 sin cuerpo significa que todavía no hay cuenta.
        XCTAssertNil(viewModel.account)
        XCTAssertEqual(viewModel.step(for: wallet()), .addAccount)

        server.account = WithdrawalFixtures.account
        await viewModel.load()
        XCTAssertEqual(viewModel.account?.resumen, "BAC, terminada en 7890")
        XCTAssertEqual(viewModel.step(for: wallet()), .ready(soloCompleto: false))
        XCTAssertEqual(viewModel.step(for: wallet(balance: 80)), .ready(soloCompleto: true))
    }

    func testAnOlderServerHidesWithdrawals() async {
        let viewModel = makeViewModel()
        await viewModel.load()
        XCTAssertEqual(viewModel.step(for: wallet(minimo: nil)), .unavailable)

        server.walletStatus = 404
        let older = makeViewModel()
        await older.load()
        XCTAssertEqual(older.step(for: wallet()), .unavailable)
    }

    func testARequestedWithdrawalBecomesTheOpenOne() async {
        server.onChange = { _ in (201, WithdrawalFixtures.withdrawal(id: 5, estado: "PENDIENTE")) }
        let viewModel = makeViewModel()
        await viewModel.load()

        let requested = await viewModel.request(monto: 250)

        XCTAssertTrue(requested)
        guard case let .open(withdrawal) = viewModel.step(for: wallet()) else {
            return XCTFail("El retiro pedido tiene que quedar en curso.")
        }
        XCTAssertEqual(withdrawal.idRetiro, 5)
        XCTAssertTrue(withdrawal.puedeCancelarse)
    }

    /// Se corta la conexión después de que el servidor guardó el retiro.
    func testALostAnswerIsCheckedInsteadOfAskingTwice() async {
        server.onChange = { server in
            server.withdrawals = [WithdrawalFixtures.withdrawal(id: 5, estado: "PENDIENTE")]
            throw URLError(.networkConnectionLost)
        }
        let viewModel = makeViewModel()
        await viewModel.load()

        let requested = await viewModel.request(monto: 250)

        XCTAssertTrue(requested)
        XCTAssertFalse(viewModel.isUncertain)
        XCTAssertNil(viewModel.requestError)
        XCTAssertEqual(server.requests, 1)
    }

    func testARequestInDoubtBlocksAnotherOneUntilItIsChecked() async {
        server.onChange = { server in
            server.walletStatus = 503
            throw URLError(.timedOut)
        }
        let viewModel = makeViewModel()
        await viewModel.load()

        let requested = await viewModel.request(monto: 250)
        XCTAssertFalse(requested)
        XCTAssertEqual(viewModel.step(for: wallet()), .uncertain)

        let again = await viewModel.request(monto: 250)
        XCTAssertFalse(again)
        XCTAssertEqual(server.requests, 1)

        // Vuelve la conexión y se ve que la solicitud no llegó.
        server.walletStatus = 200
        await viewModel.load()
        XCTAssertEqual(viewModel.step(for: wallet()), .ready(soloCompleto: false))
        XCTAssertNotNil(viewModel.requestError)
    }

    func testARejectedRequestExplainsWhy() async {
        server.onChange = { _ in (403, #"{"detail": "Verificá tu identidad."}"#) }
        let viewModel = makeViewModel()
        await viewModel.load()

        let requested = await viewModel.request(monto: 250)

        XCTAssertFalse(requested)
        XCTAssertTrue(viewModel.needsIdentity)
        XCTAssertEqual(viewModel.requestError, "Verificá tu identidad.")
        XCTAssertFalse(viewModel.isUncertain)
    }

    func testOnlyAPendingWithdrawalCanBeCancelled() async throws {
        server.withdrawals = [WithdrawalFixtures.withdrawal(id: 5, estado: "PENDIENTE")]
        server.onChange = { _ in (200, WithdrawalFixtures.withdrawal(id: 5, estado: "CANCELADO")) }
        let viewModel = makeViewModel()
        await viewModel.load()

        await viewModel.cancel(try XCTUnwrap(viewModel.withdrawals?.first))

        XCTAssertEqual(viewModel.withdrawals?.first?.estado, "CANCELADO")
        XCTAssertNil(viewModel.cancelError)
        XCTAssertEqual(viewModel.step(for: wallet()), .ready(soloCompleto: false))
    }

    /// Administración lo tomó mientras la persona veía la lista vieja.
    func testACancelThatArrivesLateShowsTheRealState() async throws {
        server.withdrawals = [WithdrawalFixtures.withdrawal(id: 5, estado: "PENDIENTE")]
        server.onChange = { server in
            server.withdrawals = [WithdrawalFixtures.withdrawal(id: 5, estado: "EN_PROCESO")]
            return (409, #"{"detail": "Ya lo están pagando."}"#)
        }
        let viewModel = makeViewModel()
        await viewModel.load()

        await viewModel.cancel(try XCTUnwrap(viewModel.withdrawals?.first))

        XCTAssertEqual(viewModel.cancelError, "Ya lo están pagando.")
        XCTAssertEqual(viewModel.withdrawals?.first?.puedeCancelarse, false)
    }

    func testAWrongPasswordIsShownNextToTheField() async {
        server.account = nil
        let viewModel = makeViewModel()
        await viewModel.load()
        server.account = #"{"detail": "La contraseña no coincide."}"#
        server.walletStatus = 400

        let saved = await viewModel.saveAccount(
            SavePayoutAccountRequest(
                banco: "BAC", tipoCuenta: "AHORRO", titular: "Ana López",
                numeroCuenta: "1234567890", password: "otra"
            )
        )

        XCTAssertFalse(saved)
        XCTAssertEqual(viewModel.passwordError, "La contraseña no coincide.")
        XCTAssertNil(viewModel.accountError)
        XCTAssertNil(viewModel.account)
    }
}

enum WithdrawalFixtures {
    static let account = """
    {
      "banco": "BAC", "nombreBanco": "BAC", "tipoCuenta": "AHORRO", "titular": "Ana López",
      "ultimosCuatro": "7890", "fechaActualizacion": "2026-12-20T10:00:00"
    }
    """

    static func identity(verified: Bool) -> String {
        """
        {
          "idVerificacion": 1, "estado": "\(verified ? "APROBADA" : "NO_INICIADA")",
          "verificada": \(verified), "operacionesProtegidasHabilitadas": \(verified)
        }
        """
    }

    static func withdrawal(id: Int, estado: String) -> String {
        """
        {
          "idRetiro": \(id), "monto": 250.00, "moneda": "NIO", "estado": "\(estado)",
          "esPrueba": true, "nombreBanco": "BAC", "ultimosCuatro": "7890", "referencia": null,
          "motivoRechazo": null, "fechaSolicitud": "2026-12-20T10:00:00",
          "fechaActualizacion": "2026-12-20T10:00:00", "fechaPago": null
        }
        """
    }
}
