import XCTest
@testable import T4KASH

/// Bloquear, reportar, eliminar la cuenta y echarse atrás en un trabajo.
@MainActor
final class AccountSafetyTests: XCTestCase {

    override func setUp() {
        super.setUp()
        MockURLProtocol.reset()
    }

    override func tearDown() {
        MockURLProtocol.reset()
        super.tearDown()
    }

    /// Contesta según el método y el final de la ruta. Lo demás devuelve una lista vacía.
    private func stub(_ answers: [String: (Int, String)]) {
        MockURLProtocol.handler = { request in
            let route = "\(request.httpMethod ?? "GET") \(request.url?.path ?? "")"
            let answer = answers.first { route.hasSuffix($0.key) || route == $0.key }?.value
                ?? (200, "[]")
            return (HTTPURLResponse.make(url: request.url!, status: answer.0), Data(answer.1.utf8))
        }
    }

    private func wasCalled(_ method: String, _ suffix: String) -> Bool {
        MockURLProtocol.recorded.contains {
            $0.httpMethod == method && ($0.url?.path.hasSuffix(suffix) ?? false)
        }
    }

    // MARK: - Bloquear y reportar

    private let person = """
    {
      "idUsuario": 9, "nombreUsuario": "luis", "nombreCompleto": "Luis Pérez",
      "nombreUniversidad": null, "nombreCarrera": null, "estudianteVerificado": false
    }
    """

    func testBlockingAndUnblockingAPerson() async {
        stub(["/users/9/block": (204, ""), "/blocks": (200, "[\(person)]")])
        let viewModel = PersonSafetyViewModel(
            moderation: ModerationRepository(client: TestFixtures.makeClient())
        )

        await viewModel.block(userId: 9, nombre: "Luis Pérez")
        XCTAssertTrue(viewModel.isBlocked(9))
        XCTAssertTrue(wasCalled("POST", "/users/9/block"))
        XCTAssertNil(viewModel.actionError)

        await viewModel.unblock(userId: 9, nombre: "Luis Pérez")
        XCTAssertFalse(viewModel.isBlocked(9))
        XCTAssertTrue(wasCalled("DELETE", "/users/9/block"))
    }

    func testARepeatedReportShowsTheReasonInsideTheSheet() async {
        stub(["/users/9/reports": (409, #"{"detail": "Ya tenés un reporte pendiente."}"#)])
        let viewModel = PersonSafetyViewModel(
            moderation: ModerationRepository(client: TestFixtures.makeClient())
        )

        let sent = await viewModel.report(userId: 9, categoria: .posibleEstafa, descripcion: " ")

        XCTAssertFalse(sent)
        XCTAssertEqual(viewModel.actionError, "Ya tenés un reporte pendiente.")
        XCTAssertNil(viewModel.infoMessage)
    }

    func testAPersonIsNotReportedAsADuplicate() {
        XCTAssertFalse(Domain.CategoriaReporte.dePersonas.contains(.publicacionDuplicada))
        XCTAssertEqual(Domain.CategoriaReporte.dePersonas.count, 4)
    }

    // MARK: - Eliminar la cuenta

    private func makeDeletion() -> (DeleteAccountViewModel, TokenStorage) {
        let storage = TokenStorage()
        storage.store("token-de-prueba")
        let session = SessionStore(
            tokenStorage: storage,
            defaults: UserDefaults(suiteName: "t4kash.tests.\(UUID().uuidString)")!
        )
        let client = TestFixtures.makeClient(tokenProvider: storage)
        return (
            DeleteAccountViewModel(auth: AuthRepository(client: client), session: session),
            storage
        )
    }

    func testDeletingTheAccountEndsTheSession() async {
        stub(["/account/delete": (204, "")])
        let (viewModel, storage) = makeDeletion()
        defer { storage.clear() }

        XCTAssertTrue(viewModel.validate(password: "secreta1"))
        await viewModel.delete(password: "secreta1")

        XCTAssertFalse(storage.hasToken)
        XCTAssertNil(viewModel.actionError)
    }

    func testAPendingBalanceKeepsTheAccountAndLeadsToTheWallet() async {
        stub(["/account/delete": (409, #"{"detail": "Todavía tenés saldo disponible."}"#)])
        let (viewModel, storage) = makeDeletion()
        defer { storage.clear() }

        await viewModel.delete(password: "secreta1")

        XCTAssertTrue(storage.hasToken)
        XCTAssertEqual(viewModel.pendingReason, "Todavía tenés saldo disponible.")
        XCTAssertTrue(viewModel.pendingInWallet)
    }

    func testAWrongPasswordKeepsTheAccount() async {
        stub(["/account/delete": (400, #"{"detail": "La contraseña no coincide."}"#)])
        let (viewModel, storage) = makeDeletion()
        defer { storage.clear() }

        XCTAssertFalse(viewModel.validate(password: ""))
        await viewModel.delete(password: "otra")

        XCTAssertTrue(storage.hasToken)
        XCTAssertEqual(viewModel.passwordError, "La contraseña no coincide.")
    }

    // MARK: - Cancelar un trabajo

    private func job(estado: String, pago: String?) -> String {
        let payment = pago.map { PaymentFixtures.json(metodo: "PAGADITO", estado: $0) } ?? "null"
        return """
        {
          "idTrabajo": 1, "idTarea": 5, "idEstudiante": 7, "idCliente": 9,
          "tituloTarea": "Mover cajas", "fechaInicio": null, "fechaEntregaEsperada": null,
          "estadoTrabajo": "\(estado)", "estudiante": null, "pago": \(payment)
        }
        """
    }

    private let delivery = """
    {
      "idEntrega": 3, "idTrabajo": 1, "descripcionEntrega": "Primera versión",
      "fechaEntrega": "2026-09-02T10:00:00", "estadoEntrega": "ENVIADA",
      "comentarios": [], "revisiones": []
    }
    """

    private func loadedJob(
        estado: String,
        pago: String,
        entregas: String = "[]",
        userId: Int = 7,
        extra: [String: (Int, String)] = [:]
    ) async -> JobDetailViewModel {
        var answers: [String: (Int, String)] = [
            "/api/jobs": (200, "[\(job(estado: estado, pago: pago))]"),
            "/jobs/1/deliveries": (200, entregas),
            "/jobs/1/payment": (200, PaymentFixtures.json(metodo: "PAGADITO", estado: pago)),
        ]
        answers.merge(extra) { _, new in new }
        stub(answers)

        let client = TestFixtures.makeClient()
        let viewModel = JobDetailViewModel(
            job: Job(
                idTrabajo: 1, idTarea: 5, idEstudiante: 7, fechaInicio: nil,
                fechaEntregaEsperada: nil, estadoTrabajo: estado, estudiante: nil, pago: nil,
                idCliente: 9
            ),
            task: TaskFixtures.task(id: 5, idCliente: 9),
            marketplace: MarketplaceRepository(client: client),
            finance: FinanceRepository(client: client),
            attachments: AttachmentRepository(client: client),
            currentUserId: userId
        )
        await viewModel.load()
        return viewModel
    }

    func testAJobIsCancelledOnlyBeforeTheMoneyMovesAndWithoutDeliveries() async {
        let unpaid = await loadedJob(estado: "PENDIENTE_PAGO", pago: "PENDIENTE_PAGO")
        XCTAssertTrue(unpaid.canCancelJob)

        let verifying = await loadedJob(estado: "PENDIENTE_PAGO", pago: "PAGO_EN_VERIFICACION")
        XCTAssertFalse(verifying.canCancelJob)

        let held = await loadedJob(estado: "EN_PROCESO", pago: "FONDOS_RETENIDOS")
        XCTAssertFalse(held.canCancelJob)

        let delivered = await loadedJob(
            estado: "EN_PROCESO",
            pago: "PAGO_EXTERNO_PENDIENTE",
            entregas: "[\(delivery)]"
        )
        XCTAssertFalse(delivered.canCancelJob)

        let stranger = await loadedJob(estado: "PENDIENTE_PAGO", pago: "PENDIENTE_PAGO", userId: 99)
        XCTAssertFalse(stranger.canCancelJob)
    }

    func testCancellingAJobShowsItCancelled() async {
        let viewModel = await loadedJob(
            estado: "PENDIENTE_PAGO",
            pago: "PENDIENTE_PAGO",
            extra: ["/jobs/1/cancel": (200, job(estado: "CANCELADO", pago: "CANCELADO"))]
        )
        MockURLProtocol.recorded = []

        await viewModel.cancelJob(motivo: "  ")

        XCTAssertTrue(wasCalled("POST", "/jobs/1/cancel"))
        XCTAssertEqual(viewModel.successMessage, "El trabajo quedó cancelado.")
        XCTAssertNil(viewModel.actionError)
    }

    // MARK: - Retirar una postulación

    private func application(id: Int, estado: String, intento: Int) -> String {
        """
        {
          "idPostulacion": \(id), "idTarea": 5, "idEstudiante": 7, "mensaje": null,
          "precioPropuesto": 900, "fechaPostulacion": "2026-12-20T10:00:00",
          "estadoPostulacion": "\(estado)", "numeroIntento": \(intento), "estudiante": null
        }
        """
    }

    private func loadedTask(_ applications: [String], extra: [String: (Int, String)] = [:])
        async -> TaskDetailViewModel {
        let task = TaskFixtures.json(id: 5, idCliente: 9)
            .replacingOccurrences(of: "ASIGNADA", with: "PUBLICADA")
        var answers: [String: (Int, String)] = [
            "/tasks/5": (200, task),
            "/applications/me": (200, "[\(applications.joined(separator: ","))]"),
        ]
        answers.merge(extra) { _, new in new }
        stub(answers)

        let client = TestFixtures.makeClient()
        let viewModel = TaskDetailViewModel(
            taskId: 5,
            marketplace: MarketplaceRepository(client: client),
            attachments: AttachmentRepository(client: client),
            moderation: ModerationRepository(client: client),
            currentUserId: 7
        )
        await viewModel.load()
        return viewModel
    }

    func testAWithdrawnApplicationCanBeSentAgain() async {
        let viewModel = await loadedTask(
            [application(id: 3, estado: "PENDIENTE", intento: 1)],
            extra: [
                "/applications/3/withdraw": (200, application(id: 3, estado: "RETIRADA", intento: 1)),
            ]
        )
        XCTAssertTrue(viewModel.canWithdrawApplication)
        XCTAssertFalse(viewModel.canApply)

        await viewModel.withdrawApplication()

        XCTAssertEqual(viewModel.myApplication?.estadoLegible, "Retirada")
        XCTAssertFalse(viewModel.canWithdrawApplication)
        XCTAssertTrue(viewModel.canApply)
    }

    /// Cada intento es una postulación aparte y el servidor no asegura el orden.
    func testTheLastAttemptIsTheOneThatCounts() async {
        let viewModel = await loadedTask([
            application(id: 3, estado: "RETIRADA", intento: 1),
            application(id: 8, estado: "RECHAZADA", intento: 3),
            application(id: 5, estado: "RETIRADA", intento: 2),
        ])

        XCTAssertEqual(viewModel.myApplication?.idPostulacion, 8)
        XCTAssertEqual(viewModel.remainingAttempts, 0)
        XCTAssertFalse(viewModel.canApply)
    }
}
