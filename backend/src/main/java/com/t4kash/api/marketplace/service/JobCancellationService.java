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
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Cancela un trabajo asignado mientras el dinero no se movio y no hay entregas. */
@Service
public class JobCancellationService {
    private static final String JOB_CANCELLED = "CANCELADO";
    private static final String TASK_CANCELLED = "CANCELADA";
    private static final Set<String> CANCELLABLE_JOB_STATES = Set.of("PENDIENTE_PAGO", "EN_PROCESO");

    private final TrabajoAsignadoRepository jobRepository;
    private final EntregaRepository deliveryRepository;
    private final PagoRepository paymentRepository;
    private final JobService jobService;
    private final TaskService taskService;
    private final PaymentService paymentService;
    private final NotificationService notificationService;
    private final AuditService auditService;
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
        String previousState = job.getEstadoTrabajo();
        if (!CANCELLABLE_JOB_STATES.contains(previousState)) {
            throw new ResourceConflictException("Este trabajo ya no se puede cancelar.");
        }

        job.setEstadoTrabajo(JOB_CANCELLED);
        jobRepository.save(job);
        task.setEstadoTarea(TASK_CANCELLED);
        taskService.save(task);

        String cleanReason = reason == null || reason.isBlank() ? null : reason.trim();
        Map<String, Object> after = new HashMap<>();
        after.put("estadoTrabajo", JOB_CANCELLED);
        after.put("motivo", cleanReason);
        auditService.record(
                currentUserId, "CANCELAR_TRABAJO", "trabajos_asignados", jobId,
                Map.of("estadoTrabajo", previousState), after, null, null
        );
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
}
