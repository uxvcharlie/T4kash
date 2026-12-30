package com.t4kash.api.marketplace.service;

import com.t4kash.api.communication.entity.TipoNotificacion;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.finance.dto.PaymentResponse;
import com.t4kash.api.finance.entity.Pago;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.finance.service.PaymentService;
import com.t4kash.api.marketplace.dto.JobResponse;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import com.t4kash.api.marketplace.repository.EntregaRepository;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cancela un trabajo asignado mientras el dinero no se movio y no hay entregas. */
@Service
public class JobCancellationService {
    private static final String JOB_CANCELLED = "CANCELADO";
    private static final String TASK_CANCELLED = "CANCELADA";
    private static final String UNPAID_TITLE = "Trabajo cancelado por falta de pago";
    /** Si el servidor estuvo dormido y se juntaron mas, siguen en la proxima vuelta. */
    private static final Pageable BATCH = PageRequest.of(0, 100);
    private static final Set<String> CANCELLABLE_JOB_STATES = Set.of("PENDIENTE_PAGO", "EN_PROCESO");

    private final TrabajoAsignadoRepository jobRepository;
    private final EntregaRepository deliveryRepository;
    private final PagoRepository paymentRepository;
    private final JobService jobService;
    private final TaskService taskService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final DeadlinePolicy deadlinePolicy;
    private final TransactionTemplate transactions;

    public JobCancellationService(
            TrabajoAsignadoRepository jobRepository,
            EntregaRepository deliveryRepository,
            PagoRepository paymentRepository,
            JobService jobService,
            TaskService taskService,
            PaymentService paymentService,
            NotificationService notificationService,
            AuditService auditService,
            DeadlinePolicy deadlinePolicy,
            TransactionTemplate transactions
    ) {
        this.jobRepository = jobRepository;
        this.deliveryRepository = deliveryRepository;
        this.paymentRepository = paymentRepository;
        this.jobService = jobService;
        this.taskService = taskService;
        this.paymentService = paymentService;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.deadlinePolicy = deadlinePolicy;
        this.transactions = transactions;
    }

    /** La consulta a Pagadito va fuera de la transaccion para no retener filas ni conexion. */
    public JobResponse cancel(Integer currentUserId, Integer jobId, String reason) {
        paymentService.syncBeforeCancelling(currentUserId, jobId);
        return transactions.execute(status -> cancelUnpaidJob(currentUserId, jobId, reason));
    }

    /**
     * El pago se bloquea primero, en el mismo orden que la confirmacion de Pagadito: o el
     * cobro llega antes y no se cancela, o llega despues y encuentra el pago cancelado.
     */
    private JobResponse cancelUnpaidJob(Integer currentUserId, Integer jobId, String reason) {
        Pago payment = paymentRepository.findByIdTrabajoForUpdate(jobId).orElse(null);
        TrabajoAsignado job = jobService.findJobEntityForUpdate(jobId);
        Tarea task = taskService.findTaskEntityForUpdate(job.getIdTarea());
        boolean isStudent = job.getIdEstudiante().equals(currentUserId);
        if (!isStudent && !task.getIdCliente().equals(currentUserId)) {
            throw new ForbiddenOperationException("Solo quienes participan en el trabajo pueden cancelarlo.");
        }
        if (JOB_CANCELLED.equals(job.getEstadoTrabajo())) {
            throw new ResourceConflictException("Este trabajo ya está cancelado.");
        }
        if (deliveryRepository.existsByIdTrabajo(jobId)) {
            throw new ResourceConflictException(
                    "Este trabajo ya tiene una entrega, así que no se puede cancelar."
            );
        }
        if (payment != null) {
            paymentService.cancelUnpaid(payment);
        }
        if (!CANCELLABLE_JOB_STATES.contains(job.getEstadoTrabajo())) {
            throw new ResourceConflictException("Este trabajo ya no se puede cancelar.");
        }

        String cleanReason = reason == null || reason.isBlank() ? null : reason.trim();
        close(job, task, currentUserId, cleanReason);
        notificationService.create(
                isStudent ? task.getIdCliente() : job.getIdEstudiante(),
                "Trabajo cancelado",
                (isStudent ? "El estudiante" : "El cliente") + " canceló " + task.getTitulo() + "."
                        + (cleanReason == null ? "" : " Motivo: " + cleanReason),
                TipoNotificacion.TRABAJO,
                jobId
        );
        JobResponse response = JobResponse.fromEntity(job, task);
        return payment == null
                ? response
                : response.withPayment(PaymentResponse.fromEntity(payment, currentUserId));
    }

    private void close(TrabajoAsignado job, Tarea task, Integer userId, String reason) {
        String previousState = job.getEstadoTrabajo();
        job.setEstadoTrabajo(JOB_CANCELLED);
        jobRepository.save(job);
        task.setEstadoTarea(TASK_CANCELLED);
        taskService.save(task);
        Map<String, Object> after = new HashMap<>();
        after.put("estadoTrabajo", JOB_CANCELLED);
        after.put("motivo", reason);
        auditService.record(
                userId, "CANCELAR_TRABAJO", "trabajos_asignados", job.getIdTrabajo(),
                Map.of("estadoTrabajo", previousState), after, null, null
        );
    }

    public List<Integer> findUnpaidToWarn() {
        return deadlinePolicy.cancelsUnpaid()
                ? jobRepository.findUnpaidWithoutNotice(
                        deadlinePolicy.paymentNoticeCutoff(LocalDateTime.now()), BATCH
                )
                : List.of();
    }

    public List<Integer> findUnpaidPastDeadline() {
        LocalDateTime now = LocalDateTime.now();
        return deadlinePolicy.cancelsUnpaid()
                ? jobRepository.findUnpaidNoticedBefore(
                        now.minus(DeadlinePolicy.PAYMENT_NOTICE), deadlinePolicy.paymentStartCutoff(now), BATCH
                )
                : List.of();
    }

    public boolean warnAboutUnpaidJob(Integer jobId) {
        return Boolean.TRUE.equals(transactions.execute(status -> {
            TrabajoAsignado job = jobService.findJobEntityForUpdate(jobId);
            LocalDateTime now = LocalDateTime.now();
            if (job.getFechaAvisoPago() != null || deadlinePolicy.paymentDeadline(job, now) == null) {
                return false;
            }
            job.setFechaAvisoPago(now);
            jobRepository.save(job);
            Tarea task = taskService.findTaskEntity(job.getIdTarea());
            notificationService.create(
                    task.getIdCliente(),
                    "Falta tu pago",
                    "Pagá " + task.getTitulo() + " antes del "
                            + DeadlinePolicy.readable(deadlinePolicy.paymentDeadline(job, now))
                            + ". Si no, el trabajo se cancela.",
                    TipoNotificacion.TRABAJO,
                    jobId
            );
            return true;
        }));
    }

    /** Nadie pidio cancelar, asi que ante cualquier duda sobre el pago el trabajo se queda como esta. */
    public boolean cancelUnpaidPastDeadline(Integer jobId) {
        paymentService.syncBeforeExpiring(jobId);
        return Boolean.TRUE.equals(transactions.execute(status -> {
            Pago payment = paymentRepository.findByIdTrabajoForUpdate(jobId).orElseThrow();
            TrabajoAsignado job = jobService.findJobEntityForUpdate(jobId);
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime deadline = deadlinePolicy.paymentDeadline(job, now);
            boolean payingNow = payment.getFechaExpiracion() != null && payment.getFechaExpiracion().isAfter(now);
            if (job.getFechaAvisoPago() == null || deadline == null || deadline.isAfter(now) || payingNow) {
                return false;
            }
            Tarea task = taskService.findTaskEntityForUpdate(job.getIdTarea());
            paymentService.cancelUnpaid(payment);
            close(job, task, null, "Falta de pago");
            notificationService.create(
                    task.getIdCliente(),
                    UNPAID_TITLE,
                    "Pasó el plazo para pagar " + task.getTitulo()
                            + ". Si todavía lo necesitás, publicá la tarea de nuevo.",
                    TipoNotificacion.TRABAJO,
                    jobId
            );
            notificationService.create(
                    job.getIdEstudiante(),
                    UNPAID_TITLE,
                    "El cliente no pagó " + task.getTitulo() + " a tiempo. Ya podés tomar otro trabajo.",
                    TipoNotificacion.TRABAJO,
                    jobId
            );
            return true;
        }));
    }
}
