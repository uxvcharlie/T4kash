package com.t4kash.api.maintenance;

import com.t4kash.api.marketplace.service.DeliveryService;
import com.t4kash.api.marketplace.service.JobCancellationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Predicate;

/**
 * Lo que pasa cuando el cliente no paga o no responde. Primero se avisa y, si sigue sin responder,
 * se actua. Cada caso va por separado: si uno falla, los demas siguen y ese se reintenta.
 */
@Component
public class DeadlineJobs {
    private static final Logger LOGGER = LoggerFactory.getLogger(DeadlineJobs.class);

    private final JobCancellationService cancellationService;
    private final DeliveryService deliveryService;

    public DeadlineJobs(JobCancellationService cancellationService, DeliveryService deliveryService) {
        this.cancellationService = cancellationService;
        this.deliveryService = deliveryService;
    }

    /** Un trabajo sin pagar ocupa uno de los dos cupos del estudiante. Devuelve cuantos cancelo. */
    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "${app.scheduling.deadlines-every:PT15M}")
    public int cancelUnpaidJobs() {
        int cancelled = forEach(
                cancellationService.findUnpaidPastDeadline(), cancellationService::cancelUnpaidPastDeadline,
                "cancelar por falta de pago el trabajo"
        );
        forEach(
                cancellationService.findUnpaidToWarn(), cancellationService::warnAboutUnpaidJob,
                "avisar que falta el pago del trabajo"
        );
        if (cancelled > 0) {
            LOGGER.info("Trabajos cancelados por falta de pago: {}", cancelled);
        }
        return cancelled;
    }

    /** Sin esto, el dinero del estudiante queda retenido mientras el cliente no responda. */
    @Scheduled(initialDelayString = "PT90S", fixedDelayString = "${app.scheduling.deadlines-every:PT15M}")
    public int approveUnansweredDeliveries() {
        int approved = forEach(
                deliveryService.findUnansweredPastDeadline(), deliveryService::approveUnanswered,
                "aprobar por tiempo la entrega"
        );
        forEach(
                deliveryService.findUnansweredToWarn(), deliveryService::warnAboutUnansweredDelivery,
                "avisar que falta revisar la entrega"
        );
        if (approved > 0) {
            LOGGER.info("Entregas aprobadas por falta de respuesta: {}", approved);
        }
        return approved;
    }

    private int forEach(List<Integer> ids, Predicate<Integer> action, String description) {
        int done = 0;
        for (Integer id : ids) {
            try {
                if (action.test(id)) {
                    done++;
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("No se pudo {} {}: {}", description, id, exception.getMessage());
            }
        }
        return done;
    }
}
