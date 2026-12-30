package com.t4kash.api.marketplace.service;

import com.t4kash.api.finance.service.PaymentService;
import com.t4kash.api.marketplace.entity.Entrega;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Cuanto se espera a que el cliente pague o responda una entrega.
 *
 * <p>Un plazo nunca vence sin un margen despues del aviso. Render gratis duerme el servidor, asi
 * que el aviso puede salir tarde: en ese caso el plazo se corre y el cliente conserva su margen.
 */
@Component
public class DeadlinePolicy {
    static final Duration APPROVAL_NOTICE = Duration.ofDays(2);
    static final Duration PAYMENT_NOTICE = Duration.ofHours(4);
    private static final DateTimeFormatter READABLE =
            DateTimeFormatter.ofPattern("d 'de' MMMM 'a las' HH:mm", Locale.of("es", "NI"));

    private final Duration approvalLimit;
    private final Duration paymentLimit;

    public DeadlinePolicy(
            @Value("${app.payments.auto-approval-days:7}") int approvalDays,
            @Value("${app.payments.unpaid-job-hours:24}") int paymentHours
    ) {
        this.approvalLimit = Duration.ofDays(approvalDays);
        this.paymentLimit = Duration.ofHours(paymentHours);
    }

    /** Con 0 dias nada se aprueba solo. */
    public boolean approvesByTime() {
        return approvalLimit.isPositive();
    }

    /** Con 0 horas nada se cancela por falta de pago. */
    public boolean cancelsUnpaid() {
        return paymentLimit.isPositive();
    }

    public LocalDateTime approvalDeadline(Entrega delivery, LocalDateTime now) {
        return deadline(
                delivery.getFechaEntrega().plus(approvalLimit),
                delivery.getFechaAvisoAprobacion(), APPROVAL_NOTICE, now
        );
    }

    /** Null si el trabajo no esta esperando un pago. */
    public LocalDateTime paymentDeadline(TrabajoAsignado job, LocalDateTime now) {
        if (!cancelsUnpaid() || !PaymentService.PAYMENT_PENDING.equals(job.getEstadoTrabajo())) {
            return null;
        }
        return deadline(
                job.getFechaInicio().plus(paymentLimit), job.getFechaAvisoPago(), PAYMENT_NOTICE, now
        );
    }

    /** Las entregas enviadas hasta esta fecha ya tienen que estar avisadas. */
    LocalDateTime approvalNoticeCutoff(LocalDateTime now) {
        return now.minus(approvalLimit).plus(APPROVAL_NOTICE);
    }

    /** Lo enviado hasta esta fecha ya cumplio el plazo entero. */
    LocalDateTime approvalStartCutoff(LocalDateTime now) {
        return now.minus(approvalLimit);
    }

    LocalDateTime paymentNoticeCutoff(LocalDateTime now) {
        return now.minus(paymentLimit).plus(PAYMENT_NOTICE);
    }

    LocalDateTime paymentStartCutoff(LocalDateTime now) {
        return now.minus(paymentLimit);
    }

    static String readable(LocalDateTime date) {
        return READABLE.format(date);
    }

    private static LocalDateTime deadline(
            LocalDateTime agreed, LocalDateTime noticed, Duration margin, LocalDateTime now
    ) {
        LocalDateTime afterNotice = (noticed == null ? now : noticed).plus(margin);
        return agreed.isAfter(afterNotice) ? agreed : afterNotice;
    }
}
