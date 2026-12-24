package com.t4kash.api.marketplace.controller;

import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.identity.service.PublicProfileService;
import com.t4kash.api.identity.web.CurrentUser;
import com.t4kash.api.finance.dto.AcceptApplicationRequest;
import com.t4kash.api.marketplace.dto.ApplicationResponse;
import com.t4kash.api.marketplace.dto.CancelJobRequest;
import com.t4kash.api.marketplace.dto.CategoriaResponse;
import com.t4kash.api.marketplace.dto.CreateApplicationRequest;
import com.t4kash.api.marketplace.dto.CreateDeliveryCommentRequest;
import com.t4kash.api.marketplace.dto.CreateDeliveryRequest;
import com.t4kash.api.marketplace.dto.CreateRatingRequest;
import com.t4kash.api.marketplace.dto.CreateTaskRequest;
import com.t4kash.api.marketplace.dto.DeliveryResponse;
import com.t4kash.api.marketplace.dto.JobResponse;
import com.t4kash.api.marketplace.dto.QuickTaskResponse;
import com.t4kash.api.marketplace.dto.RatingResponse;
import com.t4kash.api.marketplace.dto.RequestDeliveryChangesRequest;
import com.t4kash.api.marketplace.dto.TaskResponse;
import com.t4kash.api.marketplace.service.ApplicationService;
import com.t4kash.api.marketplace.service.CalificacionService;
import com.t4kash.api.marketplace.service.DeliveryService;
import com.t4kash.api.marketplace.service.JobCancellationService;
import com.t4kash.api.marketplace.service.JobService;
import com.t4kash.api.marketplace.service.TaskLocationPolicy;
import com.t4kash.api.marketplace.service.TaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api")
@Tag(name = "Marketplace", description = "Oportunidades, postulaciones, trabajos asignados y entregas")
public class MarketplaceController {
    private final TaskService taskService;
    private final ApplicationService applicationService;
    private final JobService jobService;
    private final JobCancellationService cancellationService;
    private final DeliveryService deliveryService;
    private final CalificacionService calificacionService;
    private final TaskLocationPolicy locationPolicy;
    private final PublicProfileService profileService;

    public MarketplaceController(
            TaskService taskService,
            ApplicationService applicationService,
            JobService jobService,
            JobCancellationService cancellationService,
            DeliveryService deliveryService,
            CalificacionService calificacionService,
            PublicProfileService profileService,
            TaskLocationPolicy locationPolicy
    ) {
        this.taskService = taskService;
        this.applicationService = applicationService;
        this.jobService = jobService;
        this.cancellationService = cancellationService;
        this.deliveryService = deliveryService;
        this.calificacionService = calificacionService;
        this.locationPolicy = locationPolicy;
        this.profileService = profileService;
    }

    @GetMapping("/categories")
    @Operation(summary = "Listar categorias activas")
    public List<CategoriaResponse> listCategories() {
        return taskService.listCategories();
    }

    @GetMapping("/tasks")
    @Operation(summary = "Listar oportunidades")
    public List<TaskResponse> listTasks(
            @CurrentUser(required = false) AuthenticatedUserResponse viewer,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return locationPolicy.apply(enrichTasks(taskService.listTasks(page, size)), viewerId(viewer));
    }

    @GetMapping("/tasks/mine")
    @Operation(summary = "Listar mis oportunidades en cualquier estado")
    @SecurityRequirement(name = "bearerAuth")
    public List<TaskResponse> listMyTasks(
            @CurrentUser AuthenticatedUserResponse user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return enrichTasks(taskService.listMyTasks(user.idUsuario(), page, size));
    }

    @PostMapping("/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear oportunidad")
    @SecurityRequirement(name = "bearerAuth")
    public TaskResponse createTask(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @Valid @RequestBody CreateTaskRequest request
    ) {
        return enrichTask(taskService.createTask(user.idUsuario(), request));
    }

    @PutMapping("/tasks/{idTarea}")
    @Operation(summary = "Editar una oportunidad activa")
    @SecurityRequirement(name = "bearerAuth")
    public TaskResponse updateTask(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTarea,
            @Valid @RequestBody CreateTaskRequest request
    ) {
        return enrichTask(taskService.updateTask(user.idUsuario(), idTarea, request));
    }

    @DeleteMapping("/tasks/{idTarea}")
    @Operation(summary = "Cancelar una oportunidad activa")
    @SecurityRequirement(name = "bearerAuth")
    public TaskResponse cancelTask(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTarea
    ) {
        return enrichTask(taskService.cancelTask(user.idUsuario(), idTarea));
    }

    @GetMapping("/tasks/{idTarea}")
    @Operation(summary = "Obtener detalle de una oportunidad")
    public TaskResponse getTask(
            @CurrentUser(required = false) AuthenticatedUserResponse viewer,
            @PathVariable Integer idTarea
    ) {
        return locationPolicy.apply(enrichTask(taskService.getTask(idTarea)), viewerId(viewer));
    }

    @GetMapping("/quick-tasks/nearby")
    @Operation(summary = "Buscar tareas rapidas cercanas")
    @SecurityRequirement(name = "bearerAuth")
    public List<QuickTaskResponse> listNearbyQuickTasks(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @RequestParam double latitude,
            @RequestParam double longitude,
            @RequestParam(defaultValue = "1.0") double radiusKm
    ) {
        return enrichQuickTasks(
                taskService.listNearbyQuickTasks(
                        user.idUsuario(), latitude, longitude, radiusKm
                )
        );
    }

    @PostMapping("/quick-tasks/{idTarea}/claim")
    @Operation(summary = "Tomar una tarea rapida disponible")
    @SecurityRequirement(name = "bearerAuth")
    public JobResponse claimQuickTask(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTarea
    ) {
        return enrichJob(applicationService.claimQuickTask(user.idUsuario(), idTarea));
    }

    @GetMapping("/tasks/{idTarea}/applications")
    @Operation(summary = "Listar postulaciones de una oportunidad")
    @SecurityRequirement(name = "bearerAuth")
    public List<ApplicationResponse> listApplications(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTarea,
            @RequestParam(defaultValue = "0") int page,
            // 100 es el tope: quien no pagina recibe todo lo que se puede pedir de una vez.
            @RequestParam(defaultValue = "100") int size
    ) {
        return enrichApplications(
                applicationService.listApplications(user.idUsuario(), idTarea, page, size)
        );
    }

    @PostMapping("/tasks/{idTarea}/applications")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Postularse a una oportunidad")
    @SecurityRequirement(name = "bearerAuth")
    public ApplicationResponse applyToTask(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTarea,
            @Valid @RequestBody CreateApplicationRequest request
    ) {
        return enrichApplication(
                applicationService.applyToTask(user.idUsuario(), idTarea, request)
        );
    }

    @GetMapping("/applications/me")
    @Operation(summary = "Listar mis postulaciones")
    @SecurityRequirement(name = "bearerAuth")
    public List<ApplicationResponse> listMyApplications(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return enrichApplications(
                applicationService.listMyApplications(user.idUsuario(), page, size)
        );
    }

    @PostMapping("/applications/{idPostulacion}/accept")
    @Operation(summary = "Aceptar postulacion y crear trabajo asignado")
    @SecurityRequirement(name = "bearerAuth")
    public JobResponse acceptApplication(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idPostulacion,
            @Valid @RequestBody AcceptApplicationRequest request
    ) {
        return enrichJob(
                applicationService.acceptApplication(
                        user.idUsuario(), idPostulacion, request.metodoPago()
                )
        );
    }

    @PostMapping("/applications/{idPostulacion}/reject")
    @Operation(summary = "Rechazar postulacion")
    @SecurityRequirement(name = "bearerAuth")
    public ApplicationResponse rejectApplication(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idPostulacion
    ) {
        return enrichApplication(
                applicationService.rejectApplication(user.idUsuario(), idPostulacion)
        );
    }

    @PostMapping("/applications/{idPostulacion}/withdraw")
    @Operation(summary = "Retirar mi postulacion pendiente")
    @SecurityRequirement(name = "bearerAuth")
    public ApplicationResponse withdrawApplication(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @PathVariable Integer idPostulacion
    ) {
        return enrichApplication(
                applicationService.withdrawApplication(user.idUsuario(), idPostulacion)
        );
    }

    @GetMapping("/jobs")
    @Operation(summary = "Listar trabajos asignados")
    @SecurityRequirement(name = "bearerAuth")
    public List<JobResponse> listJobs(
            @CurrentUser AuthenticatedUserResponse user,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size
    ) {
        return enrichJobs(jobService.listJobs(user.idUsuario(), page, size));
    }

    @PostMapping("/jobs/{idTrabajo}/cancel")
    @Operation(summary = "Cancelar un trabajo sin pagar y sin entregas")
    @SecurityRequirement(name = "bearerAuth")
    public JobResponse cancelJob(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer idTrabajo,
            @Valid @RequestBody(required = false) CancelJobRequest request
    ) {
        return enrichJob(cancellationService.cancel(
                user.idUsuario(), idTrabajo, request == null ? null : request.motivo()
        ));
    }

    @GetMapping("/jobs/{idTrabajo}/deliveries")
    @Operation(summary = "Listar entregas de un trabajo")
    @SecurityRequirement(name = "bearerAuth")
    public List<DeliveryResponse> listDeliveries(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer idTrabajo
    ) {
        return deliveryService.listDeliveries(user.idUsuario(), idTrabajo);
    }

    @PostMapping("/jobs/{idTrabajo}/deliveries")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Enviar entrega de trabajo")
    @SecurityRequirement(name = "bearerAuth")
    public DeliveryResponse createDelivery(
            @CurrentUser(role = "ESTUDIANTE") AuthenticatedUserResponse user,
            @PathVariable Integer idTrabajo,
            @Valid @RequestBody CreateDeliveryRequest request
    ) {
        return deliveryService.createDelivery(user.idUsuario(), idTrabajo, request);
    }

    @PostMapping("/deliveries/{idEntrega}/approve")
    @Operation(summary = "Aprobar entrega")
    @SecurityRequirement(name = "bearerAuth")
    public DeliveryResponse approveDelivery(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idEntrega
    ) {
        return deliveryService.approveDelivery(user.idUsuario(), idEntrega);
    }

    @GetMapping("/jobs/{idTrabajo}/ratings")
    @Operation(summary = "Listar calificaciones de un trabajo")
    @SecurityRequirement(name = "bearerAuth")
    public List<RatingResponse> listRatings(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer idTrabajo
    ) {
        return enrichRatings(calificacionService.listarPorTrabajo(user.idUsuario(), idTrabajo));
    }

    @PostMapping("/jobs/{idTrabajo}/ratings")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Calificar un trabajo finalizado")
    @SecurityRequirement(name = "bearerAuth")
    public RatingResponse createRating(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer idTrabajo,
            @Valid @RequestBody CreateRatingRequest request
    ) {
        return enrichRating(calificacionService.crear(user.idUsuario(), idTrabajo, request));
    }

    @PostMapping("/deliveries/{idEntrega}/request-changes")
    @Operation(summary = "Solicitar correcciones sobre una entrega")
    @SecurityRequirement(name = "bearerAuth")
    public DeliveryResponse requestDeliveryChanges(
            @CurrentUser(role = "CLIENTE") AuthenticatedUserResponse user,
            @PathVariable Integer idEntrega,
            @Valid @RequestBody RequestDeliveryChangesRequest request
    ) {
        return deliveryService.requestChanges(user.idUsuario(), idEntrega, request);
    }

    @PostMapping("/deliveries/{idEntrega}/comments")
    @Operation(summary = "Comentar en el historial de una entrega")
    @SecurityRequirement(name = "bearerAuth")
    public DeliveryResponse commentDelivery(
            @CurrentUser AuthenticatedUserResponse user,
            @PathVariable Integer idEntrega,
            @Valid @RequestBody CreateDeliveryCommentRequest request
    ) {
        return deliveryService.addComment(user.idUsuario(), idEntrega, request);
    }

    private Integer viewerId(AuthenticatedUserResponse viewer) {
        return viewer == null ? null : viewer.idUsuario();
    }

    private List<TaskResponse> enrichTasks(List<TaskResponse> tasks) {
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(
                tasks.stream().map(TaskResponse::idCliente).toList()
        );
        return tasks.stream()
                .map(task -> task.withClient(identities.get(task.idCliente())))
                .toList();
    }

    private TaskResponse enrichTask(TaskResponse task) {
        return task.withClient(profileService.getIdentity(task.idCliente()));
    }

    private List<QuickTaskResponse> enrichQuickTasks(List<QuickTaskResponse> tasks) {
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(
                tasks.stream().map(task -> task.tarea().idCliente()).toList()
        );
        return tasks.stream()
                .map(task -> task.withClient(identities.get(task.tarea().idCliente())))
                .map(QuickTaskResponse::withApproximateLocation)
                .toList();
    }

    private List<ApplicationResponse> enrichApplications(
            List<ApplicationResponse> applications
    ) {
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(
                applications.stream().map(ApplicationResponse::idEstudiante).toList()
        );
        return applications.stream()
                .map(application -> application.withStudent(
                        identities.get(application.idEstudiante())
                ))
                .toList();
    }

    private ApplicationResponse enrichApplication(ApplicationResponse application) {
        return application.withStudent(
                profileService.getIdentity(application.idEstudiante())
        );
    }

    private List<JobResponse> enrichJobs(List<JobResponse> jobs) {
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(
                jobs.stream()
                        .flatMap(job -> Stream.of(job.idEstudiante(), job.idCliente()))
                        .toList()
        );
        return jobs.stream()
                .map(job -> job.withParticipants(
                        identities.get(job.idEstudiante()),
                        identities.get(job.idCliente())
                ))
                .toList();
    }

    private JobResponse enrichJob(JobResponse job) {
        return enrichJobs(List.of(job)).getFirst();
    }

    private List<RatingResponse> enrichRatings(List<RatingResponse> ratings) {
        Map<Integer, PublicIdentityResponse> identities = profileService.getIdentities(
                ratings.stream().map(RatingResponse::idCalificador).toList()
        );
        return ratings.stream()
                .map(rating -> rating.withCalificador(identities.get(rating.idCalificador())))
                .toList();
    }

    private RatingResponse enrichRating(RatingResponse rating) {
        return rating.withCalificador(profileService.getIdentity(rating.idCalificador()));
    }
}
