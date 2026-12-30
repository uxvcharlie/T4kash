package com.t4kash.api.marketplace.service;

import com.t4kash.api.communication.service.ConversationService;
import com.t4kash.api.communication.service.NotificationService;
import com.t4kash.api.exception.ForbiddenOperationException;
import com.t4kash.api.exception.AccountNotVerifiedException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.marketplace.dto.CreateApplicationRequest;
import com.t4kash.api.marketplace.dto.JobResponse;
import com.t4kash.api.marketplace.entity.Postulacion;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import com.t4kash.api.marketplace.entity.UsuarioEstudiante;
import com.t4kash.api.marketplace.repository.ApplicationKeysProjection;
import com.t4kash.api.marketplace.repository.CategoriaTareaRepository;
import com.t4kash.api.marketplace.repository.PostulacionRepository;
import com.t4kash.api.marketplace.repository.TareaRepository;
import com.t4kash.api.marketplace.repository.TrabajoAsignadoRepository;
import com.t4kash.api.marketplace.repository.UsuarioEstudianteRepository;
import com.t4kash.api.identity.service.IdentityVerificationPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {
    @Mock
    private CategoriaTareaRepository categoriaRepository;
    @Mock
    private TareaRepository tareaRepository;
    @Mock
    private PostulacionRepository postulacionRepository;
    @Mock
    private TrabajoAsignadoRepository trabajoRepository;
    @Mock
    private UsuarioEstudianteRepository estudianteRepository;
    @Mock
    private ConversationService conversationService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private IdentityVerificationPolicyService identityVerificationPolicy;

    private ApplicationService service;

    @BeforeEach
    void setUp() {
        TaskService taskService = new TaskService(
                categoriaRepository,
                tareaRepository,
                postulacionRepository,
                trabajoRepository
        );
        service = new ApplicationService(
                postulacionRepository,
                trabajoRepository,
                estudianteRepository,
                taskService,
                conversationService,
                notificationService,
                null,
                identityVerificationPolicy,
                null,
                new DeadlinePolicy(7, 24)
        );
        lenient().when(identityVerificationPolicy.isApproved(any())).thenReturn(true);
    }

    @Test
    void expiredTaskRejectsNewApplications() {
        Tarea expiredTask = task(
                10,
                "PUBLICADA",
                LocalDateTime.now().minusMinutes(1)
        );
        when(tareaRepository.findById(10)).thenReturn(Optional.of(expiredTask));

        ResourceConflictException error = assertThrows(
                ResourceConflictException.class,
                () -> service.applyToTask(
                        1,
                        10,
                        new CreateApplicationRequest(
                                "Quiero participar.",
                                new BigDecimal("20.00")
                        )
                )
        );

        assertEquals(
                "El plazo para postularse a esta tarea ya terminó.",
                error.getMessage()
        );
        assertEquals("CERRADA", expiredTask.getEstadoTarea());
    }

    @Test
    void acceptingApplicationRejectsRemainingPendingApplications() {
        Tarea task = task(
                10,
                "PUBLICADA",
                LocalDateTime.now().plusDays(1)
        );
        Postulacion accepted = application(100, 10, 1);
        Postulacion remaining = application(101, 10, 2);

        mockApplicationToAccept(accepted);
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.empty());
        when(tareaRepository.findByIdForUpdate(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.findByIdForUpdate(1))
                .thenReturn(Optional.of(new UsuarioEstudiante()));
        when(trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(eq(1), any()))
                .thenReturn(0L);
        when(
                postulacionRepository
                        .findByIdTareaAndEstadoPostulacionAndIdPostulacionNot(
                                10,
                                "PENDIENTE",
                                100
                        )
        ).thenReturn(List.of(remaining));
        when(trabajoRepository.save(any(TrabajoAsignado.class)))
                .thenAnswer(invocation -> {
                    TrabajoAsignado job = invocation.getArgument(0);
                    job.setIdTrabajo(50);
                    return job;
                });

        JobResponse response = service.acceptApplication(1, 100);

        assertEquals(50, response.idTrabajo());
        assertEquals("ASIGNADA", task.getEstadoTarea());
        assertEquals("ACEPTADA", accepted.getEstadoPostulacion());
        assertEquals("RECHAZADA", remaining.getEstadoPostulacion());
        verify(postulacionRepository).saveAll(List.of(remaining));
    }

    @Test
    void rejectedStudentCanApplyAgainWithSecondAttempt() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusDays(1));
        Postulacion previous = application(90, 10, 2);
        previous.setEstadoPostulacion("RECHAZADA");
        previous.setNumeroIntento(1);
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.existsById(2)).thenReturn(true);
        when(trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(eq(2), any()))
                .thenReturn(0L);
        when(
                postulacionRepository
                        .findFirstByIdTareaAndIdEstudianteOrderByNumeroIntentoDesc(10, 2)
        ).thenReturn(Optional.of(previous));
        when(postulacionRepository.save(any(Postulacion.class)))
                .thenAnswer(invocation -> {
                    Postulacion application = invocation.getArgument(0);
                    application.setIdPostulacion(100);
                    return application;
                });

        var response = service.applyToTask(
                2,
                10,
                new CreateApplicationRequest(
                        "Nueva propuesta con cambios.",
                        new BigDecimal("18.00")
                )
        );

        assertEquals(2, response.numeroIntento());
        assertEquals("PENDIENTE", response.estadoPostulacion());
    }

    @Test
    void applicationWithoutPriceKeepsTheBudgetPublishedAtThatMoment() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusDays(1));
        task.setPresupuesto(new BigDecimal("150.00"));
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.existsById(2)).thenReturn(true);
        when(postulacionRepository.save(any(Postulacion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.applyToTask(2, 10, new CreateApplicationRequest("Me interesa.", null));
        task.setPresupuesto(new BigDecimal("50.00"));

        assertEquals(new BigDecimal("150.00"), response.precioPropuesto());
    }

    @Test
    void studentCannotExceedThreeApplicationAttempts() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusDays(1));
        Postulacion previous = application(90, 10, 2);
        previous.setEstadoPostulacion("RECHAZADA");
        previous.setNumeroIntento(3);
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.existsById(2)).thenReturn(true);
        when(trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(eq(2), any()))
                .thenReturn(0L);
        when(
                postulacionRepository
                        .findFirstByIdTareaAndIdEstudianteOrderByNumeroIntentoDesc(10, 2)
        ).thenReturn(Optional.of(previous));

        assertThrows(
                ResourceConflictException.class,
                () -> service.applyToTask(
                        2,
                        10,
                        new CreateApplicationRequest(
                                "Cuarta propuesta.",
                                new BigDecimal("18.00")
                        )
                )
        );
    }

    @Test
    void pendingCashConfirmationCountsTowardActiveJobLimit() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusDays(1));
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.existsById(2)).thenReturn(true);
        when(trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(
                2,
                Set.of("EN_PROCESO", "PENDIENTE_PAGO", "PAGO_EFECTIVO_PENDIENTE")
        )).thenReturn(2L);

        ResourceConflictException error = assertThrows(
                ResourceConflictException.class,
                () -> service.applyToTask(
                        2,
                        10,
                        new CreateApplicationRequest(
                                "Quiero participar.",
                                new BigDecimal("20.00")
                        )
                )
        );

        assertEquals(
                "Ya tenés dos trabajos en proceso. Terminá uno antes de postularte.",
                error.getMessage()
        );
    }

    @Test
    void secondActiveJobCancelsOtherPendingApplications() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusDays(1));
        Postulacion accepted = application(100, 10, 2);
        accepted.setNumeroIntento(1);
        Postulacion otherPending = application(110, 20, 2);
        otherPending.setNumeroIntento(1);
        mockApplicationToAccept(accepted);
        when(tareaRepository.findByIdForUpdate(10)).thenReturn(Optional.of(task));
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.empty());
        when(estudianteRepository.findByIdForUpdate(2))
                .thenReturn(Optional.of(new UsuarioEstudiante()));
        when(trabajoRepository.countByIdEstudianteAndEstadoTrabajoIn(eq(2), any()))
                .thenReturn(1L);
        when(
                postulacionRepository.findByIdEstudianteAndEstadoPostulacion(
                        2,
                        "PENDIENTE"
                )
        ).thenReturn(List.of(otherPending));
        when(trabajoRepository.save(any(TrabajoAsignado.class)))
                .thenAnswer(invocation -> {
                    TrabajoAsignado job = invocation.getArgument(0);
                    job.setIdTrabajo(50);
                    return job;
                });

        service.acceptApplication(1, 100);

        assertEquals("CANCELADA_LIMITE", otherPending.getEstadoPostulacion());
    }

    @Test
    void acceptingApplicationRejectsUsersWhoDoNotOwnTheTask() {
        Postulacion application = application(100, 10, 2);
        mockApplicationToAccept(application);
        when(tareaRepository.findByIdForUpdate(10)).thenReturn(Optional.of(task(
                10,
                "PUBLICADA",
                LocalDateTime.now().plusDays(1)
        )));

        ForbiddenOperationException error = assertThrows(
                ForbiddenOperationException.class,
                () -> service.acceptApplication(99, 100)
        );

        assertEquals(
                "Solo el propietario de la tarea puede realizar esta accion.",
                error.getMessage()
        );
    }

    @Test
    void acceptingApplicationRequiresVerifiedClient() {
        Postulacion application = application(100, 10, 2);
        mockApplicationToAccept(application);
        when(tareaRepository.findByIdForUpdate(10)).thenReturn(Optional.of(task(
                10,
                "PUBLICADA",
                LocalDateTime.now().plusDays(1)
        )));
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.empty());
        when(estudianteRepository.findByIdForUpdate(2))
                .thenReturn(Optional.of(new UsuarioEstudiante()));
        doThrow(new AccountNotVerifiedException("Verifica tu identidad desde Perfil."))
                .when(identityVerificationPolicy)
                .requireApproved(1, "aceptar una postulación");

        assertThrows(
                AccountNotVerifiedException.class,
                () -> service.acceptApplication(1, 100)
        );
    }

    @Test
    void claimingQuickTaskCreatesAcceptedApplicationAndAssignedJob() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusHours(1));
        task.setTipoOportunidad("RAPIDA");
        task.setModalidad("PRESENCIAL");
        task.setLatitud(new BigDecimal("12.114990"));
        task.setLongitud(new BigDecimal("-86.236170"));
        task.setFechaLimite(LocalDateTime.now().plusHours(3));
        when(tareaRepository.findByIdForUpdate(10)).thenReturn(Optional.of(task));
        when(estudianteRepository.findByIdForUpdate(2))
                .thenReturn(Optional.of(new UsuarioEstudiante()));
        when(trabajoRepository.findByIdTarea(10)).thenReturn(Optional.empty());
        when(postulacionRepository.save(any(Postulacion.class)))
                .thenAnswer(invocation -> {
                    Postulacion application = invocation.getArgument(0);
                    application.setIdPostulacion(100);
                    return application;
                });
        when(trabajoRepository.save(any(TrabajoAsignado.class)))
                .thenAnswer(invocation -> {
                    TrabajoAsignado job = invocation.getArgument(0);
                    job.setIdTrabajo(50);
                    return job;
                });

        JobResponse response = service.claimQuickTask(2, 10);

        assertEquals(50, response.idTrabajo());
        assertEquals("ASIGNADA", task.getEstadoTarea());
        assertEquals("EN_PROCESO", response.estadoTrabajo());
        assertEquals(3, Duration.between(
                response.fechaInicio(),
                response.fechaEntregaEsperada()
        ).toHours());
        verify(conversationService).ensureForAcceptedApplication(any(), any());
    }

    @Test
    void quickTaskCannotUseRegularApplicationFlow() {
        Tarea task = task(10, "PUBLICADA", LocalDateTime.now().plusHours(1));
        task.setTipoOportunidad("RAPIDA");
        when(tareaRepository.findById(10)).thenReturn(Optional.of(task));

        ResourceConflictException error = assertThrows(
                ResourceConflictException.class,
                () -> service.applyToTask(
                        2,
                        10,
                        new CreateApplicationRequest("Quiero tomarla.", new BigDecimal("20.00"))
                )
        );

        assertEquals(
                "Las tareas rápidas se toman directamente desde el radar.",
                error.getMessage()
        );
    }

    private void mockApplicationToAccept(Postulacion application) {
        ApplicationKeysProjection keys = new ApplicationKeysProjection() {
            @Override
            public Integer getIdTarea() {
                return application.getIdTarea();
            }

            @Override
            public Integer getIdEstudiante() {
                return application.getIdEstudiante();
            }
        };
        Integer id = application.getIdPostulacion();
        when(postulacionRepository.findKeysByIdPostulacion(id)).thenReturn(Optional.of(keys));
        lenient().when(postulacionRepository.findByIdForUpdate(id)).thenReturn(Optional.of(application));
    }

    private Tarea task(
            Integer id,
            String status,
            LocalDateTime applicationDeadline
    ) {
        Tarea task = new Tarea();
        task.setIdTarea(id);
        task.setTitulo("Oportunidad de prueba");
        task.setDescripcion("Descripcion completa para la oportunidad de prueba.");
        task.setPresupuesto(new BigDecimal("25.00"));
        task.setFechaPublicacion(LocalDateTime.now().minusHours(1));
        task.setFechaLimitePostulacion(applicationDeadline);
        task.setFechaLimite(applicationDeadline.plusDays(2));
        task.setEstadoTarea(status);
        task.setIdCategoria(1);
        task.setIdCliente(1);
        task.setTipoOportunidad("TAREA");
        task.setModalidad("REMOTA");
        task.setVisibilidad("PUBLICA");
        return task;
    }

    private Postulacion application(
            Integer id,
            Integer taskId,
            Integer studentId
    ) {
        Postulacion application = new Postulacion();
        application.setIdPostulacion(id);
        application.setIdTarea(taskId);
        application.setIdEstudiante(studentId);
        application.setMensaje("Propuesta de prueba.");
        application.setPrecioPropuesto(new BigDecimal("20.00"));
        application.setFechaPostulacion(LocalDateTime.now().minusMinutes(10));
        application.setEstadoPostulacion("PENDIENTE");
        application.setNumeroIntento(1);
        return application;
    }
}
