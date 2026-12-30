import Foundation

// Modelos del módulo `finance`.

/// `finance/dto/PaymentResponse`
struct Payment: Codable, Identifiable, Equatable {
    let idPago: Int
    let idTrabajo: Int
    let idCliente: Int
    let idEstudiante: Int
    let proveedorPago: String?
    let entornoPago: String?
    let metodoPago: String
    let monedaCobro: String
    let montoEstudiante: Decimal
    let porcentajeComisionPlataforma: Decimal?
    let comisionPlataforma: Decimal?
    /// El cliente la paga por encima del precio acordado.
    let comisionCliente: Decimal?
    /// Al estudiante se le retiene del precio acordado.
    let comisionEstudiante: Decimal?
    let comisionProcesador: Decimal?
    let impuestoProcesador: Decimal?
    let montoTotalCliente: Decimal
    let estadoPago: String
    let referenciaComercio: String?
    let fechaCreacion: Date?
    let fechaActualizacion: Date?
    let fechaExpiracion: Date?
    let fechaConfirmacion: Date?
    let fechaLiberacion: Date?
    /// Lo calcula el backend: indica si el cliente puede abrir checkout ahora.
    let puedePagar: Bool

    var id: Int { idPago }

    var estadoLegible: String { Domain.EstadoPago.label(estadoPago) }
    var esEfectivo: Bool { metodoPago == Domain.MetodoPago.efectivo.rawValue }
    var esProtegido: Bool { metodoPago == Domain.MetodoPago.pagadito.rawValue }
    var fondosRetenidos: Bool { estadoPago == Domain.EstadoPago.fondosRetenidos }
    var enDisputa: Bool { estadoPago == Domain.EstadoPago.enDisputa }
    var esSandbox: Bool { entornoPago == "SANDBOX" }

    /// `montoEstudiante` ya viene con la comisión del estudiante descontada.
    var montoAcordado: Decimal { montoEstudiante + (comisionEstudiante ?? 0) }

    /// Cargos de la pasarela con su impuesto. Los paga el cliente.
    var cargosProcesador: Decimal { (comisionProcesador ?? 0) + (impuestoProcesador ?? 0) }

    /// Cada parte ve solo su propia comisión, y las cuentas le cierran.
    func desglose(paraCliente: Bool) -> [PaymentLine] {
        var lines = [PaymentLine(label: "Precio acordado", monto: montoAcordado, icon: "tag")]
        if paraCliente {
            if let comisionCliente, comisionCliente > 0 {
                lines.append(
                    PaymentLine(label: "Comisión de T4KASH", monto: comisionCliente, icon: "percent")
                )
            }
            if cargosProcesador > 0 {
                lines.append(
                    PaymentLine(label: "Cargos de Pagadito", monto: cargosProcesador, icon: "creditcard")
                )
            }
            lines.append(
                PaymentLine(
                    label: "Total a pagar",
                    monto: montoTotalCliente,
                    icon: "sum",
                    esTotal: true
                )
            )
        } else {
            if let comisionEstudiante, comisionEstudiante > 0 {
                lines.append(
                    PaymentLine(
                        label: "Comisión que se te retiene",
                        monto: comisionEstudiante,
                        icon: "percent"
                    )
                )
            }
            lines.append(
                PaymentLine(
                    label: "Recibirás",
                    monto: montoEstudiante,
                    icon: "person.badge.key",
                    esTotal: true
                )
            )
        }
        return lines
    }
}

/// Renglón del desglose de un pago.
struct PaymentLine: Identifiable, Equatable {
    let label: String
    let monto: Decimal
    let icon: String
    var esTotal = false

    var id: String { label }
}

/// Cotización que ve el cliente antes de aceptar una postulación. Repite el
/// cálculo de `PaymentService.createForAcceptedApplication`.
struct PaymentQuote: Equatable {
    let montoAcordado: Decimal
    let comisionCliente: Decimal
    let comisionEstudiante: Decimal

    var totalCliente: Decimal { montoAcordado + comisionCliente }
    var recibeEstudiante: Decimal { montoAcordado - comisionEstudiante }

    init(monto: Decimal, metodo: Domain.MetodoPago) {
        montoAcordado = monto
        // El efectivo va directo entre las partes y no paga comisión.
        let cobraComision = metodo == .pagadito
        comisionCliente = cobraComision
            ? Self.comision(sobre: monto, porcentaje: Domain.Comision.porcentajeCliente)
            : 0
        comisionEstudiante = cobraComision
            ? Self.comision(sobre: monto, porcentaje: Domain.Comision.porcentajeEstudiante)
            : 0
    }

    private static func comision(sobre monto: Decimal, porcentaje: Decimal) -> Decimal {
        var exacta = monto * porcentaje / 100
        var redondeada = Decimal()
        NSDecimalRound(&redondeada, &exacta, 2, .plain)
        return redondeada
    }
}

/// `finance/dto/CheckoutResponse`
struct Checkout: Codable {
    let idPago: Int
    let checkoutUrl: String
    let estadoPago: String?
}

/// `finance/dto/WalletMovementResponse`
struct WalletMovement: Codable, Identifiable, Equatable {
    let idTransaccion: Int64
    let idPago: Int?
    let tipoMovimiento: String
    let saldoAfectado: String
    let monto: Decimal
    let moneda: String
    let estadoMovimiento: String?
    let proveedorPago: String?
    let descripcion: String?
    let fechaRegistro: Date?

    var id: Int64 { idTransaccion }

    /// `saldo_afectado` distingue entre balance disponible y fondos retenidos.
    var afectaDisponible: Bool { saldoAfectado.uppercased().contains("DISPONIBLE") }
}

/// `finance/dto/PaymentDisputeResponse`
struct PaymentDispute: Codable, Identifiable, Equatable {
    let idDisputa: Int
    let idPago: Int
    let idUsuarioAbre: Int
    let idAdminAsignado: Int?
    let motivo: String
    let descripcion: String
    let solucionSolicitada: String
    let montoDisputado: Decimal
    let estadoDisputa: String
    let prioridad: String?
    let fechaApertura: Date?
    let fechaLimiteRespuesta: Date?
    let fechaActualizacion: Date?
    let fechaResolucion: Date?
    let resolucion: String?

    var id: Int { idDisputa }
    var resuelta: Bool { fechaResolucion != nil }
    var solucionLegible: String {
        Domain.SolucionDisputa(rawValue: solucionSolicitada)?.label
            ?? solucionSolicitada.humanizedCode
    }
}

/// `finance/dto/RefundResponse`
struct Refund: Codable, Identifiable, Equatable {
    let idReembolso: Int
    let idPago: Int
    let idDisputa: Int?
    let montoReembolso: Decimal
    let moneda: String
    let motivo: String?
    let estadoReembolso: String
    let fechaSolicitud: Date?
    let fechaConfirmacion: Date?

    var id: Int { idReembolso }
}

/// `finance/dto/PayoutResponse`
struct Payout: Codable, Identifiable, Equatable {
    let idDesembolso: Int
    let idPago: Int
    let idEstudiante: Int
    let montoDesembolso: Decimal
    let moneda: String
    let proveedorDesembolso: String?
    let estadoDesembolso: String
    let fechaCreacion: Date?
    let fechaConfirmacion: Date?

    var id: Int { idDesembolso }
}

/// `finance/dto/WalletResponse`
struct Wallet: Codable, Equatable {
    let moneda: String
    let balanceDisponible: Decimal
    let fondosRetenidos: Decimal
    let totalGanado: Decimal
    let pagos: [Payment]
    let movimientos: [WalletMovement]
    let disputas: [PaymentDispute]
    let reembolsos: [Refund]
    let desembolsos: [Payout]
    // Un servidor anterior a los retiros no los envía.
    var enRetiro: Decimal? = nil
    var totalRetirado: Decimal? = nil
    var montoMinimoRetiro: Decimal? = nil
    var saldoDePrueba: Bool? = nil

    var admiteRetiros: Bool { montoMinimoRetiro != nil }
    var minimoRetiro: Decimal { montoMinimoRetiro ?? 0 }

    /// Estado vacío coherente para el primer render, antes de la primera carga.
    static let empty = Wallet(
        moneda: "NIO",
        balanceDisponible: 0,
        fondosRetenidos: 0,
        totalGanado: 0,
        pagos: [],
        movimientos: [],
        disputas: [],
        reembolsos: [],
        desembolsos: []
    )
}

// MARK: - Peticiones

struct CreatePaymentDisputeRequest: Encodable {
    let motivo: String
    let descripcion: String
    let solucionSolicitada: String
}

struct ResolvePaymentDisputeRequest: Encodable {
    let decision: String
    let resolucion: String
}
