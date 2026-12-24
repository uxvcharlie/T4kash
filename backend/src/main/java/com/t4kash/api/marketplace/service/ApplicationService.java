package com.t4kash.api.marketplace.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.ConversationService;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.AccountNotVerifiedException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.finance.dto.PaymentResponse;
import com.t4kash.api.finance.service.PaymentService;
import com.t4kash.api.identity.service.IdentityVerificationPolicyService;
import com.t4kash.api.marketplace.dto.ApplicationResponse;
import com.t4kash.api.marketplace.dto.CreateApplicationRequest;
import com.t4kash.api.marketplace.dto.JobResponse;
import com.t4kash.api.marketplace.entity.Postulacion;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import com.t4kash.api.marketplace.repository.ApplicationKeysProjection;
import com.t4kash.api.marketplace.repository.PostulacionRepository;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import com.t4kash.api.marketplace.repository.UsuarioEstudianteRepository;
import com.t4kash.api.moderation.service.UserBlockService;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Gestiona el ciclo de las postulaciones, desde su creacion hasta su
 * aceptacion o rechazo y la asignacion resultante. Delega en TaskService las
 * consultas y validaciones de propiedad para no duplicar reglas.
 */
@Service
public class ApplicationService {
    private static final String ESTADO_TAREA_PUBLICADA = "PUBLICADA";
    private static final String ESTADO_TAREA_ASIGNADA = "ASIGNADA";
    private static final String ESTADO_POSTULACION_PENDIENTE = "PENDIENTE";
    private static final String ESTADO_POSTULACION_ACEPTADA = "ACEPTADA";
    private static final String ESTADO_POSTULACION_RECHAZADA = "RECHAZADA";
    private static final String ESTADO_POSTULACION_RETIRADA = "RETIRADA";
    private static final String ESTADO_POSTULACION_CANCELADA_LIMITE = "CANCELADA_LIMITE";
    private static final String ESTADO_POSTULACION_CANCELADA_TAREA = "CANCELADA_TAREA";
    private static final String ESTADO_TRABAJO_EN_PROCESO = "EN_PROCESO";
    private static final String ESTADO_TRABAJO_PENDIENTE_PAGO = "PENDIENTE_PAGO";
    /** Trabajos que ocupan uno de los cupos del estudiante. */
    private static final Set<String> ACTIVE_JOB_STATES = Set.of(
            ESTADO_TRABAJO_EN_PROCESO,
            ESTADO_TRABAJO_PENDIENTE_PAGO,
            PaymentService.JOB_CASH_CONFIRMATION_PENDING
    );
    private static final int MAX_ACTIVE_JOBS = 2;
    private static final int MAX_APPLICATION_ATTEMPTS = 3;

    private final PostulacionRepository postulacionRepository;
    private final TrabajoAsignadoRepository trabajoRepository;
    private final UsuarioEstudianteRepository estudianteRepository;
    private final TaskService taskService;
    private final ConversationService conversationService;
    private final NotificationService notificationService;
    private final PaymentService paymentService;
    private final IdentityVerificationPolicyService identityVerificationPolicy;
    private final UserBlockService userBlockService;

    @Autowired
    public ApplicationService(
            PostulacionRepository postulacionRepository,
            TrabajoAsignadoRepository trabajoRepository,
            UsuarioEstudianteRepository estudianteRepository,
            TaskService taskService,
            ConversationService conversationService,
            NotificationService notificationService,
            PaymentService paymentService,
            IdentityVerificationPolicyService identityVerificationPolicy,
            UserBlockService userBlockService
    ) {
        this.postulacionRepository = postulacionRepository;
        this.trabajoRepository = trabajoRepository;
        this.estudianteRepository = estudianteRepository;
        this.taskService = taskService;
        this.conversationService = conversationService;
        this.notificationService = notificationService;
        this.paymentService = paymentService;
        this.identityVerificationPolicy = identityVerificationPolicy;
        this.userBlockService = userBlockService;
    }

    public ApplicationService(
            PostulacionRepository postulacionRepository,
            TrabajoAsignadoRepository trabajoRepository,
            UsuarioEstudianteRepository estudianteRepository,
            TaskService taskService,
            ConversationService conversationService,
            NotificationService notificationService
    ) {
        this(
                postulacionRepository, trabajoRepository, estudianteRepository,
                taskService, conversationService, notificationService, null, null, null
        );
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listApplications(
            Integer currentUserId,
            Integer idTarea,
            int page,
            int size
    ) {
        Tarea tarea = taskService.findTaskEntity(idTarea);
        taskService.requireTaskOwner(tarea, currentUserId);
        return postulacionRepository
                .findByIdTareaOrderByFechaPostulacionDescIdPostulacionDesc(
                        idTarea,
                        PaginationSupport.page(page, size)
                )
                .stream()
                .map(ApplicationResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ApplicationResponse> listMyApplications(Integer currentUserId, int page, int size) {
        return postulacionRepository
                .findByIdEstudianteOrderByFechaPostulacionDescIdPostulacionDesc(
                        currentUserId,
                        PaginationSupport.page(page, size)
                )
                .stream()
                .map(ApplicationResponse::fromEntity)
                .toList();
    }

    @Transactional(noRollbackFor = ResourceConflictException.class)
    public ApplicationResponse applyToTask(
            Integer currentUserId,
            Integer idTarea,
            CreateApplicationRequest request
    ) {
        Tarea tarea = taskService.findTaskEntity(idTarea);
        if (taskService.closeExpiredTask(tarea, LocalDateTime.now())) {
            throw new ResourceConflictException(
                    "El plazo para postularse a esta tarea ya terminó."
            );
        }
        if (!ESTADO_TAREA_PUBLICADA.equals(tarea.getEstadoTarea())) {
            throw new ResourceConflictException("La tarea ya no recibe postulaciones.");
        }
        if (TaskService.TIPO_TAREA_RAPIDA.equalsIgnoreCase(tarea.getTipoOportunidad())) {
            throw new ResourceConflictException(
                    "Las tareas rápidas se toman directamente desde el radar."
            );
        }
        if (tarea.getIdCliente().equals(currentUserId)) {
            throw new ResourceConflictException("No podés postularte a tu propia tarea.");
        }
        requireNoBlockBetween(currentUserId, tarea.getIdCliente());
        if (!estudianteRepository.existsById(currentUserId)) {
            throw new ForbiddenOperationException(
                    "Tu cuenta no tiene un perfil estudiantil activo."
            );
        }
        if (activeJobs(currentUserId) >= MAX_ACTIVE_JOBS) {
            throw new ResourceConflictException(
                    "Ya tenés dos trabajos en proceso. Terminá uno antes de postularte."
            );
        }
        Postulacion previous = postulacionRepository
                .findFirstByIdTareaAndIdEstudianteOrderByNumeroIntentoDesc(
                        idTarea,
                        currentUserId
                )
                .orElse(null);
        int attemptNumber = nextAttemptNumber(previous);

        Postulacion postulacion = new Postulacion();
        postulacion.setIdTarea(idTarea);
        postulacion.setIdEstudiante(currentUserId);
        postulacion.setMensaje(request.mensaje());
        // Sin precio propio, el estudiante acepta el presupuesto publicado en este momento:
        // si el cliente lo edita despues, esta postulacion conserva el que vio.
        postulacion.setPrecioPropuesto(
                request.precioPropuesto() == null
                        ? tarea.getPresupuesto()
                        : request.precioPropuesto()
        );
        postulacion.setFechaPostulacion(LocalDateTime.now());
        postulacion.setEstadoPostulacion(ESTADO_POSTULACION_PENDIENTE);
        postulacion.setNumeroIntento(attemptNumber);

        Postulacion savedApplication = postulacionRepository.save(postulacion);
        notificationService.create(
                tarea.getIdCliente(),
                "Nueva postulación",
                "Recibiste una postulación para " + tarea.getTitulo() + ".",
                TipoNotificacion.POSTULACION,
                idTarea
        );
        return ApplicationResponse.fromEntity(savedApplication);
    }

    @Transactional
    public JobResponse claimQuickTask(Integer currentUserId, Integer idTarea) {
        Tarea tarea = taskService.findTaskEntityForUpdate(idTarea);
        LocalDateTime now = LocalDateTime.now();
        if (taskService.closeExpiredTask(tarea, now)) {
            throw new ResourceConflictException("Esta tarea rápida ya venció.");
        }
        if (!TaskService.TIPO_TAREA_RAPIDA.equalsIgnoreCase(tarea.getTipoOportunidad())) {
            throw new ResourceConflictException("Esa oportunidad no es una tarea rápida.");
        }
        if (!ESTADO_TAREA_PUBLICADA.equals(tarea.getEstadoTarea())) {
            throw new ResourceConflictException("Otra persona ya tomó esta tarea rápida.");
        }
        if (tarea.getIdCliente().equals(currentUserId)) {
            throw new ResourceConflictException("No podés tomar tu propia tarea.");
        }
        requireNoBlockBetween(currentUserId, tarea.getIdCliente());
        estudianteRepository.findByIdForUpdate(currentUserId)
                .orElseThrow(() -> new ForbiddenOperationException(
                        "Tu cuenta no tiene un perfil estudiantil activo."
                ));
        if (activeJobs(currentUserId) >= MAX_ACTIVE_JOBS) {
            throw new ResourceConflictException(
                    "Ya tenés dos trabajos en proceso. Terminá uno antes de tomar otra tarea."
            );
        }
        if (trabajoRepository.findByIdTarea(idTarea).isPresent()) {
            throw new ResourceConflictException("Otra persona ya tomó esta tarea rápida.");
        }
        requireVerifiedAssignmentParticipants(
                currentUserId,
                tarea.getIdCliente(),
                "tomar una tarea rápida"
        );

        Postulacion postulacion = new Postulacion();
        postulacion.setIdTarea(idTarea);
        postulacion.setIdEstudiante(currentUserId);
        postulacion.setMensaje("Tarea rápida tomada desde el radar.");
        postulacion.setPrecioPropuesto(tarea.getPresupuesto());
        postulacion.setFechaPostulacion(now);
        postulacion.setEstadoPostulacion(ESTADO_POSTULACION_ACEPTADA);
        postulacion.setNumeroIntento(1);
        Postulacion savedApplication = postulacionRepository.save(postulacion);

        tarea.setEstadoTarea(ESTADO_TAREA_ASIGNADA);
        taskService.save(tarea);

        TrabajoAsignado trabajo = new TrabajoAsignado();
        trabajo.setIdTarea(idTarea);
        trabajo.setIdEstudiante(currentUserId);
        trabajo.setFechaInicio(now);
        trabajo.setFechaEntregaEsperada(
                now.plusHours(TaskService.HORAS_ENTREGA_TAREA_RAPIDA)
        );
        trabajo.setEstadoTrabajo(ESTADO_TRABAJO_EN_PROCESO);
        TrabajoAsignado savedJob = trabajoRepository.save(trabajo);

        rejectRemainingApplications(savedApplication);
        if (activeJobs(currentUserId) >= MAX_ACTIVE_JOBS) {
            cancelPendingApplicationsForLimit(
                    currentUserId,
                    savedApplication.getIdPostulacion()
            );
        }
        conversationService.ensureForAcceptedApplication(savedApplication, savedJob);
        notificationService.create(
                tarea.getIdCliente(),
                "Tarea rápida tomada",
                "Un estudiante tomó " + tarea.getTitulo() + ".",
                TipoNotificacion.TRABAJO,
                savedJob.getIdTrabajo()
        );
        notificationService.create(
                currentUserId,
                "Tarea rápida asignada",
                "Ya podés coordinar y completar " + tarea.getTitulo() + ".",
                TipoNotificacion.TRABAJO,
                savedJob.getIdTrabajo()
        );

        JobResponse response = JobResponse.fromEntity(savedJob, tarea);
        if (paymentService == null) {
            return response;
        }
        PaymentResponse payment = paymentService.createForAcceptedApplication(
                savedJob,
                tarea,
                savedApplication,
                PaymentService.METHOD_CASH
        );
        return response.withPayment(payment);
    }

    @Transactional
    public JobResponse acceptApplication(Integer currentUserId, Integer idPostulacion) {
        return acceptApplication(currentUserId, idPostulacion, PaymentService.METHOD_PAGADITO);
    }

    @Transactional
    public JobResponse acceptApplication(
            Integer currentUserId,
            Integer idPostulacion,
            String paymentMethod
    ) {
        // Se bloquea en el mismo orden que al tomar una tarea rapida: tarea, estudiante y
        // postulacion. Asi una postulacion no se retira ni se acepta dos veces a la vez.
        ApplicationKeysProjection keys = postulacionRepository.findKeysByIdPostulacion(idPostulacion)
                .orElseThrow(this::applicationNotFound);
        Tarea tarea = taskService.findTaskEntityForUpdate(keys.getIdTarea());
        taskService.requireTaskOwner(tarea, currentUserId);
        estudianteRepository.findByIdForUpdate(keys.getIdEstudiante())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "El perfil estudiantil indicado no existe."
                ));
        Postulacion postulacion = findApplicationForUpdate(idPostulacion);
        if (!ESTADO_POSTULACION_PENDIENTE.equals(postulacion.getEstadoPostulacion())) {
            throw new ResourceConflictException("Solo se pueden aceptar postulaciones pendientes.");
        }
        requireNoBlockBetween(currentUserId, postulacion.getIdEstudiante());
        if (trabajoRepository.findByIdTarea(postulacion.getIdTarea()).isPresent()) {
            throw new ResourceConflictException("Esta tarea ya tiene un trabajo asignado.");
        }
        long currentJobs = activeJobs(postulacion.getIdEstudiante());
        if (currentJobs >= MAX_ACTIVE_JOBS) {
            throw new ResourceConflictException(
                    "El estudiante ya llegó al límite de dos trabajos en proceso."
            );
        }
        requireVerifiedAssignmentParticipants(
                postulacion.getIdEstudiante(),
                currentUserId,
                "aceptar una postulación"
        );

        postulacion.setEstadoPostulacion(ESTADO_POSTULACION_ACEPTADA);
        tarea.setEstadoTarea(ESTADO_TAREA_ASIGNADA);

        TrabajoAsignado trabajo = new TrabajoAsignado();
        trabajo.setIdTarea(postulacion.getIdTarea());
        trabajo.setIdEstudiante(postulacion.getIdEstudiante());
        trabajo.setFechaInicio(LocalDateTime.now());
        trabajo.setFechaEntregaEsperada(tarea.getFechaLimite());
        boolean protectedPayment = !PaymentService.METHOD_CASH.equalsIgnoreCase(paymentMethod);
        trabajo.setEstadoTrabajo(
                protectedPayment ? ESTADO_TRABAJO_PENDIENTE_PAGO : ESTADO_TRABAJO_EN_PROCESO
        );

        taskService.save(tarea);
        postulacionRepository.save(postulacion);
        rejectRemainingApplications(postulacion);
        TrabajoAsignado savedJob = trabajoRepository.save(trabajo);
        if (currentJobs + 1 >= MAX_ACTIVE_JOBS) {
            cancelPendingApplicationsForLimit(
                    postulacion.getIdEstudiante(),
                    postulacion.getIdPostulacion()
            );
        }
        conversationService.ensureForAcceptedApplication(
                postulacion,
                savedJob
        );
        notificationService.create(
                postulacion.getIdEstudiante(),
                "Postulación aceptada",
                "Fuiste seleccionado para " + tarea.getTitulo() + ".",
                TipoNotificacion.TRABAJO,
                savedJob.getIdTrabajo()
        );
        JobResponse response = JobResponse.fromEntity(savedJob, tarea);
        if (paymentService == null) {
            return response;
        }
        PaymentResponse payment = paymentService.createForAcceptedApplication(
                savedJob,
                tarea,
                postulacion,
                paymentMethod
        );
        return response.withPayment(payment);
    }

    @Transactional
    public ApplicationResponse rejectApplication(Integer currentUserId, Integer idPostulacion) {
        Postulacion postulacion = findApplicationForUpdate(idPostulacion);
        Tarea tarea = taskService.findTaskEntity(postulacion.getIdTarea());
        taskService.requireTaskOwner(tarea, currentUserId);
        if (!ESTADO_POSTULACION_PENDIENTE.equals(postulacion.getEstadoPostulacion())) {
            throw new ResourceConflictException("Solo se pueden rechazar postulaciones pendientes.");
        }
        postulacion.setEstadoPostulacion(ESTADO_POSTULACION_RECHAZADA);
        Postulacion savedApplication = postulacionRepository.save(postulacion);
        notificationService.create(
                postulacion.getIdEstudiante(),
                "Postulación no seleccionada",
                "Tu postulación para " + tarea.getTitulo() + " fue rechazada.",
                TipoNotificacion.POSTULACION,
                tarea.getIdTarea()
        );
        return ApplicationResponse.fromEntity(savedApplication);
    }

    @Transactional
    public ApplicationResponse withdrawApplication(Integer currentUserId, Integer idPostulacion) {
        Postulacion postulacion = findApplicationForUpdate(idPostulacion);
        if (!postulacion.getIdEstudiante().equals(currentUserId)) {
            throw new ForbiddenOperationException("Solo podés retirar tus propias postulaciones.");
        }
        if (!ESTADO_POSTULACION_PENDIENTE.equals(postulacion.getEstadoPostulacion())) {
            throw new ResourceConflictException("Solo podés retirar postulaciones pendientes.");
        }
        postulacion.setEstadoPostulacion(ESTADO_POSTULACION_RETIRADA);
        return ApplicationResponse.fromEntity(postulacionRepository.save(postulacion));
    }

    private Postulacion findApplicationForUpdate(Integer idPostulacion) {
        return postulacionRepository.findByIdForUpdate(idPostulacion)
                .orElseThrow(this::applicationNotFound);
    }

    private ResourceNotFoundException applicationNotFound() {
        return new ResourceNotFoundException("No encontramos esa postulación.");
    }

    private void rejectRemainingApplications(Postulacion acceptedApplication) {
        List<Postulacion> remainingApplications =
                postulacionRepository
                        .findByIdTareaAndEstadoPostulacionAndIdPostulacionNot(
                                acceptedApplication.getIdTarea(),
                                ESTADO_POSTULACION_PENDIENTE,
                                acceptedApplication.getIdPostulacion()
                        );
        remainingApplications.forEach(application ->
                application.setEstadoPostulacion(ESTADO_POSTULACION_RECHAZADA)
        );
        postulacionRepository.saveAll(remainingApplications);
    }

    private void cancelPendingApplicationsForLimit(
            Integer studentId,
            Integer acceptedApplicationId
    ) {
        List<Postulacion> pending = postulacionRepository
                .findByIdEstudianteAndEstadoPostulacion(
                        studentId,
                        ESTADO_POSTULACION_PENDIENTE
                );
        pending.stream()
                .filter(item -> !item.getIdPostulacion().equals(acceptedApplicationId))
                .forEach(item ->
                        item.setEstadoPostulacion(ESTADO_POSTULACION_CANCELADA_LIMITE)
                );
        postulacionRepository.saveAll(pending);
    }

    private int nextAttemptNumber(Postulacion previous) {
        if (previous == null) {
            return 1;
        }
        if (ESTADO_POSTULACION_PENDIENTE.equals(previous.getEstadoPostulacion())) {
            throw new ResourceConflictException(
                    "Ya tenés una postulación pendiente para esta tarea."
            );
        }
        if (ESTADO_POSTULACION_ACEPTADA.equals(previous.getEstadoPostulacion())) {
            throw new ResourceConflictException(
                    "Tu postulación para esta tarea ya fue aceptada."
            );
        }
        if (ESTADO_POSTULACION_CANCELADA_TAREA.equals(
                previous.getEstadoPostulacion()
        )) {
            throw new ResourceConflictException("La tarea fue cancelada.");
        }
        int nextAttempt = previous.getNumeroIntento() + 1;
        if (nextAttempt > MAX_APPLICATION_ATTEMPTS) {
            throw new ResourceConflictException(
                    "Ya usaste los tres intentos permitidos para esta tarea."
            );
        }
        return nextAttempt;
    }

    private void requireNoBlockBetween(Integer oneUserId, Integer otherUserId) {
        if (userBlockService != null) {
            userBlockService.requireNoBlockBetween(oneUserId, otherUserId);
        }
    }

    private long activeJobs(Integer studentId) {
        return trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(studentId, ACTIVE_JOB_STATES);
    }

    private void requireVerifiedAssignmentParticipants(
            Integer studentId,
            Integer clientId,
            String clientAction
    ) {
        if (identityVerificationPolicy == null) {
            return;
        }
        identityVerificationPolicy.requireApproved(clientId, clientAction);
        if (!identityVerificationPolicy.isApproved(studentId)) {
            throw new AccountNotVerifiedException(
                    "El estudiante debe verificar su identidad desde Perfil antes de ser asignado."
            );
        }
    }
}
