import Foundation
import Observation

/// Detalle de un trabajo asignado: pago, entregas, adjuntos y calificaciones.
///
/// Concentra el flujo completo que en el backend reparten `MarketplaceController`
/// y `PaymentController`.
@MainActor
@Observable
final class JobDetailViewModel {
    private let marketplace: MarketplaceRepository
    private let finance: FinanceRepository
    private let attachmentsRepository: AttachmentRepository
    private let currentUserId: Int

    private(set) var job: Job
    private(set) var task: TaskItem?

    init(
        job: Job,
        task: TaskItem?,
        marketplace: MarketplaceRepository,
        finance: FinanceRepository,
        attachments: AttachmentRepository,
        currentUserId: Int
    ) {
        self.job = job
        self.task = task
        self.marketplace = marketplace
        self.finance = finance
        self.attachmentsRepository = attachments
        self.currentUserId = currentUserId
    }

    private(set) var deliveries: LoadState<[Delivery]> = .idle
    private(set) var payment: Payment?
    private(set) var attachments: [Attachment] = []
    /// Solo se consultan cuando el trabajo finalizó.
    private(set) var ratings: LoadState<[JobRating]> = .idle

    var actionError: String?
    var successMessage: String?
    var checkoutDestination: WebDestination?

    /// Roles dentro del trabajo: definen qué acciones se ofrecen.
    var isStudent: Bool { job.idEstudiante == currentUserId }
    var isClient: Bool { (job.idCliente ?? task?.idCliente) == currentUserId }

    /// La última entrega manda: es la que se aprueba o devuelve.
    var latestDelivery: Delivery? { deliveries.value?.last }

    /// El backend solo acepta entregas en `EN_PROCESO` y sin otra esperando revisión.
    var canCreateDelivery: Bool {
        guard isStudent, job.enProceso, let deliveries = deliveries.value else { return false }
        return !deliveries.contains { $0.estadoEntrega == Domain.EstadoEntrega.enviada }
    }

    /// Le explica al estudiante por qué todavía no puede entregar.
    var deliveryNotice: String? {
        guard isStudent else { return nil }
        if job.estadoTrabajo == Domain.EstadoTrabajo.pendientePago {
            return "El cliente debe completar el pago. Podrás entregar apenas Pagadito lo confirme."
        }
        if job.enProceso, deliveries.value != nil, !canCreateDelivery {
            return "Entrega en revisión. Podrás enviar otra versión si el cliente solicita cambios."
        }
        return nil
    }

    /// El backend rechaza comentarios cuando el trabajo ya finalizó.
    var canCommentDeliveries: Bool { !job.finalizado }

    /// El cliente decide sobre una entrega que está esperando revisión.
    var canReviewDelivery: Bool {
        guard isClient, let latest = latestDelivery else { return false }
        return latest.estadoEntrega == Domain.EstadoEntrega.enviada
    }

    /// El backend calcula `puedePagar`; el cliente solo ve el botón si aplica.
    var canPay: Bool { isClient && (payment?.puedePagar ?? false) }

    /// Solo el estudiante confirma el efectivo, y solo después de que el cliente
    /// aprobó la entrega. `PaymentService.confirmCashReceipt` rechaza lo demás.
    var canConfirmCash: Bool {
        guard let payment, payment.esEfectivo else { return false }
        return isStudent
            && payment.estadoPago == Domain.EstadoPago.pagoExternoPendiente
            && job.estadoTrabajo == Domain.EstadoTrabajo.pagoEfectivoPendiente
    }

    /// En qué va el pago en efectivo, según quién mira.
    var cashNotice: String? {
        guard let payment, payment.esEfectivo else { return nil }
        if payment.estadoPago == Domain.EstadoPago.pagoExternoConfirmado {
            return "El estudiante confirmó que recibió el efectivo."
        }
        guard payment.estadoPago == Domain.EstadoPago.pagoExternoPendiente else { return nil }
        if canConfirmCash {
            return "Confirmá solo si ya tenés el dinero. T4KASH no retiene los pagos en efectivo."
        }
        if job.estadoTrabajo == Domain.EstadoTrabajo.pagoEfectivoPendiente {
            return "Esperando que el estudiante confirme que recibió el efectivo."
        }
        return "El efectivo se paga en persona al entregar el trabajo. T4KASH no retiene este dinero."
    }

    /// Un trabajo que nadie paga se cancela solo. Mientras Pagadito verifica no corre el plazo.
    var paymentDeadlineNotice: String? {
        guard job.estadoTrabajo == Domain.EstadoTrabajo.pendientePago,
              payment?.estadoPago != Domain.EstadoPago.pagoEnVerificacion,
              let limite = job.fechaLimitePago
        else { return nil }
        let fecha = DisplayFormatter.dateTime(limite)
        return isClient
            ? "Si no pagás antes del \(fecha), el trabajo se cancela."
            : "Si el cliente no paga antes del \(fecha), el trabajo se cancela."
    }

    /// Una entrega que nadie revisa se aprueba sola y libera el pago.
    var approvalDeadlineNotice: String? {
        guard let latest = latestDelivery,
              latest.estadoEntrega == Domain.EstadoEntrega.enviada,
              let limite = latest.fechaAprobacionAutomatica
        else { return nil }
        let fecha = DisplayFormatter.dateTime(limite)
        return isClient
            ? "Si no respondés antes del \(fecha), la entrega se aprueba sola y el pago se libera."
            : "Si el cliente no responde antes del \(fecha), tu pago se libera solo."
    }

    /// Lo que implica aprobar cambia con el método: en efectivo no hay fondos retenidos.
    var approveMessage: String {
        if payment?.esEfectivo == true {
            return "Al aprobar confirmás que entregaste el efectivo. El trabajo finalizará cuando "
                + "el estudiante confirme que lo recibió."
        }
        return "Al aprobar, el monto retenido pasa al balance disponible del estudiante. "
            + "Esta acción no se puede deshacer."
    }

    /// Una disputa solo tiene sentido con dinero comprometido.
    var canOpenDispute: Bool {
        guard let payment else { return false }
        guard isClient || isStudent else { return false }
        return payment.fondosRetenidos && !payment.enDisputa
    }

    /// El backend cancela solo si nadie puso dinero y todavía no hay entregas.
    var canCancelJob: Bool {
        guard isClient || isStudent else { return false }
        guard job.estadoTrabajo == Domain.EstadoTrabajo.pendientePago || job.enProceso else {
            return false
        }
        guard let deliveries = deliveries.value, deliveries.isEmpty else { return false }
        guard let payment else { return true }
        return Domain.EstadoPago.sinDinero.contains(payment.estadoPago)
    }

    var cancelJobMessage: String {
        let consecuencia = isClient
            ? "Le avisamos al estudiante. Nadie paga nada. Tu publicación también queda cancelada: "
                + "si todavía necesitás ayuda, vas a tener que publicar otra."
            : "Le avisamos al cliente. No se te paga nada y queda libre tu lugar para tomar otro trabajo."
        return consecuencia + " Esta acción no se puede deshacer."
    }

    /// `CancelJobRequest.motivo` admite hasta 300 caracteres. Lo ve la otra persona.
    static let maximumCancelReason = 300

    func cancelJob(motivo: String) async {
        let texto = String(
            motivo.trimmingCharacters(in: .whitespacesAndNewlines).prefix(Self.maximumCancelReason)
        )
        do {
            job = try await marketplace.cancelJob(
                id: job.idTrabajo,
                motivo: texto.isEmpty ? nil : texto
            )
            successMessage = "El trabajo quedó cancelado."
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
            // Si cambió por otro lado, la pantalla tiene que mostrar en qué quedó.
            if case .conflict = error as? APIError { await load() }
        }
    }

    func load() async {
        if deliveries.value == nil { deliveries = .loading }

        // El pago puede no existir todavía y los adjuntos dependen de permisos:
        // ninguno de los dos debe tumbar la pantalla.
        async let deliveriesRequest = marketplace.deliveries(jobId: job.idTrabajo)
        async let paymentRequest = try? await finance.payment(jobId: job.idTrabajo)
        async let attachmentsRequest = try? await attachmentsRepository.jobAttachments(
            jobId: job.idTrabajo
        )

        payment = (await paymentRequest) ?? payment ?? job.pago
        attachments = (await attachmentsRequest) ?? attachments

        do {
            let loaded = try await deliveriesRequest
            deliveries = .loaded(
                loaded.sorted { ($0.fechaEntrega ?? .distantPast) < ($1.fechaEntrega ?? .distantPast) }
            )
        } catch {
            if let message = deliveries.fail(with: error) { actionError = message }
        }

        // Refresca los datos del trabajo por si cambió de estado.
        if let refreshed = try? await marketplace.jobs()
            .first(where: { $0.idTrabajo == job.idTrabajo }) {
            job = refreshed
        }
        if task == nil {
            task = try? await marketplace.task(id: job.idTarea)
        }
        await loadRatings()
    }

    // MARK: - Calificaciones

    var myRating: JobRating? {
        ratings.value?.first { $0.idCalificador == currentUserId }
    }

    /// La que dejó la otra parte.
    var receivedRating: JobRating? {
        ratings.value?.first { $0.idCalificado == currentUserId }
    }

    /// Una por persona, y solo entre quienes participaron en el trabajo.
    var canRate: Bool {
        job.finalizado && (isClient || isStudent) && ratings.value != nil && myRating == nil
    }

    func loadRatings() async {
        guard job.finalizado else { return }
        if ratings.value == nil { ratings = .loading }
        do {
            ratings = .loaded(try await marketplace.ratings(jobId: job.idTrabajo))
        } catch {
            if let message = ratings.fail(with: error) { actionError = message }
        }
    }

    /// Devuelve el mensaje de error, para mostrarlo dentro de la hoja abierta.
    func submitRating(puntuacion: Int, comentario: String) async -> String? {
        let texto = comentario.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            let rating = try await marketplace.createRating(
                jobId: job.idTrabajo,
                puntuacion: puntuacion,
                comentario: texto.isEmpty ? nil : texto
            )
            ratings = .loaded([rating] + (ratings.value ?? []))
            successMessage = "Calificación enviada correctamente."
            return nil
        } catch {
            return ErrorPresenter.message(for: error)
        }
    }

    // MARK: - Pagos

    /// Abre el checkout de Pagadito. El backend devuelve la URL de la pasarela.
    func startCheckout() async {
        do {
            let checkout = try await finance.createCheckout(jobId: job.idTrabajo)
            guard let destination = WebDestination(checkout.checkoutUrl) else {
                actionError = "El proveedor devolvió una dirección de pago inválida."
                return
            }
            checkoutDestination = destination
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    /// Tras volver del navegador se consulta el estado real en el backend.
    func refreshPaymentAfterCheckout() async {
        guard let payment else { return }
        do {
            self.payment = try await finance.refreshPayment(id: payment.idPago)
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func refreshPayment() async {
        guard let payment else { return }
        do {
            self.payment = try await finance.refreshPayment(id: payment.idPago)
            successMessage = "Estado del pago actualizado."
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func confirmCashReceipt() async {
        do {
            payment = try await finance.confirmCashReceipt(jobId: job.idTrabajo)
            successMessage = "Confirmaste que recibiste el efectivo. El trabajo quedó finalizado."
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func openDispute(
        motivo: String,
        descripcion: String,
        solucion: Domain.SolucionDisputa
    ) async -> Bool {
        guard let payment else { return false }
        do {
            _ = try await finance.openDispute(
                paymentId: payment.idPago,
                motivo: motivo,
                descripcion: descripcion,
                solucion: solucion
            )
            successMessage = "Disputa abierta. Un administrador la revisará."
            await load()
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    // MARK: - Entregas

    func createDelivery(descripcion: String) async -> Bool {
        do {
            _ = try await marketplace.createDelivery(
                jobId: job.idTrabajo,
                descripcion: descripcion.trimmingCharacters(in: .whitespaces)
            )
            successMessage = "Entrega registrada. El cliente la revisará."
            await load()
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    func approveDelivery(_ delivery: Delivery) async {
        do {
            _ = try await marketplace.approveDelivery(id: delivery.idEntrega)
            successMessage = payment?.esEfectivo == true
                ? "Entrega aprobada. Falta que el estudiante confirme que recibió el efectivo."
                : "Entrega aprobada. El monto pasó al balance del estudiante."
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func requestChanges(_ delivery: Delivery, observacion: String) async -> Bool {
        do {
            _ = try await marketplace.requestDeliveryChanges(
                id: delivery.idEntrega,
                observacion: observacion.trimmingCharacters(in: .whitespaces)
            )
            successMessage = "Solicitaste cambios en la entrega."
            await load()
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    func comment(_ delivery: Delivery, comentario: String) async -> Bool {
        do {
            _ = try await marketplace.commentDelivery(
                id: delivery.idEntrega,
                comentario: comentario.trimmingCharacters(in: .whitespaces)
            )
            await load()
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    func uploadDeliveryAttachment(
        _ delivery: Delivery,
        prepared: PreparedAttachment
    ) async {
        do {
            _ = try await attachmentsRepository.uploadDeliveryAttachment(
                deliveryId: delivery.idEntrega,
                prepared
            )
            successMessage = "Archivo adjuntado a la entrega."
            await load()
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }
}
