import Foundation
import Observation

/// Detalle de una oportunidad: datos, adjuntos, postulación y acciones del dueño.
@MainActor
@Observable
final class TaskDetailViewModel {
    private let marketplace: MarketplaceRepository
    private let attachmentsRepository: AttachmentRepository
    private let moderation: ModerationRepository
    private let currentUserId: Int

    let taskId: Int

    init(
        taskId: Int,
        marketplace: MarketplaceRepository,
        attachments: AttachmentRepository,
        moderation: ModerationRepository,
        currentUserId: Int
    ) {
        self.taskId = taskId
        self.marketplace = marketplace
        self.attachmentsRepository = attachments
        self.moderation = moderation
        self.currentUserId = currentUserId
    }

    private(set) var state: LoadState<TaskItem> = .idle
    private(set) var attachments: [Attachment] = []
    private(set) var myApplication: Application?
    private(set) var categories: [Category] = []

    var actionError: String?
    var successMessage: String?

    var task: TaskItem? { state.value }

    /// El dueño de la tarea gestiona postulaciones; el resto puede postular.
    var isOwner: Bool { task?.idCliente == currentUserId }

    /// El backend solo envía la ubicación exacta al dueño y al estudiante
    /// asignado; al resto le redondea las coordenadas (`TaskLocationPolicy`).
    var canSeeExactLocation: Bool {
        isOwner || myApplication?.estadoPostulacion == Domain.EstadoPostulacion.aceptada
    }

    var canApply: Bool {
        guard let task, !isOwner else { return false }
        guard task.estaPublicada, !task.esTareaRapida else { return false }
        guard let myApplication else { return true }
        return Domain.EstadoPostulacion.permiteReintento.contains(myApplication.estadoPostulacion)
            && remainingAttempts > 0
    }

    /// El backend permite hasta 3 intentos por tarea (`ck_postulaciones_numero_intento`).
    var remainingAttempts: Int {
        max(0, Domain.EstadoPostulacion.maximoIntentos - (myApplication?.numeroIntento ?? 0))
    }

    /// Hasta que el cliente elija, el estudiante puede echarse atrás.
    var canWithdrawApplication: Bool { myApplication?.estaPendiente ?? false }

    var withdrawMessage: String {
        let reintento = switch remainingAttempts {
        case 0: "Era tu último intento: no vas a poder postularte de nuevo."
        case 1: "Podés volver a postularte una vez más mientras siga abierta."
        default: "Podés volver a postularte hasta \(remainingAttempts) veces mientras siga abierta."
        }
        return "El cliente ya no te va a poder elegir. " + reintento
    }

    var categoryName: String {
        guard let task else { return "" }
        return categories.first { $0.idCategoria == task.idCategoria }?.nombreCategoria
            ?? "Categoría"
    }

    func load() async {
        if state.value == nil { state = .loading }
        do {
            async let taskRequest = marketplace.task(id: taskId)
            async let attachmentsRequest = attachmentsRepository.taskAttachments(taskId: taskId)
            async let applicationsRequest = marketplace.myApplications()
            async let categoriesRequest = marketplace.categories()

            let loadedTask = try await taskRequest
            state = .loaded(loadedTask)

            // Los complementos no deben tumbar la pantalla si fallan por permisos.
            // Si fallan al refrescar, se conserva lo que ya se había cargado.
            attachments = (try? await attachmentsRequest) ?? attachments
            categories = (try? await categoriesRequest) ?? categories
            let applications = try? await applicationsRequest
            if let applications {
                // Cada intento es una postulación aparte: manda el último.
                myApplication = applications
                    .filter { $0.idTarea == taskId }
                    .max { ($0.numeroIntento ?? 0) < ($1.numeroIntento ?? 0) }
            }
        } catch {
            if let message = state.fail(with: error) { actionError = message }
        }
    }

    /// Envía una postulación. Devuelve `true` si el backend la aceptó.
    func apply(mensaje: String, precio: Decimal?) async -> Bool {
        do {
            let trimmed = mensaje.trimmingCharacters(in: .whitespaces)
            myApplication = try await marketplace.apply(
                taskId: taskId,
                mensaje: trimmed.isEmpty ? nil : trimmed,
                precioPropuesto: precio
            )
            successMessage = "Postulación enviada. El cliente la revisará pronto."
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    func withdrawApplication() async {
        guard let application = myApplication else { return }
        do {
            myApplication = try await marketplace.withdrawApplication(id: application.idPostulacion)
            successMessage = "Retiraste tu postulación."
        } catch {
            actionError = ErrorPresenter.message(for: error)
            // Puede que el cliente ya haya decidido: hay que mostrar en qué quedó.
            if case .conflict = error as? APIError { await load() }
        }
    }

    /// Cancela la tarea (solo el dueño). El backend la marca `CANCELADA`.
    func cancelTask() async -> TaskItem? {
        do {
            let cancelled = try await marketplace.cancelTask(id: taskId)
            state = .loaded(cancelled)
            successMessage = "La oportunidad fue cancelada."
            return cancelled
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return nil
        }
    }

    /// Reclama una tarea rápida: asignación inmediata al primero que llega.
    func claimQuickTask() async -> Job? {
        do {
            let job = try await marketplace.claimQuickTask(id: taskId)
            successMessage = "Reclamaste la tarea. Coordina la entrega con el cliente."
            await load()
            return job
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return nil
        }
    }

    func uploadAttachment(_ prepared: PreparedAttachment) async {
        do {
            let uploaded = try await attachmentsRepository.uploadTaskAttachment(
                taskId: taskId,
                prepared
            )
            attachments.append(uploaded)
            successMessage = "Archivo adjuntado."
        } catch {
            actionError = ErrorPresenter.message(for: error)
        }
    }

    func report(categoria: Domain.CategoriaReporte, descripcion: String) async -> Bool {
        do {
            let trimmed = descripcion.trimmingCharacters(in: .whitespaces)
            _ = try await moderation.reportTask(
                taskId: taskId,
                categoria: categoria,
                descripcion: trimmed.isEmpty ? nil : trimmed
            )
            successMessage = "Gracias. Un moderador revisará el reporte."
            return true
        } catch {
            actionError = ErrorPresenter.message(for: error)
            return false
        }
    }

    func apply(updated task: TaskItem) {
        state = .loaded(task)
    }
}
