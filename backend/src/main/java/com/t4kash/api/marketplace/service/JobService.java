package com.t4kash.api.marketplace.service;

import com.t4kash.api.config.PaginationSupport;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.finance.dto.PaymentResponse;
import com.t4kash.api.finance.entity.Pago;
import com.t4kash.api.finance.repository.PagoRepository;
import com.t4kash.api.marketplace.dto.JobResponse;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Centraliza las consultas de TrabajoAsignado que utilizan DeliveryService y
 * CalificacionService. La creacion permanece en ApplicationService.acceptApplication
 * porque forma parte de aceptar una postulacion y no constituye una operacion aislada.
 */
@Service
public class JobService {
    private final TrabajoAsignadoRepository trabajoRepository;
    private final TaskService taskService;
    private final PagoRepository paymentRepository;
    private final DeadlinePolicy deadlinePolicy;

    @Autowired
    public JobService(
            TrabajoAsignadoRepository trabajoRepository,
            TaskService taskService,
            PagoRepository paymentRepository,
            DeadlinePolicy deadlinePolicy
    ) {
        this.trabajoRepository = trabajoRepository;
        this.taskService = taskService;
        this.paymentRepository = paymentRepository;
        this.deadlinePolicy = deadlinePolicy;
    }

    public JobService(TrabajoAsignadoRepository trabajoRepository, TaskService taskService) {
        this(trabajoRepository, taskService, null, null);
    }

    @Transactional(readOnly = true)
    public List<JobResponse> listJobs(Integer currentUserId, int page, int size) {
        List<TrabajoAsignado> jobs = trabajoRepository.findVisibleToUser(
                currentUserId,
                PaginationSupport.page(page, size)
        );
        if (jobs.isEmpty()) {
            return List.of();
        }
        Map<Integer, Tarea> tasks = taskService.findTasksById(
                jobs.stream().map(TrabajoAsignado::getIdTarea).toList()
        );
        Map<Integer, Pago> payments = paymentRepository
                .findByIdTrabajoIn(jobs.stream().map(TrabajoAsignado::getIdTrabajo).toList())
                .stream()
                .collect(Collectors.toMap(Pago::getIdTrabajo, Function.identity()));
        LocalDateTime now = LocalDateTime.now();
        return jobs.stream()
                .map(job -> {
                    JobResponse response = JobResponse.fromEntity(job, tasks.get(job.getIdTarea()))
                            .withPaymentDeadline(deadlinePolicy.paymentDeadline(job, now));
                    Pago payment = payments.get(job.getIdTrabajo());
                    return payment == null
                            ? response
                            : response.withPayment(PaymentResponse.fromEntity(payment, currentUserId));
                })
                .toList();
    }

    public TrabajoAsignado findJobEntity(Integer idTrabajo) {
        return trabajoRepository.findById(idTrabajo)
                .orElseThrow(() -> new ResourceNotFoundException("El trabajo indicado no existe."));
    }

    public TrabajoAsignado findJobEntityForUpdate(Integer idTrabajo) {
        return trabajoRepository.findByIdForUpdate(idTrabajo)
                .orElseThrow(() -> new ResourceNotFoundException("El trabajo indicado no existe."));
    }

    public void requireAssignedStudent(TrabajoAsignado trabajo, Integer currentUserId) {
        if (!trabajo.getIdEstudiante().equals(currentUserId)) {
            throw new ForbiddenOperationException(
                    "Solo el estudiante asignado puede realizar esta accion."
            );
        }
    }

    public void requireJobParticipant(TrabajoAsignado trabajo, Integer currentUserId) {
        Tarea tarea = taskService.findTaskEntity(trabajo.getIdTarea());
        boolean isParticipant =
                trabajo.getIdEstudiante().equals(currentUserId) ||
                tarea.getIdCliente().equals(currentUserId);
        if (!isParticipant) {
            throw new ForbiddenOperationException(
                    "Solo los participantes del trabajo pueden consultar esta informacion."
            );
        }
    }
}
