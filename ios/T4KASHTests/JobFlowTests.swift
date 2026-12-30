import XCTest
@testable import T4KASH

/// Quién puede hacer qué en un trabajo, según el estado que manda el backend.
@MainActor
final class JobDetailViewModelTests: XCTestCase {
    private let studentId = 7
    private let clientId = 9

    override func setUp() {
        super.setUp()
        MockURLProtocol.reset()
    }

    override func tearDown() {
        MockURLProtocol.reset()
        super.tearDown()
    }

    private func deliveryJSON(
        estado: String,
        aprobacion: String = "null",
        revisiones: String = "[]"
    ) -> String {
        """
        {
          "idEntrega": 3, "idTrabajo": 1, "descripcionEntrega": "Primera versión",
          "fechaEntrega": "2026-09-02T10:00:00", "estadoEntrega": "\(estado)",
          "comentarios": [], "revisiones": \(revisiones), "fechaAprobacionAutomatica": \(aprobacion)
        }
        """
    }

    private func ratingJSON(id: Int, de calificador: Int, a calificado: Int) -> String {
        """
        {
          "idCalificacion": \(id), "idTrabajo": 1, "idCalificador": \(calificador),
          "idCalificado": \(calificado), "puntuacion": 5, "comentario": "Todo bien",
          "fechaCalificacion": "2026-09-03T10:00:00", "calificador": null
        }
        """
    }

    /// Simula las rutas que consulta el detalle de un trabajo.
    private func stub(
        trabajo: String,
        metodo: String = "PAGADITO",
        pago: String = "FONDOS_RETENIDOS",
        entregas: String = "[]",
        calificaciones: String = "[]",
        limitePago: String = "null"
    ) {
        let payment = PaymentFixtures.json(metodo: metodo, estado: pago)
        let job = """
        {
          "idTrabajo": 1, "idTarea": 5, "idEstudiante": \(studentId),
          "fechaInicio": null, "fechaEntregaEsperada": null,
          "estadoTrabajo": "\(trabajo)", "estudiante": null, "pago": \(payment),
          "fechaLimitePago": \(limitePago)
        }
        """
        MockURLProtocol.handler = { request in
            let path = request.url?.path ?? ""
            let json: String
            if path.hasSuffix("/deliveries") {
                json = entregas
            } else if path.hasSuffix("/payment") {
                json = payment
            } else if path.hasSuffix("/ratings") {
                json = calificaciones
            } else if path.hasSuffix("/attachments") {
                json = "[]"
            } else {
                json = "[\(job)]"
            }
            return (HTTPURLResponse.make(url: request.url!, status: 200), Data(json.utf8))
        }
    }

    private func makeViewModel(userId: Int) -> JobDetailViewModel {
        let client = TestFixtures.makeClient()
        return JobDetailViewModel(
            job: Job(
                idTrabajo: 1,
                idTarea: 5,
                idEstudiante: studentId,
                fechaInicio: nil,
                fechaEntregaEsperada: nil,
                estadoTrabajo: Domain.EstadoTrabajo.pendientePago,
                estudiante: nil,
                pago: nil
            ),
            task: TaskFixtures.task(id: 5, idCliente: clientId),
            marketplace: MarketplaceRepository(client: client),
            finance: FinanceRepository(client: client),
            attachments: AttachmentRepository(client: client),
            currentUserId: userId
        )
    }

    // MARK: - Plazos

    func testBothSidesSeeWhenAnUnpaidJobIsCancelled() async {
        stub(
            trabajo: "PENDIENTE_PAGO",
            pago: "PENDIENTE_PAGO",
            limitePago: "\"2026-09-02T09:30:00\""
        )

        let client = makeViewModel(userId: clientId)
        await client.load()
        XCTAssertEqual(
            client.paymentDeadlineNotice,
            "Si no pagás antes del 02/09/2026 · 09:30, el trabajo se cancela."
        )

        let student = makeViewModel(userId: studentId)
        await student.load()
        XCTAssertEqual(
            student.paymentDeadlineNotice,
            "Si el cliente no paga antes del 02/09/2026 · 09:30, el trabajo se cancela."
        )
    }

    func testThePaymentDeadlineIsHiddenWhilePagaditoVerifies() async {
        stub(
            trabajo: "PENDIENTE_PAGO",
            pago: "PAGO_EN_VERIFICACION",
            limitePago: "\"2026-09-02T09:30:00\""
        )

        let client = makeViewModel(userId: clientId)
        await client.load()

        XCTAssertNil(client.paymentDeadlineNotice)
    }

    func testBothSidesSeeWhenADeliveryIsApprovedAlone() async {
        let delivery = deliveryJSON(estado: "ENVIADA", aprobacion: "\"2026-09-09T10:00:00\"")
        stub(trabajo: "EN_PROCESO", entregas: "[\(delivery)]")

        let client = makeViewModel(userId: clientId)
        await client.load()
        XCTAssertEqual(
            client.approvalDeadlineNotice,
            "Si no respondés antes del 09/09/2026 · 10:00, la entrega se aprueba sola y el pago se libera."
        )

        let student = makeViewModel(userId: studentId)
        await student.load()
        XCTAssertEqual(
            student.approvalDeadlineNotice,
            "Si el cliente no responde antes del 09/09/2026 · 10:00, tu pago se libera solo."
        )
    }

    /// Nadie la revisó: el backend manda `idUsuarioRevisa` en `null`.
    func testADeliveryApprovedAloneCanBeRead() async {
        let review = """
        [{
          "idRevisionEntrega": 1, "idEntrega": 3, "idUsuarioRevisa": null,
          "resultadoRevision": "APROBADA", "observacion": "Se aprobó sola.",
          "fechaRevision": "2026-09-09T10:00:00", "estadoRevision": "REGISTRADA"
        }]
        """
        let delivery = deliveryJSON(estado: "APROBADA", revisiones: review)
        stub(trabajo: "FINALIZADO", pago: "PAGO_LIBERADO", entregas: "[\(delivery)]")

        let student = makeViewModel(userId: studentId)
        await student.load()

        XCTAssertEqual(student.latestDelivery?.revisiones.count, 1)
        XCTAssertNil(student.latestDelivery?.revisiones.first?.idUsuarioRevisa)
        XCTAssertNil(student.approvalDeadlineNotice)
    }

    // MARK: - Efectivo

    func testOnlyTheStudentConfirmsCashOnceTheDeliveryIsApproved() async {
        stub(trabajo: "PAGO_EFECTIVO_PENDIENTE", metodo: "EFECTIVO", pago: "PAGO_EXTERNO_PENDIENTE")

        let student = makeViewModel(userId: studentId)
        await student.load()
        XCTAssertTrue(student.canConfirmCash)

        let client = makeViewModel(userId: clientId)
        await client.load()
        XCTAssertFalse(client.canConfirmCash)
        XCTAssertEqual(
            client.cashNotice,
            "Esperando que el estudiante confirme que recibió el efectivo."
        )
    }

    func testCashCannotBeConfirmedWhileTheJobIsInProgress() async {
        stub(trabajo: "EN_PROCESO", metodo: "EFECTIVO", pago: "PAGO_EXTERNO_PENDIENTE")

        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()

        XCTAssertFalse(viewModel.canConfirmCash)
        XCTAssertNotNil(viewModel.cashNotice)
    }

    func testApproveMessageDoesNotPromiseHeldFundsInCash() async {
        stub(trabajo: "EN_PROCESO", metodo: "EFECTIVO", pago: "PAGO_EXTERNO_PENDIENTE")
        let cash = makeViewModel(userId: clientId)
        await cash.load()
        XCTAssertFalse(cash.approveMessage.contains("retenido"))

        stub(trabajo: "EN_PROCESO")
        let protected = makeViewModel(userId: clientId)
        await protected.load()
        XCTAssertTrue(protected.approveMessage.contains("retenido"))
    }

    // MARK: - Entregas

    func testDeliveryWaitsForThePayment() async {
        stub(trabajo: "PENDIENTE_PAGO", pago: "PENDIENTE_PAGO")

        let student = makeViewModel(userId: studentId)
        await student.load()
        XCTAssertFalse(student.canCreateDelivery)
        XCTAssertEqual(
            student.deliveryNotice,
            "El cliente debe completar el pago. Podrás entregar apenas Pagadito lo confirme."
        )

        let client = makeViewModel(userId: clientId)
        await client.load()
        XCTAssertNil(client.deliveryNotice)
    }

    func testStudentDeliversInProgressUnlessOneIsUnderReview() async {
        stub(trabajo: "EN_PROCESO")
        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()
        XCTAssertTrue(viewModel.canCreateDelivery)
        XCTAssertNil(viewModel.deliveryNotice)

        stub(trabajo: "EN_PROCESO", entregas: "[\(deliveryJSON(estado: "ENVIADA"))]")
        await viewModel.load()
        XCTAssertFalse(viewModel.canCreateDelivery)
        XCTAssertNotNil(viewModel.deliveryNotice)

        stub(trabajo: "EN_PROCESO", entregas: "[\(deliveryJSON(estado: "CAMBIOS_SOLICITADOS"))]")
        await viewModel.load()
        XCTAssertTrue(viewModel.canCreateDelivery)
    }

    func testFailedRefreshKeepsWhatWasLoaded() async {
        stub(trabajo: "EN_PROCESO", entregas: "[\(deliveryJSON(estado: "ENVIADA"))]")
        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()

        TestFixtures.respond(status: 500, json: #"{"detail":"Error interno"}"#)
        await viewModel.load()

        XCTAssertEqual(viewModel.deliveries.value?.count, 1)
        XCTAssertEqual(viewModel.payment?.estadoPago, "FONDOS_RETENIDOS")
        XCTAssertEqual(viewModel.actionError, "Error interno")
    }

    // MARK: - Calificaciones

    func testRatingsAreOnlyRequestedWhenTheJobIsFinished() async {
        stub(trabajo: "EN_PROCESO")
        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()

        XCTAssertFalse(viewModel.canRate)
        XCTAssertFalse(
            MockURLProtocol.recorded.contains { $0.url?.path.hasSuffix("/ratings") == true }
        )
    }

    func testEachPersonRatesOnce() async {
        stub(
            trabajo: "FINALIZADO",
            pago: "PAGO_LIBERADO",
            calificaciones: "[\(ratingJSON(id: 1, de: clientId, a: studentId))]"
        )

        let student = makeViewModel(userId: studentId)
        await student.load()
        XCTAssertTrue(student.canRate)
        XCTAssertEqual(student.receivedRating?.idCalificacion, 1)

        let client = makeViewModel(userId: clientId)
        await client.load()
        XCTAssertFalse(client.canRate)
        XCTAssertEqual(client.myRating?.idCalificacion, 1)
    }

    func testSubmittedRatingIsShownRightAway() async {
        stub(trabajo: "FINALIZADO", pago: "PAGO_LIBERADO")
        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()

        TestFixtures.respond(status: 201, json: ratingJSON(id: 2, de: studentId, a: clientId))
        let error = await viewModel.submitRating(puntuacion: 5, comentario: "Todo bien")

        XCTAssertNil(error)
        XCTAssertEqual(viewModel.myRating?.idCalificacion, 2)
        XCTAssertFalse(viewModel.canRate)
        XCTAssertEqual(MockURLProtocol.recorded.last?.httpMethod, "POST")
        XCTAssertEqual(MockURLProtocol.recorded.last?.url?.path, "/api/jobs/1/ratings")
    }

    func testRejectedRatingReturnsTheBackendMessage() async {
        stub(trabajo: "FINALIZADO", pago: "PAGO_LIBERADO")
        let viewModel = makeViewModel(userId: studentId)
        await viewModel.load()

        TestFixtures.respond(status: 409, json: #"{"detail":"Ya calificaste este trabajo."}"#)
        let error = await viewModel.submitRating(puntuacion: 4, comentario: "")

        XCTAssertEqual(error, "Ya calificaste este trabajo.")
        XCTAssertNil(viewModel.myRating)
    }
}

/// La ubicación exacta solo la ven el dueño y el estudiante asignado.
@MainActor
final class TaskDetailViewModelTests: XCTestCase {

    override func setUp() {
        super.setUp()
        MockURLProtocol.reset()
    }

    override func tearDown() {
        MockURLProtocol.reset()
        super.tearDown()
    }

    private func loadedViewModel(
        userId: Int,
        estadoPostulacion: String?
    ) async -> TaskDetailViewModel {
        let applications = estadoPostulacion.map { estado in
            """
            [{
              "idPostulacion": 1, "idTarea": 5, "idEstudiante": \(userId), "mensaje": null,
              "precioPropuesto": null, "fechaPostulacion": null,
              "estadoPostulacion": "\(estado)", "numeroIntento": 1, "estudiante": null
            }]
            """
        } ?? "[]"

        MockURLProtocol.handler = { request in
            let path = request.url?.path ?? ""
            let json: String
            if path.hasSuffix("/tasks/5") {
                json = TaskFixtures.json(id: 5, idCliente: 9)
            } else if path.contains("applications") {
                json = applications
            } else {
                json = "[]"
            }
            return (HTTPURLResponse.make(url: request.url!, status: 200), Data(json.utf8))
        }

        let client = TestFixtures.makeClient()
        let viewModel = TaskDetailViewModel(
            taskId: 5,
            marketplace: MarketplaceRepository(client: client),
            attachments: AttachmentRepository(client: client),
            moderation: ModerationRepository(client: client),
            currentUserId: userId
        )
        await viewModel.load()
        return viewModel
    }

    func testOwnerSeesTheExactLocation() async {
        let viewModel = await loadedViewModel(userId: 9, estadoPostulacion: nil)
        XCTAssertTrue(viewModel.canSeeExactLocation)
    }

    func testAssignedStudentSeesTheExactLocation() async {
        let viewModel = await loadedViewModel(userId: 7, estadoPostulacion: "ACEPTADA")
        XCTAssertTrue(viewModel.canSeeExactLocation)
    }

    func testEveryoneElseSeesTheApproximateZone() async {
        let stranger = await loadedViewModel(userId: 7, estadoPostulacion: nil)
        XCTAssertFalse(stranger.canSeeExactLocation)

        let pending = await loadedViewModel(userId: 7, estadoPostulacion: "PENDIENTE")
        XCTAssertFalse(pending.canSeeExactLocation)
    }
}

/// El desglose y la cotización deben dar lo mismo que `PaymentService`.
final class PaymentBreakdownTests: XCTestCase {

    private func decodePayment(metodo: String, estado: String) throws -> Payment {
        try JSONCoding.decoder.decode(
            Payment.self,
            from: Data(PaymentFixtures.json(metodo: metodo, estado: estado).utf8)
        )
    }

    func testEachSideSeesItsOwnFee() throws {
        let payment = try decodePayment(metodo: "PAGADITO", estado: "PENDIENTE_PAGO")

        XCTAssertEqual(payment.desglose(paraCliente: true).map(\.monto), [1_000, 100, 1_100])
        XCTAssertEqual(payment.desglose(paraCliente: false).map(\.monto), [1_000, 50, 950])
    }

    func testCashHasNoFees() throws {
        let payment = try decodePayment(metodo: "EFECTIVO", estado: "PAGO_EXTERNO_PENDIENTE")

        XCTAssertEqual(payment.desglose(paraCliente: true).map(\.monto), [1_000, 1_000])
        XCTAssertEqual(payment.desglose(paraCliente: false).map(\.monto), [1_000, 1_000])
    }

    func testQuoteForProtectedPayment() {
        let quote = PaymentQuote(monto: 1_000, metodo: .pagadito)
        XCTAssertEqual(quote.totalCliente, 1_100)
        XCTAssertEqual(quote.recibeEstudiante, 950)
    }

    func testQuoteForCashChargesNothing() {
        let quote = PaymentQuote(monto: 1_000, metodo: .efectivo)
        XCTAssertEqual(quote.totalCliente, 1_000)
        XCTAssertEqual(quote.recibeEstudiante, 1_000)
    }

    /// El backend redondea cada comisión a dos decimales con `HALF_UP`.
    func testQuoteRoundsLikeTheBackend() throws {
        let quote = PaymentQuote(monto: try XCTUnwrap(Decimal(string: "333.35")), metodo: .pagadito)
        XCTAssertEqual(quote.comisionCliente, Decimal(string: "33.34"))
        XCTAssertEqual(quote.comisionEstudiante, Decimal(string: "16.67"))
        XCTAssertEqual(quote.totalCliente, Decimal(string: "366.69"))
    }

    func testStatesMatchTheOnesTheBackendSends() {
        XCTAssertEqual(Domain.EstadoPago.label("PAGO_LIBERADO"), "Pago liberado")
        XCTAssertEqual(Domain.EstadoPago.label("PAGO_EXTERNO_PENDIENTE"), "Efectivo pendiente")
        XCTAssertEqual(Domain.EstadoPago.label("PAGO_EXTERNO_CONFIRMADO"), "Efectivo confirmado")
        XCTAssertEqual(
            Domain.EstadoTrabajo.label("PAGO_EFECTIVO_PENDIENTE"),
            "Efectivo por confirmar"
        )
        XCTAssertEqual(
            Domain.EstadoTrabajo.label("CANCELADO_DISPUTA"),
            "Cancelado por disputa"
        )
        XCTAssertEqual(
            Domain.EstadoPostulacion.label("CANCELADA_LIMITE"),
            "Cancelada por límite de trabajos"
        )
    }

    func testClaimMessageStatesPaymentAndDeadline() {
        let message = Domain.QuickTask.claimMessage(presupuesto: 200)
        XCTAssertTrue(message.contains("200.00"))
        XCTAssertTrue(message.contains("3 horas"))
    }
}

final class PublicProfileTests: XCTestCase {

    private func decodeProfile(_ reputation: String) throws -> PublicProfile {
        let json = """
        {
          "identidad": {
            "idUsuario": 7, "nombreUsuario": "ana.lopez", "nombreCompleto": "Ana López",
            "nombreUniversidad": null, "nombreCarrera": null, "estudianteVerificado": true
          },
          "miembroDesde": "2026-01-01T10:00:00", "publicaciones": 2,
          "trabajosCompletados": 4, "proximoCambioNombreUsuario": null,
          \(reputation)
        }
        """
        return try JSONCoding.decoder.decode(PublicProfile.self, from: Data(json.utf8))
    }

    func testDecodesReputation() throws {
        let profile = try decodeProfile("""
        "promedioCalificacion": 4.5, "totalCalificaciones": 1,
        "insignia": "Usuario confiable",
        "ultimasResenas": [{
          "idCalificacion": 1, "idTrabajo": 1, "idCalificador": 9, "idCalificado": 7,
          "puntuacion": 5, "comentario": null, "fechaCalificacion": "2026-09-03T10:00:00",
          "calificador": null
        }]
        """)

        XCTAssertEqual(profile.promedioCalificacion, 4.5)
        XCTAssertEqual(profile.totalCalificacionesLegible, "1 calificación")
        XCTAssertEqual(profile.insignia, "Usuario confiable")
        XCTAssertEqual(profile.ultimasResenas.first?.puntuacion, 5)
    }

    func testDecodesProfileWithoutRatings() throws {
        let profile = try decodeProfile("""
        "promedioCalificacion": null, "totalCalificaciones": 0,
        "insignia": null, "ultimasResenas": []
        """)

        XCTAssertNil(profile.promedioCalificacion)
        XCTAssertNil(profile.insignia)
        XCTAssertTrue(profile.ultimasResenas.isEmpty)
    }
}

/// Pagos de ejemplo sobre un precio acordado de C$ 1,000.
enum PaymentFixtures {
    static func json(metodo: String, estado: String) -> String {
        let cash = metodo == "EFECTIVO"
        return """
        {
          "idPago": 1, "idTrabajo": 1, "idCliente": 9, "idEstudiante": 7,
          "proveedorPago": null, "entornoPago": null, "metodoPago": "\(metodo)",
          "monedaCobro": "NIO", "montoEstudiante": \(cash ? 1_000 : 950),
          "porcentajeComisionPlataforma": \(cash ? 0 : 15),
          "comisionPlataforma": \(cash ? 0 : 150),
          "comisionCliente": \(cash ? 0 : 100),
          "comisionEstudiante": \(cash ? 0 : 50),
          "comisionProcesador": 0, "impuestoProcesador": 0,
          "montoTotalCliente": \(cash ? 1_000 : 1_100),
          "estadoPago": "\(estado)", "referenciaComercio": null,
          "fechaCreacion": null, "fechaActualizacion": null, "fechaExpiracion": null,
          "fechaConfirmacion": null, "fechaLiberacion": null, "puedePagar": false
        }
        """
    }
}

/// Publicaciones propias y rol del cliente dentro del trabajo.
@MainActor
final class OwnWorkTests: XCTestCase {

    override func setUp() {
        super.setUp()
        MockURLProtocol.reset()
    }

    override func tearDown() {
        MockURLProtocol.reset()
        super.tearDown()
    }

    func testPublicationsComeFromTheOwnTasksRoute() async {
        MockURLProtocol.handler = { request in
            let path = request.url?.path ?? ""
            let json = path.hasSuffix("/tasks/mine")
                ? "[\(TaskFixtures.json(id: 5, idCliente: 8))]"
                : "[]"
            return (HTTPURLResponse.make(url: request.url!, status: 200), Data(json.utf8))
        }

        let viewModel = WorkViewModel(
            marketplace: MarketplaceRepository(client: TestFixtures.makeClient())
        )
        await viewModel.loadPublications()

        XCTAssertEqual(viewModel.publications.value?.map(\.idTarea), [5])
        XCTAssertFalse(MockURLProtocol.recorded.contains { $0.url?.path.hasSuffix("/api/tasks") == true })
    }

    func testJobDecodesWithAndWithoutTheClientFields() throws {
        let base = #""idTrabajo": 1, "idTarea": 5, "idEstudiante": 7, "estadoTrabajo": "EN_PROCESO""#

        let old = try JSONCoding.decoder.decode(Job.self, from: Data("{\(base)}".utf8))
        XCTAssertNil(old.idCliente)
        XCTAssertNil(old.tituloTarea)

        let new = try JSONCoding.decoder.decode(
            Job.self,
            from: Data(#"{\#(base), "idCliente": 8, "tituloTarea": "Mover cajas"}"#.utf8)
        )
        XCTAssertEqual(new.idCliente, 8)
        XCTAssertEqual(new.tituloTarea, "Mover cajas")
    }
}

enum TaskFixtures {
    static func task(id: Int, idCliente: Int) -> TaskItem {
        TaskItem(
            idTarea: id,
            titulo: "Mover cajas",
            descripcion: "Dos cajas livianas",
            presupuesto: 1_000,
            fechaPublicacion: nil,
            fechaLimitePostulacion: nil,
            fechaLimite: nil,
            estadoTarea: "ASIGNADA",
            idCategoria: 1,
            idCliente: idCliente,
            tipoOportunidad: "TAREA",
            modalidad: "PRESENCIAL",
            visibilidad: "PUBLICA",
            direccionReferencia: nil,
            latitud: nil,
            longitud: nil,
            cliente: nil
        )
    }

    static func json(id: Int, idCliente: Int) -> String {
        """
        {
          "idTarea": \(id), "titulo": "Mover cajas", "descripcion": "Dos cajas livianas",
          "presupuesto": 1000, "fechaPublicacion": null, "fechaLimitePostulacion": null,
          "fechaLimite": null, "estadoTarea": "ASIGNADA", "idCategoria": 1,
          "idCliente": \(idCliente), "tipoOportunidad": "TAREA", "modalidad": "PRESENCIAL",
          "visibilidad": "PUBLICA", "direccionReferencia": null,
          "latitud": 12.135, "longitud": -86.250, "cliente": null
        }
        """
    }
}
